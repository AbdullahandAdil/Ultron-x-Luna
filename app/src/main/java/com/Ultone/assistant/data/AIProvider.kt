
package com.ultone.assistant.data

import android.content.Context

enum class AIProvider {
    GEMINI,
    OPENAI
}

object AIProviderPreferences {

    private const val PREF_NAME = "ai_provider_preferences"
    private const val KEY_ACTIVE_PROVIDER = "active_ai_provider"

    fun saveProvider(
        context: Context,
        provider: AIProvider
    ) {
        context.getSharedPreferences(
            PREF_NAME,
            Context.MODE_PRIVATE
        )
            .edit()
            .putString(KEY_ACTIVE_PROVIDER, provider.name)
            .apply()
    }

    fun getProvider(context: Context): AIProvider {
        val savedProvider = context.getSharedPreferences(
            PREF_NAME,
            Context.MODE_PRIVATE
        ).getString(KEY_ACTIVE_PROVIDER, AIProvider.GEMINI.name)

        return runCatching {
            AIProvider.valueOf(savedProvider ?: AIProvider.GEMINI.name)
        }.getOrDefault(AIProvider.GEMINI)
    }

    fun hasApiKey(
        context: Context,
        provider: AIProvider
    ): Boolean {
        return when (provider) {
            AIProvider.GEMINI ->
                !SecureApiKeyStorage.getGeminiApiKey(context).isNullOrBlank()

            AIProvider.OPENAI ->
                !SecureApiKeyStorage.getOpenAIApiKey(context).isNullOrBlank()
        }
    }

    fun getActiveApiKey(context: Context): String? {
        return when (getProvider(context)) {
            AIProvider.GEMINI ->
                SecureApiKeyStorage.getGeminiApiKey(context)

            AIProvider.OPENAI ->
                SecureApiKeyStorage.getOpenAIApiKey(context)
        }
    }
}
