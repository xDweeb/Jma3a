package com.xdweb.jma3a.academic.ui

import android.os.Looper
import android.content.res.Configuration
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.isVisible
import androidx.lifecycle.ViewModelProvider
import com.xdweb.jma3a.academic.MainActivity
import com.xdweb.jma3a.academic.R
import com.xdweb.jma3a.academic.data.AppLanguage
import com.xdweb.jma3a.academic.data.OfflineWordContentRepository
import com.xdweb.jma3a.academic.data.SharedPreferencesSettingsRepository
import com.xdweb.jma3a.academic.data.SqliteGameHistoryRepository
import com.xdweb.jma3a.academic.data.SqlitePlayerRepository
import com.xdweb.jma3a.academic.game.RoundPhase
import com.xdweb.jma3a.academic.game.PlayStyle
import com.xdweb.jma3a.academic.integration.CoreGameBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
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
        assertEquals(0, round.state.revealIndex)
        assertFalse(round.state.currentRevealVisible)
        assertEquals(
            activity.getString(R.string.reveal_prompt),
            activity.findViewById<TextView>(R.id.gameText).text.toString(),
        )
        activity.findViewById<View>(R.id.gameAction).performClick()
        assertEquals(0, round.state.revealIndex)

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
        assertTrue((targets.getChildAt(0) as RadioButton).isChecked)

        // A repeated confirm must not submit another vote or skip the next voter.
        confirmButton.performClick()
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

    @Test
    fun discussionSeparatesQuestionPairAndLabelsBothStyles() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val model = prepareReadyModel(activity)
        startThreePlayerClassicRound(
            activity,
            playerNames = listOf("LongQuestionAsker", "LongQuestionTarget", "ThirdPlayer"),
        )
        val round = model.session!!.activeRound!!
        repeat(3) {
            activity.findViewById<View>(R.id.gameAction).performClick()
            activity.findViewById<View>(R.id.gameAction).performClick()
        }
        assertEquals(RoundPhase.DISCUSSION, round.state.phase)
        val binding = com.xdweb.jma3a.academic.databinding.ScreenGameBinding.bind(
            activity.findViewById<android.view.ViewGroup>(R.id.content).getChildAt(0),
        )
        val initialPair = checkNotNull(round.state.questionPair)
        assertTrue(binding.discussionPairCard.isVisible)
        assertEquals(initialPair.asker, binding.discussionAsker.text.toString())
        assertEquals(initialPair.target, binding.discussionTarget.text.toString())
        assertEquals(activity.getString(R.string.questions), binding.gameBadge.text.toString())

        binding.gameSecondary.performClick()
        val nextPair = checkNotNull(round.state.questionPair)
        assertEquals(nextPair.asker, binding.discussionAsker.text.toString())
        assertEquals(nextPair.target, binding.discussionTarget.text.toString())

        activity.findViewById<View>(R.id.gameAction).performClick()
        assertEquals(RoundPhase.VOTING, round.state.phase)
        assertFalse(
            com.xdweb.jma3a.academic.databinding.ScreenGameBinding.bind(
                (activity.findViewById<View>(R.id.content) as android.view.ViewGroup).getChildAt(0),
            ).discussionPairCard.isVisible,
        )
        controller.pause().stop().destroy()

        val oneWordController = Robolectric.buildActivity(MainActivity::class.java).setup()
        val oneWordActivity = oneWordController.get()
        val oneWordModel = prepareReadyModel(oneWordActivity)
        startThreePlayerClassicRound(oneWordActivity, oneWord = true)
        val oneWordRound = oneWordModel.session!!.activeRound!!
        repeat(3) {
            oneWordActivity.findViewById<View>(R.id.gameAction).performClick()
            oneWordActivity.findViewById<View>(R.id.gameAction).performClick()
        }
        val oneWordBinding = com.xdweb.jma3a.academic.databinding.ScreenGameBinding.bind(
            (oneWordActivity.findViewById<View>(R.id.content) as android.view.ViewGroup).getChildAt(0),
        )
        assertEquals(RoundPhase.DISCUSSION, oneWordRound.state.phase)
        assertNull(oneWordRound.state.questionPair)
        assertEquals(oneWordActivity.getString(R.string.one_word), oneWordBinding.gameBadge.text.toString())
        assertFalse(oneWordBinding.discussionPairCard.isVisible)
        assertTrue(oneWordBinding.gameText.text.contains(oneWordActivity.getString(R.string.hint_order)))
        oneWordController.pause().stop().destroy()
    }

    @Test
    fun mrWhiteInputAndResultActionsRemainUsableAndReplayKeepsScore() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val model = prepareReadyModel(activity)
        val names = listOf("Amal", "Bela", "Cem", "Dara")
        val revealedWords = mutableListOf<String>()

        activity.findViewById<View>(R.id.play).performClick()
        names.forEach { name ->
            activity.findViewById<EditText>(R.id.nameInput).setText(name)
            activity.findViewById<View>(R.id.add).performClick()
        }
        activity.findViewById<View>(R.id.chooseMode).performClick()
        activity.findViewById<View>(R.id.undercover).performClick()
        activity.findViewById<View>(R.id.mrWhite).performClick()
        val modeContainer = activity.findViewById<android.view.ViewGroup>(R.id.content)
        val modeColumn = (modeContainer.getChildAt(0) as android.view.ViewGroup).getChildAt(0) as android.view.ViewGroup
        modeColumn.getChildAt(modeColumn.childCount - 1).performClick()
        repeat(4) { activity.findViewById<View>(R.id.gameAction).performClick() }

        val round = model.session!!.activeRound!!
        var mrWhite: String? = null
        repeat(names.size) {
            activity.findViewById<View>(R.id.gameAction).performClick()
            val text = activity.findViewById<TextView>(R.id.gameText).text.toString()
            if (text == activity.getString(R.string.white_message)) {
                mrWhite = round.state.currentPlayer
            } else {
                revealedWords += text
            }
            activity.findViewById<View>(R.id.gameAction).performClick()
        }
        val whitePlayer = checkNotNull(mrWhite)
        assertEquals(RoundPhase.DISCUSSION, round.state.phase)
        activity.findViewById<View>(R.id.gameAction).performClick()
        repeat(names.size) {
            val voter = checkNotNull(round.state.nextVoter)
            activity.findViewById<View>(R.id.gameAction).performClick()
            val choices = activity.findViewById<RadioGroup>(R.id.targets)
            val selected = (0 until choices.childCount)
                .map { choices.getChildAt(it) as RadioButton }
                .single { it.text.toString() == if (voter == whitePlayer) names.first { it != whitePlayer } else whitePlayer }
            selected.performClick()
            activity.findViewById<View>(R.id.gameAction).performClick()
        }

        assertEquals(RoundPhase.MR_WHITE_GUESS, round.state.phase)
        val guess = activity.findViewById<EditText>(R.id.guess)
        val confirm = activity.findViewById<View>(R.id.gameAction)
        assertTrue(guess.isVisible)
        assertFalse(confirm.isEnabled)
        val normalWord = revealedWords.groupingBy { it }.eachCount().maxBy { it.value }.key
        guess.setText(normalWord)
        assertTrue(confirm.isEnabled)
        confirm.performClick()

        assertEquals(RoundPhase.COMPLETE, round.state.phase)
        assertEquals(activity.getString(R.string.hidden_win), activity.findViewById<TextView>(R.id.gameTitle).text)
        val resultBinding = com.xdweb.jma3a.academic.databinding.ScreenGameBinding.bind(
            (activity.findViewById<View>(R.id.content) as android.view.ViewGroup).getChildAt(0),
        )
        assertEquals(names.size, resultBinding.targets.childCount)
        assertTrue(resultBinding.gameText.text.contains(activity.getString(R.string.result_words)))

        val score = checkNotNull(model.session).score
        assertTrue(score.hidden > 0)
        activity.findViewById<View>(R.id.gameAction).performClick()
        assertEquals(RoundPhase.REVEAL, model.session!!.activeRound!!.state.phase)
        assertEquals(score, model.session!!.score)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        controller.pause().stop().destroy()
    }

    @Test
    @Config(sdk = [28], qualifiers = "w320dp-h640dp")
    fun compactArabicLayoutAtLargeFontScaleKeepsGameplayControlsScrollable() {
        val context = RuntimeEnvironment.getApplication()
        val settings = SharedPreferencesSettingsRepository(context)
        settings.resetToDefaults()
        settings.setLanguage(AppLanguage.AR)
        AppCompatDelegate.setApplicationLocales(androidx.core.os.LocaleListCompat.forLanguageTags("ar"))
        val configuration = Configuration(context.resources.configuration).apply { fontScale = 1.5f }
        context.resources.updateConfiguration(configuration, context.resources.displayMetrics)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val model = prepareReadyModel(activity)
        startThreePlayerClassicRound(
            activity,
            playerNames = listOf(
                "اسملاعبطويلجداواحد",
                "اسملاعبطويلجداثاني",
                "اسملاعبطويلجداثالث",
            ),
        )
        val round = model.session!!.activeRound!!
        repeat(3) {
            activity.findViewById<View>(R.id.gameAction).performClick()
            activity.findViewById<View>(R.id.gameAction).performClick()
        }

        val binding = com.xdweb.jma3a.academic.databinding.ScreenGameBinding.bind(
            activity.findViewById<android.view.ViewGroup>(R.id.content).getChildAt(0),
        )
        val widthPx = (320 * activity.resources.displayMetrics.density).toInt()
        val heightPx = (640 * activity.resources.displayMetrics.density).toInt()
        binding.root.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY),
        )
        binding.root.layout(0, 0, widthPx, heightPx)

        assertEquals(RoundPhase.DISCUSSION, round.state.phase)
        assertEquals(1.5f, activity.resources.configuration.fontScale, 0f)
        assertEquals(View.LAYOUT_DIRECTION_RTL, binding.root.layoutDirection)
        assertTrue(binding.root.getChildAt(0).height >= binding.root.height)
        assertTrue(binding.gameAction.bottom <= binding.root.getChildAt(0).height)
        assertTrue(binding.gameAction.measuredHeight >= (56 * activity.resources.displayMetrics.density).toInt())
        assertTrue(binding.discussionPairCard.isVisible)
        assertEquals("←", binding.discussionArrow.text.toString())
        controller.pause().stop().destroy()

        settings.resetToDefaults()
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

    private fun startThreePlayerClassicRound(
        activity: MainActivity,
        oneWord: Boolean = false,
        playerNames: List<String> = listOf("Ari", "Bela", "Cem"),
    ) {
        activity.findViewById<View>(R.id.play).performClick()
        for (name in playerNames) {
            activity.findViewById<EditText>(R.id.nameInput).setText(name)
            activity.findViewById<View>(R.id.add).performClick()
        }
        activity.findViewById<View>(R.id.chooseMode).performClick()
        val modeContainer = activity.findViewById<android.widget.FrameLayout>(R.id.content)
        val modeColumn = (modeContainer.getChildAt(0) as android.view.ViewGroup).getChildAt(0) as android.view.ViewGroup
        modeColumn.getChildAt(modeColumn.childCount - 1).performClick()
        if (oneWord) {
            activity.findViewById<RadioGroup>(R.id.targets).getChildAt(1).performClick()
        }
        repeat(4) { activity.findViewById<View>(R.id.gameAction).performClick() }
    }
}
