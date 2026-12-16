package com.xdweb.jma3a.academic.setup

enum class GameMode { CLASSIC, UNDERCOVER }

data class GameSetup(val players: List<String>, val mode: GameMode, val includeMrWhite: Boolean)

enum class NameError { EMPTY, DUPLICATE }

/** Owns editable session state. Exposes a detached snapshot for the round engine. */
class PartySetup {
    private val names = mutableListOf<String>()
    val players: List<String> get() = names.toList()
    val ready: Boolean get() = names.size >= 3
    var mode: GameMode = GameMode.CLASSIC
        private set
    val canIncludeMrWhite: Boolean get() = mode == GameMode.UNDERCOVER && names.size >= 4
    var includeMrWhite: Boolean = false
        private set

    fun add(rawName: String): NameError? {
        val name = rawName.trim()
        if (name.isEmpty()) return NameError.EMPTY
        if (names.any { it.equals(name, ignoreCase = true) }) return NameError.DUPLICATE
        names.add(name)
        return null
    }

    fun remove(name: String) {
        names.remove(name)
        if (!canIncludeMrWhite) includeMrWhite = false
    }

    fun select(mode: GameMode) {
        this.mode = mode
        if (!canIncludeMrWhite) includeMrWhite = false
    }

    fun setMrWhite(enabled: Boolean) {
        includeMrWhite = enabled && canIncludeMrWhite
    }

    fun snapshot(): GameSetup {
        check(ready) { "At least three players are required" }
        return GameSetup(players, mode, includeMrWhite)
    }
}
