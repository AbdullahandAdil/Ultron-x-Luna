
package com.ultone.assistant.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultone.assistant.R
import com.ultone.assistant.theme.AppColors
import com.ultone.assistant.voice.WhisperModelManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val MODEL_PREFS = "ultron_model_files"

private const val WHISPER_URL =
    "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q8_0.bin"

private const val GEMMA_URL =
    "https://huggingface.co/google/gemma-4-E2B-it"

private const val KOKORO_URL =
    "https://huggingface.co/litert-community/Kokoro-82M/resolve/main/kokoro_int8_gpu_fp16.litertlm"

private fun modelFile(
    context: Context,
    key: String
): File {
    val directory = File(
        context.filesDir,
        "offline_models"
    )

    if (!directory.exists()) {
        directory.mkdirs()
    }

    val fileName = when (key) {
        "gemma" -> "gemma_model"
        "kokoro" -> "kokoro_int8_gpu_fp16.litertlm"
        else -> "ggml-small-q8_0.bin"
    }

    return if (key == "whisper") {
        File(
            File(context.filesDir, "whisper"),
            "ggml-small-q8_0.bin"
        ).apply {
            parentFile?.mkdirs()
        }
    } else {
        File(directory, fileName)
    }
}

private fun getSavedModelPath(
    context: Context,
    key: String
): String? {
    return context.getSharedPreferences(
        MODEL_PREFS,
        Context.MODE_PRIVATE
    ).getString(key, null)
}

private fun isModelSaved(
    context: Context,
    key: String
): Boolean {
    val path = getSavedModelPath(context, key)
        ?: return false

    return File(path).exists() &&
        File(path).length() > 0L
}

private fun getDisplayName(
    context: Context,
    uri: Uri
): String {
    var name = ""

    context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(
                OpenableColumns.DISPLAY_NAME
            )

            if (index >= 0) {
                name = cursor.getString(index) ?: ""
            }
        }
    }

    return name
}

private suspend fun importModel(
    context: Context,
    uri: Uri,
    key: String
): String = withContext(Dispatchers.IO) {

    try {
        val originalName = getDisplayName(
            context,
            uri
        )

        val valid = when (key) {
            "whisper" ->
                originalName.equals(
                    "ggml-small-q8_0.bin",
                    ignoreCase = true
                )

            "gemma" ->
                originalName.contains(
                    "gemma",
                    ignoreCase = true
                ) ||
                originalName.equals(
                    "model.safetensors",
                    ignoreCase = true
                )

            "kokoro" ->
                originalName.contains(
                    "kokoro_int8_gpu_fp16",
                    ignoreCase = true
                )

            else -> false
        }

        if (!valid) {
            return@withContext "Wrong file selected"
        }

        val destination = modelFile(
            context,
            key
        )

        val tempFile = File(
            destination.parentFile,
            "${destination.name}.importing"
        )

        context.contentResolver
            .openInputStream(uri)
            ?.use { input ->

                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                    output.flush()
                }

            } ?: return@withContext "Cannot open selected file"

        if (!tempFile.exists() || tempFile.length() == 0L) {
            tempFile.delete()
            return@withContext "Import failed"
        }

        if (key == "whisper") {
            val expectedSize = 1L

            if (tempFile.length() < expectedSize) {
                tempFile.delete()
                return@withContext "Invalid Whisper file"
            }
        }

        if (destination.exists()) {
            destination.delete()
        }

        if (!tempFile.renameTo(destination)) {
            tempFile.copyTo(
                destination,
                overwrite = true
            )
            tempFile.delete()
        }

        context.getSharedPreferences(
            MODEL_PREFS,
            Context.MODE_PRIVATE
        ).edit()
            .putString(
                key,
                destination.absolutePath
            )
            .apply()

        "Imported"

    } catch (error: Exception) {
        "Import failed: ${error.message ?: "Unknown error"}"
    }
}

private fun openChromeDownload(
    context: Context,
    url: String
): Boolean {
    return try {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(url)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage("com.android.chrome")
        }

        context.startActivity(intent)
        true

    } catch (_: Exception) {
        try {
            val fallback = Intent(
                Intent.ACTION_VIEW,
                Uri.parse(url)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(fallback)
            true

        } catch (_: Exception) {
            false
        }
    }
}

