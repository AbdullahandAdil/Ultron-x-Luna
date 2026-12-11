
package com.ultone.assistant.data

import android.content.Context

object AppPreferences {

    private const val PREF_NAME = "ultron_luna_preferences"

    private const val KEY_USER_NAME = "user_name"
    private const val KEY_PERSONA = "selected_persona"
    private const val KEY_SETUP_COMPLETE = "setup_complete"

    private const val KEY_PERMISSIONS_COMPLETE = "permissions_setup_complete"
    private const val KEY_GEMINI_API_COMPLETE = "gemini_api_setup_complete"
    private const val KEY_CUSTOMIZE_COMPLETE = "customize_setup_complete"

    private const val KEY_LANGUAGE = "app_language"
    private const val KEY_VOICE_ENABLED = "voice_enabled"
    private const val KEY_VOICE_PERSONALITY = "voice_personality"

    // GEMINI TTS VOICE SETTINGS
    private const val KEY_ULTRON_VOICE = "ultron_tts_voice"
    private const val KEY_LUNA_VOICE = "luna_tts_voice"
    private const val KEY_ULTRON_VOICE_SELECTED = "ultron_voice_selected"
    private const val KEY_LUNA_VOICE_SELECTED = "luna_voice_selected"
    private const val KEY_SETUP_GUIDE_PERSONA = "setup_guide_persona"

    private fun preferences(context: Context) =
        context.getSharedPreferences(
            PREF_NAME,
            Context.MODE_PRIVATE
        )

    // USER NAME

    fun saveUserName(context: Context, name: String) {
        preferences(context).edit()
            .putString(KEY_USER_NAME, name)
            .apply()
    }

    fun getUserName(context: Context): String {
        return preferences(context)
            .getString(KEY_USER_NAME, "Boss") ?: "Boss"
    }

    // ACTIVE PERSONA

    fun savePersona(context: Context, persona: Persona) {
        preferences(context).edit()
            .putString(KEY_PERSONA, persona.name)
            .apply()
    }

    fun getPersona(context: Context): Persona {
        val saved = preferences(context)
            .getString(KEY_PERSONA, Persona.ULTRON.name)

        return runCatching {
            Persona.valueOf(saved ?: "ULTRON")
        }.getOrDefault(Persona.ULTRON)
    }

    // ONBOARDING STATUS

    fun setSetupComplete(context: Context, complete: Boolean) {
        preferences(context).edit()
            .putBoolean(KEY_SETUP_COMPLETE, complete)
            .apply()
    }

    fun isSetupComplete(context: Context): Boolean {
        return preferences(context)
            .getBoolean(KEY_SETUP_COMPLETE, false)
    }

    fun setPermissionsComplete(context: Context, complete: Boolean) {
        preferences(context).edit()
            .putBoolean(KEY_PERMISSIONS_COMPLETE, complete)
            .apply()
    }

    fun isPermissionsComplete(context: Context): Boolean {
        return preferences(context)
            .getBoolean(KEY_PERMISSIONS_COMPLETE, false)
    }

    fun setGeminiApiComplete(context: Context, complete: Boolean) {
        preferences(context).edit()
            .putBoolean(KEY_GEMINI_API_COMPLETE, complete)
            .apply()
    }

    fun isGeminiApiComplete(context: Context): Boolean {
        return preferences(context)
            .getBoolean(KEY_GEMINI_API_COMPLETE, false)
    }

    fun setCustomizeComplete(context: Context, complete: Boolean) {
        preferences(context).edit()
            .putBoolean(KEY_CUSTOMIZE_COMPLETE, complete)
            .apply()
    }

    fun isCustomizeComplete(context: Context): Boolean {
        return preferences(context)
            .getBoolean(KEY_CUSTOMIZE_COMPLETE, false)
    }

    // APP LANGUAGE

    fun saveLanguage(context: Context, language: String) {
        preferences(context).edit()
            .putString(KEY_LANGUAGE, language)
            .apply()
    }

