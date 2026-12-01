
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

    private val preferences = appContext.getSharedPreferences(
        "ultone_local_model",
        Context.MODE_PRIVATE
    )

    companion object {
        private const val KEY_MODEL_FILENAME = "model_filename"

        private const val DEFAULT_MODEL =
            "gemma-4-E2B-it.litertlm"

        private const val MIN_MODEL_SIZE =
            500L * 1024L * 1024L

        private const val MAX_MODEL_SIZE =
            4L * 1024L * 1024L * 1024L
    }

    suspend fun importModel(uri: Uri): Result<File> =
        withContext(Dispatchers.IO) {

            var temporaryFile: File? = null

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

                                copiedBytes += count

                                if (copiedBytes > MAX_MODEL_SIZE) {
                                    throw IOException(
                                        "Model file exceeds the 4 GB limit."
                                    )
                                }

                                output.write(
                                    buffer,
                                    0,
                                    count
                                )
                            }
                        }
                }

                if (copiedBytes < MIN_MODEL_SIZE) {
                    throw IOException(
                        "Model file is too small or incomplete."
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

                preferences.edit()
                    .putString(KEY_MODEL_FILENAME, fileName)
                    .apply()

                Result.success(finalFile)

            } catch (e: Exception) {

                temporaryFile?.let {
                    if (it.exists()) it.delete()
                }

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

        val savedName = preferences.getString(
            KEY_MODEL_FILENAME,
            DEFAULT_MODEL
        ) ?: DEFAULT_MODEL

        return File(modelDirectory, savedName)
    }

    fun isModelImported(): Boolean {

        val file = getImportedModel()

        return file.exists() &&
                file.isFile &&
                file.length() >= MIN_MODEL_SIZE
    }

    fun deleteModel(): Boolean {

        val file = getImportedModel()

        val deleted = if (file.exists()) {
            file.delete()
        } else {
            true
        }

        if (deleted) {
            preferences.edit()
                .remove(KEY_MODEL_FILENAME)
                .apply()
        }

        return deleted
    }
}
