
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

    private const val GEMMA_NAME =
        "gemma-4-E2B-it.litertlm"

    private const val KOKORO_MODEL_NAME =
        "kokoro-v1.0.int8.onnx"

    private const val KOKORO_VOICE_NAME =
        "voices-v1.0.bin"

    private const val GEMMA_MIN_SIZE =
        2_000_000_000L

    private const val KOKORO_MODEL_MIN_SIZE =
        90_000_000L

    private const val KOKORO_VOICE_MIN_SIZE =
        20_000_000L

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

        if (key !in listOf(
                "gemma",
                "kokoro",
                "whisper"
            )
        ) {
            return@withContext ImportResult(
                false,
                "Unknown model: $model"
            )
        }

        val directory = when (key) {
            "whisper" ->
                File(context.filesDir, "whisper")

            else ->
                File(
                    context.filesDir,
                    "offline_models/$key"
                )
        }

        if (!directory.exists() &&
            !directory.mkdirs()
        ) {
            return@withContext ImportResult(
                false,
                "Model folder create nahi hua."
            )
        }

        val imported = mutableListOf<String>()

        try {

            val selectedNames = uris.map {
                getFileName(context, it)
            }

            if (selectedNames.any { it.isBlank() }) {
                return@withContext ImportResult(
                    false,
                    "Kisi file ka naam read nahi hua."
                )
            }

            // ---------------------------------
            // WHISPER VALIDATION
            // ---------------------------------

            if (key == "whisper") {

                if (uris.size != 1 ||
                    selectedNames.first() != WHISPER_NAME
                ) {
                    return@withContext ImportResult(
                        false,
                        "Sirf $WHISPER_NAME select karo."
                    )
                }
            }

            // ---------------------------------
            // GEMMA VALIDATION
            // ---------------------------------

            if (key == "gemma") {

                if (uris.size != 1 ||
                    selectedNames.first() != GEMMA_NAME
                ) {
                    return@withContext ImportResult(
                        false,
                        "Gemma ki sahi file select karo:\n$GEMMA_NAME"
                    )
                }
            }

            // ---------------------------------
            // KOKORO VALIDATION
            // ---------------------------------

            if (key == "kokoro") {

                val allowedNames = setOf(
                    KOKORO_MODEL_NAME,
                    KOKORO_VOICE_NAME
                )

                if (selectedNames.any {
                        it !in allowedNames
                    }
                ) {
                    return@withContext ImportResult(
                        false,
                        "Kokoro ki sirf ONNX model aur voice file select karo."
                    )
                }

                if (selectedNames.distinct().size !=
                    selectedNames.size
                ) {
                    return@withContext ImportResult(
                        false,
                        "Ek hi file do baar select hui hai."
                    )
                }
            }

            // ---------------------------------
            // COPY AND VALIDATE FILES
            // ---------------------------------

            for (index in uris.indices) {

                val uri = uris[index]
                val name = selectedNames[index]

                val destination = File(
                    directory,
                    name
                )

                val temp = File(
                    directory,
                    "$name.part"
                )

                temp.delete()

                context.contentResolver
                    .openInputStream(uri)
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
                        "File open nahi hui: $name"
                    )

                if (!temp.exists() ||
                    !temp.isFile ||
                    temp.length() == 0L
                ) {
                    temp.delete()

                    return@withContext ImportResult(
                        false,
                        "File empty ya damaged hai: $name"
                    )
                }

                // File-specific size validation
                val validSize = when (key) {

                    "whisper" ->
                        temp.length() >= 200_000_000L

                    "gemma" ->
                        temp.length() >= GEMMA_MIN_SIZE

                    "kokoro" -> when (name) {

                        KOKORO_MODEL_NAME ->
                            temp.length() >=
                                KOKORO_MODEL_MIN_SIZE

                        KOKORO_VOICE_NAME ->
                            temp.length() >=
                                KOKORO_VOICE_MIN_SIZE

                        else -> false
                    }

                    else -> false
                }

                if (!validSize) {

                    temp.delete()

                    return@withContext ImportResult(
                        false,
                        "File ka size expected size se kam hai: $name"
                    )
                }

                // Preserve old valid file until
                // new temporary file is ready.
                if (destination.exists()) {
                    destination.delete()
                }

                if (!temp.renameTo(destination)) {

                    temp.copyTo(
                        destination,
                        overwrite = true
                    )

                    temp.delete()
                }

                if (!destination.exists() ||
                    destination.length() == 0L
                ) {
                    return@withContext ImportResult(
                        false,
                        "File save nahi hui: $name"
                    )
                }

                imported.add(
                    destination.absolutePath
                )
            }

            // ---------------------------------
            // WHISPER SHA + NATIVE LOAD
            // ---------------------------------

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

            // ---------------------------------
            // GEMMA VALIDATION STATUS
            // ---------------------------------

            if (key == "gemma") {

                val file = File(
                    directory,
                    GEMMA_NAME
                )

                if (!file.exists() ||
                    file.length() < GEMMA_MIN_SIZE
                ) {
                    return@withContext ImportResult(
                        false,
                        "Gemma model validation fail hui."
                    )
                }
            }

            // ---------------------------------
            // KOKORO PAIR CHECK
            // ---------------------------------

            if (key == "kokoro") {

                val modelFile = File(
                    directory,
                    KOKORO_MODEL_NAME
                )

                val voiceFile = File(
                    directory,
                    KOKORO_VOICE_NAME
                )

                val modelReady =
                    modelFile.exists() &&
                    modelFile.length() >=
                        KOKORO_MODEL_MIN_SIZE

                val voicesReady =
                    voiceFile.exists() &&
                    voiceFile.length() >=
                        KOKORO_VOICE_MIN_SIZE

                if (!modelReady || !voicesReady) {

                    return@withContext ImportResult(
                        false,
                        "Kokoro ki dono files import karo:\n" +
                            "$KOKORO_MODEL_NAME\n" +
                            KOKORO_VOICE_NAME
                    )
                }
            }

            // ---------------------------------
            // SAVE IMPORTED FILE PATHS
            // ---------------------------------

            val preferences =
                context.getSharedPreferences(
                    PREFS,
                    Context.MODE_PRIVATE
                )

            val oldFiles =
                preferences.getStringSet(
                    "${key}_files",
                    emptySet()
                ) ?: emptySet()

            val allFiles = oldFiles
                .filter { File(it).exists() }
                .toMutableSet()

            allFiles.addAll(imported)

            preferences.edit()
                .putStringSet(
                    "${key}_files",
                    allFiles
                )
                .apply()

            val message = when (key) {

                "whisper" ->
                    "Whisper model imported and loaded successfully."

                "gemma" ->
                    "Gemma imported. LiteRT-LM engine integration pending."

                "kokoro" ->
                    "Kokoro model and voice files imported. ONNX engine integration pending."

                else ->
                    "Import successful."
            }

            ImportResult(
                true,
                message,
                imported
            )

        } catch (error: Exception) {

            ImportResult(
                false,
                "Import failed: ${
                    error.message ?: "Unknown error"
                }"
            )
        }
    }

    // ---------------------------------
    // READ FILE NAME
    // ---------------------------------

    private fun getFileName(
        context: Context,
        uri: Uri
    ): String {

        var name = ""

        context.contentResolver.query(
            uri,
            arrayOf(
                OpenableColumns.DISPLAY_NAME
            ),
            null,
            null,
            null
        )?.use { cursor ->

            if (cursor.moveToFirst()) {

                val index =
                    cursor.getColumnIndex(
                        OpenableColumns.DISPLAY_NAME
                    )

                if (index >= 0) {
                    name = cursor.getString(index) ?: ""
                }
            }
        }

        return File(name).name
    }

    // ---------------------------------
    // GET IMPORTED FILES
    // ---------------------------------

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
