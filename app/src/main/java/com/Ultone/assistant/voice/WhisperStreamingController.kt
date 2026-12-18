
package com.ultone.assistant.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class WhisperStreamingController(
    context: Context,
    private val onPartialText: (String) -> Unit,
    private val onError: (String) -> Unit,
    private val onStatus: (String) -> Unit,
    private val onFinalText: (String) -> Unit = {}
) {

    companion object {
        private const val SAMPLE_RATE = 16000

        private const val CHANNEL_CONFIG =
            AudioFormat.CHANNEL_IN_MONO

        private const val AUDIO_FORMAT =
            AudioFormat.ENCODING_PCM_16BIT

        private const val CHUNK_SECONDS = 2
        private const val OVERLAP_SECONDS = 0.5

        // Voice activity detection
        private const val SILENCE_THRESHOLD = 550.0
        private const val SILENCE_DURATION_MS = 1100L

        // Bahut chhoti audio ko ignore karna
        private const val MIN_SPEECH_MS = 250L
    }

    private val appContext = context.applicationContext

    private val mainHandler =
        Handler(Looper.getMainLooper())

    // Saare Whisper inference ek hi queue mein honge.
    private val executor =
        Executors.newSingleThreadExecutor()

    private val isReleased =
        AtomicBoolean(false)

    @Volatile
    private var isRunning = false

    @Volatile
    private var audioRecord: AudioRecord? = null

    private var recordingThread: Thread? = null

    private val chunkSamples =
        SAMPLE_RATE * CHUNK_SECONDS

    private val overlapSamples =
        (SAMPLE_RATE * OVERLAP_SECONDS).toInt()

    private val readSamples = 1024

    private val committedTexts =
        mutableListOf<String>()

    private var currentLanguage = "auto"

    @Volatile
    private var speechDetected = false

    @Volatile
    private var lastVoiceTime = 0L

    @Volatile
    private var speechStartTime = 0L

    @Synchronized
    fun start(language: String = "auto") {

        if (isReleased.get()) {
            showError("Whisper controller release ho chuka hai.")
            return
        }

        if (isRunning) return

        if (!WhisperNative.isModelLoaded()) {
            showError("Pehle Whisper model load karo.")
            return
        }

        if (
            appContext.checkSelfPermission(
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            showError("Microphone permission required.")
            return
        }

        currentLanguage = language

        synchronized(committedTexts) {
            committedTexts.clear()
        }

        speechDetected = false
        lastVoiceTime = 0L
        speechStartTime = 0L

        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT
        )

        if (minBuffer <= 0) {
            showError("Audio recording supported nahi hai.")
            return
        }

        val bufferSize = maxOf(
            minBuffer * 2,
            readSamples * 2 * 4
        )

        try {

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSize
            )

            if (
                recorder.state !=
                AudioRecord.STATE_INITIALIZED
            ) {
                recorder.release()
                showError("Microphone initialize nahi hua.")
                return
            }

            audioRecord = recorder

            recorder.startRecording()

            if (
                recorder.recordingState !=
                AudioRecord.RECORDSTATE_RECORDING
            ) {
                recorder.release()
                audioRecord = null

                showError("Microphone start nahi hua.")
                return
            }

            isRunning = true

            showStatus("Whisper listening...")

            recordingThread = Thread {
                captureAudio(recorder)
            }.apply {
                name = "Whisper-Audio-Capture"
                start()
            }

        } catch (e: Exception) {

            isRunning = false

            releaseRecorder()

            showError(
                e.message ?: "Microphone start failed."
            )
        }
    }

    // =====================================
    // AUDIO CAPTURE + SILENCE DETECTION
    // =====================================

    private fun captureAudio(recorder: AudioRecord) {

        val audioBuffer = ArrayList<Float>()

        val shortBuffer = ShortArray(readSamples)

        try {

            while (isRunning) {

                val count = try {

                    recorder.read(
                        shortBuffer,
                        0,
                        shortBuffer.size
                    )

                } catch (_: Exception) {
                    break
                }

                if (count <= 0) continue

                val now =
                    SystemClock.elapsedRealtime()

                val voiceLevel =
                    calculateRms(shortBuffer, count)

                val isVoice =
                    voiceLevel >= SILENCE_THRESHOLD

                if (isVoice) {

                    if (!speechDetected) {
                        speechDetected = true
                        speechStartTime = now
                    }

                    lastVoiceTime = now
                }

                for (i in 0 until count) {

                    audioBuffer.add(
                        shortBuffer[i].toFloat() / 32768.0f
                    )
                }

                // Regular 2-second Whisper chunks
                while (audioBuffer.size >= chunkSamples) {

                    val chunk =
                        FloatArray(chunkSamples)

                    for (i in 0 until chunkSamples) {
                        chunk[i] = audioBuffer[i]
                    }

                    val remaining =
                        ArrayList<Float>()

                    val startIndex =
                        chunkSamples - overlapSamples

                    for (
                        i in startIndex until audioBuffer.size
                    ) {
                        remaining.add(audioBuffer[i])
                    }

                    audioBuffer.clear()
                    audioBuffer.addAll(remaining)

                    enqueueChunk(chunk)
                }

                // Speech complete hone ki detection
                if (
                    speechDetected &&
                    lastVoiceTime > 0L &&
                    now - lastVoiceTime >= SILENCE_DURATION_MS
                ) {

                    val speechDuration =
                        lastVoiceTime - speechStartTime

                    if (speechDuration >= MIN_SPEECH_MS) {

                        finishUtterance(audioBuffer)

                    } else {

                        audioBuffer.clear()
                        speechDetected = false
                        lastVoiceTime = 0L
                        speechStartTime = 0L
                    }
                }
            }

        } catch (e: Exception) {

            if (isRunning) {
                showError(
                    e.message ?: "Audio capture failed."
                )
            }

        } finally {

            // Recording stop hone par bacha hua audio process karo.
            if (speechDetected) {
                finishUtterance(audioBuffer)
            }

        }
    }

    // =====================================
    // AUDIO RMS
    // =====================================

    private fun calculateRms(
        samples: ShortArray,
        count: Int
    ): Double {

        if (count <= 0) return 0.0

        var sum = 0.0

        for (i in 0 until count) {

            val value = samples[i].toDouble()

            sum += value * value
        }

        return kotlin.math.sqrt(sum / count)
    }

    // =====================================
    // PROCESS A NORMAL AUDIO CHUNK
    // =====================================

    private fun enqueueChunk(audio: FloatArray) {

        if (isReleased.get()) return

        try {

            executor.execute {

                if (isReleased.get()) return@execute

                transcribeChunk(audio)
            }

        } catch (e: Exception) {

            if (!isReleased.get()) {
                showError(
                    e.message ?: "Whisper queue failed."
                )
            }
        }
    }

    private fun transcribeChunk(audio: FloatArray) {

        try {

            val result = WhisperNative.transcribe(
                audioData = audio,
                language = currentLanguage,
                threadCount = 2
            ).trim()

            if (
                result.isNotBlank() &&
                result != "Model load nahi hua." &&
                result != "Native library load nahi hui."
            ) {

                val mergedText: String

                synchronized(committedTexts) {

                    val previous =
                        committedTexts.joinToString(" ")

                    mergedText = mergeText(
                        previous,
                        result
                    )

                    committedTexts.clear()

                    if (mergedText.isNotBlank()) {
                        committedTexts.add(mergedText)
                    }
                }

                if (mergedText.isNotBlank()) {
                    showPartial(mergedText)
                }

            } else if (
                result == "Model load nahi hua." ||
                result == "Native library load nahi hui."
            ) {

                showError(result)
            }

        } catch (e: Exception) {

            showError(
                e.message ?: "Whisper transcription failed."
            )
        }
    }

    // =====================================
    // FINALIZE COMPLETE UTTERANCE
    // =====================================

    private fun finishUtterance(
        audioBuffer: ArrayList<Float>
    ) {

        if (!speechDetected) return

        // Remaining audio ko process karne ke liye
        // ek final chunk queue mein bhejo.
        if (audioBuffer.isNotEmpty()) {

            val finalAudio = FloatArray(
                audioBuffer.size
            )

            for (i in audioBuffer.indices) {
                finalAudio[i] = audioBuffer[i]
            }

            enqueueChunk(finalAudio)
        }

        audioBuffer.clear()

        speechDetected = false
        lastVoiceTime = 0L
        speechStartTime = 0L

        // Single-thread executor ki wajah se
        // ye callback pichhle audio chunks ke baad chalega.
        try {

            executor.execute {

                if (isReleased.get()) return@execute

                val finalText: String

                synchronized(committedTexts) {

                    finalText =
                        committedTexts.joinToString(" ").trim()

                    committedTexts.clear()
                }

                if (finalText.isNotBlank()) {
                    showFinal(finalText)
                }
            }

        } catch (e: Exception) {

            if (!isReleased.get()) {
                showError(
                    e.message ?: "Utterance finalization failed."
                )
            }
        }
    }

    // =====================================
    // TEXT MERGING
    // =====================================

    private fun mergeText(
        previous: String,
        current: String
    ): String {

        if (previous.isBlank()) return current
        if (current.isBlank()) return previous

        val oldWords = previous
            .trim()
            .split(Regex("\\s+"))

        val newWords = current
            .trim()
            .split(Regex("\\s+"))

        val maxOverlap = minOf(
            oldWords.size,
            newWords.size
        )

        var overlap = 0

        for (size in maxOverlap downTo 1) {

            val oldPart = oldWords
                .takeLast(size)
                .joinToString(" ")

            val newPart = newWords
                .take(size)
                .joinToString(" ")

            if (
                oldPart.equals(
                    newPart,
                    ignoreCase = true
                )
            ) {
                overlap = size
                break
            }
        }

        val remainingWords =
            newWords.drop(overlap)

        return (
            oldWords + remainingWords
        ).joinToString(" ").trim()
    }

    // =====================================
    // STOP
    // =====================================

    @Synchronized
    fun stop() {

        if (!isRunning) return

        isRunning = false

        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }

        recordingThread?.interrupt()

        try {
            recordingThread?.join(700)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }

        recordingThread = null

        releaseRecorder()

        showStatus("Whisper stopped.")
    }

    // =====================================
    // RELEASE AUDIO RECORDER
    // =====================================

    private fun releaseRecorder() {

        try {
            audioRecord?.release()
        } catch (_: Exception) {
        }

        audioRecord = null
    }

    // =====================================
    // CURRENT TEXT
    // =====================================

    fun getCurrentText(): String {

        synchronized(committedTexts) {
            return committedTexts.joinToString(" ")
        }
    }

    // =====================================
    // LISTENING STATUS
    // =====================================

    fun isListening(): Boolean {
        return isRunning
    }

    // =====================================
    // RELEASE
    // =====================================

    @Synchronized
    fun release() {

        if (!isReleased.compareAndSet(false, true)) {
            return
        }

        stop()

        executor.shutdown()

        synchronized(committedTexts) {
            committedTexts.clear()
        }
    }

    // =====================================
    // CALLBACKS
    // =====================================

    private fun showPartial(text: String) {

        mainHandler.post {

            if (!isReleased.get() && isRunning) {
                onPartialText(text)
            }
        }
    }

    private fun showFinal(text: String) {

        mainHandler.post {

            if (!isReleased.get()) {
                onFinalText(text)
            }
        }
    }

    private fun showStatus(status: String) {

        mainHandler.post {

            if (!isReleased.get()) {
                onStatus(status)
            }
        }
    }

    private fun showError(error: String) {

        mainHandler.post {

            if (!isReleased.get()) {
                onError(error)
            }
        }
    }
}
