
package com.ultone.assistant.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.ultone.assistant.data.Persona

/**
 * Coordinates Kokoro speech output for ULTRON and LUNA.
 *
 * Kokoro remains the primary offline TTS engine.
 */
class AssistantSpeechController(
    context: Context,
    private val onStatus: (String) -> Unit = {}
) {

    private val appContext = context.applicationContext

    private val mainHandler = Handler(Looper.getMainLooper())

    private val kokoroEngine = KokoroTtsEngine(appContext)

    @Volatile
    private var isReleased = false

    @Volatile
    private var isLoading = false

    private fun publishStatus(status: String) {
        mainHandler.post {
            if (!isReleased) {
                onStatus(status)
            }
        }
    }

    /**
     * Load Kokoro only when speech output is needed.
     */
    suspend fun prepare(): Boolean {

        if (isReleased) {
            publishStatus("Speech controller is closed.")
            return false
        }

        if (kokoroEngine.isReady()) {
            return true
        }

        if (isLoading) {
            publishStatus("Kokoro is already loading.")
            return false
        }

        isLoading = true

        return try {

            publishStatus("Loading Kokoro voice engine...")

            val loaded = kokoroEngine.loadModel()

            if (loaded && !isReleased) {
                publishStatus("Kokoro voice engine ready.")
                true
            } else {
                publishStatus("Kokoro model could not be loaded.")
                false
            }

        } catch (error: Exception) {

            publishStatus(
                error.message
                    ?: "Kokoro model loading failed."
            )

            false

        } finally {
            isLoading = false
        }
    }

    /**
     * Speak using the selected assistant persona.
     */
    suspend fun speak(
        text: String,
        persona: Persona
    ): Boolean {

        if (isReleased) {
            publishStatus("Speech controller is closed.")
            return false
        }

        if (text.isBlank()) {
            return false
        }

        return try {

            if (!kokoroEngine.isReady()) {

                val loaded = prepare()

                if (!loaded) {
                    return false
                }
            }

            if (isReleased) {
                return false
            }

            val voicePersona = when (persona) {
                Persona.ULTRON -> KokoroTtsEngine.ULTRON
                Persona.LUNA -> KokoroTtsEngine.LUNA
            }

            publishStatus(
                "${persona.name} is speaking..."
            )

            val success = kokoroEngine.speak(
                text = text.trim(),
                persona = voicePersona
            )

            if (success && !isReleased) {
                publishStatus("Speech completed.")
            }

            success

        } catch (error: Exception) {

            publishStatus(
                error.message
                    ?: "Speech generation failed."
            )

            false
        }
    }

    /**
     * Stop current speech immediately.
     */
    fun stop() {

        if (isReleased) return

        kokoroEngine.stop()

        publishStatus("Speech stopped.")
    }

    /**
     * Check whether Kokoro is ready.
     */
    fun isReady(): Boolean {
        return !isReleased && kokoroEngine.isReady()
    }

    /**
     * Release Kokoro resources when the owner is destroyed.
     */
    suspend fun release() {

        if (isReleased) return

        isReleased = true

        try {
            kokoroEngine.stop()
            kokoroEngine.release()
        } catch (_: Exception) {
        }
    }
}
