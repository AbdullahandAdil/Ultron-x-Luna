
package com.ultone.assistant.voice

import android.Manifest
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.util.Base64
import android.util.Log
import androidx.annotation.RequiresPermission
import com.ultone.assistant.data.Persona
import com.ultone.assistant.data.SecureApiKeyStorage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiLiveVoiceEngine(
    context: Context,
    private val persona: Persona,
    private val onStatus: (String) -> Unit
) {
    private val appContext = context.applicationContext

    companion object {
        private const val TAG = "GeminiLiveVoice"
        private const val MODEL_NAME = "models/gemini-4-live"
        private const val WS_URL =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"

        private const val INPUT_RATE = 16000
        private const val OUTPUT_RATE = 24000
        private const val AUDIO_CHUNK_SIZE = 2048
        private const val SETUP_TIMEOUT_MS = 25000L
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    @Volatile private var webSocket: WebSocket? = null
    @Volatile private var running = false
    @Volatile private var recordingThread: Thread? = null

    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var gainControl: AutomaticGainControl? = null

    private val audioLock = Any()

    private fun voiceName(): String {
        return when (persona) {
            Persona.ULTRON -> "Zeno"
            Persona.LUNA -> "Leda"
        }
    }

    private fun systemPrompt(): String {
        return when (persona) {
            Persona.ULTRON -> """
                You are ULTRON, a young male personal AI assistant.
                Be professional, intelligent, disciplined, calm,
                confident and helpful.
                Use the Zeno voice. Sound youthful, masculine,
                clear and confident.
                Speak naturally and keep simple replies concise.
                Reply in the same language the user speaks.
                Support Hindi, Urdu and English.
                Never pretend to be human.
            """.trimIndent()

            Persona.LUNA -> """
                You are LUNA, a young female personal AI assistant.
                Be friendly, caring, intelligent, warm and supportive.
                Use the Leda voice. Sound youthful, feminine,
                soft and clear.
                Speak naturally and keep simple replies concise.
                Reply in the same language the user speaks.
                Support Hindi, Urdu and English.
                Never pretend to be human.
            """.trimIndent()
        }
    }

    private fun safeLogMessage(message: String, apiKey: String): String {
        return message
            .replace(apiKey, "[REDACTED]")
            .take(1500)
    }

    private fun logServerMessage(message: JSONObject) {
        val keys = mutableListOf<String>()
        val iterator = message.keys()

        while (iterator.hasNext()) {
            keys.add(iterator.next())
        }

        Log.i(TAG, "Gemini server message fields: ${keys.joinToString()}")

        if (message.has("setupComplete")) {
            Log.i(TAG, "Gemini sent setupComplete")
        }

        if (message.has("error")) {
            val error = message.optJSONObject("error")
            Log.e(
                TAG,
                "Gemini server error: ${
                    error?.optString("message", "Unknown server error")
                        ?: "Unknown server error"
                }"
            )
            Log.e(
                TAG,
                "Gemini error details: ${
                    error?.toString()?.take(1500) ?: "No error details"
                }"
            )
        }

        if (message.has("goAway")) {
            Log.w(TAG, "Gemini sent goAway notification")
        }

        if (message.has("serverContent")) {
            val content = message.optJSONObject("serverContent")
            val contentKeys = mutableListOf<String>()
            val contentIterator = content?.keys()

            while (contentIterator?.hasNext() == true) {
                contentKeys.add(contentIterator.next())
            }

            Log.i(
                TAG,
                "Server content fields: ${contentKeys.joinToString()}"
            )
        }
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    suspend fun start() {
        stop()

        val apiKey = SecureApiKeyStorage.getGeminiApiKey(appContext)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: throw IllegalStateException(
                "Gemini API key not found. Please add your Gemini API key in Settings."
            )

        onStatus("Connecting directly to Gemini Live...")

        Log.i(TAG, "Starting Gemini Live diagnostic session")
        Log.i(TAG, "Model: $MODEL_NAME")
        Log.i(TAG, "Persona: ${persona.displayName}")
        Log.i(TAG, "Voice: ${voiceName()}")
        Log.i(TAG, "Input audio: PCM 16-bit, 16000 Hz, mono")
        Log.i(TAG, "Output audio: PCM 16-bit, 24000 Hz, mono")

        val setupReady = CompletableDeferred<Unit>()

        val httpsUrl = WS_URL.replaceFirst("wss://", "https://")

        val requestUrl = httpsUrl.toHttpUrl()
            .newBuilder()
            .addQueryParameter("key", apiKey)
            .build()

        val request = Request.Builder()
            .url(requestUrl)
            .build()

        val socket = httpClient.newWebSocket(
            request,
            object : WebSocketListener() {

                override fun onOpen(
                    webSocket: WebSocket,
                    response: Response
                ) {
                    Log.i(
                        TAG,
                        "WebSocket handshake successful. HTTP ${response.code}"
                    )
                    Log.i(
                        TAG,
                        "Handshake protocol: ${response.protocol}"
                    )
                    Log.i(
                        TAG,
                        "Handshake content type: ${
                            response.header("Content-Type") ?: "not provided"
                        }"
                    )

                    try {
                        val voiceConfig = JSONObject()
                            .put(
                                "prebuiltVoiceConfig",
                                JSONObject().put(
                                    "voiceName",
                                    voiceName()
                                )
                            )

                        val speechConfig = JSONObject()
                            .put("voiceConfig", voiceConfig)

                        val generationConfig = JSONObject()
                            .put(
                                "responseModalities",
                                JSONArray().put("AUDIO")
                            )
                            .put("speechConfig", speechConfig)

                        val systemInstruction = JSONObject()
                            .put(
                                "parts",
                                JSONArray().put(
                                    JSONObject().put(
                                        "text",
                                        systemPrompt()
                                    )
                                )
                            )

                        val setup = JSONObject()
                            .put("model", MODEL_NAME)
                            .put("generationConfig", generationConfig)
                            .put("systemInstruction", systemInstruction)
                            .put("inputAudioTranscription", JSONObject())
                            .put("outputAudioTranscription", JSONObject())

                        val message = JSONObject()
                            .put("setup", setup)

                        Log.i(TAG, "Sending Gemini setup message")
                        Log.i(
                            TAG,
                            "Setup configuration: model=$MODEL_NAME, modality=AUDIO, voice=${voiceName()}"
                        )

                        if (!webSocket.send(message.toString())) {
                            throw IllegalStateException(
                                "Could not send Gemini setup message"
                            )
                        }

                        Log.i(TAG, "Gemini setup message sent successfully")

                    } catch (error: Exception) {
                        Log.e(TAG, "Could not send setup message", error)

                        setupReady.completeExceptionally(error)
                    }
                }

                override fun onMessage(
                    webSocket: WebSocket,
                    text: String
                ) {
                    try {
                        val message = JSONObject(text)

                        // Log response structure only.
                        // Audio data and user transcripts are not logged.
                        logServerMessage(message)

                        if (message.has("setupComplete")) {
                            Log.i(TAG, "Gemini setup completed successfully")
                            setupReady.complete(Unit)
                            return
                        }

                        if (message.has("error")) {
                            val error = message.optJSONObject("error")
                            val reason = error?.optString(
                                "message",
                                "Gemini server error"
                            ) ?: "Gemini server error"

                            Log.e(
                                TAG,
                                "Setup/server error: ${safeLogMessage(reason, apiKey)}"
                            )

                            if (!setupReady.isCompleted) {
                                setupReady.completeExceptionally(
                                    IllegalStateException(
                                        safeLogMessage(reason, apiKey)
                                    )
                                )
                            }
                            return
                        }

                        val serverContent =
                            message.optJSONObject("serverContent")
                                ?: return

                        if (serverContent.optBoolean("interrupted")) {
                            Log.i(TAG, "Gemini interrupted current response")

                            synchronized(audioLock) {
                                try {
                                    audioTrack?.pause()
                                    audioTrack?.flush()
                                    audioTrack?.play()
                                } catch (error: Exception) {
                                    Log.w(
                                        TAG,
                                        "Audio interruption handling failed",
                                        error
                                    )
                                }
                            }
                        }

                        val modelTurn =
                            serverContent.optJSONObject("modelTurn")
                                ?: return

                        val parts = modelTurn.optJSONArray("parts")
                            ?: return

                        for (index in 0 until parts.length()) {
                            val part = parts.optJSONObject(index)
                                ?: continue

                            val inlineData =
                                part.optJSONObject("inlineData")
                                    ?: continue

                            val encodedAudio =
                                inlineData.optString("data")

                            if (encodedAudio.isBlank()) continue

                            val audioBytes = Base64.decode(
                                encodedAudio,
                                Base64.DEFAULT
                            )

                            synchronized(audioLock) {
                                val track = audioTrack

                                if (running && track != null) {
                                    track.write(
                                        audioBytes,
                                        0,
                                        audioBytes.size,
                                        AudioTrack.WRITE_BLOCKING
                                    )
                                }
                            }
                        }

                    } catch (error: Exception) {
                        Log.e(TAG, "Message processing error", error)

                        if (!setupReady.isCompleted) {
                            setupReady.completeExceptionally(error)
                        }
                    }
                }

                override fun onFailure(
                    webSocket: WebSocket,
                    t: Throwable,
                    response: Response?
                ) {
                    Log.e(TAG, "WebSocket failure: ${t.javaClass.simpleName}")
                    Log.e(
                        TAG,
                        "WebSocket failure message: ${
                            safeLogMessage(t.message ?: "No error message", apiKey)
                        }"
                    )

                    if (response != null) {
                        Log.e(
                            TAG,
                            "WebSocket HTTP failure status: ${response.code} ${response.message}"
                        )
                        Log.e(
                            TAG,
                            "WebSocket response content type: ${
                                response.header("Content-Type") ?: "not provided"
                            }"
                        )

                        try {
                            val errorBody = response.peekBody(4096).string()

                            if (errorBody.isNotBlank()) {
                                Log.e(
                                    TAG,
                                    "WebSocket server response: ${
                                        safeLogMessage(errorBody, apiKey)
                                    }"
                                )
                            }
                        } catch (bodyError: Exception) {
                            Log.w(TAG, "Could not read failure response body")
                        }
                    } else {
                        Log.e(TAG, "No HTTP failure response was provided")
                    }

                    if (!setupReady.isCompleted) {
                        setupReady.completeExceptionally(
                            IllegalStateException(
                                safeLogMessage(
                                    t.message ?: "WebSocket connection failed",
                                    apiKey
                                )
                            )
                        )
                    }

                    if (running) {
                        onStatus(
                            "Gemini Live connection lost: ${
                                t.message ?: "Network error"
                            }"
                        )
                    }
                }

                override fun onClosing(
                    webSocket: WebSocket,
                    code: Int,
                    reason: String
                ) {
                    Log.w(
                        TAG,
                        "WebSocket closing: code=$code, reason=${
                            safeLogMessage(reason, apiKey)
                        }"
                    )

                    if (!setupReady.isCompleted) {
                        setupReady.completeExceptionally(
                            IllegalStateException(
                                "Gemini closed connection before setup completed: $code"
                            )
                        )
                    }
                }

                override fun onClosed(
                    webSocket: WebSocket,
                    code: Int,
                    reason: String
                ) {
                    Log.i(
                        TAG,
                        "WebSocket closed: code=$code, reason=${
                            safeLogMessage(reason, apiKey)
                        }"
                    )
                }
            }
        )

        webSocket = socket

        try {
            Log.i(TAG, "Waiting for Gemini setupComplete...")

            withTimeout(SETUP_TIMEOUT_MS) {
                setupReady.await()
            }

            Log.i(TAG, "Gemini setup handshake confirmed")

            withContext(Dispatchers.IO) {
                prepareAudio()
            }

            running = true
            startMicrophone()

            onStatus("${persona.displayName} Live Voice Active")
            Log.i(TAG, "Direct Gemini Live audio started successfully")

        } catch (error: Exception) {
            if (error is kotlinx.coroutines.TimeoutCancellationException) {
                Log.e(
                    TAG,
                    "TIMEOUT: Gemini did not send setupComplete within ${SETUP_TIMEOUT_MS}ms"
                )
            } else {
                Log.e(
                    TAG,
                    "Gemini Live startup error: ${safeLogMessage(error.message ?: "Unknown error", apiKey)}",
                    error
                )
            }

            stop()
            throw error
        }
    }

    private fun prepareAudio() {
        val inputBufferSize = AudioRecord.getMinBufferSize(
            INPUT_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        if (inputBufferSize <= 0) {
            throw IllegalStateException(
                "Microphone audio format is not supported"
            )
        }

        val outputBufferSize = AudioTrack.getMinBufferSize(
            OUTPUT_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        if (outputBufferSize <= 0) {
            throw IllegalStateException(
                "Speaker audio format is not supported"
            )
        }

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            INPUT_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(inputBufferSize, AUDIO_CHUNK_SIZE * 2)
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            throw IllegalStateException("Microphone could not initialize")
        }

        val playbackFormat = AudioFormat.Builder()
            .setSampleRate(OUTPUT_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()

        val playbackAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(playbackAttributes)
            .setAudioFormat(playbackFormat)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(maxOf(outputBufferSize, 8192))
            .build()

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            recorder.release()
            track.release()
            throw IllegalStateException("Speaker could not initialize")
        }

        audioRecord = recorder
        audioTrack = track

        try {
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler =
                    AcousticEchoCanceler.create(recorder.audioSessionId)
                echoCanceler?.enabled = true
            }

            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor =
                    NoiseSuppressor.create(recorder.audioSessionId)
                noiseSuppressor?.enabled = true
            }

            if (AutomaticGainControl.isAvailable()) {
                gainControl =
                    AutomaticGainControl.create(recorder.audioSessionId)
                gainControl?.enabled = true
            }
        } catch (error: Exception) {
            Log.w(TAG, "Audio effects unavailable", error)
        }

        Log.i(TAG, "Microphone and speaker initialized")
    }

    private fun startMicrophone() {
        val recorder = audioRecord
            ?: throw IllegalStateException("Microphone is unavailable")

        val track = audioTrack
            ?: throw IllegalStateException("Speaker is unavailable")

        track.play()
        recorder.startRecording()

        if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            throw IllegalStateException("Microphone did not start")
        }

        Log.i(TAG, "Microphone recording started")

        recordingThread = Thread {
            val buffer = ByteArray(AUDIO_CHUNK_SIZE)

            while (running && !Thread.currentThread().isInterrupted) {
                try {
                    val count = recorder.read(
                        buffer,
                        0,
                        buffer.size,
                        AudioRecord.READ_BLOCKING
                    )

                    if (count > 0 && running) {
                        val audioData = Base64.encodeToString(
                            buffer.copyOf(count),
                            Base64.NO_WRAP
                        )

                        val audioMessage = JSONObject()
                            .put(
                                "realtimeInput",
                                JSONObject().put(
                                    "audio",
                                    JSONObject()
                                        .put(
                                            "mimeType",
                                            "audio/pcm;rate=16000"
                                        )
                                        .put("data", audioData)
                                )
                            )

                        val sent = webSocket?.send(
                            audioMessage.toString()
                        ) ?: false

                        if (!sent) {
                            Log.w(TAG, "Audio frame could not be sent")
                        }
                    }

                } catch (error: Exception) {
                    if (running) {
                        Log.e(TAG, "Microphone streaming error", error)
                    }
                    break
                }
            }

            Log.i(TAG, "Microphone thread stopped")
        }.apply {
            name = "GeminiLiveMicrophone"
            start()
        }
    }

    fun stop() {
        running = false

        try {
            recordingThread?.interrupt()
            recordingThread = null
        } catch (_: Exception) {
        }

        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }

        try {
            audioRecord?.release()
        } catch (_: Exception) {
        }
        audioRecord = null

        synchronized(audioLock) {
            try {
                audioTrack?.pause()
                audioTrack?.flush()
                audioTrack?.stop()
                audioTrack?.release()
            } catch (_: Exception) {
            }
            audioTrack = null
        }

        try {
            echoCanceler?.release()
            noiseSuppressor?.release()
            gainControl?.release()
        } catch (_: Exception) {
        }

        echoCanceler = null
        noiseSuppressor = null
        gainControl = null

        try {
            webSocket?.close(1000, "Voice session stopped")
        } catch (_: Exception) {
        }
        webSocket = null

        Log.i(TAG, "Direct Gemini Live stopped")
    }

    fun isRunning(): Boolean = running
}
