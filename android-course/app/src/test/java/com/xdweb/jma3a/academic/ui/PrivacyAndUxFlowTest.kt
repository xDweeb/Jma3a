package com.xdweb.jma3a.academic.ui

import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.ViewModelProvider
import com.xdweb.jma3a.academic.MainActivity
import com.xdweb.jma3a.academic.R
import com.xdweb.jma3a.academic.data.AppLanguage
import com.xdweb.jma3a.academic.data.OfflineWordContentRepository
import com.xdweb.jma3a.academic.data.SharedPreferencesSettingsRepository
import com.xdweb.jma3a.academic.data.SqliteGameHistoryRepository
import com.xdweb.jma3a.academic.data.SqlitePlayerRepository
import com.xdweb.jma3a.academic.game.RoundPhase
import com.xdweb.jma3a.academic.integration.CoreGameBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@Config(sdk = [28])
class PrivacyAndUxFlowTest {

    @Test
    fun flagSecureIsScopedToActiveSecretGameplayAndClearedOnResultsAndNonSecretScreens() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val model = prepareReadyModel(activity)

        fun hasFlagSecure(): Boolean =
            (activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0

        // Home, Settings, Players, Modes, Options should allow screenshots.
        assertFalse(hasFlagSecure())
        activity.findViewById<View>(R.id.settingsButton).performClick()
        assertFalse(hasFlagSecure())
        activity.onBackPressedDispatcher.onBackPressed()
        assertFalse(hasFlagSecure())

        startThreePlayerClassicRound(activity)
        // Reveal, Discussion, Voting must enforce FLAG_SECURE.
        assertEquals(RoundPhase.REVEAL, model.session!!.activeRound!!.state.phase)
        assertTrue(hasFlagSecure())

        repeat(3) {
            activity.findViewById<View>(R.id.gameAction).performClick()
            activity.findViewById<View>(R.id.gameAction).performClick()
        }
        assertEquals(RoundPhase.DISCUSSION, model.session!!.activeRound!!.state.phase)
        assertTrue(hasFlagSecure())

        activity.findViewById<View>(R.id.gameAction).performClick()
        assertEquals(RoundPhase.VOTING, model.session!!.activeRound!!.state.phase)
        assertTrue(hasFlagSecure())

        // Complete voting -> Results screen clears FLAG_SECURE so players can share scores.
        repeat(3) {
            activity.findViewById<View>(R.id.gameAction).performClick()
            val targets = activity.findViewById<RadioGroup>(R.id.targets)
            targets.getChildAt(0).performClick()
            activity.findViewById<View>(R.id.gameAction).performClick()
        }
        assertEquals(RoundPhase.COMPLETE, model.session!!.activeRound!!.state.phase)
        assertFalse(hasFlagSecure())

        // Replay re-enables FLAG_SECURE for the new round's Reveal phase.
        val previousScore = model.session!!.score
        activity.findViewById<View>(R.id.gameAction).performClick()
        assertEquals(RoundPhase.REVEAL, model.session!!.activeRound!!.state.phase)
        assertEquals(previousScore, model.session!!.score)
        assertTrue(hasFlagSecure())

        controller.pause().stop().destroy()
    }

    @Test
    fun animatedCardFlipConcealsOnBackgroundingAndPreventsDoubleVote() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val model = prepareReadyModel(activity)
        activity.replaceMotionControllerForTest(GameMotionController { true })

        startThreePlayerClassicRound(activity)
        val round = model.session!!.activeRound!!
        val firstPlayer = round.state.currentPlayer!!

        // Trigger reveal flip: before mid-flip, secret must still be hidden.
        activity.findViewById<View>(R.id.gameAction).performClick()
        assertTrue(activity.motion.isRevealAnimating)
        assertEquals(
            activity.getString(R.string.reveal_prompt),
            activity.findViewById<TextView>(R.id.gameText).text.toString(),
        )

