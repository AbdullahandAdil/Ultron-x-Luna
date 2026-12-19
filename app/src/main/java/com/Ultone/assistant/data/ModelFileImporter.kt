
package com.ultone.assistant.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.ultone.assistant.voice.WhisperModelManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object ModelFileImporter {

    private const val PREFS = "ultron_model_files"

    private const val WHISPER_NAME =
        "ggml-small-q8_0.bin"

    private const val KOKORO_GPU_NAME =
        "kokoro_int8_gpu_fp16.litertlm"

    private const val KOKORO_CPU_NAME =
        "kokoro_int8_fp16.litertlm"

    private const val WHISPER_MIN_SIZE =
        200_000_000L

    private const val KOKORO_MIN_SIZE =
        250_000_000L

    data class ImportResult(
        val success: Boolean,
        val message: String,
        val importedFiles: List<String> = emptyList()
    )

    suspend fun importFiles(
        context: Context,
        model: String,
        uris: List<Uri>
    ): ImportResult = withContext(Dispatchers.IO) {

        if (uris.isEmpty()) {
            return@withContext ImportResult(
                false,
                "Koi file select nahi hui."
            )
        }

        val key = model.lowercase()

        if (key != "whisper" && key != "kokoro") {
            return@withContext ImportResult(
                false,
                "Unknown model: $model"
            )
        }

        if (uris.size != 1) {
            return@withContext ImportResult(
                false,
                "Ek baar mein sirf ek model file select karo."
            )
        }

        val name = getFileName(context, uris.first())

        val expectedName = when (key) {
            "whisper" -> WHISPER_NAME

            "kokoro" -> {
                when (name) {
                    KOKORO_GPU_NAME -> KOKORO_GPU_NAME
                    KOKORO_CPU_NAME -> KOKORO_CPU_NAME

                    else -> return@withContext ImportResult(
                        false,
                        "Galat Kokoro file select hui.\n" +
                            "Allowed files:\n" +
                            "$KOKORO_GPU_NAME\n" +
                            "$KOKORO_CPU_NAME\n" +
                            "Selected: $name"
                    )
                }
            }

            else -> return@withContext ImportResult(
                false,
                "Unknown model: $model"
            )
        }

        if (name != expectedName) {
            return@withContext ImportResult(
                false,
                "Galat file select hui.\n" +
                    "Expected: $expectedName\n" +
                    "Selected: $name"
            )
        }

        val directory = when (key) {
            "whisper" ->
                File(context.filesDir, "whisper")

            else ->
                File(
                    context.filesDir,
                    "offline_models/kokoro"
                )
        }

        if (!directory.exists() && !directory.mkdirs()) {
            return@withContext ImportResult(
                false,
                "Model folder create nahi hua."
            )
        }

        val destination = File(directory, expectedName)
        val temp = File(directory, "$expectedName.part")

        try {

            temp.delete()

            context.contentResolver
                .openInputStream(uris.first())
                ?.use { input ->

                    temp.outputStream().use { output ->
                        input.copyTo(
                            output,
                            bufferSize = 64 * 1024
                        )
                        output.flush()
                    }

                } ?: return@withContext ImportResult(
                    false,
                    "File open nahi hui."
                )

            val minimumSize = when (key) {
                "whisper" -> WHISPER_MIN_SIZE
                else -> KOKORO_MIN_SIZE
            }

            if (
                !temp.exists() ||
                temp.length() < minimumSize
            ) {
                temp.delete()

                return@withContext ImportResult(
                    false,
                    "File incomplete ya size galat hai."
                )
            }

            // Replace only the matching model file.
            // The other Kokoro model remains untouched.
            if (
                destination.exists() &&
                !destination.delete()
            ) {
                temp.delete()

                return@withContext ImportResult(
                    false,
                    "Purani model file replace nahi hui."
                )
            }

            if (!temp.renameTo(destination)) {
                temp.copyTo(destination, overwrite = true)
                temp.delete()
            }

            if (
                !destination.exists() ||
                destination.length() < minimumSize
            ) {
                return@withContext ImportResult(
                    false,
                    "Model file save nahi hui."
                )
            }

            // Whisper SHA verification and native loading.
            if (key == "whisper") {

                val loaded =
                    WhisperModelManager.loadModel(context)

                if (!loaded) {
                    return@withContext ImportResult(
                        false,
                        "Whisper SHA-256 verification ya native loading fail hui."
                    )
                }
            }

            val preferences =
                context.getSharedPreferences(
                    PREFS,
                    Context.MODE_PRIVATE
                )

            // Preserve previously imported model paths.
            val existingFiles =
                preferences.getStringSet(
                    "${key}_files",
                    emptySet()
                )?.toMutableSet() ?: mutableSetOf()

            existingFiles.add(destination.absolutePath)

            preferences.edit()
                .putStringSet(
                    "${key}_files",
                    existingFiles
                )
                .apply()

            val message = when (key) {
                "whisper" ->
                    "Whisper imported and loaded successfully."

                else ->
                    "Kokoro model imported successfully: $expectedName"
            }

            ImportResult(
                success = true,
                message = message,
                importedFiles = listOf(
                    destination.absolutePath
                )
            )

        } catch (error: Exception) {

            temp.delete()

            ImportResult(
                false,
                "Import failed: ${
                    error.message ?: "Unknown error"
                }"
            )
        }
    }

    private fun getFileName(
        context: Context,
        uri: Uri
    ): String {

        var name = ""

        context.contentResolver.query(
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
                    name = cursor.getString(index) ?: ""
                }
            }
        }

        return File(name).name
    }

    fun getImportedFiles(
        context: Context,
        model: String
    ): List<String> {

        val files =
            context.getSharedPreferences(
                PREFS,
                Context.MODE_PRIVATE
            ).getStringSet(
                "${model.lowercase()}_files",
                emptySet()
            ) ?: emptySet()

        return files.filter {
            File(it).exists()
        }
    }
}
