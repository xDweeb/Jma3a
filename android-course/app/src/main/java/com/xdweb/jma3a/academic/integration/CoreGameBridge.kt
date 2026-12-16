package com.xdweb.jma3a.academic.integration

import com.xdweb.jma3a.academic.data.AppSettings
import com.xdweb.jma3a.academic.data.ContentValidationException
import com.xdweb.jma3a.academic.data.GameHistoryEntry
import com.xdweb.jma3a.academic.data.GameHistoryRepository
import com.xdweb.jma3a.academic.data.RoundWordSelection
import com.xdweb.jma3a.academic.data.SettingsRepository
import com.xdweb.jma3a.academic.data.WordContentRepository
import com.xdweb.jma3a.academic.data.WordPackParser
import com.xdweb.jma3a.academic.game.GameLanguages
import com.xdweb.jma3a.academic.game.GameRound
import com.xdweb.jma3a.academic.game.GameSession
import com.xdweb.jma3a.academic.game.PlayStyle
import com.xdweb.jma3a.academic.game.RoundOptions
import com.xdweb.jma3a.academic.game.RoundOutcome
import com.xdweb.jma3a.academic.game.RoundPhase
import com.xdweb.jma3a.academic.game.WordPayload
import com.xdweb.jma3a.academic.setup.GameMode
import com.xdweb.jma3a.academic.setup.GameSetup
import java.util.Random as JavaRandom
import kotlin.random.Random as KotlinRandom
import com.xdweb.jma3a.academic.data.WinningSide as DataWinningSide
import com.xdweb.jma3a.academic.game.WinningSide as GameWinningSide

/**
 * Combined round handle returned to UI callers when starting or replaying a round.
 */
data class StartedRound(
    val session: GameSession,
    val round: GameRound,
    val wordSelection: RoundWordSelection,
    val payload: WordPayload,
)

/**
 * Pure Kotlin bridge between the offline data layer (`data/`) and the gameplay engine (`game/`).
 *
 * Keeps `GameEngine` free of Android dependencies while handling category normalization (`global` ->
 * empty set), `RoundWordSelection` -> `WordPayload` conversion, round startup/replay, and
 * privacy-safe `RoundOutcome` -> `GameHistoryEntry` persistence.
 */
