
package com.ultone.assistant.data

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class ModelDownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val percentage: Int?
)

class ModelDownloadManager(context: Context) {

    private val appContext = context.applicationContext

    private val modelDirectory = File(
        appContext.filesDir,
        "local_models"
    )

    suspend fun downloadModel(
        modelUrl: String,
        fileName: String,
        onProgress: (ModelDownloadProgress) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {

        var connection: HttpURLConnection? = null

        try {
            if (!modelUrl.startsWith("https://")) {
                throw IllegalArgumentException(
                    "Only secure HTTPS downloads are allowed."
                )
            }

            if (!fileName.endsWith(".litertlm")) {
                throw IllegalArgumentException(
                    "Model file must end with .litertlm"
                )
            }

            if (!fileName.matches(
                    Regex("[A-Za-z0-9._-]+")
                )
            ) {
                throw IllegalArgumentException(
                    "Invalid model filename."
                )
            }

            if (!modelDirectory.exists() &&
                !modelDirectory.mkdirs()
            ) {
                throw IOException(
                    "Could not create model directory."
                )
            }

            val finalFile = File(
                modelDirectory,
                fileName
            )

            val temporaryFile = File(
                modelDirectory,
                "$fileName.part"
            )

            connection =
                URL(modelUrl).openConnection()
                        as HttpURLConnection

            connection.connectTimeout = 30000
            connection.readTimeout = 60000
            connection.requestMethod = "GET"
            connection.instanceFollowRedirects = true

            connection.connect()

            val responseCode =
                connection.responseCode

            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException(
                    "Download failed. HTTP code: $responseCode"
                )
            }

            val totalBytes =
                connection.contentLengthLong

            var downloadedBytes = 0L

            connection.inputStream.use { input ->

                temporaryFile.outputStream().buffered().use { output ->

                    val buffer = ByteArray(64 * 1024)

                    while (true) {

                        currentCoroutineContext().ensureActive()

                        val bytesRead =
                            input.read(buffer)

                        if (bytesRead == -1) {
                            break
                        }

                        output.write(
                            buffer,
                            0,
                            bytesRead
                        )

                        downloadedBytes += bytesRead

                        val percentage =
                            if (totalBytes > 0) {
                                ((downloadedBytes * 100) /
                                        totalBytes).toInt()
                            } else {
                                null
                            }

                        onProgress(
                            ModelDownloadProgress(
                                downloadedBytes = downloadedBytes,
                                totalBytes = totalBytes,
                                percentage = percentage
                            )
                        )
                    }
                }
            }

            if (totalBytes > 0 &&
                downloadedBytes != totalBytes
            ) {
                throw IOException(
                    "Downloaded file size does not match."
                )
            }

            if (downloadedBytes <= 0) {
                throw IOException(
                    "Downloaded model file is empty."
                )
            }

            if (finalFile.exists() && !finalFile.delete()) {
                throw IOException(
                    "Could not replace old model file."
                )
            }

            if (!temporaryFile.renameTo(finalFile)) {
                throw IOException(
                    "Could not save completed model."
                )
            }

            Result.success(finalFile)

        } catch (e: Exception) {

            File(
                modelDirectory,
                "$fileName.part"
            ).delete()

            Result.failure(e)

        } finally {
            connection?.disconnect()
        }
    }

    fun getModelFile(fileName: String): File {

        require(
            fileName.matches(Regex("[A-Za-z0-9._-]+"))
        ) {
            "Invalid model filename."
        }

        return File(modelDirectory, fileName)
    }

    fun isModelDownloaded(fileName: String): Boolean {

        val file = getModelFile(fileName)

        return file.exists() &&
                file.isFile &&
                file.length() > 0
    }

    fun deleteModel(fileName: String): Boolean {

        val file = getModelFile(fileName)

        return !file.exists() || file.delete()
    }
}
