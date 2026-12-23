
package com.ultone.assistant.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.ultone.assistant.data.Persona
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VoiceAssistantController(
    context: Context,
    private val persona: Persona,
    private val onCommand: (String) -> Unit,
    private val onStatus: (String) -> Unit,
    private val onWakeWord: (String) -> Unit
) {

    companion object {
        private const val TAG = "VoiceAssistantController"
    }

    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())

    private val controllerScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate
    )

    private val liveScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO
    )

    private var isRunning = false
    private var isDestroyed = false
    private var isInitialized = false

    private var usingWhisper = false
    private var fallbackActivated = false
    private var liveActive = false

    private var currentLanguage = "en-US"

    private var liveStartJob: kotlinx.coroutines.Job? = null

    private val liveEngine = GeminiLiveVoiceEngine(
        context = appContext,
        persona = persona,
        onStatus = { status ->
            handler.post {
                if (isRunning && !isDestroyed) {
                    onStatus(status)
                }
            }
        }
    )

    private val voiceAssistant = VoiceAssistant(
        onWakeWordDetected = { name ->
            if (isRunning && !isDestroyed) {
                handler.post {
                    if (isRunning && !isDestroyed) {
                        onWakeWord(name)
                    }
                }
            }
        },
        onCommandDetected = { command ->
            if (isRunning && !isDestroyed) {
                handler.post {
                    if (isRunning && !isDestroyed) {
                        onCommand(command)
                    }
                }
            }
        },
        onStatusChanged = { status ->
            handler.post {
                if (!isDestroyed) {
                    onStatus(status)
                }
            }
        }
    )

    private val whisperEngine = WhisperSttEngine(
        context = appContext,

        onText = { text ->
            if (isRunning && !isDestroyed && usingWhisper) {
                handler.post {
                    if (isRunning && !isDestroyed && usingWhisper) {
                        onStatus("Listening: $text")
                    }
                }
            }
        },

        onError = { error ->
            handler.post {
                if (isRunning && !isDestroyed && usingWhisper) {
                    activateAndroidFallback(error)
                }
            }
        },

        onStatus = { status ->
            if (isRunning && !isDestroyed && usingWhisper) {
                handler.post {
                    if (isRunning && !isDestroyed && usingWhisper) {
                        onStatus(status)
                    }
                }
            }
        },

        onFinalText = { finalText ->
            if (
                isRunning &&
                !isDestroyed &&
                usingWhisper &&
                finalText.isNotBlank()
            ) {
                handler.post {
                    if (isRunning && !isDestroyed && usingWhisper) {
                        voiceAssistant.processSpeech(finalText)
                    }
                }
            }
        }
    )

    private val speechController = SpeechController(
        context = appContext,

        onResult = { result ->
            handler.post {
                if (
                    isRunning &&
                    !isDestroyed &&
                    !usingWhisper &&
                    !liveActive
                ) {
                    voiceAssistant.processSpeech(result)
                    restartListening()
                }
            }
        },

        onError = { error ->
            handler.post {
                if (
                    isRunning &&
                    !isDestroyed &&
                    !usingWhisper &&
                    !liveActive
                ) {
                    onStatus(error)

                    if (
                        error != "Microphone permission required" &&
                        error != "Speech recognition is not available"
                    ) {
                        restartListening()
                    }
                }
            }
        }
    )

    init {
        voiceAssistant.setActivePersona(persona.displayName)
    }

    fun start(language: String = "en-US") {

        if (isDestroyed || isRunning) {
            Log.w(TAG, "Start ignored: already running or destroyed")
            return
        }

        val permissionGranted =
            appContext.checkSelfPermission(
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

        if (!permissionGranted) {
            onStatus("Microphone permission required")
            return
        }

        currentLanguage = language

        isRunning = true
        liveActive = false
        usingWhisper = false
        fallbackActivated = false

        onStatus("Connecting to Gemini Live...")

        Log.i(TAG, "Starting Gemini Live for ${persona.displayName}")

        liveStartJob = liveScope.launch {

            try {

                liveEngine.start()

                withContext(Dispatchers.Main) {

                    if (!isRunning || isDestroyed) {
                        liveEngine.stop()
                        return@withContext
                    }

                    liveActive = true
                    usingWhisper = false

                    Log.i(TAG, "Gemini Live started successfully")

                    onStatus("${persona.displayName} Live Voice Active")
                }

            } catch (error: CancellationException) {

                Log.i(TAG, "Gemini Live startup cancelled")
                throw error

            } catch (error: Exception) {

                Log.e(TAG, "Gemini Live connection failed", error)

                withContext(Dispatchers.Main) {

                    if (!isRunning || isDestroyed) {
                        return@withContext
                    }

                    liveActive = false
                    usingWhisper = false

                    val reason = error.message
                        ?: error.javaClass.simpleName

                    onStatus("Gemini Live connection failed: $reason")

                    Log.e(TAG, "Backup voice is disabled for this test")
                }
            }
        }
    }

    private fun startFallbackVoice() {

        if (!isRunning || isDestroyed) return

        fallbackActivated = true

        Log.i(TAG, "Starting fallback voice system")

        if (whisperEngine.isModelReady()) {

            usingWhisper = true

            onStatus(
                "Using Whisper backup for ${persona.displayName}..."
            )

            whisperEngine.startListening(currentLanguage)

            return
        }

        startAndroidFallback()
    }

    private fun startAndroidFallback() {

        if (!isRunning || isDestroyed) return

        usingWhisper = false
        liveActive = false

        if (!isInitialized) {

            isInitialized = speechController.initialize()

            if (!isInitialized) {

                onStatus(
                    "Android speech recognition could not start."
                )

                isRunning = false
                return
            }
        }

        onStatus(
            "Android speech recognition backup active for ${persona.displayName}"
        )

        speechController.startListening(currentLanguage)
    }

    private fun activateAndroidFallback(error: String) {

        if (
            !isRunning ||
            isDestroyed ||
            !usingWhisper ||
            fallbackActivated
        ) {
            return
        }

        fallbackActivated = true
        usingWhisper = false

        onStatus("Whisper unavailable: $error")

        whisperEngine.releaseSession()

        onStatus("Using Android speech recognition backup.")

        startAndroidFallback()
    }

    private fun restartListening() {

        if (
            !isRunning ||
            isDestroyed ||
            usingWhisper ||
            liveActive
        ) {
            return
        }

        handler.postDelayed({

            if (
                isRunning &&
                !isDestroyed &&
                !usingWhisper &&
                !liveActive
            ) {
                speechController.startListening(currentLanguage)
            }

        }, 700)
    }

    fun stop() {

        if (isDestroyed) return

        val wasRunning = isRunning

        isRunning = false
        liveActive = false

        liveStartJob?.cancel()
        liveStartJob = null

        handler.removeCallbacksAndMessages(null)

        liveEngine.stop()

        if (usingWhisper) {
            whisperEngine.releaseSession()
        }

        speechController.stopListening()

        usingWhisper = false
        fallbackActivated = false

        voiceAssistant.deactivate()

        if (wasRunning) {
            Log.i(TAG, "Voice assistant stopped")
            onStatus("Voice assistant stopped.")
        }
    }

    fun destroy() {

        if (isDestroyed) return

        stop()

        isDestroyed = true

        controllerScope.cancel()
        liveScope.cancel()

        whisperEngine.releaseSession()
        speechController.destroy()

        isInitialized = false

        Log.i(TAG, "Voice assistant destroyed")
    }

    fun isRunning(): Boolean {
        return isRunning && !isDestroyed
    }

    fun isActive(): Boolean {
        return voiceAssistant.isActive()
    }
}
