package com.xdweb.jma3a.academic.game

import java.util.Collections
import java.util.Random

/** Builds non-self question turns and avoids repeating the previous first pair. */
object QuestionPairing {
    /**
     * Creates one asker/target pair per distinct player.
     *
     * A correct Fisher-Yates shuffle is used through [Collections.shuffle].
     * The first pair never immediately repeats [lastPair], and candidates are
     * scored to prefer changing both its asker and target when possible.
     */
    fun buildQuestionPairQueue(
        players: List<String>,
        lastPair: QuestionPair? = null,
        random: Random = Random(),
    ): List<QuestionPair> {
        val uniquePlayers = players.distinct()
        if (uniquePlayers.size < 2) return emptyList()

        val attempts = maxOf(24, uniquePlayers.size * 12)
        var best: List<QuestionPair>? = null
        var bestScore = Int.MIN_VALUE
        repeat(attempts) {
            val askers = uniquePlayers.shuffled(random)
            val targets = uniquePlayers.shuffled(random)
            if (targets.indices.any { targets[it] == askers[it] }) return@repeat
            val pairs = askers.indices.map { QuestionPair(askers[it], targets[it]) }
            val first = pairs.first()
            if (lastPair != null && first == lastPair) return@repeat

            var score = pairs.map { it.asker }.distinct().size +
                pairs.map { it.target }.distinct().size
            if (lastPair != null) {
                if (first.asker != lastPair.asker) score += 4
                if (first.target != lastPair.target) score += 4
                if (first.asker != lastPair.asker && first.target != lastPair.target) score += 6
            }
            if (score > bestScore) {
                best = pairs
                bestScore = score
            }
        }
        if (best != null) return best

        val askers = uniquePlayers.shuffled(random)
        for (offset in 1 until askers.size) {
            val targets = askers.drop(offset) + askers.take(offset)
            if (targets.indices.any { targets[it] == askers[it] }) continue
            val pairs = askers.indices.map { QuestionPair(askers[it], targets[it]) }
            if (lastPair == null || pairs.first() != lastPair) return pairs
        }

        error("Unable to create a non-self question pairing")
    }

    private fun <T> List<T>.shuffled(random: Random): List<T> =
        toMutableList().also { Collections.shuffle(it, random) }
}
