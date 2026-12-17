package com.xdweb.jma3a.academic.ui

import android.content.Context
import android.content.res.Configuration
import android.view.View
import android.widget.RadioGroup
import android.widget.TextView
import androidx.core.view.ViewCompat
import com.google.android.material.card.MaterialCardView
import com.xdweb.jma3a.academic.R
import com.xdweb.jma3a.academic.data.AppLanguage
import com.xdweb.jma3a.academic.data.GameHistoryEntry
import com.xdweb.jma3a.academic.data.SharedPreferencesSettingsRepository
import com.xdweb.jma3a.academic.data.WinningSide
import com.xdweb.jma3a.academic.databinding.ScreenGameBinding
import com.xdweb.jma3a.academic.setup.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@Config(sdk = [28])
class WesternDigitsAndI18nTest {

    private val arabicIndicRegex = Regex("[\u0660-\u0669\u06F0-\u06F9]")

    @Test
    fun normalizesArabicIndicAndEasternArabicDigitsAndSignedNumbers() {
        assertEquals("0123456789", WesternDigits.normalize("٠١٢٣٤٥٦٧٨٩"))
        assertEquals("0123456789", WesternDigits.normalize("۰۱۲۳۴۵۶۷۸۹"))
        assertEquals("الخطوة 1 من 4", WesternDigits.normalize("الخطوة ١ من ٤"))
        assertEquals("3.5", WesternDigits.normalize("٣٫٥"))
        assertEquals("-12", WesternDigits.formatInt(-12))
        assertEquals("0", WesternDigits.formatInt(0))
        assertEquals("42", WesternDigits.formatInt(42))
        assertEquals("-4.25", WesternDigits.formatDecimal(-4.25, fractionDigits = 2))
    }

    @Test
    fun formatsArabicStringsWithWesternDigitsEvenUnderArabicEgyptLocale() {
        val arEgContext = localizedContext(Locale("ar", "EG"))
        assertTrue(WesternDigits.isContextRtl(arEgContext))

        val step = WesternDigits.formatStepCounter(arEgContext, 1, 4)
        assertEquals("الخطوة 1 من 4", step)
        assertNoEasternDigits(step)

        val setupStep = WesternDigits.formatSetupStep(arEgContext, 0)
        assertEquals("الخطوة 1 من 4", setupStep)
        assertNoEasternDigits(setupStep)

        val fourPlayers = WesternDigits.formatPlayersCount(arEgContext, 4)
        assertEquals("4 لاعبين", fourPlayers)
        assertNoEasternDigits(fourPlayers)

        val elevenPlayers = WesternDigits.formatPlayersCount(arEgContext, 11)
        assertEquals("11 لاعبًا", elevenPlayers)
        assertNoEasternDigits(elevenPlayers)

        val revealProgress = WesternDigits.formatRevealProgress(arEgContext, 2, 6)
        assertEquals("اللاعب 2 من 6", revealProgress)
        assertNoEasternDigits(revealProgress)

        val scoreLine = WesternDigits.formatScoreLine(arEgContext, 3, 1)
        assertEquals("الجماعة 3 · المخبيين 1", scoreLine)
        assertNoEasternDigits(scoreLine)

        val formattedDate = WesternDigits.formatMediumDate(arEgContext, 1_765_970_000_000L)
        assertNoEasternDigits(formattedDate)
        assertTrue(formattedDate.any { it in '0'..'9' })
    }

    @Test
    fun formatsEnglishFrenchAndItalianWithWesternDigitsAndPlurals() {
        val en = localizedContext(Locale.US)
        val fr = localizedContext(Locale.FRANCE)
        val it = localizedContext(Locale.ITALY)

        assertFalse(WesternDigits.isContextRtl(en))
        assertEquals("Step 1 of 4", WesternDigits.formatStepCounter(en, 1, 4))
        assertEquals("Étape 1 sur 4", WesternDigits.formatStepCounter(fr, 1, 4))
        assertEquals("Passaggio 1 di 4", WesternDigits.formatStepCounter(it, 1, 4))

        assertEquals("1 player", WesternDigits.formatPlayersCount(en, 1))
        assertEquals("4 players", WesternDigits.formatPlayersCount(en, 4))
        assertEquals("1 joueur", WesternDigits.formatPlayersCount(fr, 1))
        assertEquals("4 joueurs", WesternDigits.formatPlayersCount(fr, 4))
        assertEquals("1 giocatore", WesternDigits.formatPlayersCount(it, 1))
        assertEquals("4 giocatori", WesternDigits.formatPlayersCount(it, 4))

        assertEquals("1 category selected", WesternDigits.formatSelectedCategoriesCount(en, 1))
        assertEquals("3 categories selected", WesternDigits.formatSelectedCategoriesCount(en, 3))
        assertEquals("1 catégorie choisie", WesternDigits.formatSelectedCategoriesCount(fr, 1))
        assertEquals("3 catégories choisies", WesternDigits.formatSelectedCategoriesCount(fr, 3))
        assertEquals("1 categoria selezionata", WesternDigits.formatSelectedCategoriesCount(it, 1))
        assertEquals("3 categorie selezionate", WesternDigits.formatSelectedCategoriesCount(it, 3))

        assertEquals("Player 2 of 6", WesternDigits.formatRevealProgress(en, 2, 6))
        assertEquals("Joueur 2 sur 6", WesternDigits.formatRevealProgress(fr, 2, 6))
        assertEquals("Giocatore 2 di 6", WesternDigits.formatRevealProgress(it, 2, 6))
    }

