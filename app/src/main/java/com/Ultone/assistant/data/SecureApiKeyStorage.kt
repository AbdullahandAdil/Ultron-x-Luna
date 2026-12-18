
package com.ultone.assistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object SecureApiKeyStorage {

    private const val PREF_NAME = "secure_api_keys"
    private const val KEY_ALIAS = "ultron_luna_api_encryption_key"
    private const val KEY_GEMINI = "gemini_api_key"

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH = 128
    private const val GCM_IV_LENGTH = 12

    private fun getPreferences(context: Context) =
        context.applicationContext.getSharedPreferences(
            PREF_NAME,
            Context.MODE_PRIVATE
        )

    private fun getSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE)
        keyStore.load(null)

        val existingKey = keyStore.getKey(
            KEY_ALIAS,
            null
        ) as? SecretKey

        if (existingKey != null) {
            return existingKey
        }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )

        val keySpec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or
                KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(
                KeyProperties.ENCRYPTION_PADDING_NONE
            )
            .setRandomizedEncryptionRequired(true)
            .build()

        keyGenerator.init(keySpec)

        return keyGenerator.generateKey()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)

        cipher.init(
            Cipher.ENCRYPT_MODE,
            getSecretKey()
        )

        val encryptedBytes = cipher.doFinal(
            value.toByteArray(Charsets.UTF_8)
        )

        val iv = cipher.iv

        require(iv.size == GCM_IV_LENGTH) {
            "Invalid encryption IV"
        }

        val combined = ByteBuffer.allocate(
            4 + iv.size + encryptedBytes.size
        )
            .putInt(iv.size)
            .put(iv)
            .put(encryptedBytes)
            .array()

        return Base64.encodeToString(
            combined,
            Base64.NO_WRAP
        )
    }

    private fun decrypt(value: String): String {
        val combined = Base64.decode(
            value,
            Base64.NO_WRAP
        )

        require(combined.size >= 4 + GCM_IV_LENGTH + 16) {
            "Invalid encrypted data"
        }

        val buffer = ByteBuffer.wrap(combined)

        val ivLength = buffer.int

        require(ivLength == GCM_IV_LENGTH) {
            "Invalid encryption IV length"
        }

        require(buffer.remaining() > ivLength + 15) {
            "Incomplete encrypted data"
        }

        val iv = ByteArray(ivLength)
        buffer.get(iv)

        val encryptedBytes = ByteArray(
            buffer.remaining()
        )
        buffer.get(encryptedBytes)

        val cipher = Cipher.getInstance(TRANSFORMATION)

        cipher.init(
            Cipher.DECRYPT_MODE,
            getSecretKey(),
            GCMParameterSpec(GCM_TAG_LENGTH, iv)
        )

        val decryptedBytes = cipher.doFinal(
            encryptedBytes
        )

        return String(
            decryptedBytes,
            Charsets.UTF_8
        )
    }

    private fun saveKey(
        context: Context,
        preferenceKey: String,
        apiKey: String
    ) {
        require(apiKey.isNotBlank()) {
            "API key cannot be empty"
        }

        val encryptedValue = encrypt(apiKey.trim())

        getPreferences(context)
            .edit()
            .putString(preferenceKey, encryptedValue)
            .apply()
    }

    private fun getKey(
        context: Context,
        preferenceKey: String
    ): String? {
        val preferences = getPreferences(context)

        val encryptedValue = preferences.getString(
            preferenceKey,
            null
        ) ?: return null

        return try {
            decrypt(encryptedValue)
        } catch (_: Exception) {
            // Remove unreadable saved data.
            // The user can enter the API key again.
            preferences.edit()
                .remove(preferenceKey)
                .apply()

            null
        }
    }

    fun saveGeminiApiKey(
        context: Context,
        apiKey: String
    ) {
        saveKey(context, KEY_GEMINI, apiKey)
    }

    fun getGeminiApiKey(
        context: Context
    ): String? {
        return getKey(context, KEY_GEMINI)
    }

    fun deleteGeminiApiKey(context: Context) {
        getPreferences(context)
            .edit()
            .remove(KEY_GEMINI)
            .apply()
    }

    fun deleteAllApiKeys(context: Context) {
        getPreferences(context)
            .edit()
            .clear()
            .apply()
    }
}