@Composable
fun GeminiApiSetupScreen(
    onContinue: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gold = Color(0xFFD9AE50)

    var apiKey by remember {
        mutableStateOf("")
    }

    var showKey by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    var gemmaStatus by remember {
        mutableStateOf(
            if (isModelSaved(context, "gemma"))
                "ADDED" else "NOT ADDED"
        )
    }

    var whisperStatus by remember {
        mutableStateOf(
            if (WhisperModelManager.isModelDownloaded(context))
                "LOADING..." else "NOT ADDED"
        )
    }

    var kokoroStatus by remember {
        mutableStateOf(
            if (isModelSaved(context, "kokoro"))
                "ADDED" else "NOT ADDED"
        )
    }

    var importingModel by remember {
        mutableStateOf("")
    }

    var whisperBusy by remember {
        mutableStateOf(false)
    }

    // GEMMA PICKER

    val gemmaPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    importingModel = "gemma"
                    gemmaStatus = "IMPORTING..."

                    val result = importModel(
                        context,
                        uri,
                        "gemma"
                    )

                    gemmaStatus = if (result == "Imported") {
                        "ADDED"
                    } else {
                        result
                    }

                    importingModel = ""
                }
            }
        }

    // WHISPER PICKER

    val whisperPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    importingModel = "whisper"
                    whisperStatus = "IMPORTING..."

                    val result = importModel(
                        context,
                        uri,
                        "whisper"
                    )

                    if (result == "Imported") {
                        whisperStatus = "VERIFYING..."

                        val loaded =
                            WhisperModelManager.loadModel(context)

                        whisperStatus = if (loaded) {
                            "READY"
                        } else {
                            "VERIFY FAILED"
                        }
                    } else {
                        whisperStatus = result
                    }

                    importingModel = ""
                }
            }
        }

    // KOKORO PICKER

    val kokoroPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    importingModel = "kokoro"
                    kokoroStatus = "IMPORTING..."

                    val result = importModel(
                        context,
                        uri,
                        "kokoro"
                    )

                    kokoroStatus = if (result == "Imported") {
                        "ADDED"
                    } else {
                        result
                    }

                    importingModel = ""
                }
            }
        }

    // LOAD SAVED WHISPER

    LaunchedEffect(Unit) {
        if (WhisperModelManager.isModelDownloaded(context) &&
            !whisperBusy
        ) {
            whisperStatus = "LOADING..."

            val loaded =
                WhisperModelManager.loadModel(context)

            whisperStatus = if (loaded) {
                "READY"
            } else {
                "VERIFY FAILED"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 28.dp, bottom = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // LOGO

        Image(
            painter = painterResource(R.drawable.app_logo),
            contentDescription = "Ultron x Luna Logo",
            modifier = Modifier.size(110.dp)
        )

        Spacer(Modifier.height(18.dp))

        Text(
            "AI MODEL SETUP",
            color = gold,
            fontSize = 12.sp,
            letterSpacing = 3.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Connect Your Intelligence",
            color = AppColors.TextPrimary,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Ultron x Luna ko online aur offline AI se connect karo.",
            color = AppColors.TextSecondary,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(28.dp))

        // GEMINI API

        SectionHeading(
            title = "GEMINI ONLINE BRAIN",
            gold = gold
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = apiKey,
            onValueChange = {
                apiKey = it
                errorMessage = ""
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text("Enter your Gemini API key")
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            visualTransformation = if (showKey) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                TextButton(
                    onClick = {
                        showKey = !showKey
                    }
                ) {
                    Text(
                        if (showKey) "Hide" else "Show",
                        color = gold
                    )
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = gold,
                unfocusedBorderColor = AppColors.Border,
                focusedTextColor = AppColors.TextPrimary,
                unfocusedTextColor = AppColors.TextPrimary,
                cursorColor = gold
            )
        )

        Spacer(Modifier.height(10.dp))

        Text(
            "Your API key will be encrypted and stored securely on this device.",
            color = AppColors.TextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(24.dp))

        SectionHeading(
            title = "API KEY KAISE LEIN?",
            gold = gold
        )

        Spacer(Modifier.height(12.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFF172235),
            shape = RoundedCornerShape(15.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                val steps = listOf(
                    "Google AI Studio website kholo.",
                    "Google account se sign in karo.",
                    "Get API Key par tap karo.",
                    "Create API Key select karo.",
                    "API key copy karo.",
                    "Wapas aakar key yahan paste karo."
                )

                steps.forEachIndexed { index, step ->
                    Row(
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            "${index + 1}.",
                            color = gold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )

                        Spacer(Modifier.width(9.dp))

                        Text(
                            step,
                            color = AppColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 19.sp
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                }

                Button(
                    onClick = {
                        openChromeDownload(
                            context,
                            "https://aistudio.google.com/apikey"
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = gold
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "GET API KEY  ↗",
                        color = Color(0xFF10131B),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(28.dp))

        // OFFLINE MODELS

        SectionHeading(
            title = "OFFLINE AI MODELS",
            gold = gold
        )

        Spacer(Modifier.height(6.dp))

        Text(
            "Download Chrome se karo, phir Import karke app mein save karo.",
            color = AppColors.TextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))

        // GEMMA

        ModelCard(
            title = "Gemma 4 E2B",
            description = "Offline AI Brain",
            status = gemmaStatus,
            downloadText = "DOWNLOAD",
            importText = "IMPORT",
            onDownload = {
                openChromeDownload(context, GEMMA_URL)
            },
            onImport = {
                gemmaPicker.launch(arrayOf("*/*"))
            },
            gold = gold,
            busy = importingModel == "gemma"
        )

        Spacer(Modifier.height(12.dp))

        // WHISPER

        ModelCard(
            title = "Whisper Small Q8_0",
            description = "Speech to Text (STT) • Approx. 264 MB",
            status = whisperStatus,
            downloadText = "DOWNLOAD",
            importText = "IMPORT",
            onDownload = {
                openChromeDownload(context, WHISPER_URL)
            },
            onImport = {
                whisperPicker.launch(arrayOf("*/*"))
            },
            gold = gold,
            busy = importingModel == "whisper" || whisperBusy
        )

        Spacer(Modifier.height(12.dp))

        // KOKORO

        ModelCard(
            title = "Kokoro TTS",
            description = "ULTRON & LUNA Voice Engine • Approx. 295 MB",
            status = kokoroStatus,
            downloadText = "DOWNLOAD",
            importText = "IMPORT",
            onDownload = {
                openChromeDownload(context, KOKORO_URL)
            },
            onImport = {
                kokoroPicker.launch(arrayOf("*/*"))
            },
            gold = gold,
            busy = importingModel == "kokoro"
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "Import hone ke baad model app ke private storage mein save rahega. App dobara kholne par baar-baar import nahi karna padega.",
            color = AppColors.TextSecondary,
            fontSize = 10.sp,
            lineHeight = 16.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(24.dp))

        if (errorMessage.isNotBlank()) {
            Text(
                errorMessage,
                color = Color(0xFFFF7777),
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))
        }

        // CONTINUE

        Button(
            onClick = {
                val key = apiKey.trim()

                if (key.isEmpty()) {
                    errorMessage =
                        "Gemini API key enter karo."
                } else {
                    onContinue(key)
                }
            },
            enabled = apiKey.trim().isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(55.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = gold,
                disabledContainerColor = Color(0xFF454545)
            )
        ) {
            Text(
                "SAVE & CONTINUE  →",
                color = Color(0xFF10131B),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "ULTRON × LUNA",
            color = AppColors.TextMuted,
            fontSize = 10.sp,
            letterSpacing = 2.sp
        )
    }
}

@Composable
private fun ModelCard(
    title: String,
    description: String,
    status: String,
    downloadText: String,
    importText: String,
    onDownload: () -> Unit,
    onImport: () -> Unit,
    gold: Color,
    busy: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFF151C29),
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(
            1.dp,
            Color(0xFF30394A)
        )
    ) {
        Column(
            modifier = Modifier.padding(15.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        title,
                        color = AppColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        description,
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }

                Text(
                    status,
                    color = when {
                        status == "READY" ||
                            status == "ADDED" ->
                            Color(0xFF69D69A)

                        status.contains("FAILED") ||
                            status.contains("Wrong") ->
                            Color(0xFFFF7777)

                        else -> gold
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDownload,
                    enabled = !busy,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = gold
                    )
                ) {
                    Text(
                        downloadText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }

                Button(
                    onClick = onImport,
                    enabled = !busy,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = gold,
                        disabledContainerColor = Color(0xFF454545)
                    )
                ) {
                    Text(
                        if (busy) "PLEASE WAIT" else importText,
                        color = Color(0xFF10131B),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(
    title: String,
    gold: Color
) {
    Text(
        title,
        color = gold,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.fillMaxWidth()
    )
}
