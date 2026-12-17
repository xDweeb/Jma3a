package com.xdweb.jma3a.academic

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.RadioGroup
import android.os.Looper
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.RecyclerView
import androidx.lifecycle.ViewModelProvider
import com.xdweb.jma3a.academic.data.OfflineWordContentRepository
import com.xdweb.jma3a.academic.data.SharedPreferencesSettingsRepository
import com.xdweb.jma3a.academic.data.SqliteGameHistoryRepository
import com.xdweb.jma3a.academic.data.SqlitePlayerRepository
import com.xdweb.jma3a.academic.data.AppLanguage
import com.xdweb.jma3a.academic.data.AppearanceMode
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
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.*
import kotlinx.coroutines.CompletableDeferred

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@Config(sdk = [28])
class GameplayFlowTest {
    @Test fun darkArabicSettingsKeepIndependentSelectionsAndRtlLayout() {
        val settings = SharedPreferencesSettingsRepository(RuntimeEnvironment.getApplication())
        settings.resetToDefaults()
        settings.setLanguage(AppLanguage.AR)
        settings.setAppearance(AppearanceMode.DARK)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertEquals(
            android.content.res.Configuration.UI_MODE_NIGHT_YES,
            activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK,
        )
        assertEquals(View.LAYOUT_DIRECTION_RTL, activity.findViewById<View>(R.id.root).layoutDirection)

        activity.findViewById<View>(R.id.settingsButton).performClick()
        val sections = activity.findViewById<RadioGroup>(R.id.targets)
        val languages = sections.getChildAt(1) as RadioGroup
        val appearances = sections.getChildAt(3) as RadioGroup
        assertNotEquals(View.NO_ID, languages.checkedRadioButtonId)
        assertNotEquals(View.NO_ID, appearances.checkedRadioButtonId)
        assertEquals(
            activity.getString(R.string.theme_dark),
            appearances.findViewById<android.widget.RadioButton>(appearances.checkedRadioButtonId).text,
        )

        controller.pause().stop().destroy()
        settings.resetToDefaults()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setApplicationLocales(androidx.core.os.LocaleListCompat.getEmptyLocaleList())
    }

    @Test fun longPlayerNamesRenderInBrandedPlayerRows() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val longName = "Player-" + "L".repeat(72)
        val recycler = RecyclerView(activity)
        recycler.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(activity)
        val adapter = PlayerAdapter {}
        adapter.submitList(listOf(longName))
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        recycler.adapter = adapter
        val holder = adapter.onCreateViewHolder(recycler, 0)
        adapter.onBindViewHolder(holder, 0)

        assertEquals(longName, holder.itemView.findViewById<TextView>(R.id.name).text)
        assertEquals("P", holder.itemView.findViewById<TextView>(R.id.avatarBadge).text)
        assertEquals(2, holder.itemView.findViewById<TextView>(R.id.name).maxLines)
        assertTrue(holder.itemView.findViewById<View>(R.id.remove).contentDescription.toString().contains(longName))
    }

    @Test fun offlineContentLoadIsSharedAcrossRepeatedRequests() {
        val state = GameplayState()
        val content = OfflineWordContentRepository.fromAssets(RuntimeEnvironment.getApplication())
        val gate = CompletableDeferred<Unit>()
        val first = state.loadContentIfNeeded {
            gate.await()
            content
        }
        val second = state.loadContentIfNeeded {
            error("A second Activity must reuse the in-flight content load")
        }

        assertSame(first, second)
        assertTrue(state.contentLoading)
        gate.complete(Unit)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertNotNull(state.bridge)
        assertFalse(state.contentLoading)
    }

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
            // Choose Questions and preserve the category-list scroll while selecting categories.
            activity.findViewById<View>(R.id.gameAction).performClick()
            if (mode == GameMode.CLASSIC) {
                val scroll = activity.findViewById<FrameLayout>(R.id.content).getChildAt(0) as NestedScrollView
                val width = View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY)
                val height = View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY)
                scroll.measure(width, height)
                scroll.layout(0, 0, 360, 600)
                scroll.scrollTo(0, 10_000)
                val beforeSelection = scroll.scrollY
                assertTrue(beforeSelection > 0)
                val categoryGroup = activity.findViewById<RadioGroup>(R.id.targets)
                categoryGroup.getChildAt(categoryGroup.childCount - 1).performClick()
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                val restored = activity.findViewById<FrameLayout>(R.id.content).getChildAt(0) as NestedScrollView
                assertTrue("Category picker should retain its scroll position", restored.scrollY > 0)
                val updatedGroup = activity.findViewById<RadioGroup>(R.id.targets)
                updatedGroup.getChildAt(updatedGroup.childCount - 2).performClick()
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                assertEquals(2, model.options.selectedCategories.size)
            }
            // Categories, outsider count, summary/start.
            repeat(3) { activity.findViewById<View>(R.id.gameAction).performClick() }
            val active = model.session!!.activeRound!!
            if (mode == GameMode.CLASSIC) {
                val firstPlayer = active.state.currentPlayer
                activity.findViewById<View>(R.id.gameAction).performClick()
                assertTrue(activity.findViewById<TextView>(R.id.gameText).text.isNotBlank())
                controller.pause().stop().start().resume()
                assertEquals(firstPlayer, active.state.currentPlayer)
                assertEquals(
                    activity.getString(R.string.reveal_prompt),
                    activity.findViewById<TextView>(R.id.gameText).text.toString(),
                )
            }
            repeat(3) {
                assertEquals(
                    activity.getString(R.string.reveal_prompt),
                    activity.findViewById<TextView>(R.id.gameText).text.toString(),
                )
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
            assertTrue(controller.get().findViewById<TextView>(R.id.gameText).text.isNotBlank())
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
