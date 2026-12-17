package com.xdweb.jma3a.academic.ui

import com.xdweb.jma3a.academic.data.GameHistoryEntry
import com.xdweb.jma3a.academic.data.GameHistoryRepository
import com.xdweb.jma3a.academic.data.SettingsRepository
import com.xdweb.jma3a.academic.data.SqlitePlayerRepository
import com.xdweb.jma3a.academic.data.WordContentRepository
import com.xdweb.jma3a.academic.integration.CoreGameBridge
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import java.util.Collections
import java.util.WeakHashMap
import com.xdweb.jma3a.academic.game.GameSession
import com.xdweb.jma3a.academic.game.GameRound
import com.xdweb.jma3a.academic.game.RoundOptions
import com.xdweb.jma3a.academic.game.RoundPhase

enum class PersistenceError { PLAYER_ROSTER, GAME_HISTORY }

class GameplayState : ViewModel() {
    private val stateScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    var options = RoundOptions()
    var step = 0
    var optionsScrollY = 0
    var session: GameSession? = null
    var contentRepository: WordContentRepository? = null
    var historyRepository: GameHistoryRepository? = null
    var settingsRepository: SettingsRepository? = null
    var playerRepository: SqlitePlayerRepository? = null
    var bridge: CoreGameBridge? = null
    var contentLoading: Boolean = false
    var contentLoadError: String? = null
    private val recordedRounds: MutableSet<GameRound> =
        Collections.newSetFromMap(WeakHashMap())
    private val celebratedRounds: MutableSet<GameRound> =
        Collections.newSetFromMap(WeakHashMap())
    private val mrWhiteAlertedRounds: MutableSet<GameRound> =
        Collections.newSetFromMap(WeakHashMap())
    val persistenceErrors = Channel<PersistenceError>(Channel.BUFFERED)
    var historyEntries: List<GameHistoryEntry> = emptyList()
    var historyLoaded: Boolean = false
    var rosterHydrated: Boolean = false
    var rosterLoadFailed: Boolean = false
    var rosterPersistenceFailed: Boolean = false
        private set
    var historyPersistenceFailed: Boolean = false
        private set

    private var latestRoster: List<String> = emptyList()
    private var rosterRevision = 0L
    private var rosterWriteRunning = false
    private var contentLoadJob: Job? = null
    private val historyWriteJobs = mutableSetOf<Job>()

    /** Loads the offline word bank once in the retained state scope across Activity recreation. */
    fun loadContentIfNeeded(
        retry: Boolean = false,
        loader: suspend () -> WordContentRepository,
    ): Job? {
        if (bridge != null) return null
        contentLoadJob?.takeIf { it.isActive }?.let { return it }
        if (contentLoadError != null && !retry) return null

        contentLoading = true
        return stateScope.launch {
            try {
                val content = loader()
                contentRepository = content
                bridge = CoreGameBridge(content, historyRepository, settingsRepository)
                contentLoadError = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                contentLoadError = error.message ?: "Unknown content error"
                android.util.Log.e("GameplayState", "Could not load offline word content", error)
            } finally {
                contentLoading = false
            }
        }.also { contentLoadJob = it }
    }

    /** Serializes roster snapshots and coalesces rapid edits to the newest roster. */
    fun persistRoster(players: List<String>) {
        if (!rosterHydrated && !rosterLoadFailed) return
        rosterHydrated = true
        rosterLoadFailed = false
        latestRoster = players.toList()
        rosterRevision += 1
        rosterPersistenceFailed = false
        if (rosterWriteRunning) return
        rosterWriteRunning = true
        stateScope.launch {
            try {
                while (true) {
                    val revision = rosterRevision
                    checkNotNull(playerRepository).replacePlayers(latestRoster)
                    if (revision == rosterRevision) break
                }
                rosterPersistenceFailed = false
            } catch (error: Exception) {
                rosterPersistenceFailed = true
                persistenceErrors.trySend(PersistenceError.PLAYER_ROSTER)
                android.util.Log.e("GameplayState", "Could not persist player roster", error)
            } finally {
                rosterWriteRunning = false
            }
        }
    }

    /** Records a completed round at most once while the activity is recreated. */
    fun recordCompletedRound(round: GameRound) {
        if (round.state.phase != RoundPhase.COMPLETE || !recordedRounds.add(round)) return
        val currentSession = checkNotNull(session)
        val job = stateScope.launch {
            try {
                checkNotNull(bridge).recordCompletedRound(currentSession, round)
                historyLoaded = false
                historyPersistenceFailed = false
            } catch (error: Exception) {
                recordedRounds.remove(round)
                historyPersistenceFailed = true
                persistenceErrors.trySend(PersistenceError.GAME_HISTORY)
                android.util.Log.e("GameplayState", "Could not persist completed round", error)
            }
        }
        historyWriteJobs.add(job)
        job.invokeOnCompletion { historyWriteJobs.remove(job) }
    }

    /** Returns true only the first time [round] enters celebratory result presentation. */
    fun markRoundCelebrated(round: GameRound): Boolean = celebratedRounds.add(round)

    /** Returns true only the first time [round] enters Mr White's guess phase. */
    fun markMrWhiteAlertPlayed(round: GameRound): Boolean = mrWhiteAlertedRounds.add(round)

    /** Waits for an in-flight result insert before history is queried. */
    suspend fun awaitHistoryWrite() {
        while (historyWriteJobs.isNotEmpty()) historyWriteJobs.toList().joinAll()
    }

    fun persistenceErrorsFlow() = persistenceErrors.receiveAsFlow()

    override fun onCleared() {
        stateScope.cancel()
        super.onCleared()
    }
}