    fun getLanguage(context: Context): String {
        return preferences(context)
            .getString(KEY_LANGUAGE, "Auto") ?: "Auto"
    }

    // VOICE ENABLE / DISABLE

    fun saveVoiceEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit()
            .putBoolean(KEY_VOICE_ENABLED, enabled)
            .apply()
    }

    fun isVoiceEnabled(context: Context): Boolean {
        return preferences(context)
            .getBoolean(KEY_VOICE_ENABLED, true)
    }

    // VOICE PERSONALITY

    fun saveVoicePersonality(context: Context, personality: String) {
        preferences(context).edit()
            .putString(KEY_VOICE_PERSONALITY, personality)
            .apply()
    }

    fun getVoicePersonality(context: Context): String {
        return preferences(context)
            .getString(KEY_VOICE_PERSONALITY, "Automatic")
            ?: "Automatic"
    }

    // ULTRON VOICE

    fun saveUltronVoice(context: Context, voice: String) {
        preferences(context).edit()
            .putString(KEY_ULTRON_VOICE, voice)
            .putBoolean(KEY_ULTRON_VOICE_SELECTED, true)
            .apply()
    }

    fun getUltronVoice(context: Context): String {
        return preferences(context)
            .getString(KEY_ULTRON_VOICE, "Achird")
            ?: "Achird"
    }

    fun isUltronVoiceSelected(context: Context): Boolean {
        return preferences(context)
            .getBoolean(KEY_ULTRON_VOICE_SELECTED, false)
    }

    // LUNA VOICE

    fun saveLunaVoice(context: Context, voice: String) {
        preferences(context).edit()
            .putString(KEY_LUNA_VOICE, voice)
            .putBoolean(KEY_LUNA_VOICE_SELECTED, true)
            .apply()
    }

    fun getLunaVoice(context: Context): String {
        return preferences(context)
            .getString(KEY_LUNA_VOICE, "Achernar")
            ?: "Achernar"
    }

    fun isLunaVoiceSelected(context: Context): Boolean {
        return preferences(context)
            .getBoolean(KEY_LUNA_VOICE_SELECTED, false)
    }

    // SETUP GUIDE VOICE

    fun saveSetupGuidePersona(context: Context, persona: Persona) {
        preferences(context).edit()
            .putString(KEY_SETUP_GUIDE_PERSONA, persona.name)
            .apply()
    }

    fun getSetupGuidePersona(context: Context): Persona {
        val saved = preferences(context)
            .getString(KEY_SETUP_GUIDE_PERSONA, Persona.ULTRON.name)

        return runCatching {
            Persona.valueOf(saved ?: "ULTRON")
        }.getOrDefault(Persona.ULTRON)
    }

    // PERSONALITY MODES

    private fun personalityKey(persona: Persona): String {
        return "personality_mode_${persona.name.lowercase()}"
    }

    fun savePersonalityMode(
        context: Context,
        persona: Persona,
        mode: String
    ) {
        preferences(context).edit()
            .putString(personalityKey(persona), mode)
            .apply()
    }

    fun getPersonalityMode(
        context: Context,
        persona: Persona
    ): String {
        return preferences(context)
            .getString(personalityKey(persona), "Best Friend")
            ?: "Best Friend"
    }

    // ROMANTIC NICKNAME

    private fun nicknameKey(persona: Persona): String {
        return "romantic_nickname_${persona.name.lowercase()}"
    }

    fun saveRomanticNickname(
        context: Context,
        persona: Persona,
        nickname: String
    ) {
        preferences(context).edit()
            .putString(nicknameKey(persona), nickname)
            .apply()
    }

    fun getRomanticNickname(
        context: Context,
        persona: Persona
    ): String {
        return preferences(context)
            .getString(nicknameKey(persona), "Jaan")
            ?: "Jaan"
    }

    // CLEAR ALL PREFERENCES

    fun clearPreferences(context: Context) {
        preferences(context).edit()
            .clear()
            .apply()
    }
}
