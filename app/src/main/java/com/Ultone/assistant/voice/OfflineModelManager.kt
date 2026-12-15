
package com.ultone.assistant.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object OfflineModelManager {

    // =====================================
    // MODEL FILE NAMES
    // =====================================

    private const val GEMMA_NAME =
        "gemma-4-E2B-it.litertlm"

    private const val KOKORO_MODEL_NAME =
        "kokoro-v1.0.int8.onnx"

    private const val KOKORO_VOICE_NAME =
        "voices-v1.0.bin"

    // =====================================
    // MINIMUM FILE SIZES
    // =====================================

    private const val GEMMA_MIN_SIZE =
        2_000_000_000L

    private const val KOKORO_MODEL_MIN_SIZE =
        90_000_000L

    private const val KOKORO_VOICE_MIN_SIZE =
        20_000_000L

    // =====================================
    // DIRECTORIES
    // =====================================

    private fun getDirectory(
        context: Context,
        folder: String
    ): File {

        return File(
            context.filesDir,
            "offline_models/$folder"
        ).apply {
            if (!exists()) {
                mkdirs()
            }
        }
    }

    // =====================================
    // GEMMA FILE
    // =====================================

    fun getGemmaFile(
        context: Context
    ): File {

        return File(
            getDirectory(context, "gemma"),
            GEMMA_NAME
        )
    }

    fun isGemmaDownloaded(
        context: Context
    ): Boolean {

        val file = getGemmaFile(context)

        return file.exists() &&
            file.isFile &&
            file.length() >= GEMMA_MIN_SIZE &&
            file.extension == "litertlm"
    }

    // =====================================
    // KOKORO MODEL FILE
    // =====================================

    fun getKokoroModelFile(
        context: Context
    ): File {

        return File(
            getDirectory(context, "kokoro"),
            KOKORO_MODEL_NAME
        )
    }

    // =====================================
    // KOKORO VOICE FILE
    // =====================================

    fun getKokoroVoiceFile(
        context: Context
    ): File {

        return File(
            getDirectory(context, "kokoro"),
            KOKORO_VOICE_NAME
        )
    }

    // =====================================
    // KOKORO VALIDATION
    // =====================================

    fun isKokoroDownloaded(
        context: Context
    ): Boolean {

        val model = getKokoroModelFile(context)
        val voices = getKokoroVoiceFile(context)

        val modelValid =
            model.exists() &&
            model.isFile &&
            model.length() >=
                KOKORO_MODEL_MIN_SIZE &&
            model.extension == "onnx"

        val voicesValid =
            voices.exists() &&
            voices.isFile &&
            voices.length() >=
                KOKORO_VOICE_MIN_SIZE &&
            voices.extension == "bin"

        return modelValid && voicesValid
    }

    // =====================================
    // MODEL STATUS
    // =====================================

    fun getGemmaStatus(
        context: Context
    ): String {

        return if (isGemmaDownloaded(context)) {
            "IMPORTED - ENGINE PENDING"
        } else {
            "NOT IMPORTED"
        }
    }

    fun getKokoroStatus(
        context: Context
    ): String {

        return if (isKokoroDownloaded(context)) {
            "IMPORTED - ENGINE PENDING"
        } else {
            "FILES MISSING"
        }
    }

    // =====================================
    // GEMMA IMPORTED FILE CHECK
    // =====================================

    suspend fun downloadGemma(
        context: Context,
        onProgress: (Int) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {

        /*
         * Gemma file is imported through
         * ModelFileImporter.
         *
         * Old GGUF downloader has been
         * intentionally removed because
         * our selected model is LiteRT-LM.
         */

        val ready = isGemmaDownloaded(context)

        if (ready) {
            onProgress(100)
        }

        ready
    }

    // =====================================
    // KOKORO IMPORTED FILE CHECK
    // =====================================

    suspend fun downloadKokoro(
        context: Context,
        onProgress: (Int) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {

        /*
         * Kokoro ONNX and voice files are
         * imported through ModelFileImporter.
         *
         * Old FP16 downloader is removed.
         */

        val ready = isKokoroDownloaded(context)

        if (ready) {
            onProgress(100)
        }

        ready
    }

    // =====================================
    // FILE INFORMATION
    // =====================================

    fun getModelInformation(
        context: Context
    ): Map<String, Any> {

        val gemma = getGemmaFile(context)
        val kokoro = getKokoroModelFile(context)
        val voices = getKokoroVoiceFile(context)

        return mapOf(
            "gemma_exists" to gemma.exists(),
            "gemma_size" to gemma.length(),

            "kokoro_exists" to kokoro.exists(),
            "kokoro_size" to kokoro.length(),

            "voices_exists" to voices.exists(),
            "voices_size" to voices.length(),

            "gemma_ready" to isGemmaDownloaded(context),
            "kokoro_ready" to isKokoroDownloaded(context)
        )
    }

    // =====================================
    // DELETE MODEL FILES
    // =====================================

    fun deleteGemma(
        context: Context
    ): Boolean {

        val file = getGemmaFile(context)

        return if (file.exists()) {
            file.delete()
        } else {
            true
        }
    }

    fun deleteKokoro(
        context: Context
    ): Boolean {

        val model = getKokoroModelFile(context)
        val voices = getKokoroVoiceFile(context)

        val modelDeleted =
            !model.exists() || model.delete()

        val voicesDeleted =
            !voices.exists() || voices.delete()

        return modelDeleted && voicesDeleted
    }
}
