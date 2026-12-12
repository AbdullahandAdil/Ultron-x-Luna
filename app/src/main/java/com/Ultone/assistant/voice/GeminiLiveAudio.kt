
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
        fun onError(message: String)
    }

    companion object {
        private const val LIVE_URL =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"

        private const val MODEL = "models/gemini-3.8-live"
        private const val INPUT_RATE = 16000
        private const val OUTPUT_RATE = 24000
        private const val CHUNK_SIZE = 3200
    }

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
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

    private var listener: Listener? = null

    fun start(
        apiKey: String,
        persona: LivePersona,
        listener: Listener
    ) {
        stop()
        this.listener = listener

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
                "You are ULTRON, a confident, calm and professional young adult male assistant. Speak naturally in a clear, medium-pitched youthful male voice. Avoid a very deep or bass-heavy delivery."

            LivePersona.LUNA ->
                "You are LUNA, a friendly, caring and helpful female assistant. Speak naturally in a soft, warm and clear female voice."
        }

        val setup = JSONObject().apply {
            put("model", MODEL)

            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().put(
                    JSONObject().put(
                        "text",
                        "$personality Respond in the same language and script used by the user."
                    )
                ))
            })

            put("generationConfig", JSONObject().apply {
                put("responseModalities", JSONArray().put("AUDIO"))

                put("speechConfig", JSONObject().apply {
                    put("voiceConfig", JSONObject().apply {
                        put("prebuiltVoiceConfig", JSONObject().apply {
                            put("voiceName", voiceName)
                        })
                    })
                })
            })

            put("inputAudioTranscription", JSONObject())
            put("outputAudioTranscription", JSONObject())
        }

        val request = Request.Builder()
            .url(LIVE_URL)
            .addHeader("x-goog-api-key", apiKey)
            .build()

        socket = client.newWebSocket(
            request,
            object : WebSocketListener() {

                override fun onOpen(
                    webSocket: WebSocket,
                    response: Response
                ) {
                    webSocket.send(
                        JSONObject().put("setup", setup).toString()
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
                    t: Throwable,
                    response: Response?
                ) {
                    isConnected = false
                    stopMicrophone()
                    reportError(
                        t.message ?: "Live connection failed."
                    )
                }

                override fun onClosed(
                    webSocket: WebSocket,
                    code: Int,
                    reason: String
                ) {
                    isConnected = false
                    stopMicrophone()
                    notifyDisconnected()
                }
            }
        )
    }

    private fun handleMessage(message: String) {
        try {
            val json = JSONObject(message)

            if (json.has("setupComplete")) {
                isConnected = true
                notifyConnected()
                startMicrophone()
            }

            val serverContent = json.optJSONObject("serverContent")
                ?: return

            val inputTranscript =
                serverContent.optJSONObject("inputTranscription")
                    ?.optString("text", "")
                    .orEmpty()

            if (inputTranscript.isNotBlank()) {
                mainHandler.post {
                    listener?.onUserTranscript(inputTranscript)
                }
            }

            val outputTranscript =
                serverContent.optJSONObject("outputTranscription")
                    ?.optString("text", "")
                    .orEmpty()

            if (outputTranscript.isNotBlank()) {
                mainHandler.post {
                    listener?.onAssistantTranscript(outputTranscript)
                }
            }

            val modelTurn =
                serverContent.optJSONObject("modelTurn")
                    ?: return

            val parts = modelTurn.optJSONArray("parts")
                ?: return

            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val inlineData = part.optJSONObject("inlineData")
                    ?: continue

                val mimeType = inlineData.optString("mimeType", "")

                if (!mimeType.startsWith("audio/pcm")) continue

                val encoded = inlineData.optString("data", "")
                if (encoded.isBlank()) continue

                val audioBytes = Base64.decode(
                    encoded,
                    Base64.DEFAULT
                )

                playAudio(audioBytes)
            }

        } catch (e: Exception) {
            reportError("Audio response error: ${e.message}")
        }
    }

    private fun startMicrophone() {
        if (!isConnected || isRecording) return

        try {
            val minBuffer = AudioRecord.getMinBufferSize(
                INPUT_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            if (minBuffer <= 0) {
                reportError("Microphone audio format unavailable.")
                return
            }

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                INPUT_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuffer * 2, CHUNK_SIZE * 2)
            )

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                reportError("Microphone could not start.")
                return
            }

            audioRecord = recorder
            recorder.startRecording()
            isRecording = true

            thread(name = "GeminiLiveMic") {
                val buffer = ByteArray(CHUNK_SIZE)

                try {
                    while (isRecording && isConnected) {
                        val count = recorder.read(
                            buffer,
                            0,
                            buffer.size
                        )

                        if (count > 0 && isConnected) {
                            val encoded = Base64.encodeToString(
                                buffer.copyOf(count),
                                Base64.NO_WRAP
                            )

                            val audioMessage = JSONObject().apply {
                                put("realtimeInput", JSONObject().apply {
                                    put("audio", JSONObject().apply {
                                        put(
                                            "mimeType",
                                            "audio/pcm;rate=16000"
                                        )
                                        put("data", encoded)
                                    })
                                })
                            }

                            socket?.send(audioMessage.toString())
                        }
                    }
                } catch (e: Exception) {
                    if (isRecording) {
                        reportError(
                            "Microphone error: ${e.message}"
                        )
                    }
                }
            }

        } catch (e: SecurityException) {
            reportError("Microphone permission is required.")
        } catch (e: Exception) {
            reportError("Could not start microphone: ${e.message}")
        }
    }

    private fun playAudio(bytes: ByteArray) {
        try {
            var track = audioTrack

            if (track == null) {
                val minBuffer = AudioTrack.getMinBufferSize(
                    OUTPUT_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )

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
                            .setSampleRate(OUTPUT_RATE)
                            .setChannelMask(
                                AudioFormat.CHANNEL_OUT_MONO
                            )
                            .build()
                    )
                    .setBufferSizeInBytes(
                        maxOf(minBuffer * 2, 8192)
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

        } catch (e: Exception) {
            reportError("Audio playback error: ${e.message}")
        }
    }

    fun sendText(text: String) {
        if (!isConnected || text.isBlank()) return

        val message = JSONObject().apply {
            put("realtimeInput", JSONObject().apply {
                put("text", text)
            })
        }

        socket?.send(message.toString())
    }

    fun stop() {
        isRecording = false
        isConnected = false

        stopMicrophone()

        socket?.close(1000, "User stopped")
        socket = null

        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {
        }

        audioTrack = null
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
