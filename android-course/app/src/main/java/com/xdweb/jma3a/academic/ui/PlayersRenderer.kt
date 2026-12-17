package com.xdweb.jma3a.academic.ui

import android.content.Context
import android.view.inputmethod.EditorInfo
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.xdweb.jma3a.academic.R
import com.xdweb.jma3a.academic.databinding.ScreenPlayersBinding
import com.xdweb.jma3a.academic.setup.NameError
import com.xdweb.jma3a.academic.setup.PartySetup

internal class PlayersRenderer(
    private val context: Context,
    private val motion: GameMotionController,
    private val sound: GameSoundManager,
    private val haptics: GameHaptics,
) {
    fun bind(
        binding: ScreenPlayersBinding,
        setup: PartySetup,
        playersLoaded: Boolean,
        onRosterChanged: () -> Unit,
        onContinueToModes: () -> Unit,
    ) = with(binding) {
        lateinit var adapter: PlayerAdapter

        fun refresh() {
            val names = setup.players
            adapter.submitList(names)
            count.text = WesternDigits.formatPlayerRoster(context, names.size)
            emptyPlayersHint.isVisible = names.isEmpty()
            if (setup.ready) {
                readinessBadge.setText(R.string.players_ready_badge)
                readinessBadge.setTextColor(ContextCompat.getColor(context, R.color.primary))
            } else {
                val missing = 3 - names.size
                readinessBadge.text = WesternDigits.formatPlayersNeeded(context, missing)
                readinessBadge.setTextColor(ContextCompat.getColor(context, R.color.tertiary))
            }
            chooseMode.isEnabled = playersLoaded && setup.ready
            add.isEnabled = playersLoaded
            nameInput.isEnabled = playersLoaded
        }

        adapter = PlayerAdapter { name ->
            val previousOrder = setup.players
            val removedIndex = previousOrder.indexOf(name)
            setup.remove(name)
            sound.play(GameSound.TAP)
            haptics.perform(playerList, HapticCue.SELECT)
            refresh()
            onRosterChanged()
            if (removedIndex >= 0) {
                Snackbar.make(
                    playersScroll,
                    context.getString(R.string.removed_player, name),
                    Snackbar.LENGTH_SHORT,
                ).setAction(R.string.undo) {
                    val current = setup.players.toMutableList()
                    val insertAt = removedIndex.coerceIn(0, current.size)
                    current.add(insertAt, name)
                    previousOrder.indices.forEach { _ -> }
                    // Rebuild roster in exact preserved order
                    setup.players.forEach { setup.remove(it) }
                    current.forEach { setup.add(it) }
                    sound.play(GameSound.SELECT)
                    haptics.perform(playerList, HapticCue.SELECT)
                    refresh()
                    onRosterChanged()
                }.show()
            }
        }

        playerList.layoutManager = LinearLayoutManager(context)
        playerList.itemAnimator = DefaultItemAnimator().apply {
            addDuration = 160L
            removeDuration = 160L
            moveDuration = 160L
        }
        playerList.adapter = adapter
        refresh()

        fun addName() {
            val error = setup.add(nameInput.text.toString())
            nameField.error = when (error) {
                NameError.EMPTY -> {
                    haptics.perform(nameInput, HapticCue.REJECT)
                    context.getString(R.string.empty)
                }
                NameError.DUPLICATE -> {
                    haptics.perform(nameInput, HapticCue.REJECT)
                    context.getString(R.string.duplicate)
                }
                null -> {
                    nameInput.text?.clear()
                    sound.play(GameSound.SELECT)
                    haptics.perform(add, HapticCue.SELECT)
                    refresh()
                    onRosterChanged()
                    null
                }
            }
        }

        motion.attachPressFeedback(add)
        motion.attachPressFeedback(chooseMode)
        nameInput.doAfterTextChanged { nameField.error = null }
        add.setOnClickListener { addName() }
        nameInput.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) {
                addName()
                true
            } else {
                false
            }
        }
        chooseMode.setOnClickListener { view ->
            sound.play(GameSound.TAP)
            haptics.perform(view, HapticCue.CONFIRM)
            onContinueToModes()
        }
    }
}