class CoreGameBridge(
    private val contentRepository: WordContentRepository,
    private val historyRepository: GameHistoryRepository? = null,
    private val settingsRepository: SettingsRepository? = null,
) {

    /**
     * Normalizes UI/data category selections for [RoundOptions.selectedCategories].
     *
     * Data repositories recognize `"global"` as all categories, whereas [RoundOptions] requires
     * concrete category IDs or an empty set for all categories.
     */
    fun normalizeSelectedCategories(categoryIds: Collection<String>): Set<String> {
        if (categoryIds.isEmpty()) return emptySet()

        var includesAll = false
        val concreteIds = linkedSetOf<String>()
        for (rawId in categoryIds) {
            if (rawId.isBlank()) {
                throw ContentValidationException("Category ID must not be blank")
            }
            // Validate every requested category ID against the repository, including unknown IDs.
            contentRepository.getCategory(rawId)
            if (rawId == WordPackParser.ALL_CATEGORY_ID) {
                includesAll = true
            } else {
                concreteIds.add(rawId)
            }
        }
        return if (includesAll) emptySet() else concreteIds.toSet()
    }

    /**
     * Draws an offline entry for [mode] and converts it to a validated [WordPayload].
     */
    fun selectWordPayload(
        mode: GameMode,
        categoryIds: Collection<String> = emptySet(),
        random: KotlinRandom = KotlinRandom.Default,
    ): Pair<RoundWordSelection, WordPayload> {
        val normalized = normalizeSelectedCategories(categoryIds)
        val selection = contentRepository.selectRoundWords(mode, normalized, random)
        return selection to selection.toWordPayload()
    }

    /**
     * Creates a [GameSession], selects an offline [WordPayload] matching [setup] and
     * [selectedCategories], and immediately starts the first [GameRound].
     */
    fun startSession(
        setup: GameSetup,
        playStyle: PlayStyle = PlayStyle.QUESTIONS,
        selectedCategories: Collection<String> = emptySet(),
        outsiderCount: Int = 1,
        engineRandom: JavaRandom = JavaRandom(),
        wordRandom: KotlinRandom = KotlinRandom.Default,
    ): StartedRound {
        val normalizedCategories = normalizeSelectedCategories(selectedCategories)
        val options = RoundOptions(
            playStyle = playStyle,
            selectedCategories = normalizedCategories,
            outsiderCount = outsiderCount,
        )
        val session = GameSession(setup, options, engineRandom)
        val (selection, payload) = selectWordPayload(setup.mode, normalizedCategories, wordRandom)
        val round = session.startRound(payload)
        return StartedRound(
            session = session,
            round = round,
            wordSelection = selection,
            payload = payload,
        )
    }

    /**
     * Draws a new offline [WordPayload] using [session]'s mode and selected categories, then
     * calls [GameSession.replay].
     */
    fun replayRound(
        session: GameSession,
        wordRandom: KotlinRandom = KotlinRandom.Default,
    ): StartedRound {
        val (selection, payload) = selectWordPayload(
            mode = session.setup.mode,
            categoryIds = session.options.selectedCategories,
            random = wordRandom,
        )
        val round = session.replay(payload)
        return StartedRound(
            session = session,
            round = round,
            wordSelection = selection,
            payload = payload,
        )
    }

    /**
     * Converts a completed [RoundOutcome] into a privacy-safe [GameHistoryEntry] without storing
     * secret words or hidden player role assignments.
     */
    fun toHistoryEntry(
        outcome: RoundOutcome,
        setup: GameSetup,
        categoryId: String,
        playedAtEpochMillis: Long = System.currentTimeMillis(),
    ): GameHistoryEntry = GameHistoryEntry(
        playedAtEpochMillis = playedAtEpochMillis,
        mode = setup.mode,
        playerCount = setup.players.size,
        winningSide = outcome.winner.toDataWinningSide(),
        resultReason = outcome.reason.name,
        selectedCategoryId = categoryId,
        mrWhiteInvolved = setup.includeMrWhite,
    )

    /**
     * Persists a completed [RoundOutcome] to [GameHistoryRepository].
     */
    suspend fun recordCompletedRound(
        outcome: RoundOutcome,
        setup: GameSetup,
        categoryId: String,
        playedAtEpochMillis: Long = System.currentTimeMillis(),
    ): Long {
        val repo = checkNotNull(historyRepository) {
            "GameHistoryRepository is required to persist completed rounds"
        }
        return repo.insert(toHistoryEntry(outcome, setup, categoryId, playedAtEpochMillis))
    }

    /**
     * Convenience overload that extracts the completed [RoundOutcome] and `categoryId` from [round].
     */
    suspend fun recordCompletedRound(
        session: GameSession,
        round: GameRound,
        playedAtEpochMillis: Long = System.currentTimeMillis(),
    ): Long {
        val state = round.state
        check(state.phase == RoundPhase.COMPLETE && state.outcome != null) {
            "Round must be COMPLETE with a non-null outcome before recording history"
        }
        return recordCompletedRound(
            outcome = state.outcome,
            setup = session.setup,
            categoryId = state.categoryId,
            playedAtEpochMillis = playedAtEpochMillis,
        )
    }

    /**
     * Returns the active language code from [SettingsRepository], defaulting to `"ar"`.
     */
    fun activeLanguageCode(): String =
        settingsRepository?.getLanguage()?.code ?: AppSettings.DEFAULT_LANGUAGE.code
}

/**
 * Converts a data-layer [RoundWordSelection] into a game-engine [WordPayload], validating that all
 * four supported locales (`ar`, `fr`, `en`, `it`) are present.
 */
fun RoundWordSelection.toWordPayload(): WordPayload {
    require(normalWords.keys == GameLanguages.codes) {
        "normalWords must contain exactly ${GameLanguages.codes.sorted().joinToString(", ")}"
    }
    undercoverWords?.let { undercover ->
        require(undercover.keys == GameLanguages.codes) {
            "undercoverWords must contain exactly ${GameLanguages.codes.sorted().joinToString(", ")}"
        }
    }
    return WordPayload(
        categoryId = categoryId,
        normalWords = normalWords.toMap(),
        undercoverWords = undercoverWords?.toMap(),
    )
}

/**
 * Explicitly maps [game.WinningSide] (`null` for ties) to [data.WinningSide].
 */
fun GameWinningSide?.toDataWinningSide(): DataWinningSide = when (this) {
    GameWinningSide.GROUP -> DataWinningSide.GROUP
    GameWinningSide.HIDDEN -> DataWinningSide.HIDDEN
    null -> DataWinningSide.TIE
}
