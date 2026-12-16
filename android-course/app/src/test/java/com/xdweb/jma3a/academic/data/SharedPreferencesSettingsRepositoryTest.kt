package com.xdweb.jma3a.academic.data

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@Config(sdk = [28])
class SharedPreferencesSettingsRepositoryTest {

    @Test
    fun defaultsAndPersistenceAcrossInstances() {
        val context: Context = RuntimeEnvironment.getApplication()
        val prefsName = "test_settings_${System.nanoTime()}"
        val writer = SharedPreferencesSettingsRepository(context, prefsName)

        assertEquals(AppLanguage.AR, writer.getLanguage())
        assertEquals(AppearanceMode.SYSTEM, writer.getAppearance())
        assertTrue(writer.isSoundEffectsEnabled())

        writer.setLanguage(AppLanguage.FR)
        writer.setAppearance(AppearanceMode.DARK)
        writer.setSoundEffectsEnabled(false)

        val reader = SharedPreferencesSettingsRepository(context, prefsName)
        assertEquals(
            AppSettings(
                language = AppLanguage.FR,
                appearance = AppearanceMode.DARK,
                soundEffectsEnabled = false,
            ),
            reader.getSettings(),
        )

        val updated = reader.updateSettings { current ->
            current.copy(language = AppLanguage.IT, appearance = AppearanceMode.LIGHT)
        }
        assertEquals(AppLanguage.IT, updated.language)
        assertEquals(AppearanceMode.LIGHT, updated.appearance)
        assertFalse(updated.soundEffectsEnabled)

        reader.resetToDefaults()
        assertEquals(AppSettings(), writer.getSettings())
    }

    @Test
    fun unknownStoredValuesFallBackSafelyToDefaults() {
        val context: Context = RuntimeEnvironment.getApplication()
        val prefsName = "test_corrupt_settings_${System.nanoTime()}"
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            .edit()
            .putString(SharedPreferencesSettingsRepository.KEY_LANGUAGE, "xx")
            .putString(SharedPreferencesSettingsRepository.KEY_APPEARANCE, "neon")
            .apply()

        val repo = SharedPreferencesSettingsRepository(context, prefsName)
        assertEquals(AppLanguage.AR, repo.getLanguage())
        assertEquals(AppearanceMode.SYSTEM, repo.getAppearance())
        assertTrue(repo.isSoundEffectsEnabled())
    }
}
