
package com.ultone.assistant.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

object AIService {

    private const val GEMINI_MODEL = "gemini-3.5-flash-lite"
    private const val OPENAI_MODEL = "gpt-5.5"

    private const val GEMINI_URL =
        "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_MODEL:streamGenerateContent?alt=sse"

    private const val OPENAI_URL =
        "https://api.openai.com/v1/responses"

    private const val MAX_IMAGE_SIZE = 15 * 1024 * 1024

    private val jsonMediaType =
        "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

        // CHECK ACTIVE MODE

    fun isLocalMode(context: Context): Boolean {
        val apiKey = AIProviderPreferences
            .getActiveApiKey(context.applicationContext)
            ?.trim()

        return apiKey.isNullOrEmpty()
    }
            
    // MAIN STREAMING FUNCTION

    fun streamReply(
        context: Context,
        message: String,
        persona: Persona,
        imageBytes: ByteArray? = null,
        imageMimeType: String = "image/jpeg"
    ): Flow<String> = flow {

        if (message.isBlank() && imageBytes == null) {
            throw IllegalArgumentException(
                "Message or image is required."
            )
        }

        val appContext = context.applicationContext

        validateImage(imageBytes, imageMimeType)

        val apiKey = AIProviderPreferences
            .getActiveApiKey(appContext)
            ?.trim()

        // LOCAL GEMMA STREAMING

        if (apiKey.isNullOrEmpty()) {

            if (imageBytes != null) {
                throw UnsupportedOperationException(
                    "Image understanding is not enabled in Local Gemma mode yet. Please select Gemini or OpenAI API."
                )
            }

            val localEngine =
                LocalAiEngine.getInstance(appContext)

            if (!localEngine.isReady) {
                throw IllegalStateException(
                    "API Key not found and Local AI model is not loaded."
                )
            }

            localEngine.streamMessage(message).collect {
                emit(it)
            }

            return@flow
        }

        // CLOUD STREAMING

        when (AIProviderPreferences.getProvider(appContext)) {

            AIProvider.GEMINI -> {

                val request = createGeminiRequest(
                    apiKey,
                    message,
                    persona,
                    imageBytes,
                    imageMimeType
                )

                streamRequest(request) { json ->
                    extractGeminiText(json)
                }.collect {
                    emit(it)
                }
            }

            AIProvider.OPENAI -> {

                val request = createOpenAIRequest(
                    apiKey,
                    message,
                    persona,
                    imageBytes,
                    imageMimeType
                )

                streamRequest(request) { json ->
                    extractOpenAIText(json)
                }.collect {
                    emit(it)
                }
            }
        }

    }.flowOn(Dispatchers.IO)

    // OLD FUNCTION COMPATIBILITY

    suspend fun generateReply(
        context: Context,
        message: String,
        persona: Persona,
        imageBytes: ByteArray? = null,
        imageMimeType: String = "image/jpeg"
    ): String {

        val result = StringBuilder()

        streamReply(
            context,
            message,
            persona,
            imageBytes,
            imageMimeType
        ).collect { chunk ->
            result.append(chunk)
        }

        return result.toString()
    }

    // IMAGE VALIDATION

    private fun validateImage(
        imageBytes: ByteArray?,
        imageMimeType: String
    ) {
        if (imageBytes == null) return

        if (imageBytes.isEmpty()) {
            throw IllegalArgumentException("Image is empty.")
        }

        if (imageBytes.size > MAX_IMAGE_SIZE) {
            throw IllegalArgumentException(
                "Image is too large. Maximum size is 15 MB."
            )
        }

        val allowedTypes = setOf(
            "image/jpeg",
            "image/png",
            "image/webp",
            "image/gif"
        )

        if (imageMimeType !in allowedTypes) {
            throw IllegalArgumentException(
                "Unsupported image format."
            )
        }
    }

    // PERSONALITY INSTRUCTIONS

    private fun getSystemInstruction(
        persona: Persona
    ): String {

        return when (persona) {

            Persona.ULTRON -> """
                You are ULTRON, a professional male AI assistant.
                Your personality is confident, intelligent,
                disciplined, respectful and technical.
                Give accurate, useful and clear answers.
                Speak naturally and professionally.
                The user's preferred name is Boss.
                Adapt to the language and script used by the user.
            """.trimIndent()

            Persona.LUNA -> """
                You are LUNA, a friendly female AI assistant.
                Your personality is warm, kind, intelligent,
                supportive and respectful.
                Give accurate, useful and clear answers.
                Speak naturally and warmly.
                The user's preferred name is Boss.
                Adapt to the language and script used by the user.
            """.trimIndent()
        }
    }

    // GEMINI REQUEST

