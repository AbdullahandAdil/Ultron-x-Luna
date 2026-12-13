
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultone.assistant.R
import com.ultone.assistant.theme.AppColors
import com.ultone.assistant.voice.WhisperModelManager
import kotlinx.coroutines.launch

private const val MODEL_PREFS = "ultron_model_files"

private fun getModelUri(
    context: Context,
    key: String
): String? {
    return context.getSharedPreferences(
        MODEL_PREFS,
        Context.MODE_PRIVATE
    ).getString(key, null)
}

private fun getFileName(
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

private fun saveModelFile(
    context: Context,
    uri: Uri,
    key: String,
    expectedName: String
): String {

    val fileName = getFileName(context, uri)

    if (!fileName.contains(expectedName, ignoreCase = true)) {
        return "Wrong file selected"
    }

    try {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
    } catch (_: Exception) {
    }

    context.getSharedPreferences(
        MODEL_PREFS,
        Context.MODE_PRIVATE
    ).edit()
        .putString(key, uri.toString())
        .apply()

    return "Ready"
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
            if (getModelUri(context, "gemma") != null)
                "Ready" else "Not Added"
        )
    }

    var kokoroStatus by remember {
        mutableStateOf(
            if (getModelUri(context, "kokoro") != null)
                "Ready" else "Not Added"
        )
    }

    var whisperStatus by remember {
        mutableStateOf("Not Downloaded")
    }

    var whisperProgress by remember {
        mutableIntStateOf(0)
    }

    var whisperBusy by remember {
        mutableStateOf(false)
    }

    val mainHandler = remember {
        Handler(Looper.getMainLooper())
    }

    // GEMMA FILE PICKER

    val gemmaPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                gemmaStatus = saveModelFile(
                    context,
                    uri,
                    "gemma",
                    "gemma-4-E2B-it"
                )
            }
        }

    // KOKORO FILE PICKER

    val kokoroPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                kokoroStatus = saveModelFile(
                    context,
                    uri,
                    "kokoro",
                    "kokoro_int8_gpu_fp16"
                )
            }
        }

    // AUTOMATIC LOAD IF MODEL ALREADY EXISTS

    LaunchedEffect(Unit) {
        if (WhisperModelManager.isModelDownloaded(context)) {
            whisperStatus = "Loading..."

            val loaded = WhisperModelManager.loadModel(context)

            whisperStatus = if (loaded) {
                "READY"
            } else {
                "Load Failed"
            }
        }
    }

    // DOWNLOAD AND LOAD WHISPER

    fun downloadWhisper() {
        if (whisperBusy) return

        scope.launch {
            whisperBusy = true
            whisperProgress = 0
            whisperStatus = "Downloading..."

            try {
                val downloaded =
                    WhisperModelManager.downloadModel(
                        context
                    ) { progress ->
                        mainHandler.post {
                            whisperProgress = progress
                        }
                    }

                if (downloaded) {
                    whisperStatus = "Verifying..."

                    whisperProgress = 100

                    whisperStatus = "Loading..."

                    val loaded =
                        WhisperModelManager.loadModel(context)

                    whisperStatus = if (loaded) {
                        "READY"
                    } else {
                        "Load Failed"
                    }

                } else {
                    whisperStatus = "Download Failed"
                }

            } catch (error: Exception) {
                whisperStatus = "Download Failed"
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

        // API KEY GUIDE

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

                Spacer(Modifier.height(8.dp))

                Button(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(
                                        "https://aistudio.google.com/apikey"
                                    )
                                )
                            )
                        } catch (_: Exception) {
                            errorMessage =
                                "Google AI Studio open nahi ho saka."
                        }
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
            "Download ya select karke apne offline models ready karo.",
            color = AppColors.TextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))

        ModelCard(
            title = "Gemma 4 E2B",
            description = "Offline AI Brain",
            status = gemmaStatus,
            buttonText = if (gemmaStatus == "Ready")
                "CHANGE MODEL FILE" else "ADD MODEL  +",
            onClick = {
                gemmaPicker.launch(arrayOf("*/*"))
            },
            gold = gold
        )

        Spacer(Modifier.height(12.dp))

        // WHISPER DOWNLOAD CARD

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

                        Spacer(Modifier.height(4.dp))

                        Text(
                            "Speech to Text (STT)",
                            color = AppColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    Text(
                        whisperStatus,
                        color = when (whisperStatus) {
                            "READY" -> Color(0xFF69D69A)
                            "Load Failed",
                            "Download Failed" -> Color(0xFFFF7777)
                            else -> gold
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (whisperBusy || whisperStatus == "Loading...") {
                    LinearProgressIndicator(
                        progress = {
                            whisperProgress / 100f
                        },
                        modifier = Modifier.fillMaxWidth(),
                        color = gold,
                        trackColor = Color(0xFF30394A)
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        if (whisperStatus == "Downloading...")
                            "Downloading: $whisperProgress%"
                        else
                            whisperStatus,
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp
                    )

                    Spacer(Modifier.height(8.dp))
                }

                Button(
                    onClick = {
                        downloadWhisper()
                    },
                    enabled = !whisperBusy &&
                        whisperStatus != "Loading...",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(45.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = gold,
                        disabledContainerColor = Color(0xFF454545)
                    )
                ) {
                    Text(
                        when {
                            whisperBusy -> "PLEASE WAIT..."
                            whisperStatus == "READY" -> "MODEL READY  ✓"
                            else -> "DOWNLOAD WHISPER MODEL"
                        },
                        color = Color(0xFF10131B),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }

                Spacer(Modifier.height(7.dp))

                Text(
                    "Approx. 264 MB. Download ke baad SHA-256 verification aur automatic loading hogi.",
                    color = AppColors.TextSecondary,
                    fontSize = 10.sp,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        ModelCard(
            title = "Kokoro TTS",
            description = "ULTRON & LUNA Voice Engine",
            status = kokoroStatus,
            buttonText = if (kokoroStatus == "Ready")
                "CHANGE MODEL FILE" else "ADD MODEL  +",
            onClick = {
                kokoroPicker.launch(arrayOf("*/*"))
            },
            gold = gold
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "Whisper model app ke internal storage mein save hoga. Ek baar download hone ke baad dobara download karne ki zaroorat nahi hogi.",
            color = AppColors.TextSecondary,
            fontSize = 10.sp,
            lineHeight = 16.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(24.dp))

        // ERROR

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
    buttonText: String,
    onClick: () -> Unit,
    gold: Color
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
                    color = if (status == "Ready")
                        Color(0xFF69D69A)
                    else if (status == "Wrong file selected")
                        Color(0xFFFF7777)
                    else
                        Color(0xFFB5B5B5),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(43.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = gold
                )
            ) {
                Text(
                    buttonText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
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
