
package com.ultone.assistant.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
        "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_MODEL:generateContent"

    private const val OPENAI_URL =
        "https://api.openai.com/v1/responses"

    private const val MAX_IMAGE_SIZE = 15 * 1024 * 1024
    private const val MAX_RETRIES = 3

    private val jsonMediaType =
        "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun generateReply(
        context: Context,
        message: String,
        persona: Persona,
        imageBytes: ByteArray? = null,
        imageMimeType: String = "image/jpeg"
    ): String = withContext(Dispatchers.IO) {

        if (message.isBlank() && imageBytes == null) {
            throw IllegalArgumentException(
                "Message or image is required."
            )
        }

        val appContext = context.applicationContext

        if (imageBytes != null) {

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

        val apiKey = AIProviderPreferences
            .getActiveApiKey(appContext)
            ?.trim()

        // LOCAL AI

        if (apiKey.isNullOrEmpty()) {

            if (imageBytes != null) {
                throw UnsupportedOperationException(
                    "Image understanding is not enabled in Local Gemma mode yet. Please select Gemini or OpenAI API."
                )
            }

            val localAiEngine =
                LocalAiEngine.getInstance(appContext)

            if (!localAiEngine.isReady) {
                throw IllegalStateException(
                    "API Key not found and Local AI model is not loaded. Please load Gemma model in Settings or add an API Key."
                )
            }

            return@withContext localAiEngine
                .sendMessage(message)
                .getOrElse { error ->
                    throw IOException(
                        "Local AI failed: ${error.message}",
                        error
                    )
                }
        }

        // CLOUD AI

        when (AIProviderPreferences.getProvider(appContext)) {

            AIProvider.GEMINI ->
                generateGeminiReply(
                    apiKey,
                    message,
                    persona,
                    imageBytes,
                    imageMimeType
                )

            AIProvider.OPENAI ->
                generateOpenAIReply(
                    apiKey,
                    message,
                    persona,
                    imageBytes,
                    imageMimeType
                )
        }
    }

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

    // GEMINI

    private fun generateGeminiReply(
        apiKey: String,
        message: String,
        persona: Persona,
        imageBytes: ByteArray?,
        imageMimeType: String
    ): String {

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

        val request = Request.Builder()
            .url(GEMINI_URL)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(
                requestBody.toString()
                    .toRequestBody(jsonMediaType)
            )
            .build()

        return executeRequest(request) { response ->

            val candidates =
                response.optJSONArray("candidates")
                    ?: throw IOException(
                        "Gemini returned no response."
                    )

            if (candidates.length() == 0) {
                throw IOException(
                    "Gemini could not generate a response."
                )
            }

            val content = candidates
                .getJSONObject(0)
                .optJSONObject("content")
                ?: throw IOException(
                    "Invalid Gemini response."
                )

            val responseParts =
                content.optJSONArray("parts")
                    ?: throw IOException(
                        "Gemini response contains no text."
                    )

            val result = StringBuilder()

            for (i in 0 until responseParts.length()) {

                val text = responseParts
                    .optJSONObject(i)
                    ?.optString("text", "")
                    .orEmpty()

                if (text.isNotBlank()) {
                    result.append(text)
                }
            }

            result.toString().trim().ifBlank {
                "I couldn't generate a text response."
            }
        }
    }

    // OPENAI

    private fun generateOpenAIReply(
        apiKey: String,
        message: String,
        persona: Persona,
        imageBytes: ByteArray?,
        imageMimeType: String
    ): String {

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
            .put("max_output_tokens", 2048)

        val request = Request.Builder()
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

        return executeRequest(request) { response ->

            val output =
                response.optJSONArray("output")
                    ?: throw IOException(
                        "OpenAI returned no output."
                    )

            val result = StringBuilder()

            for (i in 0 until output.length()) {

                val item = output.optJSONObject(i)
                    ?: continue

                if (item.optString("type") != "message") {
                    continue
                }

                val content =
                    item.optJSONArray("content")
                        ?: continue

                for (j in 0 until content.length()) {

                    val part =
                        content.optJSONObject(j)
                            ?: continue

                    if (
                        part.optString("type") == "output_text"
                    ) {
                        result.append(
                            part.optString("text", "")
                        )
                    }
                }
            }

            result.toString().trim().ifBlank {
                "I couldn't generate a text response."
            }
        }
    }

    // AUTOMATIC RETRY SYSTEM

    private fun <T> executeRequest(
        request: Request,
        parseResponse: (JSONObject) -> T
    ): T {

        var lastError: IOException? = null

        for (attempt in 1..MAX_RETRIES) {

            try {

                client.newCall(request).execute().use { response ->

                    val responseText =
                        response.body?.string().orEmpty()

                    if (!response.isSuccessful) {

                        val errorMessage = try {
                            val errorJson =
                                JSONObject(responseText)

                            errorJson
                                .optJSONObject("error")
                                ?.optString("message")
                                ?.takeIf { it.isNotBlank() }

                        } catch (_: Exception) {
                            null
                        }

                        val message = errorMessage
                            ?: "API request failed: HTTP ${response.code}"

                        val error = IOException(message)

                        val retryableCodes = setOf(
                            408, 429, 500, 502, 503, 504
                        )

                        if (
                            response.code in retryableCodes &&
                            attempt < MAX_RETRIES
                        ) {
                            lastError = error
                            return@use
                        }

                        throw error
                    }

                    if (responseText.isBlank()) {
                        throw IOException(
                            "AI provider returned an empty response."
                        )
                    }

                    return parseResponse(
                        JSONObject(responseText)
                    )
                }

            } catch (error: IOException) {

                lastError = error

                if (attempt >= MAX_RETRIES) {
                    throw error
                }

                val retryable = error.message
                    ?.contains("HTTP 503") == true ||
                    error.message?.contains("HTTP 429") == true ||
                    error.message?.contains("HTTP 500") == true ||
                    error.message?.contains("HTTP 502") == true ||
                    error.message?.contains("HTTP 504") == true ||
                    error.message?.contains("HTTP 408") == true

                if (!retryable) {
                    throw error
                }
            }

            // WAIT BEFORE NEXT ATTEMPT

            val delayMillis = when (attempt) {
                1 -> 1000L
                2 -> 2000L
                else -> 3000L
            }

            try {
                Thread.sleep(delayMillis)
            } catch (interrupted: InterruptedException) {
                Thread.currentThread().interrupt()
                throw IOException(
                    "Request was interrupted.",
                    interrupted
                )
            }
        }

        throw lastError ?: IOException(
            "AI service is temporarily unavailable. Please try again."
        )
    }
}