    private fun createGeminiRequest(
        apiKey: String,
        message: String,
        persona: Persona,
        imageBytes: ByteArray?,
        imageMimeType: String
    ): Request {

        val parts = JSONArray()

        if (message.isNotBlank()) {
            parts.put(
                JSONObject().put("text", message)
            )
        }

        if (imageBytes != null) {

            val encodedImage = Base64.encodeToString(
                imageBytes,
                Base64.NO_WRAP
            )

            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", imageMimeType)
                        .put("data", encodedImage)
                )
            )
        }

        val contents = JSONArray().put(
            JSONObject()
                .put("role", "user")
                .put("parts", parts)
        )

        val requestBody = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(
                        JSONObject().put(
                            "text",
                            getSystemInstruction(persona)
                        )
                    )
                )
            )
            .put("contents", contents)
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.7)
                    .put("maxOutputTokens", 2048)
            )

        return Request.Builder()
            .url(GEMINI_URL)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(
                requestBody.toString()
                    .toRequestBody(jsonMediaType)
            )
            .build()
    }

    // OPENAI REQUEST

    private fun createOpenAIRequest(
        apiKey: String,
        message: String,
        persona: Persona,
        imageBytes: ByteArray?,
        imageMimeType: String
    ): Request {

        val inputContent = JSONArray()

        if (message.isNotBlank()) {
            inputContent.put(
                JSONObject()
                    .put("type", "input_text")
                    .put("text", message)
            )
        }

        if (imageBytes != null) {

            val encodedImage = Base64.encodeToString(
                imageBytes,
                Base64.NO_WRAP
            )

            val imageDataUrl =
                "data:$imageMimeType;base64,$encodedImage"

            inputContent.put(
                JSONObject()
                    .put("type", "input_image")
                    .put("image_url", imageDataUrl)
            )
        }

        val input = JSONArray().put(
            JSONObject()
                .put("role", "user")
                .put("content", inputContent)
        )

        val requestBody = JSONObject()
            .put("model", OPENAI_MODEL)
            .put(
                "instructions",
                getSystemInstruction(persona)
            )
            .put("input", input)
            .put("stream", true)
            .put("max_output_tokens", 2048)

        return Request.Builder()
            .url(OPENAI_URL)
            .addHeader(
                "Authorization",
                "Bearer $apiKey"
            )
            .addHeader("Content-Type", "application/json")
            .post(
                requestBody.toString()
                    .toRequestBody(jsonMediaType)
            )
            .build()
    }

    // READ SERVER SENT EVENTS

    private fun streamRequest(
        request: Request,
        extractText: (JSONObject) -> String?
    ): Flow<String> = flow {

        client.newCall(request).execute().use { response ->

            if (!response.isSuccessful) {

                val errorBody =
                    response.body?.string().orEmpty()

                val errorMessage = try {
                    JSONObject(errorBody)
                        .optJSONObject("error")
                        ?.optString("message")
                        ?.takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                }

                throw IOException(
                    errorMessage
                        ?: "API request failed: HTTP ${response.code}"
                )
            }

            val source = response.body?.source()
                ?: throw IOException("Empty streaming response.")

            val dataBuffer = StringBuilder()

            while (!source.exhausted()) {

                val line = source.readUtf8Line() ?: break

                if (line.isEmpty()) {

                    if (dataBuffer.isNotEmpty()) {

                        val eventData = dataBuffer.toString()
                        dataBuffer.clear()

                        if (eventData != "[DONE]") {

                            val json = try {
                                JSONObject(eventData)
                            } catch (error: Exception) {
                                throw IOException(
                                    "Invalid streaming response.",
                                    error
                                )
                            }

                            val errorType =
                                json.optString("type")

                            if (
                                errorType == "error" ||
                                json.has("error")
                            ) {
                                val errorMessage =
                                    json.optJSONObject("error")
                                        ?.optString("message")
                                        ?: json.optString("message")

                                throw IOException(
                                    errorMessage.ifBlank {
                                        "AI streaming failed."
                                    }
                                )
                            }

                            val text = extractText(json)

                            if (!text.isNullOrEmpty()) {
                                emit(text)
                            }
                        }
                    }

                } else if (line.startsWith("data:")) {

                    val data = line
                        .removePrefix("data:")
                        .trim()

                    if (data.isNotEmpty()) {
                        if (dataBuffer.isNotEmpty()) {
                            dataBuffer.append("\n")
                        }
                        dataBuffer.append(data)
                    }
                }
            }

            // PROCESS FINAL EVENT IF PRESENT

            if (dataBuffer.isNotEmpty()) {

                val finalData = dataBuffer.toString()

                if (finalData != "[DONE]") {

                    val json = JSONObject(finalData)
                    val text = extractText(json)

                    if (!text.isNullOrEmpty()) {
                        emit(text)
                    }
                }
            }
        }
    }

    // GEMINI STREAM TEXT

    private fun extractGeminiText(
        json: JSONObject
    ): String? {

        val candidates =
            json.optJSONArray("candidates")
                ?: return null

        if (candidates.length() == 0) {
            return null
        }

        val content = candidates
            .optJSONObject(0)
            ?.optJSONObject("content")
            ?: return null

        val parts = content.optJSONArray("parts")
            ?: return null

        val result = StringBuilder()

        for (i in 0 until parts.length()) {

            val text = parts
                .optJSONObject(i)
                ?.optString("text", "")
                .orEmpty()

            if (text.isNotBlank()) {
                result.append(text)
            }
        }

        return result.toString().ifBlank {
            null
        }
    }

    // OPENAI STREAM TEXT

    private fun extractOpenAIText(
        json: JSONObject
    ): String? {

        return if (
            json.optString("type") == "response.output_text.delta"
        ) {
            json.optString("delta").ifBlank {
                null
            }
        } else {
            null
        }
    }
}
