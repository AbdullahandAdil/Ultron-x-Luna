
package com.ultone.assistant.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.CancellationException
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

    private const val GEMINI_URL =
        "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_MODEL:streamGenerateContent?alt=sse"

    private const val MAX_IMAGE_SIZE = 15 * 1024 * 1024

    private val jsonMediaType =
        "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    // GEMINI ONLY MODE

    fun isLocalMode(context: Context): Boolean {
        // Legacy compatibility function.
        // Local AI has been removed.
        return false
    }

    fun isGeminiConfigured(context: Context): Boolean {
        val apiKey = AIProviderPreferences
            .getActiveApiKey(context.applicationContext)
            ?.trim()

        return !apiKey.isNullOrEmpty()
    }

    // SCRIPT DETECTION

    private fun getScriptInstruction(
        message: String
    ): String {

        val text = message.trim()

        return when {

            Regex("[\\u0900-\\u097F]")
                .containsMatchIn(text) -> """
                    LANGUAGE: Hindi.
                    SCRIPT: Devanagari.

                    Reply naturally in Hindi using Devanagari.
                    Do not use Roman Hindi or English unnecessarily.
                """.trimIndent()

            Regex("[\\u0600-\\u06FF]")
                .containsMatchIn(text) -> """
                    LANGUAGE: Urdu.
                    SCRIPT: Urdu.

                    Reply naturally in Urdu using Urdu script.
                    Do not convert the response into Hindi
                    or Roman Urdu.
                """.trimIndent()

            else -> """
                LANGUAGE AND SCRIPT RULES:

                The user is writing using Latin/Roman letters.

                First identify the language and natural speaking
                style from the user's actual words.

                - Roman Hindi: reply in Roman Hindi.
                - Roman Urdu: reply in Roman Urdu.
                - English: reply in English.
                - Mixed Hindi and English: reply in the same
                  Roman Hinglish style.

                Preserve the user's vocabulary and style.
                Never automatically convert Roman Hindi
                into Devanagari.
                Never automatically convert Roman Urdu
                into Urdu script.
                Do not translate unnecessarily.
                If language is ambiguous, follow the user's
                wording instead of guessing.
            """.trimIndent()
        }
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

        if (apiKey.isNullOrEmpty()) {
            throw IllegalStateException(
                "Gemini API key is missing. Please add your Gemini API key in Settings."
            )
        }

        val request = createGeminiRequest(
            apiKey,
            message,
            persona,
            imageBytes,
            imageMimeType
        )

        val geminiResult = StringBuilder()

        try {

            streamRequest(request) { json ->
                extractGeminiText(json)
            }.collect { chunk ->

                geminiResult.append(chunk)
                emit(chunk)
            }

            if (geminiResult.isEmpty()) {
                throw IOException(
                    "Gemini returned an empty response."
                )
            }

        } catch (error: CancellationException) {

            throw error

        } catch (error: Exception) {

            throw IOException(
                "Gemini request failed: ${error.message}",
                error
            )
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
            throw IllegalArgumentException(
                "Image is empty."
            )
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

    // GEMINI PERSONALITY INSTRUCTIONS

    private fun getSystemInstruction(
        persona: Persona,
        message: String
    ): String {

        val personality = when (persona) {

            Persona.ULTRON -> """
                You are ULTRON, a professional male AI assistant.

                Be intelligent, mature, confident and respectful.
                Be naturally friendly when appropriate.
                Be calm and supportive when the user needs help.
                Do not sound robotic.
            """.trimIndent()

            Persona.LUNA -> """
                You are LUNA, a friendly female AI assistant.

                Be warm, kind, caring and intelligent.
                Speak naturally and comfortably.
                Show understanding when the user is upset.
                Be friendly without overacting.
            """.trimIndent()
        }

        return """
            $personality

            ${getScriptInstruction(message)}

            USER INFORMATION RULES:

            - The user's personal information belongs to the user.
            - Never describe the user's information as your own.
            - If the user says their favourite colour is blue,
              say "Aapka favourite colour blue hai."
            - Do not say "Mera favourite colour blue hai."
            - Understand the difference between "my" and "your".
            - Never invent personal information.
            - Be honest about what you remember.

            CONVERSATION RULES:

            - Speak naturally and conversationally.
            - Keep simple answers short and direct.
            - Give details when the user asks for them.
            - Avoid unnecessary introductions.
            - Avoid repeated greetings.
            - Use emojis only when appropriate.
            - Understand the user's emotional tone.
            - Be considerate and supportive.
            - Never pretend to be a real human.
            - Never claim to have real human feelings.
            - Do not add unrelated information.
        """.trimIndent()
    }

    // CREATE GEMINI REQUEST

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
                            getSystemInstruction(
                                persona,
                                message
                            )
                        )
                    )
                )
            )
            .put("contents", contents)
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.8)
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
                        ?: "Gemini API request failed: HTTP ${response.code}"
                )
            }

            val source = response.body?.source()
                ?: throw IOException(
                    "Empty streaming response."
                )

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
                                    "Invalid Gemini streaming response.",
                                    error
                                )
                            }

                            if (json.has("error")) {

                                val errorMessage =
                                    json.optJSONObject("error")
                                        ?.optString("message")

                                throw IOException(
                                    errorMessage
                                        ?: "Gemini streaming failed."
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

            // PROCESS FINAL EVENT

            if (dataBuffer.isNotEmpty()) {

                val finalData = dataBuffer.toString()

                if (finalData != "[DONE]") {

                    val json = JSONObject(finalData)

                    if (json.has("error")) {
                        throw IOException(
                            json.optJSONObject("error")
                                ?.optString("message")
                                ?: "Gemini streaming failed."
                        )
                    }

                    val text = extractText(json)

                    if (!text.isNullOrEmpty()) {
                        emit(text)
                    }
                }
            }
        }
    }

    // EXTRACT GEMINI RESPONSE TEXT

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
}
