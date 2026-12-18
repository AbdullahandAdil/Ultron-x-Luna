
package com.ultone.assistant.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Whisper STT Engine
 *
 * Partial text:
 * Continuously updated transcription.
 *
 * Final text:
 * Complete utterance after silence detection.
 */
class WhisperSttEngine(
    context: Context,
    private val onText: (String) -> Unit,
    private val onError: (String) -> Unit,
    private val onStatus: (String) -> Unit,
    private val onFinalText: (String) -> Unit = {}
) {

    private val appContext =
        context.applicationContext

    private var streamingController:
        WhisperStreamingController? = null

    @Volatile
    private var modelReady =
        WhisperNative.isModelLoaded()

    @Volatile
    private var released = false

    suspend fun loadModel(): Boolean =
        withContext(Dispatchers.IO) {

            if (released) {
                return@withContext false
            }

            try {

                onStatus("Whisper model loading...")

                val loaded =
                    if (WhisperNative.isModelLoaded()) {
                        true
                    } else {
                        WhisperModelManager.loadModel(
                            appContext
                        )
                    }

                modelReady = loaded

                if (loaded) {

                    onStatus("Whisper model ready.")

                } else {

                    onError(
                        "Whisper model load failed. " +
                            "File aur SHA-256 check karo."
                    )
                }

                loaded

            } catch (error: Exception) {

                modelReady =
                    WhisperNative.isModelLoaded()

                onError(
                    error.message
                        ?: "Whisper model loading error."
                )

                modelReady
            }
        }

    @Synchronized
    fun startListening(
        language: String = "auto"
    ) {

        if (released) {
            onError(
                "Whisper engine release ho chuka hai."
            )
            return
        }

        modelReady = WhisperNative.isModelLoaded()

        if (!modelReady) {
            onError("Pehle Whisper model load karo.")
            return
        }

        if (streamingController?.isListening() == true) {
            return
        }

        try {

            val controller =
                streamingController
                    ?: createStreamingController().also {
                        streamingController = it
                    }

            controller.start(
                language = normalizeLanguage(language)
            )

        } catch (error: Exception) {

            onError(
                error.message
                    ?: "Whisper listening start nahi hua."
            )
        }
    }

    private fun createStreamingController():
        WhisperStreamingController {

        return WhisperStreamingController(

            context = appContext,

            onPartialText = { text ->
                if (!released && text.isNotBlank()) {
                    onText(text)
                }
            },

            onError = { error ->
                if (!released) {
                    onError(error)
                }
            },

            onStatus = { status ->
                if (!released) {
                    onStatus(status)
                }
            },

            onFinalText = { text ->
                if (!released && text.isNotBlank()) {
                    onFinalText(text)
                }
            }
        )
    }

    @Synchronized
    fun stopListening() {

        try {
            streamingController?.stop()
        } catch (error: Exception) {
            onError(
                error.message ?: "Whisper stop error."
            )
        }
    }

    /**
     * Release microphone and streaming resources.
     * Keep the shared native Whisper model loaded.
     * Engine can be started again after this call.
     */
    @Synchronized
    fun releaseSession() {

        try {
            streamingController?.release()
        } catch (_: Exception) {
        }

        streamingController = null
    }

    fun getCurrentText(): String {

        return try {
            streamingController?.getCurrentText() ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    fun isListening(): Boolean {
        return streamingController?.isListening() ?: false
    }

    fun isModelReady(): Boolean {

        modelReady = WhisperNative.isModelLoaded()

        return !released && modelReady
    }

    private fun normalizeLanguage(
        language: String
    ): String {

        return when (language.trim().lowercase()) {

            "hindi", "hi-in", "hi" -> "hi"

            "english", "en-us", "en-gb", "en" -> "en"

            "urdu", "ur-pk", "ur" -> "ur"

            "auto", "automatic", "" -> "auto"

            else -> language.trim().lowercase()
        }
    }

    @Synchronized
    fun release() {

        if (released) return

        released = true
        modelReady = false

        releaseSession()

        // Full release: also unload native model.
        WhisperNative.release()
    }
}
