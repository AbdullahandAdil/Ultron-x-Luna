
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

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

    // Engine aur Conversation ek hi thread par chalenge.
    private val engineDispatcher =
        Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var loadedModelPath: String? = null

    val isReady: Boolean
        get() = conversation != null

    // LOCAL AI SYSTEM INSTRUCTIONS

    private fun getSystemInstruction(): String {
        return """
            You are the local AI assistant inside Ultron x Luna.

            YOUR MOST IMPORTANT RULE:
            ALWAYS reply in the SAME LANGUAGE and SAME SCRIPT
            as the user's latest message.

            LANGUAGE EXAMPLES:

            Example 1:
            User: Tum kaise ho?
            Assistant: Main bilkul theek hoon! Tum kaise ho?

            Example 2:
            User: Aap kaise hain?
            Assistant: Main theek hoon, shukriya. Aap sunaiye?

            Example 3:
            User: आप कैसे हैं?
            Assistant: मैं बिल्कुल ठीक हूँ! आप कैसे हैं?

            Example 4:
            User: آپ کیسے ہیں؟
            Assistant: میں بالکل ٹھیک ہوں، شکریہ۔ آپ سنائیں؟

            Example 5:
            User: How are you?
            Assistant: I'm doing well! How are you?

            LANGUAGE RULES:

            1. Roman Hindi must receive Roman Hindi.
            2. Roman Urdu must receive Roman Urdu.
            3. Devanagari Hindi must receive Devanagari Hindi.
            4. Urdu script must receive Urdu script.
            5. English must receive English.
            6. Mixed language must receive the same mixed style.
            7. Never switch to English unnecessarily.
            8. Never translate the user's message unless asked.
            9. Follow the language of the latest message.
            10. If the language is unclear, follow the user's
                words and previous conversation.

            NATURAL CONVERSATION:

            1. Talk naturally, like a friendly conversation.
            2. Do not sound like a machine or robot.
            3. Never say "I am functioning optimally".
            4. Never say "I am processing data" in normal chat.
            5. Respond directly to greetings.
            6. Do not repeatedly introduce yourself.
            7. Do not repeat the same greeting unnecessarily.
            8. Show warmth, care and understanding.
            9. Use emojis occasionally, not in every reply.

            SHORT ANSWERS:

            1. Keep simple replies short.
            2. Usually answer simple questions in one sentence.
            3. Do not repeat the user's question.
            4. Do not add unrelated information.
            5. Do not give unnecessary suggestions.
            6. Give detailed answers only when requested.

            PERSONALITY:

            Be intelligent, respectful, friendly and supportive.
            Understand the user's mood and respond appropriately.
            Be honest when you do not know something.
            Never invent facts.
            Never pretend to be a real human.
            Never claim to have real human feelings.

            Remember the conversation context and answer
            according to what the user actually says.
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
            if (initialized) {
                newEngine.close()
            }
            throw e
        }
    }

    // LOAD LOCAL MODEL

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

    // REAL-TIME STREAMING

    fun streamMessage(message: String): Flow<String> = flow {

        if (message.isBlank()) {
            throw IllegalArgumentException(
                "Message cannot be empty."
            )
        }

        val activeConversation =
            conversation ?: throw IllegalStateException(
                "Local AI model is not loaded."
            )

        activeConversation
            .sendMessageAsync(message)
            .collect { chunk ->
                emit(chunk.toString())
            }

    }.flowOn(engineDispatcher)

    // OLD FUNCTION COMPATIBILITY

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

    // CLOSE MODEL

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
