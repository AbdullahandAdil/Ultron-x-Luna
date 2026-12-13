
package com.ultone.assistant.voice

object WhisperNative {

    private var contextHandle: Long = 0L

    init {
        System.loadLibrary("whisper_jni")
    }

    // Native C++ functions
    private external fun nativeInit(
        modelPath: String
    ): Long

    private external fun nativeTranscribe(
        contextHandle: Long,
        audioData: FloatArray,
        threadCount: Int,
        language: String
    ): String

    private external fun nativeFree(
        contextHandle: Long
    )

    private external fun nativeVersion(): String

    // Load the local Whisper model
    @Synchronized
    fun loadModel(modelPath: String): Boolean {

        if (contextHandle != 0L) {
            nativeFree(contextHandle)
            contextHandle = 0L
        }

        return try {
            contextHandle = nativeInit(modelPath)
            contextHandle != 0L
        } catch (e: Exception) {
            contextHandle = 0L
            false
        }
    }

    // Convert recorded audio into text
    @Synchronized
    fun transcribe(
        audioData: FloatArray,
        language: String = "auto",
        threadCount: Int = 4
    ): String {

        if (contextHandle == 0L) {
            return "Model load nahi hua."
        }

        if (audioData.isEmpty()) {
            return ""
        }

        return try {
            nativeTranscribe(
                contextHandle,
                audioData,
                threadCount.coerceIn(1, 4),
                language
            )
        } catch (e: Exception) {
            ""
        }
    }

    // Get Whisper version
    fun getVersion(): String {
        return try {
            nativeVersion()
        } catch (e: Exception) {
            "Unknown"
        }
    }

    // Release model memory
    @Synchronized
    fun release() {

        if (contextHandle != 0L) {
            nativeFree(contextHandle)
            contextHandle = 0L
        }
    }

    fun isModelLoaded(): Boolean {
        return contextHandle != 0L
    }
}
