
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

    private val speechController = SpeechController(
        context = appContext,

        onResult = { result ->
            if (isRunning && !isDestroyed) {
                voiceAssistant.processSpeech(result)
                restartListening()
            }
        },

        onError = { error ->
            if (isRunning && !isDestroyed) {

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

        if (!isInitialized) {

            isInitialized = speechController.initialize()

            if (!isInitialized) {
                onStatus("Speech recognition could not start")
                return
            }
        }

        isRunning = true

        onStatus("Listening for ${persona.displayName}")

        speechController.startListening(currentLanguage)
    }

    private fun restartListening() {

        if (!isRunning || isDestroyed) return

        handler.postDelayed({

            if (isRunning && !isDestroyed) {
                speechController.startListening(currentLanguage)
            }

        }, 700)
    }

    fun stop() {

        if (isDestroyed) return

        isRunning = false

        handler.removeCallbacksAndMessages(null)

        speechController.stopListening()

        voiceAssistant.deactivate()
    }

    fun destroy() {

        if (isDestroyed) return

        stop()

        isDestroyed = true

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
