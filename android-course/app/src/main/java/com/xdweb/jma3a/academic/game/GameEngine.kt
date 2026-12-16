package com.xdweb.jma3a.academic.game

import com.xdweb.jma3a.academic.setup.GameMode
import com.xdweb.jma3a.academic.setup.GameSetup
import java.text.Normalizer
import java.util.Collections
import java.util.Locale
import java.util.Random

/** The supported discussion styles. */
enum class PlayStyle { QUESTIONS, ONE_WORD }

/** The complete set of language codes accepted by word payloads and guesses. */
object GameLanguages {
    /** Supported locale codes, in the same form used by the data layer. */
    val codes: Set<String> = setOf("ar", "fr", "en", "it")
}

/**
 * Round-level choices independent of player setup and word-bank content.
 *
 * [outsiderCount] defaults to one. Two outsiders require at least six players
 * and cannot be combined with Mr White.
 */
data class RoundOptions(
    val playStyle: PlayStyle = PlayStyle.QUESTIONS,
    val selectedCategories: Set<String> = emptySet(),
    val outsiderCount: Int = 1,
)

/**
 * Language-independent word-bank output for one selected category.
 *
 * Each word map must contain exactly the `ar`, `fr`, `en`, and `it` keys.
 */
data class WordPayload(
    val categoryId: String,
    val normalWords: Map<String, String>,
    val undercoverWords: Map<String, String>? = null,
)

/** Session tally for the two competing sides. */
data class SessionScore(val group: Int = 0, val hidden: Int = 0)

/** High-level state the UI needs to render; no unrevealed roles or words are exposed. */
enum class RoundPhase { REVEAL, DISCUSSION, VOTING, MR_WHITE_GUESS, COMPLETE }

/** Display-safe role labels used only for the current private reveal or final results. */
enum class RevealedRole { CIVILIAN, OUTSIDER, UNDERCOVER, MR_WHITE }

/** A single player's own private reveal. Undercover players receive no special role label. */
data class PrivateReveal(
    val player: String,
    val role: RevealedRole,
    val word: String?,
)

/** The question turn pairing chosen for discussion. */
data class QuestionPair(val asker: String, val target: String)

/** Result reasons remain stable for localization and analytics at the UI boundary. */
enum class ResultReason {
    CAUGHT_CLASSIC,
    CAUGHT_UNDERCOVER,
    WRONG_VOTE,
    TIE,
    MR_WHITE_CORRECT,
    MR_WHITE_WRONG,
}

/** The side awarded a point after a decisive result. */
enum class WinningSide { GROUP, HIDDEN }

/** Final vote and role summary, available only after the round is decided. */
data class RoundOutcome(
    val reason: ResultReason,
    val leaders: List<String>,
    val voteTotals: Map<String, Int>,
    val winner: WinningSide?,
    val roles: Map<String, RevealedRole>,
)

/** Immutable state snapshot safe for normal UI rendering. */
data class RoundState(
    val phase: RoundPhase,
    val categoryId: String,
    val players: List<String>,
    val revealIndex: Int,
    val currentPlayer: String?,
    val currentRevealVisible: Boolean,
    val nextVoter: String?,
    val guessingPlayer: String?,
    val votesSubmitted: Int,
    val questionPair: QuestionPair?,
    val outcome: RoundOutcome?,
)

/** Raised when a setup, option combination, or word payload violates game rules. */
class InvalidGameConfigurationException(message: String) : IllegalArgumentException(message)

/**
 * Owns one player's session score and the current round.
 *
 * A fresh [startRound] replaces all temporary round state but preserves scores.
 * [replay] is restricted to completed rounds; [resetForNewGame] clears scores.
 */
