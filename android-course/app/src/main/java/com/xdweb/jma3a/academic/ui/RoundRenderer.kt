package com.xdweb.jma3a.academic.ui

import android.content.Context
import android.content.res.ColorStateList
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.RadioGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.radiobutton.MaterialRadioButton
import com.xdweb.jma3a.academic.R
import com.xdweb.jma3a.academic.databinding.ScreenGameBinding
import com.xdweb.jma3a.academic.game.ResultReason
import com.xdweb.jma3a.academic.game.RevealedRole
import com.xdweb.jma3a.academic.game.RoundPhase
import com.xdweb.jma3a.academic.game.WinningSide

internal class RoundRenderer(
    private val context: Context,
    private val motion: GameMotionController,
    private val sound: GameSoundManager,
    private val haptics: GameHaptics,
) {
    fun bind(
        binding: ScreenGameBinding,
        game: GameplayState,
        window: Window,
        confettiOverlay: ConfettiOverlayView,
        language: String,
        onRenderGame: () -> Unit,
        onNewGame: () -> Unit,
        onBackToHome: () -> Unit,
    ) {
        val session = game.session ?: return
        val round = session.activeRound ?: return
        with(binding) {
        val state = round.state

        guess.isVisible = false
        gameSecondary.isVisible = false
        gameHub.isVisible = false
        gameProgress.isVisible = false
        gameArt.isVisible = false
        gameBadge.isVisible = false
        gameSubtitle.isVisible = false
        discussionPairCard.isVisible = false
        gameCard.setOnClickListener(null)
        gameCard.isClickable = false
        gameCard.rotationY = 0f
        gameCard.alpha = 1f
        gameCard.scaleX = 1f
        gameCard.scaleY = 1f
        gameCard.setCardBackgroundColor(ContextCompat.getColor(context, R.color.card))
        gameCard.strokeColor = ContextCompat.getColor(context, R.color.outline)
        gameCard.strokeWidth = dpPx(1)
        gameText.setTextColor(ContextCompat.getColor(context, R.color.ink))
        gameText.textSize = 18f
        gameTitle.setTextColor(ContextCompat.getColor(context, R.color.ink))

        motion.attachPressFeedback(gameAction)
        motion.attachPressFeedback(gameSecondary)

        fun action(label: Int, callback: () -> Unit) {
            gameAction.isEnabled = true
            gameAction.setText(label)
            gameAction.setOnClickListener { view ->
                if (!view.isEnabled || motion.isRevealAnimating) return@setOnClickListener
                gameAction.isEnabled = false
                haptics.perform(view, HapticCue.CONFIRM)
                callback()
            }
        }

        when (state.phase) {
            RoundPhase.REVEAL -> {
                gameBadge.isVisible = true
                gameBadge.text = WesternDigits.formatRevealProgress(
                    context,
                    state.revealIndex + 1,
                    state.players.size,
                )
                gameTitle.text = WesternDigits.formatString(
                    context,
                    R.string.pass_phone,
                    WesternDigits.isolateForContext(context, checkNotNull(state.currentPlayer)),
                )
                applyConcealedRevealAppearance(binding)

                fun triggerReveal() {
                    if (motion.isRevealAnimating) return
                    gameAction.isEnabled = false
                    gameCard.isClickable = false
                    sound.play(GameSound.REVEAL)
                    haptics.perform(gameCard, HapticCue.REVEAL)
                    motion.flipSecretCard(
                        card = gameCard,
                        onMidFlip = {
                            val reveal = round.showCurrentReveal(language)
                            gameCard.setCardBackgroundColor(ContextCompat.getColor(context, R.color.card))
                            gameCard.strokeColor = ContextCompat.getColor(context, R.color.primary)
                            gameCard.strokeWidth = dpPx(2)
                            gameArt.isVisible = false
                            gameText.setTextColor(ContextCompat.getColor(context, R.color.ink))
                            gameText.textSize = if (reveal.word != null) 26f else 19f
                            gameText.text = reveal.word ?: context.getString(
                                if (reveal.role == RevealedRole.MR_WHITE) {
                                    R.string.white_message
                                } else {
                                    R.string.outsider_message
                                },
                            )
                            gameSubtitle.isVisible = true
                            gameSubtitle.setTextColor(ContextCompat.getColor(context, R.color.ink_muted))
                            gameSubtitle.setText(R.string.privacy_protected_note)
                            action(R.string.hide_next) {
                                gameAction.isEnabled = false
                                gameCard.isClickable = false
                                sound.play(GameSound.TAP)
                                motion.concealCardTransition(gameCard) {
                                    applyConcealedRevealAppearance(binding)
                                    round.advanceReveal()
                                    onRenderGame()
                                }
                            }
                        },
                        onComplete = {
                            gameAction.isEnabled = true
                            gameCard.isClickable = true
                            gameCard.setOnClickListener {
                                if (gameAction.isEnabled && !motion.isRevealAnimating) {
                                    gameAction.performClick()
                                }
                            }
                        },
                    )
                }

                gameCard.isClickable = true
                gameCard.setOnClickListener { triggerReveal() }
                gameAction.setText(R.string.reveal_secret)
                gameAction.isEnabled = true
                gameAction.setOnClickListener { triggerReveal() }
            }

            RoundPhase.DISCUSSION -> {
                val categoryLabel = game.contentRepository?.let { repo ->
                    val category = repo.getCategory(state.categoryId)
                    "${category.emoji} ${category.labelFor(language)}"
                } ?: state.categoryId
                gameBadge.isVisible = true
                gameBadge.setText(
                    if (state.questionPair == null) R.string.one_word else R.string.questions,
                )
                gameSubtitle.isVisible = true
                gameSubtitle.text = categoryLabel
                gameTitle.setText(R.string.discussion_title)
                val pair = state.questionPair
                gameText.text = if (pair == null) {
                    context.getString(R.string.discussion_prompt) + "\n\n" +
                        context.getString(R.string.hint_order) + "\n\n" + state.players.joinToString("\n")
                } else {
                    context.getString(R.string.discussion_prompt)
                }
                discussionPairCard.isVisible = pair != null
                discussionArrow.text = if (language == "ar") "←" else "→"
                pair?.let {
                    discussionAsker.text = it.asker
                    discussionTarget.text = it.target
                }
                if (pair != null) {
                    gameSecondary.isVisible = true
                    gameSecondary.setText(R.string.next_question)
                    gameSecondary.setOnClickListener { view ->
                        sound.play(GameSound.TAP)
                        haptics.perform(view, HapticCue.SELECT)
                        val nextPair = round.nextQuestionPair()
                        discussionAsker.text = nextPair.asker
                        discussionTarget.text = nextPair.target
                        motion.animateSelectionPulse(gameCard)
                    }
                }
                action(R.string.start_voting) {
                    sound.play(GameSound.TAP)
                    round.beginVoting()
                    onRenderGame()
                }
            }

            RoundPhase.VOTING -> {
                val voter = state.nextVoter!!
                gameBadge.isVisible = true
                gameBadge.text = WesternDigits.formatVoterProgress(
                    context,
                    state.votesSubmitted + 1,
                    state.players.size,
                )
                gameTitle.text = WesternDigits.formatString(
                    context,
                    R.string.pass_phone,
                    WesternDigits.isolateForContext(context, voter),
                )
                gameText.setText(R.string.vote_prompt)
                action(R.string.ready_vote) {
                    sound.play(GameSound.TAP)
                    var selected: String? = null
                    targets.removeAllViews()
                    for (player in state.players.filter { it != voter }) {
                        val choice = MaterialRadioButton(context).apply {
                            id = View.generateViewId()
                            text = player
                            minHeight = dpPx(60)
                            textSize = 17f
                            setTextColor(ContextCompat.getColor(context, R.color.ink))
                            setPadding(dpPx(16), dpPx(10), dpPx(16), dpPx(10))
                            buttonTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.primary))
                            setBackgroundResource(R.drawable.bg_choice_card)
                            layoutParams = RadioGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                            ).apply {
                                bottomMargin = dpPx(8)
                            }
                        }
                        motion.attachPressFeedback(choice)
                        choice.setOnCheckedChangeListener { button, checked ->
                            if (checked) {
                                selected = player
                                gameAction.isEnabled = true
                                sound.play(GameSound.SELECT)
                                haptics.perform(button, HapticCue.SELECT)
                                motion.animateSelectionPulse(button)
                            }
                        }
                        targets.addView(choice)
                    }
                    action(R.string.confirm_vote) {
                        val chosen = selected ?: return@action
                        sound.play(GameSound.VOTE)
                        round.submitVote(voter, chosen)
                        onRenderGame()
                    }
                    gameAction.isEnabled = false
                }
            }

            RoundPhase.MR_WHITE_GUESS -> {
                if (game.markMrWhiteAlertPlayed(round)) {
                    sound.play(GameSound.MR_WHITE)
                    haptics.perform(gameCard, HapticCue.REVEAL)
                    motion.animateSelectionPulse(gameCard)
                }
                gameBadge.isVisible = true
                gameBadge.setText(R.string.mr_white_badge)
                gameTitle.text = state.guessingPlayer
                gameText.setText(R.string.white_message)
                gameText.setTextColor(ContextCompat.getColor(context, R.color.on_tertiary))
                gameCard.setCardBackgroundColor(ContextCompat.getColor(context, R.color.tertiary))
                gameCard.strokeColor = ContextCompat.getColor(context, R.color.tertiary)
                gameArt.isVisible = true
                gameArt.setImageResource(R.drawable.intrus_emblem)
                guess.isVisible = true
                guess.requestFocus()
                root.post {
                    WindowCompat.getInsetsController(window, guess).show(WindowInsetsCompat.Type.ime())
                    root.post { root.smoothScrollTo(0, gameAction.bottom) }
                }
                action(R.string.confirm_guess) {
                    sound.play(GameSound.VOTE)
                    round.submitMrWhiteGuess(guess.text.toString(), language)
                    WindowCompat.getInsetsController(window, root).hide(WindowInsetsCompat.Type.ime())
                    onRenderGame()
                }
                gameAction.isEnabled = !guess.text.isNullOrBlank()
                guess.doAfterTextChanged { gameAction.isEnabled = !it.isNullOrBlank() }
            }

            RoundPhase.COMPLETE -> {
                game.recordCompletedRound(round)
                val result = state.outcome!!
                val firstCelebration = game.markRoundCelebrated(round)
                if (firstCelebration) {
                    val outcomeSound = when (result.winner) {
                        WinningSide.GROUP -> GameSound.VICTORY
                        WinningSide.HIDDEN -> GameSound.DEFEAT
                        null -> GameSound.TIE
                    }
                    sound.play(outcomeSound)
                    haptics.perform(gameCard, HapticCue.OUTCOME)
                    if (result.winner != null) {
                        confettiOverlay.startBurst(motion.areAnimationsEnabled(context))
                    }
                }

                val resultSurface = when (result.winner) {
                    WinningSide.GROUP -> R.color.primary
                    WinningSide.HIDDEN -> R.color.tertiary
                    null -> R.color.secondary
                }
                gameCard.setCardBackgroundColor(ContextCompat.getColor(context, resultSurface))
                gameCard.strokeColor = ContextCompat.getColor(context, resultSurface)
                val resultText = when (result.winner) {
                    WinningSide.GROUP -> R.color.on_primary
                    WinningSide.HIDDEN -> R.color.on_tertiary
                    null -> R.color.on_secondary
                }
                gameText.setTextColor(ContextCompat.getColor(context, resultText))
                gameArt.isVisible = true
                gameArt.setImageResource(R.drawable.intrus_emblem)
                gameBadge.isVisible = true
                gameBadge.text = WesternDigits.formatScoreLine(context, session.score.group, session.score.hidden)
                if (firstCelebration) {
                    motion.animateScorePop(gameBadge)
                }

                gameTitle.setText(
                    when (result.winner) {
                        WinningSide.GROUP -> R.string.group_win
                        WinningSide.HIDDEN -> R.string.hidden_win
                        null -> R.string.tie_result
                    },
                )
                val reason = when (result.reason) {
                    ResultReason.CAUGHT_CLASSIC -> R.string.caught_classic
                    ResultReason.CAUGHT_UNDERCOVER -> R.string.caught_undercover
                    ResultReason.WRONG_VOTE -> R.string.wrong_vote
                    ResultReason.TIE -> R.string.tie
                    ResultReason.MR_WHITE_CORRECT -> R.string.mr_white_correct
                    ResultReason.MR_WHITE_WRONG -> R.string.mr_white_wrong
                }
                val words = round.resultWords(language)
                gameText.text = context.getString(reason) + "\n\n" +
                    context.getString(R.string.result_words) + "\n" +
                    listOfNotNull(words.first, words.second).joinToString("  /  ")

                targets.removeAllViews()
                result.roles.entries.sortedBy { state.players.indexOf(it.key) }.forEach { (player, role) ->
                    val label = when (role) {
                        RevealedRole.CIVILIAN -> R.string.civilian
                        RevealedRole.OUTSIDER -> R.string.outsider
                        RevealedRole.UNDERCOVER -> R.string.undercover_role
                        RevealedRole.MR_WHITE -> R.string.mr_white_role
                    }
                    val row = TextView(context).apply {
                        text = WesternDigits.formatString(
                            context,
                            R.string.result_player_line,
                            WesternDigits.isolateForContext(context, player),
                            WesternDigits.isolateForContext(context, context.getString(label)),
                            result.voteTotals.getValue(player),
                        )
                        textSize = 16f
                        setTextColor(ContextCompat.getColor(context, R.color.ink))
                        setPadding(dpPx(16), dpPx(14), dpPx(16), dpPx(14))
                        setBackgroundResource(R.drawable.bg_choice_card)
                    }
                    targets.addView(
                        row,
                        RadioGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                        ).apply {
                            bottomMargin = dpPx(8)
                        },
                    )
                }

                action(R.string.replay) {
                    sound.play(GameSound.TAP)
                    try {
                        checkNotNull(game.bridge).replayRound(session)
                        onRenderGame()
                    } catch (error: Exception) {
                        gameAction.isEnabled = true
                        gameText.text = context.getString(R.string.unavailable) + "\n" + error.message.orEmpty()
                    }
                }
                gameSecondary.isVisible = true
                gameSecondary.setText(R.string.new_game)
                gameSecondary.setOnClickListener { view ->
                    sound.play(GameSound.TAP)
                    haptics.perform(view, HapticCue.SELECT)
                    onNewGame()
                }
                gameHub.isVisible = true
                gameHub.setText(R.string.back_to_home)
                gameHub.setOnClickListener { view ->
                    sound.play(GameSound.TAP)
                    haptics.perform(view, HapticCue.SELECT)
                    onBackToHome()
                }
            }
        }
        }
    }

    fun applyConcealedRevealAppearance(binding: ScreenGameBinding) = with(binding) {
        gameCard.rotationY = 0f
        gameCard.alpha = 1f
        gameCard.scaleX = 1f
        gameCard.scaleY = 1f
        gameCard.setCardBackgroundColor(ContextCompat.getColor(context, R.color.primary))
        gameCard.strokeColor = ContextCompat.getColor(context, R.color.primary)
        gameCard.strokeWidth = dpPx(1)
        gameArt.isVisible = true
        gameArt.setImageResource(R.drawable.intrus_emblem)
        gameText.setText(R.string.reveal_prompt)
        gameText.textSize = 21f
        gameText.setTextColor(ContextCompat.getColor(context, R.color.on_primary))
        gameSubtitle.isVisible = true
        gameSubtitle.setTextColor(ContextCompat.getColor(context, R.color.on_primary))
        gameSubtitle.setText(R.string.tap_card_reveal)
    }

    private fun dpPx(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
