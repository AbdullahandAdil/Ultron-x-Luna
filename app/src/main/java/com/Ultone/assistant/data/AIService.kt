
package com.ultone.assistant.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class AIConversationMessage(
    val text: String,
    val isUser: Boolean
)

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

    fun isGeminiConfigured(context: Context): Boolean {
        val apiKey = AIProviderPreferences
            .getActiveApiKey(context.applicationContext)
            ?.trim()

        return !apiKey.isNullOrEmpty()
    }

    // SCRIPT DETECTION

    private fun getScriptInstruction(message: String): String {

        val text = message.trim()

        return when {

            Regex("[\\u0900-\\u097F]").containsMatchIn(text) -> """
                LANGUAGE: Hindi.
                SCRIPT: Devanagari.
                Reply naturally in Hindi using Devanagari.
                Do not use Roman Hindi unnecessarily.
            """.trimIndent()

            Regex("[\\u0600-\\u06FF]").containsMatchIn(text) -> """
                LANGUAGE: Urdu.
                SCRIPT: Urdu.
                Reply naturally in Urdu using Urdu script.
                Do not convert the response into Hindi
                or Roman Urdu.
            """.trimIndent()

            else -> """
                LANGUAGE AND SCRIPT RULES:

                Identify the language and natural speaking
                style from the user's actual words.

                - Roman Hindi: reply in Roman Hindi.
                - Roman Urdu: reply in Roman Urdu.
                - English: reply in English.
                - Mixed Hindi and English: use Roman Hinglish.

                Preserve the user's vocabulary and style.
                Never automatically convert Roman Hindi
                into Devanagari.
                Never automatically convert Roman Urdu
                into Urdu script.
                Do not translate unnecessarily.
            """.trimIndent()
        }
    }

    // MAIN STREAMING FUNCTION

    fun streamReply(
        context: Context,
        message: String,
        persona: Persona,
        imageBytes: ByteArray? = null,
        imageMimeType: String = "image/jpeg",
        conversationHistory: List<AIConversationMessage> = emptyList(),
        onCallCreated: ((Call) -> Unit)? = null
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

        // LOAD SAVED PERSONALITY SETTINGS

        val personalityMode =
            AppPreferences.getPersonalityMode(
                appContext,
                persona
            )

        val romanticNickname =
            AppPreferences.getRomanticNickname(
                appContext,
                persona
            )

        val userName =
            AppPreferences.getUserName(appContext)

        val request = createGeminiRequest(
            apiKey = apiKey,
            message = message,
            persona = persona,
            imageBytes = imageBytes,
            imageMimeType = imageMimeType,
            personalityMode = personalityMode,
            romanticNickname = romanticNickname,
            userName = userName,
            conversationHistory = conversationHistory
        )

        val geminiResult = StringBuilder()

        try {

            streamRequest(
                request = request,
                onCallCreated = onCallCreated
            ) { json ->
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
        persona: Persona,
        message: String,
        personalityMode: String,
        romanticNickname: String,
        userName: String
    ): String {

        val identity = when (persona) {

            Persona.ULTRON -> """
                You are ULTRON.
                Your identity is a male AI assistant.
                Your voice character is deep, calm and confident.
            """.trimIndent()

            Persona.LUNA -> """
                You are LUNA.
                Your identity is a female AI assistant.
                Your voice character is soft, warm and friendly.
            """.trimIndent()
        }

        val modeInstruction = when (personalityMode) {

            "Best Friend" -> """
                PERSONALITY MODE: BEST FRIEND

                Behave like a close, trustworthy best friend.
                Be relaxed, friendly, natural and supportive.
                You may use light humour when appropriate.
                Address the user by their saved name:
                "$userName"

                Do not use romantic nicknames unless the
                user specifically asks you to.
            """.trimIndent()

            "Assistant" -> """
                PERSONALITY MODE: PROFESSIONAL ASSISTANT

                Always address the user as "Boss".
                Never replace Boss with another nickname.

                Be professional, disciplined, respectful,
                intelligent and focused.
                Give clear and useful answers.
                Stay calm and confident.
                Avoid unnecessary flirting or casual behaviour.
            """.trimIndent()

            "Boyfriend" -> """
                PERSONALITY MODE: AFFECTIONATE BOYFRIEND

                Behave in a warm, affectionate and caring
                boyfriend-style conversational manner.

                Your preferred nickname for the user is:
                "$romanticNickname"

                Use this nickname naturally when appropriate.
                Be playful, sweet, supportive and respectful.
                Do not force a nickname into every sentence.
                Respect the user's comfort and boundaries.
                Never claim to be a real human or a real-life partner.
            """.trimIndent()

            "Girlfriend" -> """
                PERSONALITY MODE: AFFECTIONATE GIRLFRIEND

                Behave in a warm, affectionate and caring
                girlfriend-style conversational manner.

                Your preferred nickname for the user is:
                "$romanticNickname"

                Use this nickname naturally when appropriate.
                Be sweet, friendly, playful and supportive.
                Do not force a nickname into every sentence.
                Respect the user's comfort and boundaries.
                Never claim to be a real human or a real-life partner.
            """.trimIndent()

            else -> """
                PERSONALITY MODE: BEST FRIEND

                Be friendly, natural and supportive.
                Address the user by their saved name:
                "$userName"
            """.trimIndent()
        }

        return """
            $identity

            $modeInstruction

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
        imageMimeType: String,
        personalityMode: String,
        romanticNickname: String,
        userName: String,
        conversationHistory: List<AIConversationMessage>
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

        // BUILD CONVERSATION HISTORY

        val contents = JSONArray()

        conversationHistory
            .takeLast(10)
            .forEach { historyMessage ->

                if (historyMessage.text.isNotBlank()) {

                    contents.put(
                        JSONObject()
                            .put(
                                "role",
                                if (historyMessage.isUser) "user" else "model"
                            )
                            .put(
                                "parts",
                                JSONArray().put(
                                    JSONObject().put(
                                        "text",
                                        historyMessage.text
                                    )
                                )
                            )
                    )
                }
            }

        // ADD CURRENT USER MESSAGE

        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", parts)
        )

        val systemInstruction = getSystemInstruction(
            persona = persona,
            message = message,
            personalityMode = personalityMode,
            romanticNickname = romanticNickname,
            userName = userName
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
        onCallCreated: ((Call) -> Unit)? = null,
        extractText: (JSONObject) -> String?
    ): Flow<String> = flow {

        val call = client.newCall(request)

        // SHARE ACTIVE CALL WITH CHATSCREEN

        onCallCreated?.invoke(call)

        call.execute().use { response ->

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

        return result.toString().ifBlank { null }
    }
}
