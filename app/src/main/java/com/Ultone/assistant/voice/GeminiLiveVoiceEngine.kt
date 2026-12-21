
package com.ultone.assistant.voice

import android.Manifest
import android.content.Context
import android.util.Log
import androidx.annotation.RequiresPermission
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import com.ultone.assistant.data.Persona
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(PublicPreviewAPI::class)
class GeminiLiveVoiceEngine(
    context: Context,
    private val persona: Persona,
    private val onStatus: (String) -> Unit
) {

    private val appContext = context.applicationContext

    private var liveSession: LiveSession? = null

    companion object {
        private const val TAG = "GeminiLiveVoice"
        private const val MODEL_NAME = "gemini-4-live"
    }

    private fun getVoiceName(): String {
        return when (persona) {
            Persona.ULTRON -> "Neno"
            Persona.LUNA -> "Achernar"
        }
    }

    private fun getSystemPrompt(): String {
        return when (persona) {
            Persona.ULTRON -> """
                You are ULTRON, a young male personal AI assistant.

                PERSONALITY:
                Professional, intelligent, disciplined,
                calm, confident and helpful.

                VOICE:
                Use a natural, youthful male voice.
                Sound young, clear and energetic.
                Do not sound old or overly mature.
                Keep a confident but natural tone.

                CONVERSATION:
                Speak naturally and clearly.
                Keep simple replies concise.
                Understand the user's language and reply
                in the same language.
                Never pretend to be a human.
            """.trimIndent()

            Persona.LUNA -> """
                You are LUNA, a young female personal AI assistant.

                PERSONALITY:
                Friendly, caring, intelligent,
                warm and supportive.

                VOICE:
                Use a natural, youthful female voice.
                Sound young, soft and clear.
                Do not sound old or overly mature.
                Keep a gentle but natural tone.

                CONVERSATION:
                Speak naturally and clearly.
                Keep simple replies concise.
                Understand the user's language and reply
                in the same language.
                Never pretend to be a human.
            """.trimIndent()
        }
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    suspend fun start() {
        stop()

        try {
            onStatus("Connecting to Gemini Live...")

            val systemInstruction = content {
                text(getSystemPrompt())
            }

            val model = Firebase.ai(
                backend = GenerativeBackend.googleAI()
            ).liveModel(
                modelName = MODEL_NAME,
                generationConfig = liveGenerationConfig {
                    responseModality = ResponseModality.AUDIO
                    speechConfig = SpeechConfig(
                        voice = Voice(getVoiceName())
                    )
                },
                systemInstruction = systemInstruction
            )

            val session = model.connect()
            liveSession = session

            session.startAudioConversation()

            onStatus("${persona.displayName} Live Voice Active")

        } catch (error: Exception) {
            Log.e(TAG, "Live voice start failed", error)

            stop()

            onStatus(
                "Live connection failed: ${
                    error.message ?: "Unknown error"
                }"
            )

            throw error
        }
    }

    fun stop() {
        val session = liveSession ?: return

        liveSession = null

        try {
            session.stopAudioConversation()
        } catch (error: Exception) {
            Log.w(TAG, "Audio stop warning", error)
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                session.close()
                Log.d(TAG, "Live session closed")
            } catch (error: Exception) {
                Log.w(TAG, "Session close warning", error)
            }
        }

        onStatus("Live Voice Stopped")
    }

    fun isRunning(): Boolean {
        return liveSession != null
    }
}