class GameSession(
    setup: GameSetup,
    options: RoundOptions = RoundOptions(),
    private val random: Random = Random(),
) {
    /** Detached, validated player setup. */
    val setup: GameSetup = setup.copy(players = setup.players.toList())

    /** Detached round options. */
    val options: RoundOptions = options.copy(selectedCategories = options.selectedCategories.toSet())

    /** Accumulated score for this session. */
    var score: SessionScore = SessionScore()
        private set

    /** Current round, if one has been started. */
    var activeRound: GameRound? = null
        private set

    init {
        validateSetupAndOptions(this.setup, this.options)
    }

    /**
     * Starts a fresh round from data-layer words, replacing any previous round.
     * Roles and reveal order use the injected [Random] instance.
     */
    fun startRound(words: WordPayload): GameRound {
        validatePayload(setup, options, words)
        val round = GameRound(setup, options, words.detached(), random) { outcome ->
            when (outcome.winner) {
                WinningSide.GROUP -> score = score.copy(group = score.group + 1)
                WinningSide.HIDDEN -> score = score.copy(hidden = score.hidden + 1)
                null -> Unit
            }
        }
        activeRound = round
        return round
    }

    /** Replays a completed round with the same roster/options and preserves its score. */
    fun replay(words: WordPayload): GameRound {
        check(activeRound?.state?.phase == RoundPhase.COMPLETE) {
            "Replay is available only after a round is complete"
        }
        return startRound(words)
    }

    /** Resets the session score and discards any current round's temporary state. */
    fun resetForNewGame() {
        score = SessionScore()
        activeRound = null
    }

    private companion object {
        fun validateSetupAndOptions(setup: GameSetup, options: RoundOptions) {
            if (setup.players.size < 3) invalid("At least three players are required")
            if (setup.players.any { it.isBlank() || it != it.trim() }) {
                invalid("Player names must be non-empty and trimmed")
            }
            if (setup.players.map { it.lowercase(Locale.ROOT) }.toSet().size != setup.players.size) {
                invalid("Player names must be unique")
            }
            if (setup.includeMrWhite && (setup.mode != GameMode.UNDERCOVER || setup.players.size < 4)) {
                invalid("Mr White requires Undercover and at least four players")
            }
            if (options.outsiderCount !in 1..2) invalid("Outsider count must be one or two")
            if (options.outsiderCount == 2 && setup.players.size < 6) {
                invalid("Two outsiders require at least six players")
            }
            if (setup.includeMrWhite && options.outsiderCount != 1) {
                invalid("Mr White rounds require exactly one Undercover player")
            }
            if (options.selectedCategories.any { it.isBlank() }) {
                invalid("Selected category IDs must be non-empty")
            }
        }

        fun validatePayload(setup: GameSetup, options: RoundOptions, words: WordPayload) {
            if (words.categoryId.isBlank()) invalid("Category ID must be non-empty")
            if (options.selectedCategories.isNotEmpty() && words.categoryId !in options.selectedCategories) {
                invalid("Word payload category was not selected")
            }
            validateWordMap("normalWords", words.normalWords)
            if (setup.mode == GameMode.UNDERCOVER) {
                val undercoverWords = words.undercoverWords
                    ?: invalid("Undercover rounds require related undercover words")
                validateWordMap("undercoverWords", undercoverWords)
            }
        }

        private fun validateWordMap(label: String, words: Map<String, String>) {
            if (words.keys != GameLanguages.codes) {
                invalid("$label must contain exactly ar, fr, en, and it")
            }
            if (words.values.any { it.isBlank() }) invalid("$label values must be non-empty")
        }

        private fun invalid(message: String): Nothing =
            throw InvalidGameConfigurationException(message)
    }
}

/**
 * Stateful, single-round rules engine. Hidden assignments remain private and
 * are exposed only one player at a time through [showCurrentReveal].
 */
