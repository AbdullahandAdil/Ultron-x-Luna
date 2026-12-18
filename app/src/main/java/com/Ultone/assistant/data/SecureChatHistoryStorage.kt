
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

object SecureChatHistoryStorage {

    private const val PREF_NAME = "secure_chat_history"
    private const val KEY_ALIAS = "ultron_luna_chat_encryption_key"

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_LENGTH = 12
    private const val TAG_LENGTH = 128

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(
            PREF_NAME,
            Context.MODE_PRIVATE
        )

    private fun getSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE)
        keyStore.load(null)

        val existing = keyStore.getKey(
            KEY_ALIAS,
            null
        ) as? SecretKey

        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )

        generator.init(
            KeyGenParameterSpec.Builder(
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
        )

        return generator.generateKey()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)

        cipher.init(
            Cipher.ENCRYPT_MODE,
            getSecretKey()
        )

        val encrypted = cipher.doFinal(
            value.toByteArray(Charsets.UTF_8)
        )

        val iv = cipher.iv

        require(iv.size == IV_LENGTH) {
            "Invalid encryption IV"
        }

        val combined = ByteBuffer.allocate(
            4 + iv.size + encrypted.size
        )
            .putInt(iv.size)
            .put(iv)
            .put(encrypted)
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

        require(combined.size >= 4 + IV_LENGTH + 16) {
            "Invalid encrypted chat data"
        }

        val buffer = ByteBuffer.wrap(combined)
        val ivLength = buffer.int

        require(ivLength == IV_LENGTH) {
            "Invalid IV length"
        }

        val iv = ByteArray(ivLength)
        buffer.get(iv)

        val encrypted = ByteArray(buffer.remaining())
        buffer.get(encrypted)

        val cipher = Cipher.getInstance(TRANSFORMATION)

        cipher.init(
            Cipher.DECRYPT_MODE,
            getSecretKey(),
            GCMParameterSpec(TAG_LENGTH, iv)
        )

        return String(
            cipher.doFinal(encrypted),
            Charsets.UTF_8
        )
    }

    fun save(
        context: Context,
        persona: Persona,
        chatJson: String
    ) {
        require(chatJson.isNotBlank()) {
            "Chat history cannot be empty"
        }

        val encrypted = encrypt(chatJson)

        preferences(context)
            .edit()
            .putString("chat_${persona.name}", encrypted)
            .apply()
    }

    fun load(
        context: Context,
        persona: Persona
    ): String? {
        val prefs = preferences(context)
        val key = "chat_${persona.name}"

        val saved = prefs.getString(key, null)
            ?: return null

        return try {
            decrypt(saved)
        } catch (_: Exception) {
            prefs.edit().remove(key).apply()
            null
        }
    }
}
