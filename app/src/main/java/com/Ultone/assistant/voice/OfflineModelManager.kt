
package com.ultone.assistant.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object OfflineModelManager {

    // =====================================
    // MODEL FILE NAMES
    // =====================================

    const val GEMMA_NAME =
        "gemma-4-E2B-it.litertlm"

    const val KOKORO_NAME =
        "kokoro_int8_gpu_fp16.litertlm"

    // Legacy ONNX files are not used by
    // the selected LiteRT-LM integration.
    private const val LEGACY_KOKORO_ONNX =
        "kokoro-v1.0.int8.onnx"

    private const val LEGACY_KOKORO_VOICES =
        "voices-v1.0.bin"

    // =====================================
    // MINIMUM FILE SIZES
    // =====================================

    private const val GEMMA_MIN_SIZE =
        2_000_000_000L

    private const val KOKORO_MIN_SIZE =
        250_000_000L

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

    fun getGemmaStatus(
        context: Context
    ): String {

        return if (isGemmaDownloaded(context)) {
            "IMPORTED - ENGINE PENDING"
        } else {
            "NOT IMPORTED"
        }
    }

    // =====================================
    // KOKORO LITERT-LM FILE
    // =====================================

    fun getKokoroModelFile(
        context: Context
    ): File {

        return File(
            getDirectory(context, "kokoro"),
            KOKORO_NAME
        )
    }

    fun isKokoroDownloaded(
        context: Context
    ): Boolean {

        val file = getKokoroModelFile(context)

        return file.exists() &&
            file.isFile &&
            file.length() >= KOKORO_MIN_SIZE &&
            file.extension == "litertlm"
    }

    fun getKokoroStatus(
        context: Context
    ): String {

        return if (isKokoroDownloaded(context)) {
            "IMPORTED - ENGINE PENDING"
        } else {
            "NOT IMPORTED"
        }
    }

    // =====================================
    // LEGACY ONNX FILE ACCESS
    // =====================================

    fun getKokoroVoiceFile(
        context: Context
    ): File {

        return File(
            getDirectory(context, "kokoro"),
            LEGACY_KOKORO_VOICES
        )
    }

    fun getLegacyKokoroOnnxFile(
        context: Context
    ): File {

        return File(
            getDirectory(context, "kokoro"),
            LEGACY_KOKORO_ONNX
        )
    }

    // =====================================
    // GEMMA IMPORT CHECK
    // =====================================

    suspend fun downloadGemma(
        context: Context,
        onProgress: (Int) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {

        val ready = isGemmaDownloaded(context)

        if (ready) {
            onProgress(100)
        }

        ready
    }

    // =====================================
    // KOKORO IMPORT CHECK
    // =====================================

    suspend fun downloadKokoro(
        context: Context,
        onProgress: (Int) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {

        val ready = isKokoroDownloaded(context)

        if (ready) {
            onProgress(100)
        }

        ready
    }

    // =====================================
    // MODEL INFORMATION
    // =====================================

    fun getModelInformation(
        context: Context
    ): Map<String, Any> {

        val gemma = getGemmaFile(context)
        val kokoro = getKokoroModelFile(context)

        val legacyOnnx =
            getLegacyKokoroOnnxFile(context)

        val legacyVoices =
            getKokoroVoiceFile(context)

        return mapOf(
            "gemma_exists" to gemma.exists(),
            "gemma_size" to gemma.length(),
            "gemma_ready" to isGemmaDownloaded(context),

            "kokoro_exists" to kokoro.exists(),
            "kokoro_size" to kokoro.length(),
            "kokoro_ready" to isKokoroDownloaded(context),

            "legacy_onnx_exists" to legacyOnnx.exists(),
            "legacy_voices_exists" to legacyVoices.exists()
        )
    }

    // =====================================
    // DELETE GEMMA
    // =====================================

    fun deleteGemma(
        context: Context
    ): Boolean {

        val file = getGemmaFile(context)

        return !file.exists() || file.delete()
    }

    // =====================================
    // DELETE KOKORO
    // =====================================

    fun deleteKokoro(
        context: Context
    ): Boolean {

        val model = getKokoroModelFile(context)
        val onnx = getLegacyKokoroOnnxFile(context)
        val voices = getKokoroVoiceFile(context)

        val modelDeleted =
            !model.exists() || model.delete()

        val onnxDeleted =
            !onnx.exists() || onnx.delete()

        val voicesDeleted =
            !voices.exists() || voices.delete()

        return modelDeleted &&
            onnxDeleted &&
            voicesDeleted
    }
}
