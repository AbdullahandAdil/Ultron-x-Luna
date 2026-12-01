
package com.ultone.assistant.data

import android.content.Context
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

    private const val GEMINI_MODEL = "gemini-2.5-flash"
    private const val OPENAI_MODEL = "gpt-5.5"

    private const val GEMINI_URL =
        "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_MODEL:generateContent"

    private const val OPENAI_URL =
        "https://api.openai.com/v1/responses"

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
        persona: Persona
    ): String = withContext(Dispatchers.IO) {

        if (message.isBlank()) {
            throw IllegalArgumentException(
                "Message cannot be empty"
            )
        }

        val appContext = context.applicationContext

        val apiKey = AIProviderPreferences
            .getActiveApiKey(appContext)
            ?.trim()

        // LOCAL AI FALLBACK

        if (apiKey.isNullOrEmpty()) {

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

        val provider =
            AIProviderPreferences.getProvider(appContext)

        when (provider) {

            AIProvider.GEMINI ->
                generateGeminiReply(
                    apiKey,
                    message,
                    persona
                )

            AIProvider.OPENAI ->
                generateOpenAIReply(
                    apiKey,
                    message,
                    persona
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
                Adapt to the language used by the user.
            """.trimIndent()

            Persona.LUNA -> """
                You are LUNA, a friendly female AI assistant.
                Your personality is warm, kind, intelligent,
                supportive and respectful.
                Give accurate, useful and clear answers.
                Speak naturally and warmly.
                The user's preferred name is Boss.
                Adapt to the language used by the user.
            """.trimIndent()
        }
    }

    private fun generateGeminiReply(
        apiKey: String,
        message: String,
        persona: Persona
    ): String {

        val systemInstruction =
            getSystemInstruction(persona)

        val contents = JSONArray().put(
            JSONObject()
                .put("role", "user")
                .put(
                    "parts",
                    JSONArray().put(
                        JSONObject().put(
                            "text",
                            message
                        )
                    )
                )
        )

        val requestBody = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(
                        JSONObject().put(
                            "text",
                            systemInstruction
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

            val parts = content.optJSONArray("parts")
                ?: throw IOException(
                    "Gemini response contains no text."
                )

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

            result.toString().trim().ifBlank {
                "I couldn't generate a text response."
            }
        }
    }

    private fun generateOpenAIReply(
        apiKey: String,
        message: String,
        persona: Persona
    ): String {

        val requestBody = JSONObject()
            .put("model", OPENAI_MODEL)
            .put(
                "instructions",
                getSystemInstruction(persona)
            )
            .put("input", message)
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

    private fun <T> executeRequest(
        request: Request,
        parseResponse: (JSONObject) -> T
    ): T {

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

                throw IOException(message)
            }

            if (responseText.isBlank()) {
                throw IOException(
                    "AI provider returned an empty response."
                )
            }

            val jsonResponse =
                JSONObject(responseText)

            return parseResponse(jsonResponse)
        }
    }
}
