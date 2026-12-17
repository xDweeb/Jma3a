package com.xdweb.jma3a.academic.ui

import android.content.Context
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.xdweb.jma3a.academic.R
import com.xdweb.jma3a.academic.databinding.ScreenHomeBinding

internal class HomeRenderer(
    private val context: Context,
    private val motion: GameMotionController,
    private val sound: GameSoundManager,
    private val haptics: GameHaptics,
) {
    fun bind(
        binding: ScreenHomeBinding,
        savedPlayerCount: Int,
        onPlay: () -> Unit,
        onOpenSettings: () -> Unit,
        onOpenHistory: () -> Unit,
    ) = with(binding) {
        if (savedPlayerCount >= 3) {
            homeStatus.text = context.getString(R.string.offline_note) +
                " · " + WesternDigits.formatPlayerRoster(context, savedPlayerCount)
        } else {
            homeStatus.setText(R.string.offline_note)
        }

        motion.attachPressFeedback(play)
        motion.attachPressFeedback(quickRulesCard)
        motion.attachPressFeedback(settingsButton)
        motion.attachPressFeedback(historyButton)

        play.setOnClickListener { view ->
            sound.play(GameSound.TAP)
            haptics.perform(view, HapticCue.SELECT)
            onPlay()
        }

        quickRulesCard.setOnClickListener { view ->
            sound.play(GameSound.SELECT)
            haptics.perform(view, HapticCue.SELECT)
            MaterialAlertDialogBuilder(context)
                .setTitle(R.string.quick_rules_title)
                .setMessage(R.string.quick_rules_body)
                .setPositiveButton(R.string.got_it, null)
                .show()
        }

        settingsButton.setOnClickListener { view ->
            sound.play(GameSound.TAP)
            haptics.perform(view, HapticCue.SELECT)
            onOpenSettings()
        }

        historyButton.setOnClickListener { view ->
            sound.play(GameSound.TAP)
            haptics.perform(view, HapticCue.SELECT)
            onOpenHistory()
        }
    }
}