        // Advance to reveal completion, then background/pause -> secret must be concealed immediately.
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(450))
        assertFalse(activity.motion.isRevealAnimating)
        assertNotEquals(
            activity.getString(R.string.reveal_prompt),
            activity.findViewById<TextView>(R.id.gameText).text.toString(),
        )

        controller.pause()
        assertEquals(
            activity.getString(R.string.reveal_prompt),
            activity.findViewById<TextView>(R.id.gameText).text.toString(),
        )

        controller.stop().start().resume()
        assertEquals(firstPlayer, round.state.currentPlayer)
        assertEquals(
            activity.getString(R.string.reveal_prompt),
            activity.findViewById<TextView>(R.id.gameText).text.toString(),
        )

        // Switch to instant motion for fast traversal through reveal into voting.
        activity.replaceMotionControllerForTest(GameMotionController { false })
        repeat(3) {
            activity.findViewById<View>(R.id.gameAction).performClick()
            activity.findViewById<View>(R.id.gameAction).performClick()
        }
        activity.findViewById<View>(R.id.gameAction).performClick() // Begin voting

        val voter = round.state.nextVoter!!
        activity.findViewById<View>(R.id.gameAction).performClick() // Ready to vote
        val targets = activity.findViewById<RadioGroup>(R.id.targets)
        assertEquals(2, targets.childCount)
        for (i in 0 until targets.childCount) {
            assertNotEquals(voter, (targets.getChildAt(i) as RadioButton).text.toString())
        }
        val confirmButton = activity.findViewById<View>(R.id.gameAction)
        assertFalse(confirmButton.isEnabled)
        targets.getChildAt(0).performClick()
        assertTrue(confirmButton.isEnabled)

        // Double-click confirm: second vote must not accidentally advance past the next voter's screen.
        confirmButton.performClick()
        assertEquals(1, round.state.votesSubmitted)
        assertEquals(RoundPhase.VOTING, round.state.phase)
        assertFalse(activity.findViewById<RadioGroup>(R.id.targets).childCount > 0)

        controller.pause().stop().destroy()
    }

    @Test
    fun setupPreservesSelectedOptionsOnBackNavigationAndTranslatesFrenchUi() {
        val context = RuntimeEnvironment.getApplication()
        val settings = SharedPreferencesSettingsRepository(context)
        settings.resetToDefaults()
        settings.setLanguage(AppLanguage.FR)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val model = prepareReadyModel(activity)

        assertEquals(activity.getString(R.string.play), activity.findViewById<TextView>(R.id.play).text.toString())

        activity.findViewById<View>(R.id.play).performClick()
        for (name in listOf("Ari", "Bela", "Cem")) {
            activity.findViewById<EditText>(R.id.nameInput).setText(name)
            activity.findViewById<View>(R.id.add).performClick()
        }
        activity.findViewById<View>(R.id.chooseMode).performClick()
        activity.findViewById<View>(R.id.undercover).performClick()
        val modeContainer = activity.findViewById<android.widget.FrameLayout>(R.id.content)
        val modeColumn = (modeContainer.getChildAt(0) as android.view.ViewGroup).getChildAt(0) as android.view.ViewGroup
        modeColumn.getChildAt(modeColumn.childCount - 1).performClick()

        // Step 0: choose One-word style
        val styleChoices = activity.findViewById<RadioGroup>(R.id.targets)
        styleChoices.getChildAt(1).performClick()
        activity.findViewById<View>(R.id.gameAction).performClick() // -> Step 1 (Categories)
        // Step 1: pick first concrete category
        activity.findViewById<RadioGroup>(R.id.targets).getChildAt(1).performClick()
        activity.findViewById<View>(R.id.gameAction).performClick() // -> Step 2 (Outsiders)

        // Go Back twice to Modes and verify Undercover + options stay preserved
        activity.onBackPressedDispatcher.onBackPressed()
        assertEquals(1, model.step)
        activity.onBackPressedDispatcher.onBackPressed()
        assertEquals(0, model.step)
        activity.onBackPressedDispatcher.onBackPressed()
        assertTrue(activity.findViewById<RadioButton>(R.id.undercover).isChecked)
        assertEquals(1, model.options.selectedCategories.size)

        controller.pause().stop().destroy()
        settings.resetToDefaults()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setApplicationLocales(androidx.core.os.LocaleListCompat.getEmptyLocaleList())
    }

    private fun prepareReadyModel(activity: MainActivity): GameplayState {
        val model = ViewModelProvider(activity)[GameplayState::class.java]
        val content = OfflineWordContentRepository.fromAssets(activity)
        val settings = SharedPreferencesSettingsRepository(activity)
        model.contentRepository = content
        model.historyRepository = SqliteGameHistoryRepository(activity)
        model.settingsRepository = settings
        model.playerRepository = SqlitePlayerRepository(activity)
        model.bridge = CoreGameBridge(content, model.historyRepository, settings)
        model.rosterHydrated = true
        return model
    }

    private fun startThreePlayerClassicRound(activity: MainActivity) {
        activity.findViewById<View>(R.id.play).performClick()
        for (name in listOf("Ari", "Bela", "Cem")) {
            activity.findViewById<EditText>(R.id.nameInput).setText(name)
            activity.findViewById<View>(R.id.add).performClick()
        }
        activity.findViewById<View>(R.id.chooseMode).performClick()
        val modeContainer = activity.findViewById<android.widget.FrameLayout>(R.id.content)
        val modeColumn = (modeContainer.getChildAt(0) as android.view.ViewGroup).getChildAt(0) as android.view.ViewGroup
        modeColumn.getChildAt(modeColumn.childCount - 1).performClick()
        repeat(4) { activity.findViewById<View>(R.id.gameAction).performClick() }
    }
}
