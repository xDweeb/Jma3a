package com.xdweb.jma3a.academic.ui

import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import com.xdweb.jma3a.academic.MainActivity
import com.xdweb.jma3a.academic.R
import com.xdweb.jma3a.academic.data.OfflineWordContentRepository
import com.xdweb.jma3a.academic.data.SharedPreferencesSettingsRepository
import com.xdweb.jma3a.academic.data.SqliteGameHistoryRepository
import com.xdweb.jma3a.academic.data.SqlitePlayerRepository
import com.xdweb.jma3a.academic.integration.CoreGameBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@Config(sdk = [28], qualifiers = "w320dp-h640dp-xxhdpi")
class V04ResponsiveSetupRegressionTest {

    @Test
    fun compactViewportKeepsSetupActionsVisibleAndExclusiveOptionsExclusive() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val model = ViewModelProvider(activity)[GameplayState::class.java]
        val content = OfflineWordContentRepository.fromAssets(activity)
        val settings = SharedPreferencesSettingsRepository(activity)
        model.contentRepository = content
        model.historyRepository = SqliteGameHistoryRepository(activity)
        model.settingsRepository = settings
        model.playerRepository = SqlitePlayerRepository(activity)
        model.bridge = CoreGameBridge(content, model.historyRepository, settings)
        model.rosterHydrated = true

        activity.findViewById<View>(R.id.play).performClick()
        val continuePlayers = activity.findViewById<View>(R.id.chooseMode)
        assertTrue(continuePlayers.isShown)
        assertTrue(continuePlayers.minimumHeight >= dp(activity, 48))

        listOf("Ari", "Bela", "Cem").forEach { player ->
            activity.findViewById<EditText>(R.id.nameInput).setText(player)
            activity.findViewById<View>(R.id.add).performClick()
        }
        assertEquals(WesternDigits.formatPlayerRoster(activity, 3), activity.findViewById<TextView>(R.id.count).text.toString())
        continuePlayers.performClick()
        activity.findViewById<View>(R.id.continueModes).performClick()

        val choices = activity.findViewById<RadioGroup>(R.id.targets)
        assertEquals(2, choices.childCount)
        assertTrue(choices.getChildAt(0) is RadioButton)
        assertTrue(choices.getChildAt(1) is RadioButton)
        choices.getChildAt(1).performClick()
        assertTrue((choices.getChildAt(1) as RadioButton).isChecked)
        assertFalse((choices.getChildAt(0) as RadioButton).isChecked)

        activity.findViewById<View>(R.id.gameAction).performClick()
        val categoryChoices = activity.findViewById<RadioGroup>(R.id.targets)
        assertTrue(categoryChoices.getChildAt(0) is CheckBox)
        assertTrue(categoryChoices.getChildAt(1) is CheckBox)
        categoryChoices.getChildAt(1).performClick()
        categoryChoices.getChildAt(2).performClick()
        assertTrue((categoryChoices.getChildAt(1) as CheckBox).isChecked)
        assertTrue((categoryChoices.getChildAt(2) as CheckBox).isChecked)

        controller.pause().stop().destroy()
        settings.resetToDefaults()
    }

    private fun dp(activity: MainActivity, value: Int): Int =
        (value * activity.resources.displayMetrics.density).toInt()
}
