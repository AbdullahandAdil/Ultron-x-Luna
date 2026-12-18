
package com.ultone.assistant.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import com.ultone.assistant.data.Persona

class VoiceAssistantController(
    context: Context,
    private val persona: Persona,
    private val onCommand: (String) -> Unit,
    private val onStatus: (String) -> Unit,
    private val onWakeWord: (String) -> Unit
) {

    private val appContext = context.applicationContext

    private val handler = Handler(Looper.getMainLooper())

    private var isRunning = false
    private var isDestroyed = false
    private var isInitialized = false

    private var usingWhisper = false
    private var fallbackActivated = false

    private var currentLanguage = "en-US"

    private val voiceAssistant = VoiceAssistant(
        onWakeWordDetected = { name ->
            onWakeWord(name)
        },
        onCommandDetected = { command ->
            onCommand(command)
        },
        onStatusChanged = { status ->
            onStatus(status)
        }
    )

    private val whisperEngine = WhisperSttEngine(
        context = appContext,

        // Partial transcript sirf display/status ke liye hai.
        // Isse command execute nahi hogi.
        onText = { text ->
            if (isRunning && !isDestroyed && usingWhisper) {
                onStatus("Listening: $text")
            }
        },

        // Whisper error par Android recognizer fallback chalega.
        onError = { error ->
            handler.post {
                if (isRunning && !isDestroyed && usingWhisper) {
                    activateAndroidFallback(error)
                }
            }
        },

        onStatus = { status ->
            if (isRunning && !isDestroyed && usingWhisper) {
                onStatus(status)
            }
        },

        // Sirf final transcript VoiceAssistant ko milega.
        onFinalText = { finalText ->
            if (
                isRunning &&
                !isDestroyed &&
                usingWhisper &&
                finalText.isNotBlank()
            ) {
                voiceAssistant.processSpeech(finalText)
            }
        }
    )

    private val speechController = SpeechController(
        context = appContext,

        onResult = { result ->
            if (
                isRunning &&
                !isDestroyed &&
                !usingWhisper
            ) {
                voiceAssistant.processSpeech(result)
                restartListening()
            }
        },

        onError = { error ->
            if (
                isRunning &&
                !isDestroyed &&
                !usingWhisper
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
    )

    init {
        voiceAssistant.setActivePersona(persona.displayName)
    }

    fun start(language: String = "en-US") {

        if (isDestroyed || isRunning) return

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
        fallbackActivated = false

        // Whisper model available hai to use primary engine banao.
        if (whisperEngine.isModelReady()) {

            usingWhisper = true

            onStatus(
                "Starting Whisper for ${persona.displayName}..."
            )

            whisperEngine.startListening(currentLanguage)

            return
        }

        // Whisper model unavailable ho to Android fallback.
        usingWhisper = false

        startAndroidFallback()
    }

    private fun startAndroidFallback() {

        if (!isRunning || isDestroyed) return

        usingWhisper = false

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
            "Android speech recognition active for ${persona.displayName}"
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

        onStatus(
            "Whisper unavailable: $error"
        )

        // Whisper microphone session release karo.
        // Shared native model unload nahi hoga.
        whisperEngine.releaseSession()

        onStatus(
            "Using Android speech recognition fallback."
        )

        startAndroidFallback()
    }

    private fun restartListening() {

        if (
            !isRunning ||
            isDestroyed ||
            usingWhisper
        ) {
            return
        }

        handler.postDelayed({

            if (
                isRunning &&
                !isDestroyed &&
                !usingWhisper
            ) {
                speechController.startListening(
                    currentLanguage
                )
            }

        }, 700)
    }

    fun stop() {

        if (isDestroyed) return

        isRunning = false

        handler.removeCallbacksAndMessages(null)

        if (usingWhisper) {
            whisperEngine.releaseSession()
        }

        speechController.stopListening()

        usingWhisper = false
        fallbackActivated = false

        voiceAssistant.deactivate()

        onStatus("Voice assistant stopped.")
    }

    fun destroy() {

        if (isDestroyed) return

        stop()

        isDestroyed = true

        // Streaming session release hoga,
        // shared Whisper native model loaded rahega.
        whisperEngine.releaseSession()

        speechController.destroy()

        isInitialized = false
    }

    fun isRunning(): Boolean {
        return isRunning && !isDestroyed
    }

    fun isActive(): Boolean {
        return voiceAssistant.isActive()
    }
}
