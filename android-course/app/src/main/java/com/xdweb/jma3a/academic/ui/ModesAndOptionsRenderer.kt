package com.xdweb.jma3a.academic.ui

import android.content.Context
import android.content.res.ColorStateList
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.RadioGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.radiobutton.MaterialRadioButton
import com.xdweb.jma3a.academic.R
import com.xdweb.jma3a.academic.databinding.ScreenGameBinding
import com.xdweb.jma3a.academic.databinding.ScreenModesBinding
import com.xdweb.jma3a.academic.game.PlayStyle
import com.xdweb.jma3a.academic.setup.GameMode
import com.xdweb.jma3a.academic.setup.PartySetup

internal class ModesAndOptionsRenderer(
    private val context: Context,
    private val motion: GameMotionController,
    private val sound: GameSoundManager,
    private val haptics: GameHaptics,
) {
    fun bindModes(
        binding: ScreenModesBinding,
        setup: PartySetup,
        onContinueToOptions: () -> Unit,
    ) = with(binding) {
        fun refreshOption() {
            option.isVisible = setup.mode == GameMode.UNDERCOVER
            mrWhite.isEnabled = setup.canIncludeMrWhite
            mrWhite.isChecked = setup.includeMrWhite
        }

        modeGroup.check(if (setup.mode == GameMode.CLASSIC) R.id.classic else R.id.undercover)
        refreshOption()

        motion.attachPressFeedback(classic)
        motion.attachPressFeedback(undercover)
        motion.attachPressFeedback(continueModes)

        modeGroup.setOnCheckedChangeListener { group, id ->
            val nextMode = if (id == R.id.undercover) GameMode.UNDERCOVER else GameMode.CLASSIC
            if (setup.mode != nextMode) {
                setup.select(nextMode)
                sound.play(GameSound.SELECT)
                haptics.perform(group, HapticCue.SELECT)
                val targetCard = if (nextMode == GameMode.UNDERCOVER) undercover else classic
                motion.animateSelectionPulse(targetCard)
            }
            refreshOption()
        }

        mrWhite.setOnCheckedChangeListener { view, enabled ->
            if (setup.includeMrWhite != (enabled && setup.canIncludeMrWhite)) {
                setup.setMrWhite(enabled)
                sound.play(GameSound.SELECT)
                haptics.perform(view, HapticCue.SELECT)
            }
        }

        continueModes.setOnClickListener { view ->
            sound.play(GameSound.TAP)
            haptics.perform(view, HapticCue.CONFIRM)
            onContinueToOptions()
        }
    }

    fun bindOptions(
        binding: ScreenGameBinding,
        game: GameplayState,
        setup: PartySetup,
        language: String,
        onRefreshStep: () -> Unit,
        onRetryContent: () -> Unit,
        onStartRound: () -> Unit,
    ) = with(binding) {
        guess.isVisible = false
        gameSecondary.isVisible = false
        gameHub.isVisible = false
        gameArt.isVisible = false
        gameBadge.isVisible = false
        gameSubtitle.isVisible = false
        gameProgress.isVisible = true
        gameProgress.max = 400
        motion.animateProgress(gameProgress, (game.step + 1) * 100)
        gameTitle.text = WesternDigits.formatSetupStep(context, game.step)

        if (game.step == 1) {
            root.post { root.scrollTo(0, game.optionsScrollY) }
        }

        val dp = context.resources.displayMetrics.density
        fun dpPx(value: Int): Int = (value * dp).toInt()

        fun choice(
            label: String,
            checked: Boolean,
            enabled: Boolean = true,
            exclusive: Boolean = false,
            change: () -> Unit,
        ) {
            val item: CompoundButton = (if (exclusive) MaterialRadioButton(context) else MaterialCheckBox(context)).apply {
                id = View.generateViewId()
                text = label
                isChecked = checked
                isEnabled = enabled
                minHeight = dpPx(64)
                textSize = 17f
                setTextColor(ContextCompat.getColor(context, R.color.ink))
                setPadding(dpPx(18), dpPx(10), dpPx(18), dpPx(10))
                buttonTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.primary))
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
                if (game.step == 1) game.optionsScrollY = root.scrollY
                change()
                onRefreshStep()
            }
            targets.addView(item)
        }

        when (game.step) {
            0 -> {
                gameText.setText(R.string.discussion_style)
                choice(context.getString(R.string.questions), game.options.playStyle == PlayStyle.QUESTIONS, exclusive = true) {
                    game.options = game.options.copy(playStyle = PlayStyle.QUESTIONS)
                }
                choice(context.getString(R.string.one_word), game.options.playStyle == PlayStyle.ONE_WORD, exclusive = true) {
                    game.options = game.options.copy(playStyle = PlayStyle.ONE_WORD)
                }
            }
            1 -> {
                val content = game.contentRepository
                val categoryIds = content?.getCategories()?.map { it.id }.orEmpty()
                val selectedAll = game.options.selectedCategories.isEmpty() ||
                    game.options.selectedCategories.contains("global")
                gameText.text = if (selectedAll) {
                    context.getString(R.string.categories_label)
                } else {
                    context.getString(R.string.categories_label) + " · " +
                        WesternDigits.formatSelectedCategoriesCount(context, game.options.selectedCategories.size)
                }
                val allCategory = content?.getAllCategory()
                val allLabel = allCategory?.let {
                    "${it.emoji} ${it.labelFor(language)}"
                } ?: context.getString(R.string.all_categories)
                choice(allLabel, selectedAll) {
                    game.options = game.options.copy(selectedCategories = emptySet())
                }
                for (categoryId in categoryIds) {
                    val category = checkNotNull(content).getCategory(categoryId)
                    val label = "${category.emoji} ${category.labelFor(language)}"
                    choice(label, categoryId in game.options.selectedCategories) {
                        val selected = game.options.selectedCategories
                        game.options = game.options.copy(
                            selectedCategories = if (categoryId in selected) {
                                selected - categoryId
                            } else {
                                selected + categoryId
                            },
                        )
                    }
                }
            }
            2 -> {
                if (setup.includeMrWhite || setup.players.size < 6) {
                    game.options = game.options.copy(outsiderCount = 1)
                }
                gameText.setText(R.string.outsider_count)
                choice(WesternDigits.formatOutsiderSummary(context, 1), game.options.outsiderCount == 1, exclusive = true) {
                    game.options = game.options.copy(outsiderCount = 1)
                }
                choice(
                    WesternDigits.formatOutsiderSummary(context, 2),
                    game.options.outsiderCount == 2,
                    setup.players.size >= 6 && !setup.includeMrWhite,
                    exclusive = true,
                ) {
                    game.options = game.options.copy(outsiderCount = 2)
                }
            }
            3 -> {
                gameBadge.isVisible = true
                gameBadge.setText(
                    if (game.contentRepository != null) R.string.content_ready else R.string.content_loading,
                )
                val categorySummary = if (game.options.selectedCategories.isEmpty()) {
                    game.contentRepository?.getAllCategory()?.let {
                        "${it.emoji} ${it.labelFor(language)}"
                    } ?: context.getString(R.string.all_categories)
                } else {
                    game.options.selectedCategories.joinToString(", ") { categoryId ->
                        val category = checkNotNull(game.contentRepository).getCategory(categoryId)
                        "${category.emoji} ${category.labelFor(language)}"
                    }
                }
                gameText.text = WesternDigits.formatPlayerRoster(context, setup.players.size) + "\n" +
                    context.getString(if (setup.mode == GameMode.CLASSIC) R.string.classic else R.string.undercover) +
                    (if (setup.includeMrWhite) " + " + context.getString(R.string.mr_white) else "") +
                    "\n" + context.getString(
                        if (game.options.playStyle == PlayStyle.QUESTIONS) R.string.questions else R.string.one_word,
                    ) +
                    "\n" + categorySummary +
                    "\n" + WesternDigits.formatOutsiderSummary(context, game.options.outsiderCount)
            }
        }

        game.contentLoadError?.let { message ->
            gameText.text = context.getString(R.string.content_load_error, message)
            gameSecondary.isVisible = true
            gameSecondary.setText(R.string.retry)
            gameSecondary.setOnClickListener {
                sound.play(GameSound.TAP)
                onRetryContent()
            }
        }

        motion.attachPressFeedback(gameAction)
        gameAction.setText(if (game.step == 3) R.string.start_round else R.string.continue_game)
        gameAction.isEnabled = game.step < 3 || game.bridge != null
        gameAction.setOnClickListener { view ->
            sound.play(GameSound.TAP)
            haptics.perform(view, HapticCue.CONFIRM)
            if (game.step < 3) {
                game.step++
                onRefreshStep()
            } else {
                onStartRound()
            }
        }
    }
}
