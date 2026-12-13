
package com.ultone.assistant.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class WhisperStreamingController(
    context: Context,
    private val onPartialText: (String) -> Unit,
    private val onError: (String) -> Unit,
    private val onStatus: (String) -> Unit
) {

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val CHANNEL_CONFIG =
            AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT =
            AudioFormat.ENCODING_PCM_16BIT

        // Har chunk mein 2 seconds audio
        private const val CHUNK_SECONDS = 2

        // Pichhle audio ka 0.5 second overlap
        private const val OVERLAP_SECONDS = 0.5
    }

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val executor = Executors.newSingleThreadExecutor()

    private val isProcessing = AtomicBoolean(false)

    @Volatile
    private var isRunning = false

    @Volatile
    private var audioRecord: AudioRecord? = null

    private var recordingThread: Thread? = null

    private val chunkSamples =
        (SAMPLE_RATE * CHUNK_SECONDS)

    private val overlapSamples =
        (SAMPLE_RATE * OVERLAP_SECONDS).toInt()

    private val readSamples = 1024

    private val committedTexts = mutableListOf<String>()

    private var currentLanguage = "auto"

    @Synchronized
    fun start(language: String = "auto") {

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
        committedTexts.clear()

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
                recorder.state != AudioRecord.STATE_INITIALIZED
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

    private fun captureAudio(recorder: AudioRecord) {

        val audioBuffer = ArrayList<Float>()

        val shortBuffer = ShortArray(readSamples)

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

            for (i in 0 until count) {

                val sample = shortBuffer[i].toFloat()

                audioBuffer.add(
                    sample / 32768.0f
                )
            }

            if (audioBuffer.size >= chunkSamples) {

                val chunk = FloatArray(chunkSamples)

                for (i in 0 until chunkSamples) {
                    chunk[i] = audioBuffer[i]
                }

                // Overlap ko agle chunk ke liye rakho
                val remaining = ArrayList<Float>()

                val startIndex =
                    chunkSamples - overlapSamples

                for (i in startIndex until audioBuffer.size) {
                    remaining.add(audioBuffer[i])
                }

                audioBuffer.clear()
                audioBuffer.addAll(remaining)

                processChunk(chunk)
            }
        }
    }

    private fun processChunk(audio: FloatArray) {

        // Ek waqt mein ek hi Whisper inference
        if (!isProcessing.compareAndSet(false, true)) {
            return
        }

        try {

            executor.execute {

                try {

                    if (!isRunning) return@execute

                    val result = WhisperNative.transcribe(
                        audioData = audio,
                        language = currentLanguage,
                        threadCount = 2
                    ).trim()

                    if (
                        result.isNotBlank() &&
                        result != "Model load nahi hua."
                    ) {

                        synchronized(committedTexts) {

                            val merged = mergeText(
                                committedTexts.joinToString(" "),
                                result
                            )

                            committedTexts.clear()

                            if (merged.isNotBlank()) {
                                committedTexts.add(merged)
                            }

                            showPartial(
                                committedTexts.joinToString(" ")
                            )
                        }

                    } else if (
                        result == "Model load nahi hua."
                    ) {
                        showError(result)
                    }

                } catch (e: Exception) {

                    showError(
                        e.message ?: "Whisper transcription failed."
                    )

                } finally {

                    isProcessing.set(false)
                }
            }

        } catch (e: Exception) {

            isProcessing.set(false)

            showError(
                e.message ?: "Whisper processing failed."
            )
        }
    }

    // Pichhle text aur naye chunk ke text ko jodna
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

        val remainingWords = newWords.drop(overlap)

        return (
            oldWords + remainingWords
        ).joinToString(" ").trim()
    }

    fun stop() {

        if (!isRunning) return

        isRunning = false

        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }

        recordingThread?.interrupt()
        recordingThread = null

        releaseRecorder()

        showStatus("Whisper stopped.")
    }

    private fun releaseRecorder() {

        try {
            audioRecord?.release()
        } catch (_: Exception) {
        }

        audioRecord = null
    }

    fun getCurrentText(): String {

        synchronized(committedTexts) {
            return committedTexts.joinToString(" ")
        }
    }

    fun isListening(): Boolean {
        return isRunning
    }

    fun release() {

        stop()

        executor.shutdownNow()

        committedTexts.clear()
    }

    private fun showPartial(text: String) {
        mainHandler.post {
            if (isRunning) {
                onPartialText(text)
            }
        }
    }

    private fun showStatus(status: String) {
        mainHandler.post {
            onStatus(status)
        }
    }

    private fun showError(error: String) {
        mainHandler.post {
            onError(error)
        }
    }
}
