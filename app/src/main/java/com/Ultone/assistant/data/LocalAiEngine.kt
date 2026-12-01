
package com.ultone.assistant.data

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collect

class LocalAiEngine(context: Context) {

    companion object {

        @Volatile
        private var sharedInstance: LocalAiEngine? = null

        fun getInstance(context: Context): LocalAiEngine {
            return sharedInstance ?: synchronized(this) {
                sharedInstance ?: LocalAiEngine(
                    context.applicationContext
                ).also {
                    sharedInstance = it
                }
            }
        }
    }

    private val appContext = context.applicationContext
    private val cachePath = appContext.cacheDir.absolutePath

    // Engine aur Conversation hamesha ek hi thread par chalenge.
    private val engineDispatcher =
        Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var loadedModelPath: String? = null

    val isReady: Boolean
        get() = conversation != null

    private fun getSystemInstruction(): String {
        return """
            You are Ultron x Luna, a multilingual personal AI assistant.

            LANGUAGE RULES:

            1. Always reply in the same language and script
               used by the user.

            2. Hindi in Devanagari means reply in Devanagari Hindi.

            3. Hindi in English letters means reply in Roman Hindi.

            4. Urdu means reply in Urdu script.

            5. English means reply in English.

            6. Mixed language means reply in the same mixed style.

            7. Never switch to English unnecessarily.

            RESPONSE STYLE:

            1. Keep replies short, clear and natural.
            2. Answer directly.
            3. Do not repeat the user's question.
            4. Give details only when requested.
            5. Avoid unnecessary suggestions.
            6. Respond naturally to greetings.

            PERSONALITY:

            You are operating inside Ultron x Luna.

            Be intelligent, helpful, respectful and conversational.

            Do not invent facts.
            If you do not know something, say so honestly.

        """.trimIndent()
    }

    private fun createSession(
        modelPath: String,
        backend: Backend
    ): Pair<Engine, Conversation> {

        val newEngine = Engine(
            EngineConfig(
                modelPath = modelPath,
                backend = backend,
                cacheDir = cachePath
            )
        )

        var initialized = false

        try {
            newEngine.initialize()
            initialized = true

            val newConversation =
                newEngine.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(
                            getSystemInstruction()
                        )
                    )
                )

            return Pair(newEngine, newConversation)

        } catch (e: Exception) {
            // Failed initialization wale Engine ko close nahi karna.
            if (initialized) {
                newEngine.close()
            }
            throw e
        }
    }

    suspend fun loadModel(
        modelPath: String
    ): Result<Unit> = withContext(engineDispatcher) {

        try {
            val modelFile = File(modelPath)

            if (!modelFile.exists() || !modelFile.isFile) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Local AI model file not found."
                    )
                )
            }

            if (
                loadedModelPath == modelFile.absolutePath &&
                conversation != null
            ) {
                return@withContext Result.success(Unit)
            }

            closeInternal()

            // First GPU try.
            val session = try {
                createSession(
                    modelFile.absolutePath,
                    Backend.GPU()
                )
            } catch (gpuError: Exception) {

                // GPU unavailable hone par CPU fallback.
                try {
                    createSession(
                        modelFile.absolutePath,
                        Backend.CPU()
                    )
                } catch (cpuError: Exception) {
                    cpuError.addSuppressed(gpuError)
                    throw cpuError
                }
            }

            engine = session.first
            conversation = session.second
            loadedModelPath = modelFile.absolutePath

            Result.success(Unit)

        } catch (e: Exception) {
            closeInternal()
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        message: String
    ): Result<String> = withContext(engineDispatcher) {

        try {
            if (message.isBlank()) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        "Message cannot be empty."
                    )
                )
            }

            val activeConversation =
                conversation ?: return@withContext Result.failure(
                    IllegalStateException(
                        "Local AI model is not loaded."
                    )
                )

            val response = StringBuilder()

            activeConversation
                .sendMessageAsync(message)
                .collect { chunk ->
                    response.append(chunk.toString())
                }

            Result.success(response.toString())

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun close() {
        withContext(engineDispatcher) {
            closeInternal()
        }
    }

    private fun closeInternal() {

        val oldConversation = conversation
        conversation = null

        try {
            oldConversation?.close()
        } finally {
            val oldEngine = engine
            engine = null
            loadedModelPath = null
            oldEngine?.close()
        }
    }
}
