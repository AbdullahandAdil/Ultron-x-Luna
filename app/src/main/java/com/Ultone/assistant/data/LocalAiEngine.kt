
package com.ultone.assistant.data

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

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

    private val mutex = Mutex()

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

            2. If the user writes Hindi in Devanagari,
               reply in Hindi using Devanagari script.

            3. If the user writes Hindi using English letters,
               reply in Roman Hindi (Hinglish).

            4. If the user writes Urdu,
               reply in Urdu script.

            5. If the user writes English,
               reply in English.

            6. If the user mixes languages,
               naturally reply in the same mixed language style.

            7. Never switch to English unnecessarily.

            RESPONSE STYLE:

            1. Keep replies short, clear and natural.

            2. Answer directly without unnecessary introductions.

            3. Do not repeat the user's question.

            4. Give detailed explanations only when requested.

            5. Avoid unnecessary suggestions.

            6. If the user says hello or calls your name,
               respond with a short natural greeting.

            PERSONALITY:

            You are currently operating as an AI assistant
            inside the Ultron x Luna application.

            Be intelligent, helpful, respectful and conversational.

            Do not invent facts.
            If you do not know something, say so honestly.

        """.trimIndent()
    }

    suspend fun loadModel(modelPath: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val modelFile = File(modelPath)

                    if (!modelFile.exists() || !modelFile.isFile) {
                        return@withLock Result.failure(
                            IllegalStateException(
                                "Local AI model file not found."
                            )
                        )
                    }

                    if (
                        loadedModelPath == modelFile.absolutePath &&
                        conversation != null
                    ) {
                        return@withLock Result.success(Unit)
                    }

                    closeInternal()

                    val newEngine = Engine(
                        EngineConfig(
                            modelPath = modelFile.absolutePath,
                            backend = Backend.CPU(),
                            cacheDir = cachePath
                        )
                    )

                    newEngine.initialize()

                    engine = newEngine

                    conversation = newEngine.createConversation(
                        ConversationConfig(
                            systemInstruction = Contents.of(
                                getSystemInstruction()
                            )
                        )
                    )

                    loadedModelPath = modelFile.absolutePath

                    Result.success(Unit)

                } catch (e: Exception) {
                    closeInternal()
                    Result.failure(e)
                }
            }
        }

    suspend fun sendMessage(message: String): Result<String> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    if (message.isBlank()) {
                        return@withLock Result.failure(
                            IllegalArgumentException(
                                "Message cannot be empty."
                            )
                        )
                    }

                    val activeConversation =
                        conversation ?: return@withLock Result.failure(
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
        }

    suspend fun close() {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                closeInternal()
            }
        }
    }

    private fun closeInternal() {

        conversation?.let {
            it.close()
        }

        conversation = null

        engine?.let {
            it.close()
        }

        engine = null
        loadedModelPath = null
    }
}
