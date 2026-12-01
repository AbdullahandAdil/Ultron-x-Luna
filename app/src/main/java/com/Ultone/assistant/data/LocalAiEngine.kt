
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

                    if (loadedModelPath == modelFile.absolutePath &&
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
                                """
                                You are Ultron x Luna, a helpful
                                multilingual personal AI assistant.
                                """.trimIndent()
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
