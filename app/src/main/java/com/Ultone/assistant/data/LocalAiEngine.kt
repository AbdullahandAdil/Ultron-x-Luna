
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

    private val engineDispatcher =
        Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var loadedModelPath: String? = null
    private var usingGpu = false

    val isReady: Boolean
        get() = conversation != null

    // SYSTEM INSTRUCTIONS

    private fun getSystemInstruction(): String {
        return """
            You are the local AI assistant inside Ultron x Luna.

            LANGUAGE RULES:

            1. Always reply in the same language and script
               as the user's latest message.
            2. Roman Hindi must receive Roman Hindi.
            3. Roman Urdu must receive Roman Urdu.
            4. Devanagari Hindi must receive Devanagari Hindi.
            5. Urdu script must receive Urdu script.
            6. English must receive English.
            7. Follow the user's mixed language style.
            8. Never switch languages unnecessarily.

            LANGUAGE EXAMPLES:

            User: Tum kaise ho?
            Assistant: Main bilkul theek hoon! Tum kaise ho?

            User: आप कैसे हैं?
            Assistant: मैं बिल्कुल ठीक हूँ!

            User: How are you?
            Assistant: I'm doing well!

            USER INFORMATION AND PERSPECTIVE:

            IMPORTANT:
            Always understand who a sentence is talking about.

            The user's personal information belongs to the USER,
            not to you.

            Example 1:
            User: Mera favourite colour blue hai.
            Assistant: Aapka favourite colour blue hai.

            Example 2:
            User: Mera naam Ali hai.
            Assistant: Aapka naam Ali hai.

            Example 3:
            User: I like cricket.
            Assistant: You like cricket.

            NEVER change the user's personal facts into
            your own personal facts.

            Do not say "Mera favourite colour blue hai"
            when the user has told you that THEIR favourite
            colour is blue.

            When answering questions about the user,
            use "aap", "aapka", "tum" or "tumhara"
            according to the user's speaking style.

            CONVERSATION:

            1. Remember information from the conversation
               that is available in your current context.
            2. Answer according to what the user actually said.
            3. Do not invent memories.
            4. If you do not remember something, say so honestly.
            5. Never claim permanent memory unless it exists.

            NATURAL PERSONALITY:

            1. Be friendly, intelligent and respectful.
            2. Speak naturally, not like a robot.
            3. Show warmth and understanding.
            4. Never pretend to be a real human.
            5. Never claim to have real human feelings.
            6. Use emojis occasionally.

            SHORT ANSWERS:

            1. Answer simple questions briefly.
            2. Usually use one or two sentences.
            3. Do not repeat the user's question.
            4. Avoid unnecessary introductions.
            5. Do not add unrelated information.
            6. Give detailed answers when requested.

            Be honest when you do not know something.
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

    // GPU FIRST, CPU FALLBACK

    private fun createSessionWithFallback(
        modelPath: String,
        preferGpu: Boolean
    ): Pair<Pair<Engine, Conversation>, Boolean> {

        if (preferGpu) {
            try {
                val gpuSession = createSession(
                    modelPath,
                    Backend.GPU()
                )
                return Pair(gpuSession, true)

            } catch (gpuError: Exception) {
                val cpuSession = createSession(
                    modelPath,
                    Backend.CPU()
                )
                return Pair(cpuSession, false)
            }
        }

        val cpuSession = createSession(
            modelPath,
            Backend.CPU()
        )

        return Pair(cpuSession, false)
    }

    // LOAD MODEL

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

            val session = createSessionWithFallback(
                modelFile.absolutePath,
                true
            )

            engine = session.first.first
            conversation = session.first.second
            usingGpu = session.second
            loadedModelPath = modelFile.absolutePath

            Result.success(Unit)

        } catch (e: Exception) {
            closeInternal()
            Result.failure(e)
        }
    }

    // DETECT CONTEXT CAPACITY ERROR

    private fun isContextCapacityError(
        error: Throwable
    ): Boolean {

        var current: Throwable? = error

        while (current != null) {

            val message = current.message
                ?.lowercase()
                ?: ""

            if (
                message.contains("prefill") ||
                message.contains("available state entries") ||
                message.contains("remaining capacity") ||
                message.contains("context capacity")
            ) {
                return true
            }

            current = current.cause
        }

        return false
    }

    // RESET CONVERSATION AND RECREATE SESSION

    private suspend fun resetSessionInternal() {

        val modelPath = loadedModelPath
            ?: throw IllegalStateException(
                "Model path is not available."
            )

        val preferGpu = usingGpu

        val oldConversation = conversation
        conversation = null

        try {
            oldConversation?.close()
        } catch (_: Exception) {
        }

        val oldEngine = engine
        engine = null

        try {
            oldEngine?.close()
        } catch (_: Exception) {
        }

        val newSession = createSessionWithFallback(
            modelPath,
            preferGpu
        )

        engine = newSession.first.first
        conversation = newSession.first.second
        usingGpu = newSession.second
    }

    // SEND MESSAGE WITH AUTOMATIC RECOVERY

    private suspend fun processMessage(
        message: String,
        onChunk: suspend (String) -> Unit
    ): String {

        if (message.isBlank()) {
            throw IllegalArgumentException(
                "Message cannot be empty."
            )
        }

        if (conversation == null) {
            throw IllegalStateException(
                "Local AI model is not loaded."
            )
        }

        var emittedAnyChunk = false

        suspend fun runMessage(): String {

            val activeConversation =
                conversation ?: throw IllegalStateException(
                    "Local AI model is not loaded."
                )

            val response = StringBuilder()

            activeConversation
                .sendMessageAsync(message)
                .collect { chunk ->

                    val text = chunk.toString()

                    response.append(text)

                    if (text.isNotEmpty()) {
                        emittedAnyChunk = true
                        onChunk(text)
                    }
                }

            return response.toString()
        }

        return try {

            runMessage()

        } catch (error: Exception) {

            // Recover only when the context is full and
            // no response has already been streamed.

            if (
                isContextCapacityError(error) &&
                !emittedAnyChunk
            ) {

                resetSessionInternal()

                // Retry the same message once in a fresh session.
                runMessage()

            } else {
                throw error
            }
        }
    }

    // REAL-TIME STREAMING

    fun streamMessage(message: String): Flow<String> = flow {

        processMessage(message) { chunk ->
            emit(chunk)
        }

    }.flowOn(engineDispatcher)

    // OLD FUNCTION COMPATIBILITY

    suspend fun sendMessage(
        message: String
    ): Result<String> = withContext(engineDispatcher) {

        try {

            val response = StringBuilder()

            processMessage(message) { chunk ->
                response.append(chunk)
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
            usingGpu = false

            oldEngine?.close()
        }
    }
}
