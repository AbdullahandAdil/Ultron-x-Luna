
package com.ultone.assistant.screens

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.ultone.assistant.voice.OfflineModelManager
import com.ultone.assistant.voice.WhisperModelManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun OfflineModelsScreen(
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mainHandler = remember {
        Handler(Looper.getMainLooper())
    }

    var whisperProgress by remember {
        mutableIntStateOf(0)
    }
    var gemmaProgress by remember {
        mutableIntStateOf(0)
    }
    var kokoroProgress by remember {
        mutableIntStateOf(0)
    }

    var whisperBusy by remember {
        mutableStateOf(false)
    }
    var gemmaBusy by remember {
        mutableStateOf(false)
    }
    var kokoroBusy by remember {
        mutableStateOf(false)
    }

    var whisperDownloaded by remember {
        mutableStateOf(false)
    }
    var whisperLoaded by remember {
        mutableStateOf(false)
    }
    var gemmaDownloaded by remember {
        mutableStateOf(false)
    }
    var kokoroDownloaded by remember {
        mutableStateOf(false)
    }

    var whisperStatus by remember {
        mutableStateOf("Checking model...")
    }
    var gemmaStatus by remember {
        mutableStateOf("Checking model...")
    }
    var kokoroStatus by remember {
        mutableStateOf("Checking model...")
    }

    var whisperError by remember {
        mutableStateOf("")
    }
    var gemmaError by remember {
        mutableStateOf("")
    }
    var kokoroError by remember {
        mutableStateOf("")
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val w = WhisperModelManager.isModelDownloaded(context)
            val g = OfflineModelManager.isGemmaDownloaded(context)
            val k = OfflineModelManager.isKokoroDownloaded(context)

            withContext(Dispatchers.Main) {
                whisperDownloaded = w
                gemmaDownloaded = g
                kokoroDownloaded = k

                whisperStatus =
                    if (w) "Model downloaded" else "Not downloaded"

                gemmaStatus =
                    if (g) "Downloaded" else "Not downloaded"

                kokoroStatus =
                    if (k) "Downloaded and verified" else "Not downloaded"
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = onBack) {
                    Text("Back")
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = "Offline AI Models",
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Download and manage your offline AI models.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            ModelCard(
                name = "Whisper",
                category = "Speech Recognition (STT)",
                description = "Audio ko text mein convert karta hai.",
                size = "Approx. 264 MB",
                status = whisperStatus,
                progress = whisperProgress,
                busy = whisperBusy,
                downloaded = whisperDownloaded,
                error = whisperError,
                buttonText = when {
                    whisperBusy -> "Please wait..."
                    whisperLoaded -> "Loaded"
                    whisperDownloaded -> "Load Model"
                    else -> "Download & Load"
                },
                onClick = {
                    if (whisperBusy || whisperLoaded) return@ModelCard

                    scope.launch {
                        whisperBusy = true
                        whisperError = ""

                        try {
                            if (!whisperDownloaded) {
                                whisperStatus = "Downloading..."

                                val success =
                                    WhisperModelManager.downloadModel(context) {
                                        mainHandler.post {
                                            whisperProgress = it
                                        }
                                    }

                                if (!success) {
                                    throw Exception("Download failed")
                                }

                                whisperDownloaded = true
                            }

                            whisperStatus = "Loading model..."

                            val loaded =
                                WhisperModelManager.loadModel(context)

                            if (loaded) {
                                whisperLoaded = true
                                whisperStatus = "Loaded and ready"
                            } else {
                                whisperStatus = "Downloaded, load failed"
                                whisperError = "Native model loading failed."
                            }
                        } catch (e: Exception) {
                            whisperStatus = "Download or load failed"
                            whisperError = e.message ?: "Unknown error"
                        } finally {
                            whisperBusy = false
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(14.dp))

            ModelCard(
                name = "Gemma",
                category = "Language Model (LLM)",
                description = "Text understanding aur AI responses ke liye.",
                size = "Approx. 2.8 GB minimum",
                status = gemmaStatus,
                progress = gemmaProgress,
                busy = gemmaBusy,
                downloaded = gemmaDownloaded,
                error = gemmaError,
                buttonText = if (gemmaBusy) {
                    "Downloading..."
                } else if (gemmaDownloaded) {
                    "Downloaded"
                } else {
                    "Download Model"
                },
                onClick = {
                    if (gemmaBusy || gemmaDownloaded) return@ModelCard

                    scope.launch {
                        gemmaBusy = true
                        gemmaError = ""
                        gemmaProgress = 0
                        gemmaStatus = "Downloading..."

                        try {
                            val success =
                                OfflineModelManager.downloadGemma(context) {
                                    mainHandler.post {
                                        gemmaProgress = it
                                    }
                                }

                            if (!success) {
                                throw Exception("Gemma download failed")
                            }

                            gemmaDownloaded = true
                            gemmaStatus = "Downloaded and checked"
                        } catch (e: Exception) {
                            gemmaStatus = "Download failed"
                            gemmaError = e.message ?: "Unknown error"
                        } finally {
                            gemmaBusy = false
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(14.dp))

            ModelCard(
                name = "Kokoro",
                category = "Text To Speech (TTS)",
                description = "Text ko natural AI voice mein badalta hai.",
                size = "Model + Voice files",
                status = kokoroStatus,
                progress = kokoroProgress,
                busy = kokoroBusy,
                downloaded = kokoroDownloaded,
                error = kokoroError,
                buttonText = if (kokoroBusy) {
                    "Downloading..."
                } else if (kokoroDownloaded) {
                    "Downloaded"
                } else {
                    "Download Model"
                },
                onClick = {
                    if (kokoroBusy || kokoroDownloaded) return@ModelCard

                    scope.launch {
                        kokoroBusy = true
                        kokoroError = ""
                        kokoroProgress = 0
                        kokoroStatus = "Downloading model and voices..."

                        try {
                            val success =
                                OfflineModelManager.downloadKokoro(context) {
                                    mainHandler.post {
                                        kokoroProgress = it
                                    }
                                }

                            if (!success) {
                                throw Exception("Kokoro download failed")
                            }

                            kokoroDownloaded = true
                            kokoroStatus = "Downloaded and verified"
                        } catch (e: Exception) {
                            kokoroStatus = "Download failed"
                            kokoroError = e.message ?: "Unknown error"
                        } finally {
                            kokoroBusy = false
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Note: Gemma and Kokoro download managers are ready, " +
                    "but their inference engines are not integrated yet.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ModelCard(
    name: String,
    category: String,
    description: String,
    size: String,
    status: String,
    progress: Int,
    busy: Boolean,
    downloaded: Boolean,
    error: String,
    buttonText: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 3.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = name,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = category,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = description,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Size: $size",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = status,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (busy) {
                Spacer(modifier = Modifier.height(8.dp))

                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "$progress%",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (error.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = error,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onClick,
                enabled = !busy && buttonText != "Loaded" &&
                    !(downloaded && name != "Whisper"),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(buttonText)
            }
        }
    }
}
