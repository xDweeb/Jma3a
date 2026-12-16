package com.xdweb.jma3a.academic.setup

/** Ordered roster storage implemented by the data layer. Calls must be main-safe. */
interface PlayerRepository {
    suspend fun loadPlayers(): List<String>
    suspend fun replacePlayers(players: List<String>)
}