class GameRound internal constructor(
    setup: GameSetup,
    private val options: RoundOptions,
    private val words: WordPayload,
    private val random: Random,
    private val onScored: (RoundOutcome) -> Unit,
) {
    private enum class HiddenRole { CIVILIAN, CLASSIC_OUTSIDER, UNDERCOVER, MR_WHITE }

    private val roster = setup.players.toList()
    private val assignments: Map<String, HiddenRole>
    private val order: List<String>
    private val votes = linkedMapOf<String, String>()
    private var phase = RoundPhase.REVEAL
    private var revealIndex = 0
    private var revealVisible = false
    private var outcome: RoundOutcome? = null
    private var pendingMrWhiteLeaders: List<String>? = null
    private var pendingMrWhiteTotals: Map<String, Int>? = null
    private var questionQueue = emptyList<QuestionPair>()
    private var lastQuestionPair: QuestionPair? = null
    private var questionPair: QuestionPair? = null

    init {
        order = roster.shuffled(random)
        val roleOrder = roster.shuffled(random)
        val roles = roster.associateWith { HiddenRole.CIVILIAN }.toMutableMap()
        val hiddenCount = if (setup.includeMrWhite) 1 else options.outsiderCount
        val hiddenPlayers = roleOrder.take(hiddenCount)
        when (setup.mode) {
            GameMode.CLASSIC -> hiddenPlayers.forEach { roles[it] = HiddenRole.CLASSIC_OUTSIDER }
            GameMode.UNDERCOVER -> hiddenPlayers.forEach { roles[it] = HiddenRole.UNDERCOVER }
        }
        if (setup.includeMrWhite) roles[roleOrder[1]] = HiddenRole.MR_WHITE
        assignments = roles.toMap()
    }

    /** Current UI-safe state snapshot. Partial votes and unrevealed roles are omitted. */
    val state: RoundState
        get() = RoundState(
            phase = phase,
            categoryId = words.categoryId,
            players = roster,
            revealIndex = revealIndex,
            currentPlayer = if (phase == RoundPhase.REVEAL) order[revealIndex] else null,
            currentRevealVisible = revealVisible,
            nextVoter = if (phase == RoundPhase.VOTING) order.firstOrNull { it !in votes } else null,
            guessingPlayer = if (phase == RoundPhase.MR_WHITE_GUESS) pendingMrWhiteLeaders?.singleOrNull() else null,
            votesSubmitted = votes.size,
            questionPair = questionPair,
            outcome = outcome,
        )

    /**
     * Reveals only the currently active player's information.
     *
     * Undercover players see their related word but are presented as civilians,
     * matching the web game's non-disclosure behavior.
     */
    fun showCurrentReveal(language: String): PrivateReveal {
        check(phase == RoundPhase.REVEAL) { "Private reveals are available only during reveal" }
        require(language in GameLanguages.codes) { "Unsupported language: $language" }
        revealVisible = true
        val player = order[revealIndex]
        return when (assignments.getValue(player)) {
            HiddenRole.CIVILIAN -> PrivateReveal(player, RevealedRole.CIVILIAN, words.normalWords.getValue(language))
            HiddenRole.CLASSIC_OUTSIDER -> PrivateReveal(player, RevealedRole.OUTSIDER, null)
            HiddenRole.UNDERCOVER -> PrivateReveal(
                player,
                RevealedRole.CIVILIAN,
                words.undercoverWords!!.getValue(language),
            )
            HiddenRole.MR_WHITE -> PrivateReveal(player, RevealedRole.MR_WHITE, null)
        }
    }

    /** Returns the selected-language words for the final results screen only. */
    fun resultWords(language: String): Pair<String, String?> {
        check(phase == RoundPhase.COMPLETE) { "Round words are revealed after the result only" }
        require(language in GameLanguages.codes) { "Unsupported language: $language" }
        return words.normalWords.getValue(language) to words.undercoverWords?.get(language)
    }

    /** Hides the current reveal and advances; the last player enters discussion. */
    fun advanceReveal() {
        check(phase == RoundPhase.REVEAL) { "Reveal sequence is already complete" }
        check(revealVisible) { "Reveal the current player's information before advancing" }
        revealVisible = false
        if (revealIndex + 1 == order.size) {
            phase = RoundPhase.DISCUSSION
            if (options.playStyle == PlayStyle.QUESTIONS) setNextQuestionPair()
        } else {
            revealIndex += 1
        }
    }

    /** Returns the next non-self question pair during Questions-style discussion. */
    fun nextQuestionPair(): QuestionPair {
        check(phase == RoundPhase.DISCUSSION && options.playStyle == PlayStyle.QUESTIONS) {
            "Question pairs are available only during Questions-style discussion"
        }
        setNextQuestionPair()
        return questionPair!!
    }

    /** Starts the single private vote round. */
    fun beginVoting() {
        check(phase == RoundPhase.DISCUSSION) { "Voting can begin only after discussion" }
        phase = RoundPhase.VOTING
    }

    /**
     * Submits one private vote. Self-votes, unknown IDs, and duplicate voters
     * are rejected. The result is produced only after every player has voted.
     */
    fun submitVote(voter: String, target: String) {
        check(phase == RoundPhase.VOTING) { "Votes are accepted only during voting" }
        require(voter in roster) { "Unknown voter: $voter" }
        require(target in roster) { "Unknown vote target: $target" }
        require(voter != target) { "Players cannot vote for themselves" }
        require(voter !in votes) { "Player has already voted: $voter" }
        votes[voter] = target
        if (votes.size == roster.size) finishVoting()
    }

    /**
     * Submits Mr White's one allowed guess in the selected active language.
     * Normalization trims/collapses whitespace, ignores case and diacritics.
     */
    fun submitMrWhiteGuess(guess: String, language: String) {
        check(phase == RoundPhase.MR_WHITE_GUESS) { "A Mr White guess is not currently expected" }
        require(language in GameLanguages.codes) { "Unsupported language: $language" }
        require(guess.isNotBlank()) { "Guess must not be empty" }
        val correct = normalizeGuess(guess) == normalizeGuess(words.normalWords.getValue(language))
        val reason = if (correct) ResultReason.MR_WHITE_CORRECT else ResultReason.MR_WHITE_WRONG
        finish(
            RoundOutcome(
                reason = reason,
                leaders = pendingMrWhiteLeaders!!,
                voteTotals = pendingMrWhiteTotals!!,
                winner = if (correct) WinningSide.HIDDEN else WinningSide.GROUP,
                roles = resultRoles(),
            ),
        )
    }

    private fun finishVoting() {
        val totals = roster.associateWith { 0 }.toMutableMap()
        votes.values.forEach { target -> totals[target] = totals.getValue(target) + 1 }
        val highest = totals.values.maxOrNull()!!
        val leaders = roster.filter { totals.getValue(it) == highest }
        val immutableTotals = totals.toMap()
        if (leaders.size > 1) {
            finish(RoundOutcome(ResultReason.TIE, leaders, immutableTotals, null, resultRoles()))
            return
        }
        val leader = leaders.single()
        val role = assignments.getValue(leader)
        if (role == HiddenRole.MR_WHITE) {
            pendingMrWhiteLeaders = leaders
            pendingMrWhiteTotals = immutableTotals
            phase = RoundPhase.MR_WHITE_GUESS
            return
        }
        val groupWon = role == HiddenRole.CLASSIC_OUTSIDER || role == HiddenRole.UNDERCOVER
        val reason = when {
            groupWon && role == HiddenRole.CLASSIC_OUTSIDER -> ResultReason.CAUGHT_CLASSIC
            groupWon -> ResultReason.CAUGHT_UNDERCOVER
            else -> ResultReason.WRONG_VOTE
        }
        finish(
            RoundOutcome(
                reason,
                leaders,
                immutableTotals,
                if (groupWon) WinningSide.GROUP else WinningSide.HIDDEN,
                resultRoles(),
            ),
        )
    }

    private fun finish(finalOutcome: RoundOutcome) {
        check(phase != RoundPhase.COMPLETE) { "Round is already complete" }
        outcome = finalOutcome
        phase = RoundPhase.COMPLETE
        if (finalOutcome.winner != null) onScored(finalOutcome)
    }

    private fun resultRoles(): Map<String, RevealedRole> =
        assignments.mapValues { (_, role) ->
            when (role) {
                HiddenRole.CIVILIAN -> RevealedRole.CIVILIAN
                HiddenRole.CLASSIC_OUTSIDER -> RevealedRole.OUTSIDER
                HiddenRole.UNDERCOVER -> RevealedRole.UNDERCOVER
                HiddenRole.MR_WHITE -> RevealedRole.MR_WHITE
            }
        }

    private fun setNextQuestionPair() {
        if (questionQueue.isEmpty()) {
            questionQueue = QuestionPairing.buildQuestionPairQueue(roster, lastQuestionPair, random)
        }
        questionPair = questionQueue.first()
        questionQueue = questionQueue.drop(1)
        lastQuestionPair = questionPair
    }

    private fun normalizeGuess(value: String): String {
        val decomposed = Normalizer.normalize(value.trim(), Normalizer.Form.NFKD).lowercase(Locale.ROOT)
        val cleaned = buildString {
            var index = 0
            while (index < decomposed.length) {
                val codePoint = Character.codePointAt(decomposed, index)
                val type = Character.getType(codePoint)
                val isMark = type == Character.NON_SPACING_MARK.toInt() ||
                    type == Character.COMBINING_SPACING_MARK.toInt() ||
                    type == Character.ENCLOSING_MARK.toInt()
                if (!isMark && codePoint != 0x0640) appendCodePoint(codePoint)
                index += Character.charCount(codePoint)
            }
        }
        return cleaned.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
    }
}

private fun WordPayload.detached(): WordPayload = copy(
    normalWords = normalWords.toMap(),
    undercoverWords = undercoverWords?.toMap(),
)

private fun <T> List<T>.shuffled(random: Random): List<T> =
    toMutableList().also { Collections.shuffle(it, random) }
