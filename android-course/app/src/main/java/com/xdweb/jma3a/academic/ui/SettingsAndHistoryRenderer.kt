package com.xdweb.jma3a.academic.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.radiobutton.MaterialRadioButton
import com.xdweb.jma3a.academic.R
import com.xdweb.jma3a.academic.data.AppLanguage
import com.xdweb.jma3a.academic.data.AppearanceMode
import com.xdweb.jma3a.academic.data.GameHistoryEntry
import com.xdweb.jma3a.academic.data.WinningSide
import com.xdweb.jma3a.academic.databinding.ScreenGameBinding
import com.xdweb.jma3a.academic.setup.GameMode

internal class SettingsAndHistoryRenderer(
    private val context: Context,
    private val motion: GameMotionController,
    private val sound: GameSoundManager,
    private val haptics: GameHaptics,
) {
    fun bindSettings(
        binding: ScreenGameBinding,
        game: GameplayState,
    ) = with(binding) {
        gameTitle.setText(R.string.settings)
        gameText.setText(R.string.settings_description)
        guess.isVisible = false
        gameSecondary.isVisible = false
        gameHub.isVisible = false
        gameAction.isVisible = false
        gameProgress.isVisible = false
        gameArt.isVisible = false
        gameBadge.isVisible = false
        gameSubtitle.isVisible = false
        targets.removeAllViews()

        val settings = checkNotNull(game.settingsRepository)
        val currentLanguage = settings.getLanguage()
        val languageLabels = mapOf(
            AppLanguage.AR to "العربية",
            AppLanguage.FR to "Français",
            AppLanguage.EN to "English",
            AppLanguage.IT to "Italiano",
        )

        fun section(title: String): RadioGroup {
            val heading = TextView(context).apply {
                text = title
                textSize = 17f
                setTextColor(ContextCompat.getColor(context, R.color.primary))
                setPadding(dpPx(4), dpPx(14), dpPx(4), dpPx(6))
                textDirection = View.TEXT_DIRECTION_LOCALE
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            }
            ViewCompat.setAccessibilityHeading(heading, true)
            targets.addView(heading)
            return RadioGroup(context).apply {
                orientation = RadioGroup.VERTICAL
                targets.addView(
                    this,
                    RadioGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ),
                )
            }
        }

        val languageGroup = section(context.getString(R.string.language))
        AppLanguage.entries.forEach { language ->
            val item = MaterialRadioButton(context).apply {
                id = View.generateViewId()
                text = languageLabels.getValue(language)
                isChecked = language == currentLanguage
                minHeight = dpPx(56)
                textSize = 16f
                setTextColor(ContextCompat.getColor(context, R.color.ink))
                setPadding(dpPx(14), dpPx(8), dpPx(14), dpPx(8))
                setBackgroundResource(R.drawable.bg_choice_card)
                layoutParams = RadioGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    bottomMargin = dpPx(8)
                }
            }
            motion.attachPressFeedback(item)
            item.setOnClickListener { view ->
                sound.play(GameSound.SELECT)
                haptics.perform(view, HapticCue.SELECT)
                settings.setLanguage(language)
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.code))
            }
            languageGroup.addView(item)
        }

        val appearance = settings.getAppearance()
        val appearanceGroup = section(context.getString(R.string.appearance))
        listOf(
            AppearanceMode.SYSTEM to R.string.theme_system,
            AppearanceMode.LIGHT to R.string.theme_light,
            AppearanceMode.DARK to R.string.theme_dark,
        ).forEach { (mode, label) ->
            val item = MaterialRadioButton(context).apply {
                id = View.generateViewId()
                setText(label)
                isChecked = mode == appearance
                minHeight = dpPx(56)
                textSize = 16f
                setTextColor(ContextCompat.getColor(context, R.color.ink))
                setPadding(dpPx(14), dpPx(8), dpPx(14), dpPx(8))
                setBackgroundResource(R.drawable.bg_choice_card)
                layoutParams = RadioGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    bottomMargin = dpPx(8)
                }
            }
            motion.attachPressFeedback(item)
            item.setOnClickListener { view ->
                sound.play(GameSound.SELECT)
                haptics.perform(view, HapticCue.SELECT)
                settings.setAppearance(mode)
                val nightMode = when (mode) {
                    AppearanceMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    AppearanceMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                    AppearanceMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                }
                AppCompatDelegate.setDefaultNightMode(nightMode)
            }
            appearanceGroup.addView(item)
        }

        // Sound & Haptics switches appended below the two RadioGroups (preserving getChildAt(1) & getChildAt(3))
        val feedbackHeading = TextView(context).apply {
            text = context.getString(R.string.sound_haptics_section)
            textSize = 17f
            setTextColor(ContextCompat.getColor(context, R.color.primary))
            setPadding(dpPx(4), dpPx(14), dpPx(4), dpPx(6))
            textDirection = View.TEXT_DIRECTION_LOCALE
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        ViewCompat.setAccessibilityHeading(feedbackHeading, true)
        targets.addView(feedbackHeading)

        fun switchCard(
            switchId: Int,
            titleRes: Int,
            helpRes: Int,
            initialChecked: Boolean,
            onToggle: (View, Boolean) -> Unit,
        ) {
            val container = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_option_card)
                setPadding(dpPx(16), dpPx(10), dpPx(16), dpPx(12))
            }
            val toggle = MaterialSwitch(context).apply {
                id = switchId
                setText(titleRes)
                isChecked = initialChecked
                minHeight = dpPx(48)
                setTextColor(ContextCompat.getColor(context, R.color.ink))
                setOnCheckedChangeListener { button, checked ->
                    onToggle(button, checked)
                }
            }
            val help = TextView(context).apply {
                setText(helpRes)
                textSize = 14f
                setTextColor(ContextCompat.getColor(context, R.color.ink_muted))
                textDirection = View.TEXT_DIRECTION_LOCALE
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            }
            container.addView(toggle)
            container.addView(help)
            targets.addView(
                container,
                RadioGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    bottomMargin = dpPx(8)
                },
            )
        }

        switchCard(
            switchId = R.id.soundEffectsSwitch,
            titleRes = R.string.sound_effects,
            helpRes = R.string.sound_effects_help,
            initialChecked = settings.isSoundEffectsEnabled(),
        ) { view, enabled ->
            settings.setSoundEffectsEnabled(enabled)
            if (enabled) {
                sound.play(GameSound.SELECT)
            }
            haptics.perform(view, HapticCue.SELECT)
        }

        switchCard(
            switchId = R.id.hapticsSwitch,
            titleRes = R.string.haptics_setting,
            helpRes = R.string.haptics_setting_help,
            initialChecked = settings.isHapticsEnabled(),
        ) { view, enabled ->
            settings.setHapticsEnabled(enabled)
            sound.play(GameSound.SELECT)
            if (enabled) {
                haptics.perform(view, HapticCue.CONFIRM)
            }
        }
    }

    fun bindHistoryLoading(
        binding: ScreenGameBinding,
        hasCachedEntries: Boolean,
        onBackToHome: () -> Unit,
    ) = with(binding) {
        gameTitle.setText(R.string.history)
        guess.isVisible = false
        targets.isVisible = false
        gameAction.isVisible = false
        gameSecondary.isVisible = false
        gameProgress.isVisible = false
        gameArt.isVisible = false
        gameBadge.isVisible = false
        gameSubtitle.isVisible = false
        gameCard.isVisible = true
        gameHub.isVisible = true
        gameHub.setText(R.string.back_to_home)
        gameHub.setOnClickListener { view ->
            sound.play(GameSound.TAP)
            haptics.perform(view, HapticCue.SELECT)
            onBackToHome()
        }
        gameText.setText(if (hasCachedEntries) R.string.history_loading else R.string.history_empty)
    }

    fun bindHistoryEntries(
        binding: ScreenGameBinding,
        game: GameplayState,
        language: String,
    ) = with(binding) {
        if (game.historyEntries.isEmpty()) {
            targets.isVisible = false
            gameCard.isVisible = true
            gameText.setText(R.string.history_empty)
            return@with
        }
        val categoryLabels = game.contentRepository
        targets.removeAllViews()
        targets.isVisible = true
        gameCard.isVisible = false

        game.historyEntries.forEach { entry: GameHistoryEntry ->
            val date = WesternDigits.formatMediumDate(context, entry.playedAtEpochMillis)
            val mode = context.getString(if (entry.mode == GameMode.CLASSIC) R.string.classic else R.string.undercover)
            val playersLabel = WesternDigits.formatPlayersCount(context, entry.playerCount)
            val result = when (entry.winningSide) {
                WinningSide.GROUP -> context.getString(R.string.group_win)
                WinningSide.HIDDEN -> context.getString(R.string.hidden_win)
                WinningSide.TIE -> context.getString(R.string.tie_result)
            }
            val categoryLabel = categoryLabels?.let { repo ->
                runCatching {
                    val cat = repo.getCategory(entry.selectedCategoryId)
                    "${cat.emoji} ${cat.labelFor(language)}"
                }.getOrDefault(entry.selectedCategoryId)
            } ?: entry.selectedCategoryId

            val safeDate = WesternDigits.isolateForContext(context, date)
            val safeMode = WesternDigits.isolateForContext(context, mode)
            val safeCategory = WesternDigits.isolateForContext(context, categoryLabel)
            val safeResult = WesternDigits.isolateForContext(context, result)

            val summary = WesternDigits.formatString(
                context,
                R.string.history_entry_v2,
                safeDate,
                safeMode,
                playersLabel,
                safeCategory,
                safeResult,
            )
            val spokenSummary = WesternDigits.formatString(
                context,
                R.string.a11y_history_entry,
                safeDate,
                safeMode,
                playersLabel,
                safeCategory,
                safeResult,
            )
            val rowText = TextView(context).apply {
                text = summary
                textSize = 15f
                setTextColor(ContextCompat.getColor(context, R.color.ink))
                setPadding(dpPx(16), dpPx(16), dpPx(16), dpPx(16))
                textDirection = View.TEXT_DIRECTION_LOCALE
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            }
            val accentColor = when (entry.winningSide) {
                WinningSide.GROUP -> R.color.primary
                WinningSide.HIDDEN -> R.color.tertiary
                WinningSide.TIE -> R.color.secondary
            }
            val card = MaterialCardView(context).apply {
                setCardBackgroundColor(ContextCompat.getColor(context, R.color.card))
                strokeColor = ContextCompat.getColor(context, accentColor)
                strokeWidth = dpPx(1)
                radius = dpPx(20).toFloat()
                contentDescription = spokenSummary
                addView(rowText)
            }
            targets.addView(
                card,
                RadioGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    bottomMargin = dpPx(10)
                },
            )
        }
    }

    private fun dpPx(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
