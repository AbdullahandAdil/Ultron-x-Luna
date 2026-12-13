
package com.ultone.assistant.voice

object WhisperNative {

    private var contextHandle: Long = 0L
    private var libraryLoaded = false
    private var libraryError = ""

    init {
        try {
            System.loadLibrary("whisper_jni")
            libraryLoaded = true
        } catch (error: UnsatisfiedLinkError) {
            libraryError = error.message ?: "Native library not found"
        } catch (error: Exception) {
            libraryError = error.message ?: "Library loading failed"
        }
    }

    private external fun nativeInit(modelPath: String): Long

    private external fun nativeTranscribe(
        contextHandle: Long,
        audioData: FloatArray,
        threadCount: Int,
        language: String
    ): String

    private external fun nativeFree(contextHandle: Long)

    private external fun nativeVersion(): String

    // Check whether native library loaded successfully
    fun isLibraryLoaded(): Boolean {
        return libraryLoaded
    }

    // Return library loading error
    fun getLibraryError(): String {
        return libraryError
    }

    // Test native Whisper version
    fun testEngine(): String {
        if (!libraryLoaded) {
            return "FAIL: $libraryError"
        }

        return try {
            val version = nativeVersion()

            if (version.isNotBlank()) {
                "PASS: Whisper version $version"
            } else {
                "FAIL: Empty version response"
            }
        } catch (error: Throwable) {
            "FAIL: ${error.message ?: "Native version test failed"}"
        }
    }

    @Synchronized
    fun loadModel(modelPath: String): Boolean {
        if (!libraryLoaded) return false

        if (contextHandle != 0L) {
            nativeFree(contextHandle)
            contextHandle = 0L
        }

        return try {
            contextHandle = nativeInit(modelPath)
            contextHandle != 0L
        } catch (error: Throwable) {
            contextHandle = 0L
            false
        }
    }

    @Synchronized
    fun transcribe(
        audioData: FloatArray,
        language: String = "auto",
        threadCount: Int = 4
    ): String {
        if (!libraryLoaded) {
            return "Native library load nahi hui."
        }

        if (contextHandle == 0L) {
            return "Model load nahi hua."
        }

        if (audioData.isEmpty()) return ""

        return try {
            nativeTranscribe(
                contextHandle,
                audioData,
                threadCount.coerceIn(1, 4),
                language
            )
        } catch (error: Throwable) {
            ""
        }
    }

    @Synchronized
    fun release() {
        if (contextHandle != 0L && libraryLoaded) {
            nativeFree(contextHandle)
            contextHandle = 0L
        }
    }

    @Synchronized
    fun isModelLoaded(): Boolean {
        return contextHandle != 0L
    }
}
