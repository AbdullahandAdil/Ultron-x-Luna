
package com.ultone.assistant.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

enum class LivePersona {
    ULTRON,
    LUNA
}

class GeminiLiveAudio {

    interface Listener {
        fun onConnected()
        fun onDisconnected()
        fun onUserTranscript(text: String)
        fun onAssistantTranscript(text: String)
        fun onTurnComplete()
        fun onError(message: String)
    }

    companion object {
        private const val LIVE_URL =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"

        private const val MODEL = "models/gemini-3.8-live"

        private const val INPUT_RATE = 16000
        private const val OUTPUT_RATE = 24000
        private const val CHUNK_SIZE = 3200

        private const val CONNECTION_TIMEOUT = 20000L
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var socket: WebSocket? = null

    @Volatile
    private var audioRecord: AudioRecord? = null

    @Volatile
    private var audioTrack: AudioTrack? = null

    @Volatile
    private var isRecording = false

    @Volatile
    private var isConnected = false

    @Volatile
    private var isStopped = true

    private var listener: Listener? = null

    private val connectionTimeoutRunnable = Runnable {
        if (!isConnected && !isStopped) {
            reportError(
                "Gemini Live connection timeout. Server ne 20 seconds mein setupComplete nahi bheja."
            )

            socket?.cancel()
            socket = null
        }
    }

    // START CONNECTION

    fun start(
        apiKey: String,
        persona: LivePersona,
        listener: Listener
    ) {
        stop()

        this.listener = listener
        isStopped = false

        if (apiKey.isBlank()) {
            reportError("Gemini API key missing.")
            return
        }

        val voiceName = when (persona) {
            LivePersona.ULTRON -> "Puck"
            LivePersona.LUNA -> "Kore"
        }

        val personality = when (persona) {
            LivePersona.ULTRON ->
                """
                You are ULTRON, a professional and helpful male assistant.
                Speak naturally in a clear, youthful medium-pitched voice.
                Avoid a very deep or bass-heavy delivery.
                """

            LivePersona.LUNA ->
                """
                You are LUNA, a friendly and caring female assistant.
                Speak naturally in a soft, warm and clear voice.
                """
        }

        val setup = JSONObject().apply {

            put("model", MODEL)

            put("systemInstruction", JSONObject().apply {
                put(
                    "parts",
                    JSONArray().put(
                        JSONObject().put(
                            "text",
                            """
                            $personality
                            Respond in the same language and script as the user.
                            Keep answers natural and conversational.
                            """
                        )
                    )
                )
            })

            put("generationConfig", JSONObject().apply {

                put(
                    "responseModalities",
                    JSONArray().put("AUDIO")
                )

                put("speechConfig", JSONObject().apply {

                    put("voiceConfig", JSONObject().apply {

                        put(
                            "prebuiltVoiceConfig",
                            JSONObject().put(
                                "voiceName",
                                voiceName
                            )
                        )
                    })
                })
            })

            put("inputAudioTranscription", JSONObject())
            put("outputAudioTranscription", JSONObject())
        }

        val request = Request.Builder()
            .url(LIVE_URL)
            .addHeader(
                "x-goog-api-key",
                apiKey.trim()
            )
            .build()

        try {
            socket = client.newWebSocket(
                request,
                object : WebSocketListener() {

                    override fun onOpen(
                        webSocket: WebSocket,
                        response: Response
                    ) {
                        if (isStopped) {
                            webSocket.close(
                                1000,
                                "Stopped"
                            )
                            return
                        }

                        val sent = webSocket.send(
                            JSONObject()
                                .put("setup", setup)
                                .toString()
                        )

                        if (!sent) {
                            reportError(
                                "Gemini setup message send nahi ho saka."
                            )
                            return
                        }

                        mainHandler.postDelayed(
                            connectionTimeoutRunnable,
                            CONNECTION_TIMEOUT
                        )
                    }

                    override fun onMessage(
                        webSocket: WebSocket,
                        text: String
                    ) {
                        handleMessage(text)
                    }

                    override fun onFailure(
                        webSocket: WebSocket,
                        error: Throwable,
                        response: Response?
                    ) {
                        isConnected = false

                        mainHandler.removeCallbacks(
                            connectionTimeoutRunnable
                        )

                        stopMicrophone()

                        val responseDetails = try {
                            response?.let {
                                val body = it.body?.string()
                                "HTTP ${it.code} ${it.message}: ${body ?: "No response body"}"
                            }
                        } catch (_: Exception) {
                            null
                        }

                        val errorMessage = buildString {
                            append(
                                error.message
                                    ?: "Unknown WebSocket error"
                            )

                            if (!responseDetails.isNullOrBlank()) {
                                append("\n")
                                append(responseDetails)
                            }
                        }

                        reportError(
                            "Gemini Live connection failed:\n$errorMessage"
                        )

                        notifyDisconnected()
                    }

                    override fun onClosing(
                        webSocket: WebSocket,
                        code: Int,
                        reason: String
                    ) {
                        webSocket.close(code, reason)
                    }

                    override fun onClosed(
                        webSocket: WebSocket,
                        code: Int,
                        reason: String
                    ) {
                        isConnected = false

                        mainHandler.removeCallbacks(
                            connectionTimeoutRunnable
                        )

                        stopMicrophone()
                        notifyDisconnected()
                    }
                }
            )

        } catch (error: Exception) {
            reportError(
                "Connection start error: ${error.message}"
            )
        }
    }

    // HANDLE SERVER MESSAGES

    private fun handleMessage(message: String) {
        try {
            val json = JSONObject(message)

            // SERVER ERROR

            if (json.has("error")) {
                val errorObject = json.optJSONObject("error")

                val errorMessage =
                    errorObject?.optString("message")
                        ?: "Gemini Live server error."

                reportError(errorMessage)
                return
            }

            // CONNECTION READY

            if (json.has("setupComplete")) {
                isConnected = true

                mainHandler.removeCallbacks(
                    connectionTimeoutRunnable
                )

                notifyConnected()
            }

            // SERVER CONTENT

            val serverContent =
                json.optJSONObject("serverContent")
                    ?: return

            // USER TRANSCRIPTION

            val inputTranscript =
                serverContent
                    .optJSONObject("inputTranscription")
                    ?.optString("text", "")
                    .orEmpty()

            if (inputTranscript.isNotBlank()) {
                mainHandler.post {
                    listener?.onUserTranscript(
                        inputTranscript
                    )
                }
            }

            // ASSISTANT TRANSCRIPTION

            val outputTranscript =
                serverContent
                    .optJSONObject("outputTranscription")
                    ?.optString("text", "")
                    .orEmpty()

            if (outputTranscript.isNotBlank()) {
                mainHandler.post {
                    listener?.onAssistantTranscript(
                        outputTranscript
                    )
                }
            }

            // AUDIO OUTPUT

            val modelTurn =
                serverContent.optJSONObject("modelTurn")

            val parts =
                modelTurn?.optJSONArray("parts")

            if (parts != null) {
                for (i in 0 until parts.length()) {

                    val part = parts.optJSONObject(i)
                        ?: continue

                    val inlineData =
                        part.optJSONObject("inlineData")
                            ?: continue

                    val mimeType =
                        inlineData.optString(
                            "mimeType",
                            ""
                        )

                    if (!mimeType.startsWith("audio/pcm")) {
                        continue
                    }

                    val encoded =
                        inlineData.optString(
                            "data",
                            ""
                        )

                    if (encoded.isBlank()) continue

                    val audioBytes = Base64.decode(
                        encoded,
                        Base64.DEFAULT
                    )

                    playAudio(audioBytes)
                }
            }

            // TURN COMPLETE

            if (serverContent.optBoolean("turnComplete")) {
                mainHandler.post {
                    listener?.onTurnComplete()
                }
            }

            // INTERRUPTED

            if (
                serverContent.optBoolean("interrupted")
            ) {
                mainHandler.post {
                    listener?.onTurnComplete()
                }
            }

        } catch (error: Exception) {
            reportError(
                "Response parsing error: ${error.message}"
            )
        }
    }

    // SEND TEXT MESSAGE

    fun sendText(text: String) {

        if (!isConnected) {
            reportError(
                "Gemini Live connection is not ready."
            )
            return
        }

        if (text.isBlank()) return

        val message = JSONObject().apply {

            put("clientContent", JSONObject().apply {

                put(
                    "turns",
                    JSONArray().put(
                        JSONObject().apply {

                            put("role", "user")

                            put(
                                "parts",
                                JSONArray().put(
                                    JSONObject().put(
                                        "text",
                                        text
                                    )
                                )
                            )
                        }
                    )
                )

                put("turnComplete", true)
            })
        }

        val sent = socket?.send(
            message.toString()
        ) ?: false

        if (!sent) {
            reportError(
                "Message send nahi ho saka."
            )
        }
    }

    // START MICROPHONE

    fun startListening() {

        if (!isConnected) {
            reportError(
                "Connect to Gemini first."
            )
            return
        }

        if (isRecording) return

        try {
            val minBuffer = AudioRecord.getMinBufferSize(
                INPUT_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            if (minBuffer <= 0) {
                reportError(
                    "Microphone format unavailable."
                )
                return
            }

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                INPUT_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(
                    minBuffer * 2,
                    CHUNK_SIZE * 2
                )
            )

            if (
                recorder.state !=
                AudioRecord.STATE_INITIALIZED
            ) {
                recorder.release()

                reportError(
                    "Microphone could not start."
                )
                return
            }

            audioRecord = recorder

            recorder.startRecording()

            isRecording = true

            thread(
                name = "GeminiLiveMic"
            ) {
                val buffer = ByteArray(CHUNK_SIZE)

                try {
                    while (
                        isRecording &&
                        isConnected
                    ) {
                        val count = recorder.read(
                            buffer,
                            0,
                            buffer.size
                        )

                        if (
                            count > 0 &&
                            isConnected &&
                            isRecording
                        ) {
                            val encoded =
                                Base64.encodeToString(
                                    buffer.copyOf(count),
                                    Base64.NO_WRAP
                                )

                            val audioMessage =
                                JSONObject().apply {

                                    put(
                                        "realtimeInput",
                                        JSONObject().apply {

                                            put(
                                                "audio",
                                                JSONObject().apply {

                                                    put(
                                                        "mimeType",
                                                        "audio/pcm;rate=16000"
                                                    )

                                                    put(
                                                        "data",
                                                        encoded
                                                    )
                                                }
                                            )
                                        }
                                    )
                                }

                            socket?.send(
                                audioMessage.toString()
                            )
                        }
                    }

                } catch (error: Exception) {
                    if (isRecording) {
                        reportError(
                            "Microphone error: ${error.message}"
                        )
                    }
                }
            }

        } catch (error: SecurityException) {
            reportError(
                "Microphone permission required."
            )

        } catch (error: Exception) {
            reportError(
                "Microphone error: ${error.message}"
            )
        }
    }

    // PLAY AUDIO

    private fun playAudio(bytes: ByteArray) {

        try {
            var track = audioTrack

            if (track == null) {

                val minBuffer =
                    AudioTrack.getMinBufferSize(
                        OUTPUT_RATE,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    )

                if (minBuffer <= 0) {
                    reportError(
                        "Audio output unavailable."
                    )
                    return
                }

                track = AudioTrack.Builder()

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
                            .setSampleRate(
                                OUTPUT_RATE
                            )
                            .setChannelMask(
                                AudioFormat.CHANNEL_OUT_MONO
                            )
                            .build()
                    )

                    .setBufferSizeInBytes(
                        maxOf(
                            minBuffer * 2,
                            8192
                        )
                    )

                    .setTransferMode(
                        AudioTrack.MODE_STREAM
                    )

                    .build()

                audioTrack = track

                track.play()
            }

            track.write(
                bytes,
                0,
                bytes.size,
                AudioTrack.WRITE_BLOCKING
            )

        } catch (error: Exception) {
            reportError(
                "Audio playback error: ${error.message}"
            )
        }
    }

    // STOP MICROPHONE

    fun stopListening() {

        stopMicrophone()

        if (isConnected) {

            val endMessage = JSONObject().apply {

                put(
                    "realtimeInput",
                    JSONObject().apply {
                        put(
                            "audioStreamEnd",
                            true
                        )
                    }
                )
            }

            socket?.send(
                endMessage.toString()
            )
        }
    }

    private fun stopMicrophone() {

        isRecording = false

        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (_: Exception) {
        }

        audioRecord = null
    }

    // STOP EVERYTHING

    fun stop() {

        isStopped = true
        isConnected = false

        mainHandler.removeCallbacks(
            connectionTimeoutRunnable
        )

        stopMicrophone()

        try {
            socket?.close(
                1000,
                "User stopped"
            )
        } catch (_: Exception) {
        }

        socket = null

        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {
        }

        audioTrack = null
    }

    // LISTENER CALLBACKS

    private fun notifyConnected() {
        mainHandler.post {
            listener?.onConnected()
        }
    }

    private fun notifyDisconnected() {
        mainHandler.post {
            listener?.onDisconnected()
        }
    }

    private fun reportError(message: String) {
        mainHandler.post {
            listener?.onError(message)
        }
    }
}
