package com.xdweb.jma3a.academic.data

import android.content.Context
import android.content.SharedPreferences

enum class AppLanguage(val code: String) {
    AR("ar"),
    FR("fr"),
    EN("en"),
    IT("it");

    companion object {
        fun fromCode(code: String?): AppLanguage? = entries.find { it.code == code }
    }
}

enum class AppearanceMode(val storageValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromStorage(value: String?): AppearanceMode? = entries.find { it.storageValue == value }
    }
}

data class AppSettings(
    val language: AppLanguage = DEFAULT_LANGUAGE,
    val appearance: AppearanceMode = DEFAULT_APPEARANCE,
    val soundEffectsEnabled: Boolean = DEFAULT_SOUND_EFFECTS_ENABLED,
    val hapticsEnabled: Boolean = DEFAULT_HAPTICS_ENABLED,
) {
    companion object {
        val DEFAULT_LANGUAGE = AppLanguage.AR
        val DEFAULT_APPEARANCE = AppearanceMode.SYSTEM
        const val DEFAULT_SOUND_EFFECTS_ENABLED = true
        const val DEFAULT_HAPTICS_ENABLED = true
    }
}

interface SettingsRepository {
    fun getSettings(): AppSettings
    fun getLanguage(): AppLanguage
    fun setLanguage(language: AppLanguage)
    fun getAppearance(): AppearanceMode
    fun setAppearance(appearance: AppearanceMode)
    fun isSoundEffectsEnabled(): Boolean
    fun setSoundEffectsEnabled(enabled: Boolean)
    fun isHapticsEnabled(): Boolean
    fun setHapticsEnabled(enabled: Boolean)
    fun updateSettings(transform: (AppSettings) -> AppSettings): AppSettings
    fun resetToDefaults()
}

/**
 * UI-independent SharedPreferences-backed store for language, appearance, and sound preferences.
 */
class SharedPreferencesSettingsRepository(
    private val prefs: SharedPreferences,
) : SettingsRepository {

    constructor(
        context: Context,
        prefsName: String = DEFAULT_PREFS_NAME,
    ) : this(context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE))

    override fun getSettings(): AppSettings = AppSettings(
        language = getLanguage(),
        appearance = getAppearance(),
        soundEffectsEnabled = isSoundEffectsEnabled(),
        hapticsEnabled = isHapticsEnabled(),
    )

    override fun getLanguage(): AppLanguage =
        AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, null)) ?: AppSettings.DEFAULT_LANGUAGE

    override fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
    }

    override fun getAppearance(): AppearanceMode =
        AppearanceMode.fromStorage(prefs.getString(KEY_APPEARANCE, null)) ?: AppSettings.DEFAULT_APPEARANCE

    override fun setAppearance(appearance: AppearanceMode) {
        prefs.edit().putString(KEY_APPEARANCE, appearance.storageValue).apply()
    }

    override fun isSoundEffectsEnabled(): Boolean =
        prefs.getBoolean(KEY_SOUND_EFFECTS, AppSettings.DEFAULT_SOUND_EFFECTS_ENABLED)

    override fun setSoundEffectsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND_EFFECTS, enabled).apply()
    }

    override fun isHapticsEnabled(): Boolean =
        prefs.getBoolean(KEY_HAPTICS, AppSettings.DEFAULT_HAPTICS_ENABLED)

    override fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
    }

    override fun updateSettings(transform: (AppSettings) -> AppSettings): AppSettings {
        val next = transform(getSettings())
        prefs.edit()
            .putString(KEY_LANGUAGE, next.language.code)
            .putString(KEY_APPEARANCE, next.appearance.storageValue)
            .putBoolean(KEY_SOUND_EFFECTS, next.soundEffectsEnabled)
            .putBoolean(KEY_HAPTICS, next.hapticsEnabled)
            .apply()
        return next
    }

    override fun resetToDefaults() {
        prefs.edit()
            .remove(KEY_LANGUAGE)
            .remove(KEY_APPEARANCE)
            .remove(KEY_SOUND_EFFECTS)
            .remove(KEY_HAPTICS)
            .apply()
    }

    companion object {
        const val DEFAULT_PREFS_NAME = "jma3a_academic_settings"
        const val KEY_LANGUAGE = "language"
        const val KEY_APPEARANCE = "appearance"
        const val KEY_SOUND_EFFECTS = "sound_effects_enabled"
        const val KEY_HAPTICS = "haptics_enabled"
    }
}
