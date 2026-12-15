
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

        if (key !in listOf("gemma", "kokoro", "whisper")) {
            return@withContext ImportResult(
                false,
                "Unknown model."
            )
        }

        val directory = if (key == "whisper") {
            File(context.filesDir, "whisper")
        } else {
            File(context.filesDir, "offline_models/$key")
        }

        if (!directory.exists()) {
            directory.mkdirs()
        }

        val imported = mutableListOf<String>()

        try {
            for (uri in uris) {

                val name = getFileName(context, uri)

                if (name.isBlank()) {
                    return@withContext ImportResult(
                        false,
                        "File ka naam read nahi hua."
                    )
                }

                if (key == "whisper" &&
                    name != "ggml-small-q8_0.bin"
                ) {
                    return@withContext ImportResult(
                        false,
                        "Whisper ki sahi file select karo: ggml-small-q8_0.bin"
                    )
                }

                val destination = if (key == "whisper") {
                    File(directory, "ggml-small-q8_0.bin")
                } else {
                    File(directory, File(name).name)
                }

                val temp = File(
                    directory,
                    "${destination.name}.part"
                )

                context.contentResolver
                    .openInputStream(uri)?.use { input ->

                        temp.outputStream().use { output ->
                            input.copyTo(output)
                            output.flush()
                        }

                    } ?: return@withContext ImportResult(
                        false,
                        "File open nahi ho saki: $name"
                    )

                if (!temp.exists() || temp.length() == 0L) {
                    temp.delete()

                    return@withContext ImportResult(
                        false,
                        "Empty file: $name"
                    )
                }

                if (destination.exists()) {
                    destination.delete()
                }

                if (!temp.renameTo(destination)) {
                    temp.copyTo(destination, overwrite = true)
                    temp.delete()
                }

                imported.add(destination.absolutePath)
            }

            if (key == "whisper") {
                val loaded = WhisperModelManager.loadModel(context)

                if (!loaded) {
                    return@withContext ImportResult(
                        false,
                        "Whisper file ki SHA-256 verification ya loading fail hui."
                    )
                }
            } else {
                context.getSharedPreferences(
                    PREFS,
                    Context.MODE_PRIVATE
                ).edit()
                    .putStringSet(
                        "${key}_files",
                        imported.toSet()
                    )
                    .apply()
            }

            ImportResult(
                true,
                "${imported.size} file(s) successfully imported.",
                imported
            )

        } catch (error: Exception) {
            ImportResult(
                false,
                "Import failed: ${error.message ?: "Unknown error"}"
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

        val files = context.getSharedPreferences(
            PREFS,
            Context.MODE_PRIVATE
        ).getStringSet(
            "${model.lowercase()}_files",
            emptySet()
        ) ?: emptySet()

        return files.filter { File(it).exists() }
    }
}
