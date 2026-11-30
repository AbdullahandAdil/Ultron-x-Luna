
package com.ultone.assistant.data

import android.content.Context

object AppPreferences {

    private const val PREF_NAME = "ultron_luna_preferences"

    // Existing keys
    private const val KEY_USER_NAME = "user_name"
    private const val KEY_PERSONA = "selected_persona"
    private const val KEY_SETUP_COMPLETE = "setup_complete"

    // New settings keys
    private const val KEY_LANGUAGE = "app_language"
    private const val KEY_VOICE_ENABLED = "voice_enabled"
    private const val KEY_VOICE_PERSONALITY = "voice_personality"

    private fun preferences(context: Context) =
        context.getSharedPreferences(
            PREF_NAME,
            Context.MODE_PRIVATE
        )

    // USER NAME

    fun saveUserName(context: Context, name: String) {
        preferences(context)
            .edit()
            .putString(KEY_USER_NAME, name)
            .apply()
    }

    fun getUserName(context: Context): String {
        return preferences(context)
            .getString(KEY_USER_NAME, "Boss")
            ?: "Boss"
    }

    // ACTIVE PERSONA

    fun savePersona(context: Context, persona: Persona) {
        preferences(context)
            .edit()
            .putString(KEY_PERSONA, persona.name)
            .apply()
    }

    fun getPersona(context: Context): Persona {
        val savedPersona = preferences(context)
            .getString(KEY_PERSONA, Persona.ULTRON.name)

        return runCatching {
            Persona.valueOf(savedPersona ?: "ULTRON")
        }.getOrDefault(Persona.ULTRON)
    }

    // SETUP STATUS

    fun setSetupComplete(context: Context, complete: Boolean) {
        preferences(context)
            .edit()
            .putBoolean(KEY_SETUP_COMPLETE, complete)
            .apply()
    }

    fun isSetupComplete(context: Context): Boolean {
        return preferences(context)
            .getBoolean(KEY_SETUP_COMPLETE, false)
    }

    // APP LANGUAGE

    fun saveLanguage(context: Context, language: String) {
        preferences(context)
            .edit()
            .putString(KEY_LANGUAGE, language)
            .apply()
    }

    fun getLanguage(context: Context): String {
        return preferences(context)
            .getString(KEY_LANGUAGE, "Auto")
            ?: "Auto"
    }

    // VOICE ENABLE / DISABLE

    fun saveVoiceEnabled(context: Context, enabled: Boolean) {
        preferences(context)
            .edit()
            .putBoolean(KEY_VOICE_ENABLED, enabled)
            .apply()
    }

    fun isVoiceEnabled(context: Context): Boolean {
        return preferences(context)
            .getBoolean(KEY_VOICE_ENABLED, true)
    }

    // VOICE PERSONALITY

    fun saveVoicePersonality(context: Context, personality: String) {
        preferences(context)
            .edit()
            .putString(KEY_VOICE_PERSONALITY, personality)
            .apply()
    }

    fun getVoicePersonality(context: Context): String {
        return preferences(context)
            .getString(KEY_VOICE_PERSONALITY, "Automatic")
            ?: "Automatic"
    }

    // CLEAR ALL PREFERENCES

    fun clearPreferences(context: Context) {
        preferences(context)
            .edit()
            .clear()
            .apply()
    }
}
