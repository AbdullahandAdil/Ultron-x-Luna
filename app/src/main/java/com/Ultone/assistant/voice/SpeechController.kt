
package com.ultone.assistant.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class SpeechController(
    private val context: Context,
    private val onResult: (String) -> Unit,
    private val onError: (String) -> Unit
) {

    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var isInitialized = false

    fun initialize(): Boolean {

        if (isInitialized && speechRecognizer != null) {
            return true
        }

        if (
            context.checkSelfPermission(
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            onError("Microphone permission required")
            return false
        }

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Speech recognition is not available")
            return false
        }

        return try {

            speechRecognizer =
                SpeechRecognizer.createSpeechRecognizer(context)

            speechRecognizer?.setRecognitionListener(
                object : RecognitionListener {

                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {}

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        isListening = false
                    }

                    override fun onError(error: Int) {
                        isListening = false
                        onError(getErrorMessage(error))
                    }

                    override fun onResults(results: Bundle?) {

                        isListening = false

                        val matches = results?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )

                        matches?.firstOrNull()?.let { spokenText ->
                            onResult(spokenText)
                        }
                    }

                    override fun onPartialResults(
                        partialResults: Bundle?
                    ) {}

                    override fun onEvent(
                        eventType: Int,
                        params: Bundle?
                    ) {}
                }
            )

            isInitialized = speechRecognizer != null

            isInitialized

        } catch (e: Exception) {

            speechRecognizer = null
            isInitialized = false

            onError(
                e.message ?: "Unable to initialize speech recognition"
            )

            false
        }
    }

    fun startListening(language: String = "en-US") {

        if (isListening) return

        if (
            context.checkSelfPermission(
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            onError("Microphone permission required")
            return
        }

        if (!isInitialized || speechRecognizer == null) {
            if (!initialize()) return
        }

        val intent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {

            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )

            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                language
            )

            putExtra(
                RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                true
            )

            putExtra(
                RecognizerIntent.EXTRA_MAX_RESULTS,
                3
            )
        }

        try {

            isListening = true
            speechRecognizer?.startListening(intent)

        } catch (e: Exception) {

            isListening = false

            onError(
                e.message ?: "Unable to start listening"
            )
        }
    }

    fun stopListening() {

        isListening = false

        try {
            speechRecognizer?.cancel()
        } catch (_: Exception) {
        }
    }

    fun destroy() {

        isListening = false
        isInitialized = false

        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }

        speechRecognizer = null
    }

    private fun getErrorMessage(error: Int): String {

        return when (error) {

            SpeechRecognizer.ERROR_AUDIO ->
                "Audio recording error"

            SpeechRecognizer.ERROR_CLIENT ->
                "Speech recognition client error"

            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                "Microphone permission required"

            SpeechRecognizer.ERROR_NETWORK ->
                "Network error"

            SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "Network timeout"

            SpeechRecognizer.ERROR_NO_MATCH ->
                "No speech detected"

            SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                "Recognizer is busy"

            SpeechRecognizer.ERROR_SERVER ->
                "Recognition server error"

            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                "Speech timeout"

            else ->
                "Unknown speech recognition error"
        }
    }
}
