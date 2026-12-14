
package com.ultone.assistant.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object OfflineModelManager {

    private const val GEMMA_NAME =
        "gemma-4-E2B-Q4_K_M.gguf"

    private const val GEMMA_URL =
        "https://huggingface.co/Xylolabs/gemma-4-E2B-GGUF/resolve/main/gemma-4-E2B-Q4_K_M.gguf"

    private const val KOKORO_MODEL_NAME =
        "kokoro-v1.0.fp16.onnx"

    private const val KOKORO_MODEL_URL =
        "https://github.com/thewh1teagle/kokoro-onnx/releases/download/model-files-v1.1/kokoro-v1.0.fp16.onnx"

    private const val KOKORO_VOICE_NAME =
        "voices-v1.0.bin"

    private const val KOKORO_VOICE_URL =
        "https://github.com/thewh1teagle/kokoro-onnx/releases/download/model-files-v1.1/voices-v1.0.bin"

    private const val KOKORO_MODEL_SHA256 =
        "f3a290d384fbb27966d462905c71a46cef9e5fd00516b40df32a0b4afe77ac96"

    private const val KOKORO_VOICE_SHA256 =
        "bca610b8308e8d99f32e6fe4197e7ec01679264efed0cac9140fe9c29f1fbf7d"

    private fun getDirectory(
        context: Context,
        folder: String
    ): File {
        return File(
            context.filesDir,
            "offline_models/$folder"
        ).apply {
            if (!exists()) mkdirs()
        }
    }

    fun getGemmaFile(context: Context): File {
        return File(
            getDirectory(context, "gemma"),
            GEMMA_NAME
        )
    }

    fun getKokoroModelFile(context: Context): File {
        return File(
            getDirectory(context, "kokoro"),
            KOKORO_MODEL_NAME
        )
    }

    fun getKokoroVoiceFile(context: Context): File {
        return File(
            getDirectory(context, "kokoro"),
            KOKORO_VOICE_NAME
        )
    }

    fun isGemmaDownloaded(context: Context): Boolean {
        val file = getGemmaFile(context)

        return file.exists() &&
            file.length() >= 2_800_000_000L &&
            isGgufFile(file)
    }

    fun isKokoroDownloaded(context: Context): Boolean {
        val model = getKokoroModelFile(context)
        val voices = getKokoroVoiceFile(context)

        return verifySha256(
            model,
            KOKORO_MODEL_SHA256
        ) && verifySha256(
            voices,
            KOKORO_VOICE_SHA256
        )
    }

    suspend fun downloadGemma(
        context: Context,
        onProgress: (Int) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {

        downloadFile(
            url = GEMMA_URL,
            destination = getGemmaFile(context),
            expectedSha256 = null,
            minimumSize = 2_800_000_000L,
            onProgress = onProgress
        ) { file ->
            isGgufFile(file)
        }
    }

    suspend fun downloadKokoro(
        context: Context,
        onProgress: (Int) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {

        val modelFile = getKokoroModelFile(context)
        val voiceFile = getKokoroVoiceFile(context)

        val modelReady = downloadFile(
            url = KOKORO_MODEL_URL,
            destination = modelFile,
            expectedSha256 = KOKORO_MODEL_SHA256,
            minimumSize = 100_000_000L,
            onProgress = {
                onProgress(it / 2)
            }
        )

        if (!modelReady) {
            return@withContext false
        }

        val voicesReady = downloadFile(
            url = KOKORO_VOICE_URL,
            destination = voiceFile,
            expectedSha256 = KOKORO_VOICE_SHA256,
            minimumSize = 20_000_000L,
            onProgress = {
                onProgress(50 + it / 2)
            }
        )

        if (!voicesReady) {
            return@withContext false
        }

        onProgress(100)
        true
    }

    private suspend fun downloadFile(
        url: String,
        destination: File,
        expectedSha256: String?,
        minimumSize: Long,
        onProgress: (Int) -> Unit,
        extraCheck: (File) -> Boolean = { true }
    ): Boolean = withContext(Dispatchers.IO) {

        val tempFile = File(
            destination.parentFile,
            destination.name + ".part"
        )

        if (
            destination.exists() &&
            destination.length() >= minimumSize
        ) {
            val validHash = expectedSha256 == null ||
                verifySha256(destination, expectedSha256)

            if (validHash && extraCheck(destination)) {
                onProgress(100)
                return@withContext true
            }
        }

        destination.delete()
        tempFile.delete()

        var connection: HttpURLConnection? = null

        try {
            connection = URL(url).openConnection()
                as HttpURLConnection

            connection.connectTimeout = 30000
            connection.readTimeout = 120000
            connection.instanceFollowRedirects = true
            connection.requestMethod = "GET"

            connection.connect()

            if (
                connection.responseCode !=
                HttpURLConnection.HTTP_OK
            ) {
                throw Exception(
                    "HTTP ${connection.responseCode}"
                )
            }

            val totalBytes = connection.contentLengthLong
            var downloadedBytes = 0L

            connection.inputStream.use { input ->

                tempFile.outputStream().use { output ->

                    val buffer = ByteArray(64 * 1024)

                    while (true) {
                        val count = input.read(buffer)

                        if (count == -1) break

                        output.write(buffer, 0, count)
                        downloadedBytes += count

                        if (totalBytes > 0L) {
                            val progress =
                                (downloadedBytes * 100L /
                                    totalBytes)
                                    .toInt()
                                    .coerceIn(0, 100)

                            onProgress(progress)
                        }
                    }

                    output.flush()
                }
            }

            if (tempFile.length() < minimumSize) {
                throw Exception("Incomplete model file")
            }

            if (
                expectedSha256 != null &&
                !verifySha256(tempFile, expectedSha256)
            ) {
                throw Exception("SHA-256 verification failed")
            }

            if (!extraCheck(tempFile)) {
                throw Exception("Model file format invalid")
            }

            if (!tempFile.renameTo(destination)) {
                tempFile.copyTo(
                    destination,
                    overwrite = true
                )
                tempFile.delete()
            }

            onProgress(100)
            true

        } catch (error: Exception) {
            tempFile.delete()
            throw error

        } finally {
            connection?.disconnect()
        }
    }

    private fun verifySha256(
        file: File,
        expected: String
    ): Boolean {
        if (!file.exists() || !file.isFile) {
            return false
        }

        return try {
            val digest = MessageDigest.getInstance("SHA-256")

            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)

                while (true) {
                    val count = input.read(buffer)

                    if (count == -1) break

                    digest.update(buffer, 0, count)
                }
            }

            val actual = digest.digest()
                .joinToString("") {
                    "%02x".format(it)
                }

            actual.equals(expected, ignoreCase = true)

        } catch (_: Exception) {
            false
        }
    }

    private fun isGgufFile(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) {
            return false
        }

        return try {
            file.inputStream().use { input ->
                val magic = ByteArray(4)

                if (input.read(magic) != 4) {
                    return false
                }

                String(magic, Charsets.US_ASCII) == "GGUF"
            }
        } catch (_: Exception) {
            false
        }
    }
}
