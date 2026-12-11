
package com.ultone.assistant.voice

import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Base64
import com.ultone.assistant.data.AIProviderPreferences
import com.ultone.assistant.data.AppPreferences
import com.ultone.assistant.data.Persona
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit

class StreamingSpeech(
    context: Context,
    private val persona: Persona
) {

    private val appContext = context.applicationContext

    companion object {
        private const val MODEL = "gemini-3.8-flash-tts"

        private const val BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/"

        private val JSON_TYPE =
            "application/json; charset=utf-8".toMediaType()
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val executor = Executors.newSingleThreadExecutor()
    private val textBuffer = StringBuilder()

    @Volatile
    private var currentCall: Call? = null

    @Volatile
    private var currentTrack: AudioTrack? = null

    @Volatile
    private var isStopped = false

    @Volatile
    private var isReleased = false

    private val lock = Any()

    // CHAT TEXT BUFFER

    fun addText(chunk: String) {
        if (isReleased || chunk.isEmpty()) return

        synchronized(lock) {
            if (!isStopped && !isReleased) {
                textBuffer.append(chunk)
            }
        }
    }

    // FINISH CHAT VOICE

    fun finish(onComplete: (() -> Unit)? = null) {
        if (isReleased) {
            onComplete?.invoke()
            return
        }

        val text = synchronized(lock) {
            val result = textBuffer.toString().trim()
            textBuffer.clear()
            result
        }

        if (text.isBlank()) {
            onComplete?.invoke()
            return
        }

        isStopped = false

        try {
            executor.execute {
                try {
                    generateAndPlay(text)
                } catch (_: Exception) {
                    // Voice failure should not crash chat.
                } finally {
                    onComplete?.invoke()
                }
            }
        } catch (_: RejectedExecutionException) {
            onComplete?.invoke()
        }
    }

    // PREVIEW ANY SELECTED GEMINI VOICE

    fun previewVoice(
        apiKey: String,
        voiceName: String,
        sampleText: String,
        samplePersona: Persona,
        onComplete: ((Boolean, String?) -> Unit)? = null
    ) {
        if (isReleased) {
            onComplete?.invoke(false, "Voice service is closed.")
            return
        }

        if (apiKey.isBlank()) {
            onComplete?.invoke(false, "Enter your Gemini API key first.")
            return
        }

        if (voiceName.isBlank() || sampleText.isBlank()) {
            onComplete?.invoke(false, "Voice or sample text is missing.")
            return
        }

        // Stop previous preview before starting another.
        stop()
        isStopped = false

        try {
            executor.execute {
                try {
                    generateAndPlay(
                        text = sampleText,
                        apiKeyOverride = apiKey,
                        voiceOverride = voiceName,
                        personaOverride = samplePersona
                    )

                    onComplete?.invoke(true, null)

                } catch (e: Exception) {
                    if (!isStopped && !isReleased) {
                        onComplete?.invoke(
                            false,
                            e.message ?: "Voice preview failed."
                        )
                    }
                }
            }
        } catch (_: RejectedExecutionException) {
            onComplete?.invoke(false, "Voice service is unavailable.")
        }
    }

    // GENERATE GEMINI AUDIO

    private fun generateAndPlay(
        text: String,
        apiKeyOverride: String? = null,
        voiceOverride: String? = null,
        personaOverride: Persona = persona
    ) {
        if (isStopped || isReleased) return

        val apiKey = apiKeyOverride
            ?: AIProviderPreferences
                .getActiveApiKey(appContext)
                ?.trim()

        if (apiKey.isNullOrEmpty()) {
            throw IOException("Gemini API key is missing.")
        }

        val voiceName = voiceOverride ?: when (personaOverride) {
            Persona.ULTRON ->
                AppPreferences.getUltronVoice(appContext)

            Persona.LUNA ->
                AppPreferences.getLunaVoice(appContext)
        }

        val voiceStyle = when (personaOverride) {
            Persona.ULTRON ->
                "Speak as a mature, calm and confident assistant. Use a natural deep-sounding delivery, clear pronunciation and conversational pauses."

            Persona.LUNA ->
                "Speak as a warm, gentle and friendly assistant. Use natural conversational rhythm, clear pronunciation and soft delivery."
        }

        val part = JSONObject()
            .put("text", text)
            .put(
                "speechMetadata",
                JSONObject().put("style", voiceStyle)
            )

        val contents = JSONArray().put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(part))
        )

        val generationConfig = JSONObject()
            .put(
                "responseModalities",
                JSONArray().put("AUDIO")
            )
            .put(
                "speechConfig",
                JSONObject().put(
                    "voiceConfig",
                    JSONObject().put(
                        "prebuiltVoiceConfig",
                        JSONObject().put("voiceName", voiceName)
                    )
                )
            )

        val requestBody = JSONObject()
            .put("contents", contents)
            .put("generationConfig", generationConfig)

        val request = Request.Builder()
            .url("$BASE_URL$MODEL:generateContent")
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(
                requestBody.toString()
                    .toRequestBody(JSON_TYPE)
            )
            .build()

        val call = client.newCall(request)
        currentCall = call

        try {
            val audioBytes = call.execute().use { response ->

                if (!response.isSuccessful) {
                    val errorBody =
                        response.body?.string().orEmpty()

                    val message = try {
                        JSONObject(errorBody)
                            .optJSONObject("error")
                            ?.optString("message")
                    } catch (_: Exception) {
                        null
                    }

                    throw IOException(
                        message ?: "Gemini TTS error: HTTP ${response.code}"
                    )
                }

                val responseText =
                    response.body?.string()
                        ?: throw IOException("Empty TTS response.")

                extractAudio(responseText)
            }

            if (isStopped || isReleased) return

            playAudio(audioBytes)

        } finally {
            if (currentCall === call) {
                currentCall = null
            }
        }
    }

    // EXTRACT AUDIO FROM RESPONSE

    private fun extractAudio(responseText: String): ByteArray {
        val json = JSONObject(responseText)

        val candidates =
            json.optJSONArray("candidates")
                ?: throw IOException("No audio candidate returned.")

        if (candidates.length() == 0) {
            throw IOException("Gemini returned no audio.")
        }

        val parts = candidates
            .optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?: throw IOException("Audio content is missing.")

        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue

            val inlineData =
                part.optJSONObject("inlineData")
                    ?: part.optJSONObject("inline_data")
                    ?: continue

            val encoded = inlineData.optString("data")

            if (encoded.isNotBlank()) {
                return Base64.decode(encoded, Base64.DEFAULT)
            }
        }

        throw IOException("Gemini did not return audio data.")
    }

    // AUDIO DATA

    private data class PcmData(
        val bytes: ByteArray,
        val sampleRate: Int,
        val channels: Int
    )

    private fun parseAudio(bytes: ByteArray): PcmData {
        if (bytes.size < 44) {
            return PcmData(bytes, 24000, 1)
        }

        val header = String(bytes, 0, 4, Charsets.US_ASCII)
        val wave = String(bytes, 8, 4, Charsets.US_ASCII)

        if (header != "RIFF" || wave != "WAVE") {
            return PcmData(bytes, 24000, 1)
        }

        var offset = 12
        var sampleRate = 24000
        var channels = 1
        var audioData: ByteArray? = null

        while (offset + 8 <= bytes.size) {
            val chunkName = String(
                bytes,
                offset,
                4,
                Charsets.US_ASCII
            )

            val chunkSize = readInt(bytes, offset + 4)
            val dataStart = offset + 8

            if (chunkSize < 0 ||
                dataStart.toLong() + chunkSize > bytes.size
            ) break

            when (chunkName) {
                "fmt " -> {
                    if (chunkSize >= 16) {
                        val format = readShort(bytes, dataStart)
                        channels = readShort(bytes, dataStart + 2)
                        sampleRate = readInt(bytes, dataStart + 4)
                        val bits = readShort(bytes, dataStart + 14)

                        if (format != 1 || bits != 16) {
                            throw IOException(
                                "Unsupported audio format."
                            )
                        }
                    }
                }

                "data" -> {
                    audioData = bytes.copyOfRange(
                        dataStart,
                        dataStart + chunkSize
                    )
                }
            }

            offset = dataStart + chunkSize + (chunkSize % 2)
        }

        if (sampleRate <= 0 || channels !in 1..2) {
            throw IOException("Invalid audio properties.")
        }

        return PcmData(
            audioData ?: throw IOException("WAV audio data missing."),
            sampleRate,
            channels
        )
    }

    private fun readShort(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8)
    }

    private fun readInt(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }

    // PLAY AUDIO

    private fun playAudio(bytes: ByteArray) {
        if (isStopped || isReleased) return

        val pcm = parseAudio(bytes)

        if (pcm.bytes.isEmpty()) {
            throw IOException("Audio data is empty.")
        }

        val channelConfig =
            if (pcm.channels >= 2) {
                AudioFormat.CHANNEL_OUT_STEREO
            } else {
                AudioFormat.CHANNEL_OUT_MONO
            }

        val minBuffer = AudioTrack.getMinBufferSize(
            pcm.sampleRate,
            channelConfig,
            AudioFormat.ENCODING_PCM_16BIT
        )

        if (minBuffer <= 0) {
            throw IOException("Audio output is not supported.")
        }

        val track = AudioTrack(
            AudioManager.STREAM_MUSIC,
            pcm.sampleRate,
            channelConfig,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuffer, 8192),
            AudioTrack.MODE_STREAM
        )

        currentTrack = track

        try {
            if (isStopped || isReleased) return

            track.play()

            var offset = 0

            while (
                offset < pcm.bytes.size &&
                !isStopped &&
                !isReleased
            ) {
                val written = track.write(
                    pcm.bytes,
                    offset,
                    pcm.bytes.size - offset
                )

                if (written < 0) {
                    throw IOException("Audio playback failed.")
                }

                if (written == 0) {
                    Thread.sleep(10)
                    continue
                }

                offset += written
            }

            if (!isStopped && !isReleased) {
                val bytesPerFrame = 2 * pcm.channels
                val totalFrames =
                    pcm.bytes.size.toLong() / bytesPerFrame

                while (
                    track.playbackHeadPosition.toLong() < totalFrames &&
                    !isStopped &&
                    !isReleased
                ) {
                    Thread.sleep(30)
                }
            }

        } finally {
            try {
                track.pause()
                track.flush()
                track.stop()
            } catch (_: Exception) {
            }

            track.release()

            if (currentTrack === track) {
                currentTrack = null
            }
        }
    }

    // START NEW CHAT SESSION

    fun start() {
        if (isReleased) return

        stop()
        isStopped = false
    }

    // STOP VOICE OR PREVIEW

    fun stop() {
        isStopped = true

        synchronized(lock) {
            textBuffer.clear()
        }

        currentCall?.cancel()
        currentCall = null

        try {
            currentTrack?.pause()
            currentTrack?.flush()
            currentTrack?.stop()
        } catch (_: Exception) {
        }
    }

    // RELEASE

    fun release() {
        if (isReleased) return

        stop()
        isReleased = true

        executor.shutdownNow()
        client.dispatcher.cancelAll()
    }
}
