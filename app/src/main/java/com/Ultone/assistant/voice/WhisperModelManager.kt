
package com.ultone.assistant.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object WhisperModelManager {

    private const val MODEL_NAME = "ggml-small-q8_0.bin"

    private const val MODEL_URL =
        "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q8_0.bin"

    private const val EXPECTED_SHA256 =
        "49c8fb02b65e6049d5fa6c04f81f53b867b5ec9540406812c643f177317f779f"

    private fun getModelFile(context: Context): File {
        val directory = File(context.filesDir, "whisper")

        if (!directory.exists()) {
            directory.mkdirs()
        }

        return File(directory, MODEL_NAME)
    }

    fun isModelDownloaded(context: Context): Boolean {
        val file = getModelFile(context)

        return file.exists() &&
            file.length() > 0L
    }

    fun getModelPath(context: Context): String {
        return getModelFile(context).absolutePath
    }

    suspend fun downloadModel(
        context: Context,
        onProgress: (Int) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {

        val modelFile = getModelFile(context)

        val tempFile = File(
            modelFile.parentFile,
            "$MODEL_NAME.part"
        )

        // Check existing model
        if (
            modelFile.exists() &&
            verifyModel(modelFile)
        ) {
            onProgress(100)
            return@withContext true
        }

        if (modelFile.exists()) {
            modelFile.delete()
        }

        if (tempFile.exists()) {
            tempFile.delete()
        }

        var connection: HttpURLConnection? = null

        try {

            connection =
                URL(MODEL_URL).openConnection()
                    as HttpURLConnection

            connection.connectTimeout = 30000
            connection.readTimeout = 60000
            connection.instanceFollowRedirects = true
            connection.requestMethod = "GET"

            connection.connect()

            if (connection.responseCode !=
                HttpURLConnection.HTTP_OK
            ) {
                throw Exception(
                    "Download failed: HTTP ${connection.responseCode}"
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

                        if (totalBytes > 0) {

                            val progress =
                                (
                                    downloadedBytes * 100 /
                                    totalBytes
                                ).toInt().coerceIn(0, 100)

                            onProgress(progress)
                        }
                    }

                    output.flush()
                }
            }

            // Verify downloaded model
            if (!verifyModel(tempFile)) {
                throw Exception(
                    "Model verification failed. Download dobara karo."
                )
            }

            // Move verified file into final location
            if (!tempFile.renameTo(modelFile)) {
                tempFile.copyTo(
                    modelFile,
                    overwrite = true
                )

                tempFile.delete()
            }

            onProgress(100)

            true

        } catch (e: Exception) {

            tempFile.delete()

            throw e

        } finally {

            connection?.disconnect()
        }
    }

    private fun verifyModel(file: File): Boolean {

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

            val actualHash = digest.digest()
                .joinToString("") {
                    "%02x".format(it)
                }

            actualHash.equals(
                EXPECTED_SHA256,
                ignoreCase = true
            )

        } catch (_: Exception) {
            false
        }
    }

    suspend fun loadModel(
        context: Context
    ): Boolean = withContext(Dispatchers.IO) {

        val modelFile = getModelFile(context)

        if (!modelFile.exists()) {
            return@withContext false
        }

        if (!verifyModel(modelFile)) {
            return@withContext false
        }

        WhisperNative.loadModel(
            modelFile.absolutePath
        )
    }
}
