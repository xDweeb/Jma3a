package com.xdweb.jma3a.academic.ui

import android.content.Context
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.materialswitch.MaterialSwitch
import com.xdweb.jma3a.academic.MainActivity
import com.xdweb.jma3a.academic.R
import com.xdweb.jma3a.academic.data.SharedPreferencesSettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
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
class SoundAndHapticsTest {

    @Test
    fun soundManagerRespectsMutedPreferenceAndReleasesBackend() {
        val context: Context = RuntimeEnvironment.getApplication()
        val settings = SharedPreferencesSettingsRepository(context, "sound_test_${System.nanoTime()}")
        val fakeBackend = RecordingSoundBackend()
        val manager = GameSoundManager(settings, fakeBackend)

        assertTrue(manager.isSoundEnabled())
        assertTrue(manager.play(GameSound.REVEAL))
        assertEquals(1, fakeBackend.preloads)
        assertEquals(listOf(GameSound.REVEAL), fakeBackend.played)

        settings.setSoundEffectsEnabled(false)
        assertFalse(manager.isSoundEnabled())
        assertFalse(manager.play(GameSound.VICTORY))
        assertEquals(listOf(GameSound.REVEAL), fakeBackend.played)

        settings.setSoundEffectsEnabled(true)
        assertTrue(manager.play(GameSound.MR_WHITE))
        assertEquals(listOf(GameSound.REVEAL, GameSound.MR_WHITE), fakeBackend.played)

        manager.release()
        assertTrue(fakeBackend.released)
    }

    @Test
    fun hapticsRespectPreferenceAndApiLevelConstants() {
        val context: Context = RuntimeEnvironment.getApplication()
        val settings = SharedPreferencesSettingsRepository(context, "haptics_test_${System.nanoTime()}")
        val view = View(context)
        val recordedConstants = mutableListOf<Int>()

        val hapticsApi30 = GameHaptics(
            settingsRepository = settings,
            sdkVersionProvider = { Build.VERSION_CODES.R },
            dispatcher = HapticDispatcher { _, constant ->
                recordedConstants.add(constant)
                true
            },
        )

        assertTrue(hapticsApi30.perform(view, HapticCue.SELECT))
        assertTrue(hapticsApi30.perform(view, HapticCue.CONFIRM))
        assertTrue(hapticsApi30.perform(view, HapticCue.REVEAL))
        assertEquals(
            listOf(
                HapticFeedbackConstants.CLOCK_TICK,
                HapticFeedbackConstants.CONTEXT_CLICK,
                HapticFeedbackConstants.CONFIRM,
            ),
            recordedConstants,
        )

        val hapticsApi23 = GameHaptics(
            settingsRepository = settings,
            sdkVersionProvider = { Build.VERSION_CODES.M },
            dispatcher = HapticDispatcher { _, constant ->
                recordedConstants.add(constant)
                true
            },
        )
        recordedConstants.clear()
        assertTrue(hapticsApi23.perform(view, HapticCue.REVEAL))
        assertEquals(listOf(HapticFeedbackConstants.CONTEXT_CLICK), recordedConstants)

        settings.setHapticsEnabled(false)
        recordedConstants.clear()
        assertFalse(hapticsApi30.perform(view, HapticCue.OUTCOME))
        assertTrue(recordedConstants.isEmpty())
    }

    @Test
    fun settingsSwitchesPersistSoundAndHapticsPreferences() {
        val context: Context = RuntimeEnvironment.getApplication()
        val settings = SharedPreferencesSettingsRepository(context)
        settings.resetToDefaults()

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.findViewById<View>(R.id.settingsButton).performClick()

        val soundSwitch = activity.findViewById<MaterialSwitch>(R.id.soundEffectsSwitch)
        val hapticsSwitch = activity.findViewById<MaterialSwitch>(R.id.hapticsSwitch)
        assertTrue(soundSwitch.isChecked)
        assertTrue(hapticsSwitch.isChecked)

        soundSwitch.performClick()
        hapticsSwitch.performClick()
        assertFalse(settings.isSoundEffectsEnabled())
        assertFalse(settings.isHapticsEnabled())

        controller.recreate()
        assertFalse(controller.get().findViewById<MaterialSwitch>(R.id.soundEffectsSwitch).isChecked)
        assertFalse(controller.get().findViewById<MaterialSwitch>(R.id.hapticsSwitch).isChecked)

        controller.pause().stop().destroy()
        settings.resetToDefaults()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setApplicationLocales(androidx.core.os.LocaleListCompat.getEmptyLocaleList())
    }

    private class RecordingSoundBackend : SoundBackend {
        var preloads = 0
        var released = false
        val played = mutableListOf<GameSound>()

        override fun preload() {
            preloads += 1
        }

        override fun play(sound: GameSound): Boolean {
            played.add(sound)
            return true
        }

        override fun release() {
            released = true
        }
    }
}
