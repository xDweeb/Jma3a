package com.xdweb.jma3a.academic

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.RadioGroup
import androidx.lifecycle.ViewModelProvider
import com.xdweb.jma3a.academic.data.OfflineWordContentRepository
import com.xdweb.jma3a.academic.data.SharedPreferencesSettingsRepository
import com.xdweb.jma3a.academic.data.SqliteGameHistoryRepository
import com.xdweb.jma3a.academic.data.SqlitePlayerRepository
import com.xdweb.jma3a.academic.integration.CoreGameBridge
import com.xdweb.jma3a.academic.game.*
import com.xdweb.jma3a.academic.setup.*
import com.xdweb.jma3a.academic.ui.GameplayState
import com.xdweb.jma3a.academic.ui.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@Config(sdk = [28])
class GameplayFlowTest {
    @Test fun classicAndUndercoverCompleteThroughPrivateScreens() {
        for (mode in GameMode.entries) {
            val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
            val activity = controller.get()
            val model = ViewModelProvider(activity)[GameplayState::class.java]
            val content = OfflineWordContentRepository.fromAssets(activity)
            assertEquals(18, content.getCategories().size)
            val settings = SharedPreferencesSettingsRepository(activity)
            model.contentRepository = content
            model.historyRepository = SqliteGameHistoryRepository(activity)
            model.settingsRepository = settings
            model.playerRepository = SqlitePlayerRepository(activity)
            model.bridge = CoreGameBridge(content, model.historyRepository, settings)
            model.rosterHydrated = true
            val activityOptions = model.options
            activity.findViewById<View>(R.id.play).performClick()
            for (name in listOf("A", "B", "C")) {
                activity.findViewById<android.widget.EditText>(R.id.nameInput).setText(name)
                activity.findViewById<View>(R.id.add).performClick()
            }
            activity.findViewById<View>(R.id.chooseMode).performClick()
            if (mode == GameMode.UNDERCOVER) activity.findViewById<View>(R.id.undercover).performClick()
            val modeContainer = activity.findViewById<android.widget.FrameLayout>(R.id.content)
            val modeScroll = modeContainer.getChildAt(0) as android.view.ViewGroup
            val modeColumn = modeScroll.getChildAt(0) as android.view.ViewGroup
            modeColumn.getChildAt(modeColumn.childCount - 1).performClick()
            // Choose Questions, Global categories, one outsider, and start.
            repeat(4) { activity.findViewById<View>(R.id.gameAction).performClick() }
            val active = model.session!!.activeRound!!
            repeat(3) {
                assertEquals("", activity.findViewById<TextView>(R.id.gameText).text.toString())
                activity.findViewById<View>(R.id.gameAction).performClick()
                assertTrue(activity.findViewById<TextView>(R.id.gameText).text.isNotBlank())
                activity.findViewById<View>(R.id.gameAction).performClick()
            }
            assertEquals(RoundPhase.DISCUSSION, active.state.phase)
            assertNotNull(active.state.questionPair)
            activity.findViewById<View>(R.id.gameAction).performClick()
            repeat(3) {
                val voter = active.state.nextVoter!!
                activity.findViewById<View>(R.id.gameAction).performClick()
                val targets = activity.findViewById<RadioGroup>(R.id.targets)
                assertEquals(2, targets.childCount)
                for (i in 0 until targets.childCount)
                    assertNotEquals(voter, (targets.getChildAt(i) as TextView).text.toString())
                assertFalse(activity.findViewById<View>(R.id.gameAction).isEnabled)
                targets.getChildAt(0).performClick()
                activity.findViewById<View>(R.id.gameAction).performClick()
            }
            assertEquals(RoundPhase.COMPLETE, active.state.phase)
            val score = model.session!!.score
            activity.findViewById<View>(R.id.gameAction).performClick()
            assertEquals(score, model.session!!.score)
            controller.recreate()
            assertEquals("", controller.get().findViewById<TextView>(R.id.gameText).text.toString())
            controller.pause().stop().destroy()
            model.options = activityOptions
        }
    }

    @Test fun undercoverMrWhiteOneWordRoundCanGuessAndFinish() {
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
        for (name in listOf("A", "B", "C", "D")) {
            activity.findViewById<android.widget.EditText>(R.id.nameInput).setText(name)
            activity.findViewById<View>(R.id.add).performClick()
        }
        activity.findViewById<View>(R.id.chooseMode).performClick()
        activity.findViewById<View>(R.id.undercover).performClick()
        activity.findViewById<View>(R.id.mrWhite).performClick()
        val modeContainer = activity.findViewById<android.widget.FrameLayout>(R.id.content)
        val modeColumn = (modeContainer.getChildAt(0) as android.view.ViewGroup).getChildAt(0) as android.view.ViewGroup
        modeColumn.getChildAt(modeColumn.childCount - 1).performClick()

        // Select the one-word style, leave Global selected, and start.
        val styleChoices = activity.findViewById<android.widget.LinearLayout>(R.id.targets)
        (styleChoices.getChildAt(1) as View).performClick()
        repeat(4) { activity.findViewById<View>(R.id.gameAction).performClick() }

        val round = model.session!!.activeRound!!
        var mrWhite: String? = null
        val revealedWords = mutableListOf<String>()
        repeat(4) {
            activity.findViewById<View>(R.id.gameAction).performClick()
            val revealed = activity.findViewById<TextView>(R.id.gameText).text.toString()
            if (revealed == activity.getString(R.string.white_message)) {
                mrWhite = round.state.currentPlayer
            } else {
                revealedWords += revealed
            }
            activity.findViewById<View>(R.id.gameAction).performClick()
        }
        assertNotNull(mrWhite)
        assertEquals(RoundPhase.DISCUSSION, round.state.phase)
        assertNull(round.state.questionPair)
        activity.findViewById<View>(R.id.gameAction).performClick()
        repeat(4) {
            val voter = round.state.nextVoter!!
            activity.findViewById<View>(R.id.gameAction).performClick()
            val choices = activity.findViewById<RadioGroup>(R.id.targets)
            for (index in 0 until choices.childCount) {
                val choice = choices.getChildAt(index) as android.widget.RadioButton
                if (voter != mrWhite && choice.text == mrWhite) choice.performClick()
                else if (voter == mrWhite && choice.text != mrWhite) choice.performClick()
            }
            activity.findViewById<View>(R.id.gameAction).performClick()
        }
        assertEquals(RoundPhase.MR_WHITE_GUESS, round.state.phase)
        val normalWord = revealedWords.groupingBy { it }.eachCount().maxBy { it.value }.key
        activity.findViewById<android.widget.EditText>(R.id.guess).setText(normalWord)
        activity.findViewById<View>(R.id.gameAction).performClick()

        assertEquals(RoundPhase.COMPLETE, round.state.phase)
        assertEquals(ResultReason.MR_WHITE_CORRECT, round.state.outcome?.reason)
        assertEquals(WinningSide.HIDDEN, round.state.outcome?.winner)
        controller.pause().stop().destroy()
    }
}