    @Test
    fun preservesBidiOrderingForScoresAndMixedPlayerNames() {
        val rtlScore = WesternDigits.formatScorePair(3, 1, isRtlContext = true)
        assertTrue(rtlScore.contains("3 - 1"))
        assertNoEasternDigits(rtlScore)

        val ltrScore = WesternDigits.formatScorePair(3, 1, isRtlContext = false)
        assertEquals("3 - 1", ltrScore)

        val arContext = localizedContext(Locale("ar", "MA"))
        val wrappedLatinName = WesternDigits.isolateForContext(arContext, "Ali (Host)")
        assertTrue(wrappedLatinName.contains("Ali (Host)"))
    }

    @Test
    fun settingsAndHistoryRenderWithWesternDigitsAccessibilityAndLargeFontScale() {
        val arLargeContext = localizedContext(Locale("ar", "EG"), fontScale = 2.0f)
        arLargeContext.setTheme(R.style.Theme_Jma3a)
        val settings = SharedPreferencesSettingsRepository(arLargeContext, "i18n_ui_${System.nanoTime()}")
        settings.setLanguage(AppLanguage.AR)
        val motion = GameMotionController { false }
        val sound = GameSoundManager(arLargeContext, settings)
        val haptics = GameHaptics(settings)
        val renderer = SettingsAndHistoryRenderer(arLargeContext, motion, sound, haptics)

        val state = GameplayState().apply {
            settingsRepository = settings
            historyEntries = listOf(
                GameHistoryEntry(
                    id = 1L,
                    playedAtEpochMillis = 1_765_970_000_000L,
                    mode = GameMode.UNDERCOVER,
                    playerCount = 11,
                    winningSide = WinningSide.GROUP,
                    resultReason = "CAUGHT_UNDERCOVER",
                    selectedCategoryId = "food",
                    mrWhiteInvolved = false,
                ),
            )
        }

        val binding = ScreenGameBinding.inflate(android.view.LayoutInflater.from(arLargeContext))
        binding.root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        renderer.bindSettings(binding, state)
        val widthSpec = View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY)
        binding.root.measure(widthSpec, heightSpec)
        binding.root.layout(0, 0, 720, 1280)
        val heading = binding.targets.getChildAt(0) as TextView
        assertTrue(ViewCompat.isAccessibilityHeading(heading))
        assertEquals(View.LAYOUT_DIRECTION_RTL, heading.layoutDirection)
        assertEquals(View.LAYOUT_DIRECTION_RTL, arLargeContext.resources.configuration.layoutDirection)

        renderer.bindHistoryEntries(binding, state, "ar")
        assertEquals(1, binding.targets.childCount)
        val card = binding.targets.getChildAt(0) as MaterialCardView
        val cardText = card.getChildAt(0) as TextView
        val rendered = cardText.text.toString()

        assertTrue(rendered.contains("11 لاعبًا"))
        assertNoEasternDigits(rendered)
        assertNull(cardText.ellipsize)
        assertTrue(card.contentDescription.toString().contains("11 لاعبًا"))
        assertNoEasternDigits(card.contentDescription.toString())

        // Verify all 4 locales render without crashing
        for (locale in listOf(Locale("ar", "MA"), Locale.FRANCE, Locale.US, Locale.ITALY)) {
            val ctx = localizedContext(locale, fontScale = 1.5f).apply { setTheme(R.style.Theme_Jma3a) }
            val localeBinding = ScreenGameBinding.inflate(android.view.LayoutInflater.from(ctx))
            val localeRenderer = SettingsAndHistoryRenderer(ctx, motion, sound, haptics)
            localeRenderer.bindSettings(localeBinding, state)
            localeRenderer.bindHistoryEntries(localeBinding, state, locale.language)
            assertEquals(1, (localeBinding.targets as RadioGroup).childCount)
        }
        sound.release()
    }

    private fun localizedContext(locale: Locale, fontScale: Float = 1.0f): Context {
        val base = RuntimeEnvironment.getApplication()
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
            this.fontScale = fontScale
        }
        return base.createConfigurationContext(config)
    }

    private fun assertNoEasternDigits(text: CharSequence) {
        assertFalse(
            "Expected Western digits only, but found Arabic/Eastern digits in: '$text'",
            arabicIndicRegex.containsMatchIn(text),
        )
    }
}
