
package com.ultone.assistant.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class ModelImportManager(context: Context) {

    private val appContext = context.applicationContext

    private val modelDirectory = File(
        appContext.filesDir,
        "local_models"
    )

    suspend fun importModel(uri: Uri): Result<File> =
        withContext(Dispatchers.IO) {

            val temporaryFile: File

            try {
                if (!modelDirectory.exists() &&
                    !modelDirectory.mkdirs()
                ) {
                    throw IOException(
                        "Could not create model directory."
                    )
                }

                val fileName = getFileName(uri)

                if (!fileName.endsWith(
                        ".litertlm",
                        ignoreCase = true
                    )
                ) {
                    throw IOException(
                        "Please select a .litertlm model file."
                    )
                }

                if (!fileName.matches(
                        Regex("[A-Za-z0-9._-]+")
                    )
                ) {
                    throw IOException(
                        "Invalid model filename."
                    )
                }

                val finalFile = File(
                    modelDirectory,
                    fileName
                )

                temporaryFile = File(
                    modelDirectory,
                    "$fileName.importing"
                )

                var copiedBytes = 0L

                val input = appContext.contentResolver
                    .openInputStream(uri)
                    ?: throw IOException(
                        "Could not open selected file."
                    )

                input.use { source ->

                    temporaryFile.outputStream()
                        .buffered()
                        .use { output ->

                            val buffer = ByteArray(64 * 1024)

                            while (true) {

                                currentCoroutineContext()
                                    .ensureActive()

                                val count = source.read(buffer)

                                if (count == -1) break

                                output.write(
                                    buffer,
                                    0,
                                    count
                                )

                                copiedBytes += count
                            }
                        }
                }

                if (copiedBytes < 500L * 1024L * 1024L) {
                    throw IOException(
                        "Model file is too small or incomplete."
                    )
                }

                if (copiedBytes > 1024L * 1024L * 1024L) {
                    throw IOException(
                        "Model file is larger than expected."
                    )
                }

                if (finalFile.exists() && !finalFile.delete()) {
                    throw IOException(
                        "Could not replace existing model."
                    )
                }

                if (!temporaryFile.renameTo(finalFile)) {
                    throw IOException(
                        "Could not finish importing model."
                    )
                }

                Result.success(finalFile)

            } catch (e: Exception) {

                File(
                    modelDirectory,
                    "*.importing"
                ).delete()

                Result.failure(e)
            }
        }

    private fun getFileName(uri: Uri): String {

        var name: String? = null

        appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->

            if (cursor.moveToFirst()) {

                val index = cursor.getColumnIndex(
                    OpenableColumns.DISPLAY_NAME
                )

                if (index >= 0) {
                    name = cursor.getString(index)
                }
            }
        }

        return name ?: throw IOException(
            "Could not read selected filename."
        )
    }

    fun getImportedModel(): File {

        return File(
            modelDirectory,
            "gemma3-1b-it-int4.litertlm"
        )
    }

    fun isModelImported(): Boolean {

        val file = getImportedModel()

        return file.exists() &&
                file.isFile &&
                file.length() >= 500L * 1024L * 1024L
    }
            fun deleteModel(): Boolean {
    val file = getImportedModel()

    return if (file.exists()) {
        file.delete()
    } else {
        true
    }
            }
}
