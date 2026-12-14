
package com.ultone.assistant.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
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
import com.ultone.assistant.data.SecureApiKeyStorage
import com.ultone.assistant.theme.AppColors
import com.ultone.assistant.voice.WhisperModelManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val MODEL_PREFS = "ultron_model_files"

private fun modelDirectory(context: Context): File {
    return File(context.filesDir, "offline_models").apply {
        if (!exists()) mkdirs()
    }
}

private fun savedModelPath(
    context: Context,
    key: String
): String? {
    val path = context.getSharedPreferences(
        MODEL_PREFS,
        Context.MODE_PRIVATE
    ).getString(key, null) ?: return null

    return if (File(path).exists()) path else null
}

private fun saveModelPath(
    context: Context,
    key: String,
    path: String
) {
    context.getSharedPreferences(
        MODEL_PREFS,
        Context.MODE_PRIVATE
    ).edit()
        .putString(key, path)
        .apply()
}

private fun getDisplayName(
    context: Context,
    uri: Uri
): String {
    var name = "model_file"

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
                name = cursor.getString(index) ?: name
            }
        }
    }

    return File(name).name
}

private fun openDownloadPage(
    context: Context,
    url: String
) {
    val intent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse(url)
    )

    try {
        intent.setPackage("com.android.chrome")
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            val fallback = Intent(
                Intent.ACTION_VIEW,
                Uri.parse(url)
            )
            context.startActivity(fallback)
        } catch (_: Exception) {
        }
    }
}

private suspend fun importFile(
    context: Context,
    uri: Uri,
    key: String
): String = withContext(Dispatchers.IO) {

    try {
        val originalName = getDisplayName(context, uri)

        if (originalName.isBlank()) {
            return@withContext "Invalid file name"
        }

        val lowerName = originalName.lowercase()

        val valid = when (key) {
            "gemma" -> {
                lowerName.contains("gemma") ||
                    lowerName.endsWith(".task") ||
                    lowerName.endsWith(".tflite") ||
                    lowerName.endsWith(".litertlm") ||
                    lowerName.endsWith(".safetensors")
            }

            "kokoro" -> {
                lowerName.contains("kokoro") ||
                    lowerName.endsWith(".litertlm")
            }

            "whisper" -> {
                lowerName == "ggml-small-q8_0.bin"
            }

            else -> false
        }

        if (!valid) {
            return@withContext "Wrong model file selected"
        }

        val destination = if (key == "whisper") {
            File(
                File(context.filesDir, "whisper").apply {
                    if (!exists()) mkdirs()
                },
                "ggml-small-q8_0.bin"
            )
        } else {
            File(
                modelDirectory(context),
                "${key}_${originalName}"
            )
        }

        val tempFile = File(
            destination.parentFile,
            "${destination.name}.part"
        )

        context.contentResolver.openInputStream(uri)?.use { input ->
            tempFile.outputStream().use { output ->
                input.copyTo(output)
                output.flush()
            }
        } ?: return@withContext "Cannot read selected file"

        if (!tempFile.exists() || tempFile.length() == 0L) {
            tempFile.delete()
            return@withContext "Selected file is empty"
        }

        if (key == "whisper") {
            if (destination.exists()) destination.delete()

            if (!tempFile.renameTo(destination)) {
                tempFile.copyTo(destination, overwrite = true)
                tempFile.delete()
            }

            val loaded = WhisperModelManager.loadModel(context)

            if (!loaded) {
                destination.delete()
                return@withContext "Whisper verification failed"
            }
        } else {
            if (destination.exists()) destination.delete()

            if (!tempFile.renameTo(destination)) {
                tempFile.copyTo(destination, overwrite = true)
                tempFile.delete()
            }

            saveModelPath(
                context,
                key,
                destination.absolutePath
            )
        }

        "Imported"

    } catch (error: Exception) {
        "Import failed: ${error.message ?: "Unknown error"}"
    }
}

