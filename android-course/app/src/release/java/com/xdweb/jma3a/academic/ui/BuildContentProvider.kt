package com.xdweb.jma3a.academic.ui
import com.xdweb.jma3a.academic.game.WordPayload
import com.xdweb.jma3a.academic.setup.GameMode
class BuildContentProvider : RoundContentProvider {
    override fun nextWords(mode: GameMode, categories: Set<String>): WordPayload? = null
}
