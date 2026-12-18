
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

        private const val SAMPLE_RATE = 24000
    }

    // =====================================
    // MODEL FILE
    // =====================================

    private fun getModelFile(): File {
        return File(
            appContext.filesDir,
            "offline_models/kokoro/kokoro_int8_gpu_fp16.litertlm"
        )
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
            // Verify both bundled Hindi voices.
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
    // GPU FIRST, CPU FALLBACK
    // =====================================

    suspend fun loadModel(): Boolean =
        mutex.withLock {

            withContext(Dispatchers.IO) {

                if (ready && tts != null) {
                    return@withContext true
                }

                val model = getModelFile()

                if (
                    !model.exists() ||
                    !model.isFile ||
                    model.length() < 250_000_000L
                ) {
                    throw IllegalStateException(
                        "Kokoro model missing. Import the .litertlm file first."
                    )
                }

                releaseInternal()

                // First attempt: GPU delegate.
                try {
                    val gpuEngine = createEngine(
                        model = model,
                        delegate = Delegate.GPU
                    )

                    tts = gpuEngine
                    ready = true
                    stopped = false

                    return@withContext true

                } catch (gpuError: Exception) {

                    // GPU failed. Clean up before trying CPU.
                    releaseInternal()

                    // Second attempt: CPU delegate.
                    try {
                        val cpuEngine = createEngine(
                            model = model,
                            delegate = Delegate.CPU
                        )

                        tts = cpuEngine
                        ready = true
                        stopped = false

                        return@withContext true

                    } catch (cpuError: Exception) {

                        releaseInternal()

                        throw IllegalStateException(
                            "Kokoro loading failed on both delegates. " +
                                "GPU error: ${gpuError.message}. " +
                                "CPU error: ${cpuError.message}",
                            cpuError
                        )
                    }
                }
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

                val result =
                    engine.synthesizeAsync(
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

                true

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
    // PLAY GENERATED AUDIO
    // =====================================

    private fun playAudio(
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
                maxOf(
                    minimumBuffer,
                    sampleRate * 4 / 2
                )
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
                    break
                }

                offset += written
            }

            if (!stopped) {
                track.stop()
            }

        } finally {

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
