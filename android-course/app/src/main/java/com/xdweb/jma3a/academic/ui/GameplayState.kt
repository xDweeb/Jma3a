package com.xdweb.jma3a.academic.ui

import androidx.lifecycle.ViewModel
import com.xdweb.jma3a.academic.game.*
import com.xdweb.jma3a.academic.setup.GameMode

interface RoundContentProvider {
    fun categories(): List<String> = emptyList()
    fun nextWords(mode: GameMode, categories: Set<String>): WordPayload?
}

class GameplayState : ViewModel() {
    var options = RoundOptions()
    var step = 0
    var session: GameSession? = null
    var provider: RoundContentProvider = BuildContentProvider()
}
