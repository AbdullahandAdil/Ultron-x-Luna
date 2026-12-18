
package com.ultone.assistant.ai

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class GemmaEngine(context: Context) {

    private val appContext =
        context.applicationContext

    private val mutex = Mutex()

    private var engine: Engine? = null
    private var conversation: Conversation? = null

    @Volatile
    private var ready = false

    @Volatile
    private var activePersona = "ULTRON"

    // =====================================
    // MODEL FILE
    // =====================================

    private fun getModelFile(): File {

        return File(
            appContext.filesDir,
            "offline_models/gemma/gemma-4-E2B-it.litertlm"
        )
    }

    // =====================================
    // LOAD MODEL
    // =====================================

    suspend fun loadModel(): Boolean =
        mutex.withLock {

            withContext(Dispatchers.IO) {

                if (ready && engine != null) {
                    return@withContext true
                }

                val modelFile = getModelFile()

                if (!modelFile.exists() ||
                    !modelFile.isFile ||
                    modelFile.length() < 2_000_000_000L
                ) {
                    throw IllegalStateException(
                        "Gemma model missing or incomplete. Import the model first."
                    )
                }

                try {

                    closeInternal()

                    val config = EngineConfig(
                        modelPath = modelFile.absolutePath,
                        backend = Backend.CPU(),
                        cacheDir = appContext.cacheDir.absolutePath
                    )

                    val newEngine = Engine(config)

                    newEngine.initialize()

                    engine = newEngine

                    createConversation()

                    ready = true

                    true

                } catch (error: Exception) {

                    closeInternal()

                    throw IllegalStateException(
                        "Gemma loading failed: ${error.message}",
                        error
                    )
                }
            }
        }

    // =====================================
    // CREATE CONVERSATION
    // =====================================

    private fun createConversation() {

        val currentEngine = engine
            ?: throw IllegalStateException(
                "Gemma engine is not initialized."
            )

        val systemPrompt = getSystemPrompt(
            activePersona
        )

        val config = ConversationConfig(
            systemInstruction = Contents.of(
                systemPrompt
            )
        )

        conversation =
            currentEngine.createConversation(config)
    }

    // =====================================
    // PERSONA SYSTEM PROMPT
    // =====================================

    private fun getSystemPrompt(
        persona: String
    ): String {

        return when (persona.uppercase()) {

            "LUNA" -> """
                You are LUNA, a friendly and helpful
                personal AI assistant.

                Your personality is warm, gentle,
                polite and supportive.

                Understand Hindi, English and
                Hinglish.

                Reply naturally in the user's
                preferred language.

                Keep answers clear and useful.
                Do not pretend to have abilities
                that are not available.
            """.trimIndent()

            else -> """
                You are ULTRON, a professional
                personal AI assistant.

                Your personality is intelligent,
                confident, disciplined and helpful.

                Understand Hindi, English and
                Hinglish.

                Reply naturally in the user's
                preferred language.

                Keep answers clear and useful.
                Do not pretend to have abilities
                that are not available.
            """.trimIndent()
        }
    }

    // =====================================
    // CHANGE PERSONA
    // =====================================

    suspend fun setPersona(
        persona: String
    ) = mutex.withLock {

        withContext(Dispatchers.IO) {

            val selected = persona.uppercase()

            require(
                selected == "ULTRON" ||
                    selected == "LUNA"
            ) {
                "Persona must be ULTRON or LUNA."
            }

            if (activePersona == selected &&
                conversation != null
            ) {
                return@withContext
            }

            activePersona = selected

            if (ready) {

                conversation?.close()
                conversation = null

                createConversation()
            }
        }
    }

    // =====================================
    // GENERATE RESPONSE
    // =====================================

    suspend fun generateResponse(
        prompt: String
    ): String = mutex.withLock {

        withContext(Dispatchers.IO) {

            require(prompt.isNotBlank()) {
                "Message cannot be empty."
            }

            if (!ready || conversation == null) {
                throw IllegalStateException(
                    "Gemma is not ready. Load the model first."
                )
            }

            try {

                val response =
                    conversation!!.sendMessage(
                        prompt.trim()
                    )

                response.toString().trim()

            } catch (error: Exception) {

                throw IllegalStateException(
                    "Gemma response failed: ${error.message}",
                    error
                )
            }
        }
    }

    // =====================================
    // ENGINE STATUS
    // =====================================

    fun isReady(): Boolean {
        return ready && engine != null
    }

    fun getActivePersona(): String {
        return activePersona
    }

    // =====================================
    // RELEASE RESOURCES
    // =====================================

    private fun closeInternal() {

        ready = false

        try {
            conversation?.close()
        } catch (_: Exception) {
        }

        conversation = null

        try {
            engine?.close()
        } catch (_: Exception) {
        }

        engine = null
    }

    suspend fun release() =
        mutex.withLock {

            withContext(Dispatchers.IO) {
                closeInternal()
            }
        }
}
