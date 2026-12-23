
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
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class GeminiLiveVoiceEngine(
    context: Context,
    private val persona: Persona,
    private val onStatus: (String) -> Unit
) {

    companion object {
        private const val TAG = "GeminiLiveVoice"

        private const val MODEL_NAME = "models/gemini-4-live"

        private const val WS_URL =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"

        private const val INPUT_RATE = 16000
        private const val OUTPUT_RATE = 24000
        private const val AUDIO_CHUNK_SIZE = 2048

        private const val SETUP_TIMEOUT_MS = 30000L
    }

    private val appContext = context.applicationContext

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val running = AtomicBoolean(false)
    private val stopped = AtomicBoolean(true)

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var audioRecord: AudioRecord? = null

    @Volatile
    private var audioTrack: AudioTrack? = null

    @Volatile
    private var recordingThread: Thread? = null

    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var gainControl: AutomaticGainControl? = null

    private val audioLock = Any()

    private var setupReady: CompletableDeferred<Unit>? = null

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
                Use a youthful masculine voice.
                Speak naturally and keep simple replies concise.
                Reply in the same language the user speaks.
                Support Hindi, Urdu and English.
                Never pretend to be human.
            """.trimIndent()

            Persona.LUNA -> """
                You are LUNA, a young female personal AI assistant.
                Be friendly, caring, intelligent, warm and supportive.
                Use a youthful feminine voice.
                Speak naturally and keep simple replies concise.
                Reply in the same language the user speaks.
                Support Hindi, Urdu and English.
                Never pretend to be human.
            """.trimIndent()
        }
    }

    private fun createSetupMessage(): String {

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

        return JSONObject()
            .put("setup", setup)
            .toString()
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    suspend fun start() {

        stop()

        stopped.set(false)
        running.set(false)

        val apiKey = SecureApiKeyStorage
            .getGeminiApiKey(appContext)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: throw IllegalStateException(
                "Gemini API key not found. Please add it in Settings."
            )

        onStatus("Connecting to Gemini Live...")

        Log.i(TAG, "Starting callback-based Gemini Live session")
        Log.i(TAG, "Model: $MODEL_NAME")
        Log.i(TAG, "Persona: ${persona.displayName}")
        Log.i(TAG, "Voice: ${voiceName()}")

        val setupSignal = CompletableDeferred<Unit>()
        setupReady = setupSignal

        val request = Request.Builder()
            .url("$WS_URL?key=$apiKey")
            .build()

        val socket = httpClient.newWebSocket(
            request,
            object : WebSocketListener() {

                override fun onOpen(
                    webSocket: WebSocket,
                    response: Response
                ) {

                    if (stopped.get()) {
                        webSocket.close(1000, "Session stopped")
                        return
                    }

                    Log.i(
                        TAG,
                        "WebSocket connected: HTTP ${response.code}"
                    )

                    try {

                        val setupMessage = createSetupMessage()

                        if (!webSocket.send(setupMessage)) {
                            throw IllegalStateException(
                                "Could not send Gemini setup message"
                            )
                        }

                        Log.i(TAG, "Setup message sent")

                    } catch (error: Exception) {

                        Log.e(TAG, "Setup send failed", error)

                        setupSignal.completeExceptionally(error)
                    }
                }

                override fun onMessage(
                    webSocket: WebSocket,
                    text: String
                ) {

                    if (stopped.get()) return

                    try {

                        val message = JSONObject(text)

                        if (message.has("setupComplete")) {

                            Log.i(TAG, "Gemini setupComplete received")

                            if (!setupSignal.isCompleted) {
                                setupSignal.complete(Unit)
                            }

                            return
                        }

                        if (message.has("error")) {

                            val serverError =
                                message.optJSONObject("error")

                            val reason = serverError?.optString(
                                "message",
                                "Gemini server error"
                            ) ?: "Gemini server error"

                            Log.e(TAG, "Gemini error: $reason")

                            if (!setupSignal.isCompleted) {
                                setupSignal.completeExceptionally(
                                    IllegalStateException(reason)
                                )
                            } else {
                                onStatus("Gemini error: $reason")
                            }

                            return
                        }

                        processServerContent(message)

                    } catch (error: Exception) {

                        Log.e(TAG, "Message processing failed", error)

                        if (!setupSignal.isCompleted) {
                            setupSignal.completeExceptionally(error)
                        }
                    }
                }

                override fun onFailure(
                    webSocket: WebSocket,
                    error: Throwable,
                    response: Response?
                ) {

                    Log.e(
                        TAG,
                        "WebSocket failure: ${error.message}"
                    )

                    if (response != null) {
                        Log.e(
                            TAG,
                            "HTTP error status: ${response.code}"
                        )
                    }

                    if (!setupSignal.isCompleted) {
                        setupSignal.completeExceptionally(
                            IllegalStateException(
                                error.message ?: "WebSocket connection failed"
                            )
                        )
                    }

                    if (!stopped.get()) {
                        onStatus(
                            "Gemini Live connection failed: ${
                                error.message ?: "Network error"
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
                        "WebSocket closing: $code"
                    )

                    if (!setupSignal.isCompleted) {
                        setupSignal.completeExceptionally(
                            IllegalStateException(
                                "Connection closed before setup completed"
                            )
                        )
                    }
                }

                override fun onClosed(
                    webSocket: WebSocket,
                    code: Int,
                    reason: String
                ) {

                    Log.i(TAG, "WebSocket closed: $code")
                }
            }
        )

        webSocket = socket

        try {

            Log.i(TAG, "Waiting for setupComplete callback")

            withContext(Dispatchers.IO) {
                kotlinx.coroutines.withTimeout(SETUP_TIMEOUT_MS) {
                    setupSignal.await()
                }
            }

            if (stopped.get()) {
                throw IllegalStateException(
                    "Voice session was stopped"
                )
            }

            Log.i(TAG, "Gemini setup confirmed")

            withContext(Dispatchers.IO) {
                prepareAudio()
                startAudio()
            }

            running.set(true)

            startMicrophone()

            onStatus("${persona.displayName} Live Voice Active")

            Log.i(TAG, "Live audio session started")

        } catch (error: Exception) {

            Log.e(
                TAG,
                "Gemini Live startup failed: ${error.message}",
                error
            )

            stop()

            throw error
        }
    }

    private fun processServerContent(message: JSONObject) {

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
                    Log.w(TAG, "Playback flush failed", error)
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

                if (running.get() && track != null) {

                    track.write(
                        audioBytes,
                        0,
                        audioBytes.size,
                        AudioTrack.WRITE_BLOCKING
                    )
                }
            }
        }
    }

    private fun prepareAudio() {

        val inputBufferSize = AudioRecord.getMinBufferSize(
            INPUT_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        require(inputBufferSize > 0) {
            "Microphone audio format is unsupported"
        }

        val outputBufferSize = AudioTrack.getMinBufferSize(
            OUTPUT_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        require(outputBufferSize > 0) {
            "Speaker audio format is unsupported"
        }

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            INPUT_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(inputBufferSize, AUDIO_CHUNK_SIZE * 2)
        )

        check(recorder.state == AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            "Microphone could not initialize"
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
            throw IllegalStateException(
                "Speaker could not initialize"
            )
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

        Log.i(TAG, "Audio devices prepared")
    }

    private fun startAudio() {

        val recorder = audioRecord
            ?: throw IllegalStateException("Microphone unavailable")

        val track = audioTrack
            ?: throw IllegalStateException("Speaker unavailable")

        track.play()
        recorder.startRecording()

        check(
            recorder.recordingState ==
                AudioRecord.RECORDSTATE_RECORDING
        ) {
            "Microphone did not start"
        }

        Log.i(TAG, "Audio recording initialized")
    }

    private fun startMicrophone() {

        val recorder = audioRecord
            ?: throw IllegalStateException("Microphone unavailable")

        recordingThread = Thread {

            val buffer = ByteArray(AUDIO_CHUNK_SIZE)

            while (
                running.get() &&
                !Thread.currentThread().isInterrupted
            ) {

                try {

                    val count = recorder.read(
                        buffer,
                        0,
                        buffer.size,
                        AudioRecord.READ_BLOCKING
                    )

                    if (count <= 0 || !running.get()) {
                        continue
                    }

                    val encoded = Base64.encodeToString(
                        buffer.copyOf(count),
                        Base64.NO_WRAP
                    )

                    val audioMessage = JSONObject()
                        .put(
                            "realtimeInput",
                            JSONObject()
                                .put(
                                    "audio",
                                    JSONObject()
                                        .put(
                                            "mimeType",
                                            "audio/pcm;rate=16000"
                                        )
                                        .put("data", encoded)
                                )
                        )

                    val sent = webSocket?.send(
                        audioMessage.toString()
                    ) ?: false

                    if (!sent) {
                        Log.w(TAG, "Audio frame send failed")
                    }

                } catch (error: Exception) {

                    if (running.get()) {
                        Log.e(
                            TAG,
                            "Microphone streaming failed",
                            error
                        )
                    }

                    break
                }
            }

            Log.i(TAG, "Microphone thread ended")

        }.apply {

            name = "GeminiLiveMicrophone"
            start()
        }
    }

    fun stop() {

        if (!stopped.compareAndSet(false, true)) {
            return
        }

        running.set(false)

        setupReady?.let { signal ->
            if (!signal.isCompleted) {
                signal.cancel()
            }
        }

        setupReady = null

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

        Log.i(TAG, "Gemini Live session stopped")
    }

    fun isRunning(): Boolean {
        return running.get()
    }
}
