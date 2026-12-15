
package com.ultone.assistant.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import com.ultone.assistant.data.ModelFileImporter
import com.ultone.assistant.data.SecureApiKeyStorage
import com.ultone.assistant.theme.AppColors
import com.ultone.assistant.voice.WhisperModelManager
import kotlinx.coroutines.launch

@Composable
fun GeminiApiSetupScreen(
    onContinue: (String) -> Unit
) {
    val context = LocalContext.current
    val gold = Color(0xFFD9AE50)
    val gemmaAccent = Color(0xFF35C9E8)
    val kokoroAccent = Color(0xFFB58AFF)
    val scope = rememberCoroutineScope()

    var apiKey by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    var gemmaStatus by remember { mutableStateOf("NOT IMPORTED") }
    var kokoroStatus by remember { mutableStateOf("NOT IMPORTED") }
    var whisperStatus by remember { mutableStateOf("NOT DOWNLOADED") }

    var whisperProgress by remember { mutableIntStateOf(0) }
    var whisperBusy by remember { mutableStateOf(false) }
    var importBusy by remember { mutableStateOf(false) }

    var gemmaFileCount by remember { mutableIntStateOf(0) }
    var kokoroFileCount by remember { mutableIntStateOf(0) }

    val gemmaPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenMultipleDocuments()
        ) { uris ->
            if (uris.isNotEmpty()) {
                scope.launch {
                    importBusy = true
                    gemmaStatus = "IMPORTING..."

                    val result = ModelFileImporter.importFiles(
                        context, "gemma", uris
                    )

                    gemmaStatus = if (result.success) {
                        gemmaFileCount = result.importedFiles.size
                        "IMPORTED - ENGINE PENDING"
                    } else {
                        errorMessage = result.message
                        "IMPORT FAILED"
                    }

                    importBusy = false
                }
            }
        }

    val kokoroPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenMultipleDocuments()
        ) { uris ->
            if (uris.isNotEmpty()) {
                scope.launch {
                    importBusy = true
                    kokoroStatus = "IMPORTING..."

                    val result = ModelFileImporter.importFiles(
                        context, "kokoro", uris
                    )

                    kokoroStatus = if (result.success) {
                        kokoroFileCount = result.importedFiles.size
                        "IMPORTED - ENGINE PENDING"
                    } else {
                        errorMessage = result.message
                        "IMPORT FAILED"
                    }

                    importBusy = false
                }
            }
        }

    val whisperPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri: Uri? ->
            if (uri != null) {
                scope.launch {
                    importBusy = true
                    whisperStatus = "IMPORTING..."

                    val result = ModelFileImporter.importFiles(
                        context, "whisper", listOf(uri)
                    )

                    whisperStatus = if (result.success) {
                        "READY"
                    } else {
                        errorMessage = result.message
                        "IMPORT FAILED"
                    }

                    importBusy = false
                }
            }
        }

    LaunchedEffect(Unit) {
        val gemmaFiles =
            ModelFileImporter.getImportedFiles(context, "gemma")

        val kokoroFiles =
            ModelFileImporter.getImportedFiles(context, "kokoro")

        gemmaFileCount = gemmaFiles.size
        kokoroFileCount = kokoroFiles.size

        if (gemmaFiles.isNotEmpty()) {
            gemmaStatus = "IMPORTED - ENGINE PENDING"
        }

        if (kokoroFiles.isNotEmpty()) {
            kokoroStatus = "IMPORTED - ENGINE PENDING"
        }

        if (WhisperModelManager.isModelDownloaded(context)) {
            whisperStatus = "VERIFYING..."

            whisperStatus = if (
                WhisperModelManager.loadModel(context)
            ) "READY" else "VERIFICATION FAILED"
        }
    }

    fun downloadWhisper() {
        if (whisperBusy || importBusy) return

        scope.launch {
            whisperBusy = true
            whisperProgress = 0
            whisperStatus = "DOWNLOADING..."

            try {
                val downloaded =
                    WhisperModelManager.downloadModel(context) {
                        progress ->
                        whisperProgress = progress
                    }

                if (downloaded) {
                    whisperStatus = "VERIFYING..."
                    whisperProgress = 100

                    whisperStatus =
                        if (WhisperModelManager.loadModel(context)) {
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
            placeholder = { Text("Enter your Gemini API key") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            visualTransformation = if (showKey) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                TextButton(onClick = { showKey = !showKey }) {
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
            "Pehle se downloaded files import karo ya model download karo. Imported files app ke private storage mein rahengi.",
            color = AppColors.TextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(18.dp))

        // GEMMA CARD

        ModelCard(
            title = "Gemma 4 E2B",
            subtitle = "OFFLINE INTELLIGENCE",
            description = "Ultron x Luna ka local AI brain. Internet ke bina text understanding aur response ke liye.",
            symbol = "✦",
            accent = gemmaAccent,
            status = gemmaStatus,
            detail = if (gemmaFileCount > 0) {
                "$gemmaFileCount file(s) imported"
            } else {
                "Apni Gemma model files select karo"
            },
            feature = "LOCAL AI BRAIN",
            downloadAction = {
                openDownloadPage(
                    context,
                    "https://huggingface.co/models?search=gemma-4-E2B-it"
                )
            },
            importAction = {
                gemmaPicker.launch(arrayOf("*/*"))
            },
            enabled = !importBusy && !whisperBusy
        )

        Spacer(Modifier.height(16.dp))

        // KOKORO CARD

        ModelCard(
            title = "Kokoro TTS",
            subtitle = "VOICE GENERATION SYSTEM",
            description = "ULTRON aur LUNA ke liye natural AI voice generation engine.",
            symbol = "♫",
            accent = kokoroAccent,
            status = kokoroStatus,
            detail = if (kokoroFileCount > 0) {
                "$kokoroFileCount file(s) imported"
            } else {
                "Kokoro model aur required voice files select karo"
            },
            feature = "AI VOICE ENGINE",
            downloadAction = {
                openDownloadPage(
                    context,
                    "https://huggingface.co/models?search=kokoro"
                )
            },
            importAction = {
                kokoroPicker.launch(arrayOf("*/*"))
            },
            enabled = !importBusy && !whisperBusy
        )

        Spacer(Modifier.height(16.dp))

        // WHISPER CARD

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFF151C29),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0xFF30394A))
        ) {
            Column(Modifier.padding(16.dp)) {

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Whisper Small Q8_0",
                            color = AppColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            "Speech to Text (STT)",
                            color = AppColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    StatusLabel(whisperStatus, Color(0xFF69D69A))
                }

                Spacer(Modifier.height(12.dp))

                if (whisperBusy) {
                    LinearProgressIndicator(
                        progress = { whisperProgress / 100f },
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
                    onClick = { downloadWhisper() },
                    enabled = !whisperBusy && !importBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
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
                        .height(48.dp)
                ) {
                    Text(
                        "IMPORT WHISPER MODEL",
                        color = gold
                    )
                }

                Spacer(Modifier.height(8.dp))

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
            "Gemma aur Kokoro files import hongi, lekin unke inference engines abhi integrate hone baaki hain. Whisper native engine test pass ho chuka hai.",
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
                            context, key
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
    subtitle: String,
    description: String,
    symbol: String,
    accent: Color,
    status: String,
    detail: String,
    feature: String,
    downloadAction: () -> Unit,
    importAction: () -> Unit,
    enabled: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFF151C29),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Column(Modifier.padding(16.dp)) {

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(54.dp),
                    color = accent.copy(alpha = 0.13f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        accent.copy(alpha = 0.5f)
                    )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            symbol,
                            color = accent,
                            fontSize = 29.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.width(13.dp))

                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        color = AppColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(3.dp))

                    Text(
                        subtitle,
                        color = accent,
                        fontSize = 9.sp,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(15.dp))

            Text(
                description,
                color = AppColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 19.sp
            )

            Spacer(Modifier.height(14.dp))

            Surface(
                color = accent.copy(alpha = 0.09f),
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(
                    1.dp,
                    accent.copy(alpha = 0.25f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        feature,
                        color = accent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )

                    Spacer(Modifier.weight(1f))

                    Text(
                        status,
                        color = if (status.startsWith("IMPORTED")) {
                            Color(0xFF69D69A)
                        } else {
                            accent
                        },
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(9.dp))

            Text(
                detail,
                color = AppColors.TextSecondary,
                fontSize = 10.sp
            )

            Spacer(Modifier.height(15.dp))

            Button(
                onClick = downloadAction,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    disabledContainerColor = accent.copy(alpha = 0.3f)
                )
            ) {
                Text(
                    "DOWNLOAD MODEL",
                    color = Color(0xFF10131B),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
            }

            Spacer(Modifier.height(8.dp))

            OutlinedButton(
                onClick = importAction,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, accent)
            ) {
                Text(
                    "IMPORT MODEL FILES",
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun StatusLabel(
    status: String,
    accent: Color
) {
    Text(
        status,
        color = if (status == "READY") {
            Color(0xFF69D69A)
        } else {
            accent
        },
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold
    )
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

private fun openDownloadPage(
    context: Context,
    url: String
) {
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
        )
    } catch (_: Exception) {
    }
}
