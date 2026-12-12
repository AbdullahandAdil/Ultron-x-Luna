
package com.ultone.assistant.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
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
            "https://generativelanguage.googleapis.com/v1beta/interactions"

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

    // ADD CHAT TEXT

    fun addText(chunk: String) {
        if (isReleased || chunk.isEmpty()) return

        synchronized(lock) {
            if (!isStopped && !isReleased) {
                textBuffer.append(chunk)
            }
        }
    }

    // FINISH CHAT AND SPEAK

    fun finish(
        onComplete: (() -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {

        if (isReleased) {
            onError?.invoke("Voice service is closed.")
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

                } catch (error: Exception) {
                    if (!isStopped && !isReleased) {
                        onError?.invoke(
                            error.message
                                ?: "Gemini voice generation failed."
                        )
                    }

                } finally {
                    onComplete?.invoke()
                }
            }

        } catch (_: RejectedExecutionException) {
            onError?.invoke("Voice service is unavailable.")
            onComplete?.invoke()
        }
    }

    // PREVIEW SELECTED VOICE

    fun previewVoice(
        apiKey: String,
        voiceName: String,
        sampleText: String,
        samplePersona: Persona,
        onComplete: ((Boolean, String?) -> Unit)? = null
    ) {

        if (isReleased) {
            onComplete?.invoke(
                false,
                "Voice service is closed."
            )
            return
        }

        if (apiKey.isBlank()) {
            onComplete?.invoke(
                false,
                "Enter your Gemini API key first."
            )
            return
        }

        if (voiceName.isBlank() || sampleText.isBlank()) {
            onComplete?.invoke(
                false,
                "Voice or sample text is missing."
            )
            return
        }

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

                    if (!isStopped && !isReleased) {
                        onComplete?.invoke(true, null)
                    }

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
            onComplete?.invoke(
                false,
                "Voice service is unavailable."
            )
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

        if (voiceName.isBlank()) {
            throw IOException("No voice selected.")
        }

        val voiceStyle = when (personaOverride) {

            Persona.ULTRON ->
                "Speak as a young adult male assistant, around 20 to 25 years old. Use a confident, calm and professional tone with a natural medium-pitched voice. Keep the voice clear, fresh and youthful, with only a light warmth; avoid a very deep, bass-heavy, thick or older-sounding delivery. Use natural pronunciation and conversational pauses."
            Persona.LUNA ->
                "Speak as a warm, gentle and friendly assistant. Use natural conversational rhythm, clear pronunciation and soft delivery."
        }

        // TEXT INPUT

        val textPart = JSONObject()
            .put("type", "text")
            .put("text", text)
            .put(
                "annotations",
                JSONArray().put(
                    JSONObject()
                        .put("type", "speech_metadata")
                        .put("style", voiceStyle)
                )
            )

        val userInput = JSONObject()
            .put("type", "user_input")
            .put(
                "content",
                JSONArray().put(textPart)
            )

        // VOICE CONFIGURATION

        val speechConfig = JSONArray().put(
            JSONObject().put(
                "voice",
                voiceName
            )
        )

        val generationConfig = JSONObject()
            .put(
                "speech_config",
                speechConfig
            )

        // FINAL REQUEST

        val requestBody = JSONObject()
            .put("model", MODEL)
            .put(
                "input",
                JSONArray().put(userInput)
            )
            .put(
                "response_format",
                JSONObject().put("type", "audio")
            )
            .put(
                "generation_config",
                generationConfig
            )

        val request = Request.Builder()
            .url(BASE_URL)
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

                val responseText =
                    response.body?.string().orEmpty()

                if (!response.isSuccessful) {

                    val message = try {
                        JSONObject(responseText)
                            .optJSONObject("error")
                            ?.optString("message")
                    } catch (_: Exception) {
                        null
                    }

                    throw IOException(
                        message?.takeIf { it.isNotBlank() }
                            ?: "Gemini TTS error: HTTP ${response.code}"
                    )
                }

                if (responseText.isBlank()) {
                    throw IOException("Empty Gemini response.")
                }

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

    // EXTRACT AUDIO

    private fun extractAudio(
        responseText: String
    ): ByteArray {

        val json = JSONObject(responseText)

        // Standard Interactions API response

        val outputAudio = json.optJSONObject("output_audio")

        val directData = outputAudio
            ?.optString("data")
            ?.takeIf { it.isNotBlank() }

        if (directData != null) {
            return decodeAudio(directData)
        }

        // Alternative response: steps

        val steps = json.optJSONArray("steps")
            ?: throw IOException(
                "Gemini returned no audio output."
            )

        for (i in 0 until steps.length()) {

            val step = steps.optJSONObject(i) ?: continue

            if (step.optString("type") != "model_output") {
                continue
            }

            val contents = step.optJSONArray("content")
                ?: continue

            for (j in 0 until contents.length()) {

                val content = contents.optJSONObject(j)
                    ?: continue

                if (content.optString("type") != "audio") {
                    continue
                }

                val encoded = content.optString("data")

                if (encoded.isNotBlank()) {
                    return decodeAudio(encoded)
                }
            }
        }

        throw IOException(
            "Gemini did not return audio data."
        )
    }

    private fun decodeAudio(encoded: String): ByteArray {

        return try {
            Base64.decode(
                encoded,
                Base64.DEFAULT
            )
        } catch (_: Exception) {
            throw IOException("Invalid audio data received.")
        }
    }

    // PCM AUDIO DATA

    private data class PcmData(
        val bytes: ByteArray,
        val sampleRate: Int,
        val channels: Int
    )

    // PARSE WAV OR RAW PCM

    private fun parseAudio(bytes: ByteArray): PcmData {

        if (bytes.isEmpty()) {
            throw IOException("Audio data is empty.")
        }

        if (bytes.size < 12) {
            throw IOException("Audio response is too small.")
        }

        val header = String(
            bytes,
            0,
            4,
            Charsets.US_ASCII
        )

        val wave = String(
            bytes,
            8,
            4,
            Charsets.US_ASCII
        )

        // Raw PCM fallback

        if (header != "RIFF" || wave != "WAVE") {
            return PcmData(
                bytes = bytes,
                sampleRate = 24000,
                channels = 1
            )
        }

        var offset = 12
        var sampleRate = 24000
        var channels = 1
        var audioData: ByteArray? = null

        var audioFormat = 0
        var bitsPerSample = 0

        while (offset + 8 <= bytes.size) {

            val chunkName = String(
                bytes,
                offset,
                4,
                Charsets.US_ASCII
            )

            val chunkSize = readInt(
                bytes,
                offset + 4
            )

            val dataStart = offset + 8

            if (
                chunkSize < 0 ||
                dataStart.toLong() + chunkSize > bytes.size
            ) {
                break
            }

            when (chunkName) {

                "fmt " -> {

                    if (chunkSize >= 16) {

                        audioFormat = readShort(
                            bytes,
                            dataStart
                        )

                        channels = readShort(
                            bytes,
                            dataStart + 2
                        )

                        sampleRate = readInt(
                            bytes,
                            dataStart + 4
                        )

                        bitsPerSample = readShort(
                            bytes,
                            dataStart + 14
                        )
                    }
                }

                "data" -> {

                    audioData = bytes.copyOfRange(
                        dataStart,
                        dataStart + chunkSize
                    )
                }
            }

            offset = dataStart + chunkSize +
                (chunkSize % 2)
        }

        if (audioFormat != 1 || bitsPerSample != 16) {
            throw IOException(
                "Unsupported WAV audio format."
            )
        }

        if (
            sampleRate <= 0 ||
            channels !in 1..2
        ) {
            throw IOException(
                "Invalid audio properties."
            )
        }

        return PcmData(
            bytes = audioData
                ?: throw IOException("WAV audio data missing."),
            sampleRate = sampleRate,
            channels = channels
        )
    }

    private fun readShort(
        bytes: ByteArray,
        offset: Int
    ): Int {

        return (bytes[offset].toInt() and 0xFF) or
            (
                (bytes[offset + 1].toInt() and 0xFF)
                    shl 8
            )
    }

    private fun readInt(
        bytes: ByteArray,
        offset: Int
    ): Int {

        return (bytes[offset].toInt() and 0xFF) or
            (
                (bytes[offset + 1].toInt() and 0xFF)
                    shl 8
            ) or
            (
                (bytes[offset + 2].toInt() and 0xFF)
                    shl 16
            ) or
            (
                (bytes[offset + 3].toInt() and 0xFF)
                    shl 24
            )
    }

    // PLAY AUDIO

    private fun playAudio(bytes: ByteArray) {

        if (isStopped || isReleased) return

        val pcm = parseAudio(bytes)

        if (pcm.bytes.isEmpty()) {
            throw IOException("Audio data is empty.")
        }

        val channelConfig =
            if (pcm.channels == 2) {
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
            throw IOException(
                "Audio output is not supported."
            )
        }

        val bufferSize = maxOf(
            minBuffer,
            8192
        )

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(
                        AudioAttributes.USAGE_MEDIA
                    )
                    .setContentType(
                        AudioAttributes.CONTENT_TYPE_SPEECH
                    )
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(
                        AudioFormat.ENCODING_PCM_16BIT
                    )
                    .setSampleRate(pcm.sampleRate)
                    .setChannelMask(channelConfig)
                    .build()
            )
            .setBufferSizeInBytes(bufferSize)
            .setTransferMode(
                AudioTrack.MODE_STREAM
            )
            .build()

        currentTrack = track

        try {

            if (isStopped || isReleased) return

            if (
                track.state != AudioTrack.STATE_INITIALIZED
            ) {
                throw IOException(
                    "AudioTrack initialization failed."
                )
            }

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
                    throw IOException(
                        "Audio playback failed: $written"
                    )
                }

                if (written == 0) {
                    Thread.sleep(10)
                    continue
                }

                offset += written
            }

            // Wait until audio finishes playing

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

    // STOP AUDIO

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

    // RELEASE AUDIO SERVICE

    fun release() {

        if (isReleased) return

        stop()

        isReleased = true

        executor.shutdownNow()

        client.dispatcher.cancelAll()
        client.connectionPool.evictAll()
    }
}
