
package com.ultone.assistant.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.google.mediapipe.tasks.audio.texttospeech.SynthesisOptions
import com.google.mediapipe.tasks.audio.texttospeech.TextToSpeech
import com.google.mediapipe.tasks.audio.texttospeech.TextToSpeechOptions
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class KokoroTtsEngine(context: Context) {

    private val appContext = context.applicationContext
    private val mutex = Mutex()

    private var tts: TextToSpeech? = null
    private var audioTrack: AudioTrack? = null

    @Volatile
    private var ready = false

    @Volatile
    private var stopped = false

    companion object {
        const val ULTRON = "ULTRON"
        const val LUNA = "LUNA"

        const val ULTRON_VOICE = "hm_omega"
        const val LUNA_VOICE = "hf_alpha"

        private const val KOKORO_MIN_SIZE = 250_000_000L
    }

    // =====================================
    // MODEL FILES
    // =====================================

    private fun getCpuModelFile(): File {
        return File(
            appContext.filesDir,
            "offline_models/kokoro/kokoro_int8_fp16.litertlm"
        )
    }

    private fun getGpuModelFile(): File {
        return File(
            appContext.filesDir,
            "offline_models/kokoro/kokoro_int8_gpu_fp16.litertlm"
        )
    }

    private fun isValidModel(file: File): Boolean {
        return file.exists() &&
            file.isFile &&
            file.length() >= KOKORO_MIN_SIZE
    }

    // =====================================
    // CREATE TTS ENGINE
    // =====================================

    private fun createEngine(
        model: File,
        delegate: Delegate
    ): TextToSpeech {

        val baseOptions =
            BaseOptions.builder()
                .setModelAssetPath(model.absolutePath)
                .setDelegate(delegate)
                .build()

        val options = TextToSpeechOptions(
            baseOptions = baseOptions,
            defaultVoiceId = LUNA_VOICE,
            defaultLocale = "hi",
            speakingRate = 1.0f,
            targetBucket = 64,
            cacheDir = appContext.cacheDir.absolutePath
        )

        val instance = TextToSpeech.create(options)

        try {
            val voices = instance.listVoices()

            val hasUltron = voices.any {
                it.voiceId == ULTRON_VOICE
            }

            val hasLuna = voices.any {
                it.voiceId == LUNA_VOICE
            }

            if (!hasUltron || !hasLuna) {
                throw IllegalStateException(
                    "Required Hindi voices not found in Kokoro model."
                )
            }

            return instance

        } catch (error: Exception) {
            try {
                instance.close()
            } catch (_: Exception) {
            }

            throw error
        }
    }

    // =====================================
    // LOAD MODEL
    // CPU MODEL FIRST, GPU MODEL FALLBACK
    // =====================================

    suspend fun loadModel(): Boolean =
        mutex.withLock {

            withContext(Dispatchers.IO) {

                if (ready && tts != null) {
                    return@withContext true
                }

                releaseInternal()

                val cpuModel = getCpuModelFile()
                val gpuModel = getGpuModelFile()

                var cpuError: Exception? = null
                var gpuError: Exception? = null

                // First try the CPU-compatible model
                // with CPU delegate only.
                if (isValidModel(cpuModel)) {

                    try {
                        val cpuEngine = createEngine(
                            model = cpuModel,
                            delegate = Delegate.CPU
                        )

                        tts = cpuEngine
                        ready = true
                        stopped = false

                        return@withContext true

                    } catch (error: Exception) {
                        cpuError = error
                        releaseInternal()
                    }
                }

                // If CPU model is unavailable or fails,
                // try the GPU model with GPU delegate only.
                if (isValidModel(gpuModel)) {

                    try {
                        val gpuEngine = createEngine(
                            model = gpuModel,
                            delegate = Delegate.GPU
                        )

                        tts = gpuEngine
                        ready = true
                        stopped = false

                        return@withContext true

                    } catch (error: Exception) {
                        gpuError = error
                        releaseInternal()
                    }
                }

                val cpuMessage =
                    cpuError?.message
                        ?: if (isValidModel(cpuModel)) {
                            "CPU model loading failed."
                        } else {
                            "CPU model not imported."
                        }

                val gpuMessage =
                    gpuError?.message
                        ?: if (isValidModel(gpuModel)) {
                            "GPU model loading failed."
                        } else {
                            "GPU model not imported."
                        }

                throw IllegalStateException(
                    "Kokoro loading failed.\n" +
                        "CPU: $cpuMessage\n" +
                        "GPU: $gpuMessage"
                )
            }
        }

    // =====================================
    // GET VOICE ID
    // =====================================

    fun getVoiceId(persona: String): String {
        return when (persona.uppercase()) {
            LUNA -> LUNA_VOICE
            else -> ULTRON_VOICE
        }
    }

    // =====================================
    // SPEAK TEXT
    // =====================================

    suspend fun speak(
        text: String,
        persona: String = ULTRON
    ): Boolean = mutex.withLock {

        withContext(Dispatchers.IO) {

            require(text.isNotBlank()) {
                "Speech text cannot be empty."
            }

            val engine = tts

            if (!ready || engine == null) {
                throw IllegalStateException(
                    "Kokoro model is not loaded."
                )
            }

            stopped = false

            try {
                val voiceId = getVoiceId(persona)

                val synthesisOptions =
                    SynthesisOptions(
                        voiceId,
                        "hi"
                    )

                val result = engine.synthesizeAsync(
                    text.trim(),
                    synthesisOptions
                )

                if (stopped) {
                    return@withContext false
                }

                playAudio(
                    result.samples,
                    result.sampleRateHz
                )

                !stopped

            } catch (error: Exception) {

                if (!stopped) {
                    throw IllegalStateException(
                        "Kokoro speech failed: ${error.message}",
                        error
                    )
                }

                false
            }
        }
    }

    // =====================================
    // PLAY AUDIO
    // =====================================

    private suspend fun playAudio(
        samples: FloatArray,
        sampleRate: Int
    ) {

        if (samples.isEmpty()) {
            throw IllegalStateException(
                "Kokoro generated empty audio."
            )
        }

        val minimumBuffer =
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_FLOAT
            )

        if (minimumBuffer <= 0) {
            throw IllegalStateException(
                "Audio output is not supported."
            )
        }

        // Approximately two seconds of audio buffer.
        val largerBuffer = sampleRate * 4 * 2

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(
                        AudioAttributes.USAGE_ASSISTANT
                    )
                    .setContentType(
                        AudioAttributes.CONTENT_TYPE_SPEECH
                    )
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setChannelMask(
                        AudioFormat.CHANNEL_OUT_MONO
                    )
                    .setEncoding(
                        AudioFormat.ENCODING_PCM_FLOAT
                    )
                    .build()
            )
            .setBufferSizeInBytes(
                maxOf(minimumBuffer, largerBuffer)
            )
            .setTransferMode(
                AudioTrack.MODE_STREAM
            )
            .build()

        audioTrack = track

        try {
            track.play()

            var offset = 0

            while (
                offset < samples.size &&
                !stopped
            ) {

                val written = track.write(
                    samples,
                    offset,
                    samples.size - offset,
                    AudioTrack.WRITE_BLOCKING
                )

                if (written < 0) {
                    throw IllegalStateException(
                        "Audio playback failed: $written"
                    )
                }

                if (written == 0) {
                    throw IllegalStateException(
                        "AudioTrack could not accept audio samples."
                    )
                }

                offset += written
            }

            // Wait until all samples are actually played.
            while (
                !stopped &&
                track.playbackHeadPosition.toLong() <
                    samples.size.toLong()
            ) {
                delay(10)
            }

            if (!stopped) {
                track.stop()
            }

        } finally {

            try {
                if (
                    track.playState ==
                    AudioTrack.PLAYSTATE_PLAYING
                ) {
                    track.pause()
                }

                track.flush()

            } catch (_: Exception) {
            }

            try {
                track.release()
            } catch (_: Exception) {
            }

            audioTrack = null
        }
    }

    // =====================================
    // STOP SPEECH
    // =====================================

    fun stop() {

        stopped = true

        try {
            tts?.cancel()
        } catch (_: Exception) {
        }

        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.stop()
        } catch (_: Exception) {
        }
    }

    // =====================================
    // ENGINE STATUS
    // =====================================

    fun isReady(): Boolean {
        return ready && tts != null
    }

    // =====================================
    // RELEASE
    // =====================================

    private fun releaseInternal() {

        ready = false

        try {
            audioTrack?.release()
        } catch (_: Exception) {
        }

        audioTrack = null

        try {
            tts?.close()
        } catch (_: Exception) {
        }

        tts = null
    }

    suspend fun release() =
        mutex.withLock {

            withContext(Dispatchers.IO) {
                stopped = true
                releaseInternal()
            }
        }
}