@Composable
fun GeminiApiSetupScreen(
    onContinue: (String) -> Unit
) {
    val context = LocalContext.current
    val gold = Color(0xFFD9AE50)
    val scope = rememberCoroutineScope()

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
            if (savedModelPath(context, "gemma") != null)
                "IMPORTED - ENGINE PENDING"
            else "NOT IMPORTED"
        )
    }

    var kokoroStatus by remember {
        mutableStateOf(
            if (savedModelPath(context, "kokoro") != null)
                "IMPORTED - ENGINE PENDING"
            else "NOT IMPORTED"
        )
    }

    var whisperStatus by remember {
        mutableStateOf("NOT DOWNLOADED")
    }

    var whisperProgress by remember {
        mutableIntStateOf(0)
    }

    var whisperBusy by remember {
        mutableStateOf(false)
    }

    var importBusy by remember {
        mutableStateOf(false)
    }

    val handler = remember {
        Handler(Looper.getMainLooper())
    }

    // GEMMA PICKER

    val gemmaPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    importBusy = true
                    gemmaStatus = "IMPORTING..."

                    val result = importFile(
                        context,
                        uri,
                        "gemma"
                    )

                    gemmaStatus = if (result == "Imported") {
                        "IMPORTED - ENGINE PENDING"
                    } else {
                        result
                    }

                    importBusy = false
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
                    importBusy = true
                    kokoroStatus = "IMPORTING..."

                    val result = importFile(
                        context,
                        uri,
                        "kokoro"
                    )

                    kokoroStatus = if (result == "Imported") {
                        "IMPORTED - ENGINE PENDING"
                    } else {
                        result
                    }

                    importBusy = false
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
                    importBusy = true
                    whisperStatus = "IMPORTING..."

                    val result = importFile(
                        context,
                        uri,
                        "whisper"
                    )

                    whisperStatus = if (result == "Imported") {
                        "READY"
                    } else {
                        result
                    }

                    importBusy = false
                }
            }
        }

    // CHECK WHISPER ON START

    LaunchedEffect(Unit) {
        if (WhisperModelManager.isModelDownloaded(context)) {
            whisperStatus = "VERIFYING..."

            val loaded = WhisperModelManager.loadModel(context)

            whisperStatus = if (loaded) {
                "READY"
            } else {
                "VERIFICATION FAILED"
            }
        }
    }

    // DOWNLOAD WHISPER

    fun downloadWhisper() {
        if (whisperBusy || importBusy) return

        scope.launch {
            whisperBusy = true
            whisperProgress = 0
            whisperStatus = "DOWNLOADING..."

            try {
                val downloaded =
                    WhisperModelManager.downloadModel(context) { progress ->
                        handler.post {
                            whisperProgress = progress
                        }
                    }

                if (downloaded) {
                    whisperStatus = "VERIFYING..."

                    whisperProgress = 100

                    val loaded =
                        WhisperModelManager.loadModel(context)

                    whisperStatus = if (loaded) {
                        "READY"
                    } else {
                        "LOAD FAILED"
                    }
                } else {
                    whisperStatus = "DOWNLOAD FAILED"
                }

            } catch (error: Exception) {
                whisperStatus = "DOWNLOAD FAILED"
                errorMessage =
                    error.message ?: "Whisper download failed"
            } finally {
                whisperBusy = false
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

        SectionHeading("GEMINI ONLINE BRAIN", gold)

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

        Spacer(Modifier.height(8.dp))

        Text(
            "API key device ke Android Keystore encryption ke through save hogi.",
            color = AppColors.TextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = {
                openDownloadPage(
                    context,
                    "https://aistudio.google.com/apikey"
                )
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = gold
            )
        ) {
            Text(
                "GET GEMINI API KEY",
                color = Color(0xFF10131B),
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(28.dp))

        SectionHeading("OFFLINE AI MODELS", gold)

        Spacer(Modifier.height(6.dp))

        Text(
            "Model download karo, phir file import karo. Imported files app ke private storage mein rahengi.",
            color = AppColors.TextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(16.dp))

        ModelCard(
            title = "Gemma 4 E2B",
            description = "Offline AI Brain - single model file",
            status = gemmaStatus,
            gold = gold,
            downloadAction = {
                openDownloadPage(
                    context,
                    "https://huggingface.co/models?search=gemma-4-E2B-it"
                )
            },
            importAction = {
                gemmaPicker.launch(arrayOf("*/*"))
            },
            enabled = !importBusy
        )

        Spacer(Modifier.height(12.dp))

        ModelCard(
            title = "Kokoro TTS",
            description = "ULTRON & LUNA Voice Engine",
            status = kokoroStatus,
            gold = gold,
            downloadAction = {
                openDownloadPage(
                    context,
                    "https://huggingface.co/models?search=kokoro"
                )
            },
            importAction = {
                kokoroPicker.launch(arrayOf("*/*"))
            },
            enabled = !importBusy
        )

        Spacer(Modifier.height(12.dp))

        // WHISPER CARD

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
                            "Whisper Small Q8_0",
                            color = AppColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            "Speech to Text (STT)",
                            color = AppColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    Text(
                        whisperStatus,
                        color = if (whisperStatus == "READY") {
                            Color(0xFF69D69A)
                        } else {
                            gold
                        },
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (whisperBusy) {
                    LinearProgressIndicator(
                        progress = {
                            whisperProgress / 100f
                        },
                        modifier = Modifier.fillMaxWidth(),
                        color = gold,
                        trackColor = Color(0xFF30394A)
                    )

                    Text(
                        "Downloading: $whisperProgress%",
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }

                Spacer(Modifier.height(10.dp))

                Button(
                    onClick = {
                        downloadWhisper()
                    },
                    enabled = !whisperBusy && !importBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = gold
                    )
                ) {
                    Text(
                        if (whisperBusy) "PLEASE WAIT..."
                        else "DOWNLOAD WHISPER MODEL",
                        color = Color(0xFF10131B),
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        whisperPicker.launch(arrayOf("*/*"))
                    },
                    enabled = !whisperBusy && !importBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Text(
                        "IMPORT WHISPER MODEL",
                        color = gold
                    )
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    "Approx. 264 MB. SHA-256 verification aur automatic loading hogi. File name: ggml-small-q8_0.bin",
                    color = AppColors.TextSecondary,
                    fontSize = 10.sp,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            "Note: Gemma aur Kokoro ki file import ho jayegi, lekin unke inference engines abhi integrate hone baaki hain. Whisper engine ka native test pass ho chuka hai.",
            color = AppColors.TextSecondary,
            fontSize = 11.sp,
            lineHeight = 17.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(20.dp))

        if (errorMessage.isNotBlank()) {
            Text(
                errorMessage,
                color = Color(0xFFFF7777),
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))
        }

        Button(
            onClick = {
                val key = apiKey.trim()

                if (key.isEmpty()) {
                    errorMessage = "Gemini API key enter karo."
                } else {
                    try {
                        SecureApiKeyStorage.saveGeminiApiKey(
                            context,
                            key
                        )
                        onContinue(key)
                    } catch (error: Exception) {
                        errorMessage =
                            error.message ?: "API key save failed"
                    }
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
                "SAVE & CONTINUE",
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
    gold: Color,
    downloadAction: () -> Unit,
    importAction: () -> Unit,
    enabled: Boolean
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

            Spacer(Modifier.height(8.dp))

            Text(
                status,
                color = if (status.startsWith("IMPORTED")) {
                    Color(0xFF69D69A)
                } else {
                    gold
                },
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = downloadAction,
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .height(43.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = gold
                    )
                ) {
                    Text(
                        "DOWNLOAD",
                        color = Color(0xFF10131B),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = importAction,
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .height(43.dp)
                ) {
                    Text(
                        "IMPORT",
                        color = gold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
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
