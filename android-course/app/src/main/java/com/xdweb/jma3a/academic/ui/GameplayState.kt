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
import kotlinx.coroutines.cancel
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import com.xdweb.jma3a.academic.game.GameSession
import com.xdweb.jma3a.academic.game.GameRound
import com.xdweb.jma3a.academic.game.RoundOptions
import com.xdweb.jma3a.academic.game.RoundPhase

class GameplayState : ViewModel() {
    private val stateScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    var options = RoundOptions()
    var step = 0
    var session: GameSession? = null
    var contentRepository: WordContentRepository? = null
    var historyRepository: GameHistoryRepository? = null
    var settingsRepository: SettingsRepository? = null
    var playerRepository: SqlitePlayerRepository? = null
    var bridge: CoreGameBridge? = null
    val recordedRounds: MutableSet<GameRound> = mutableSetOf()
    var historyEntries: List<GameHistoryEntry> = emptyList()
    var historyLoaded: Boolean = false
    var rosterHydrated: Boolean = false
    var rosterPersistenceFailed: Boolean = false
        private set
    var historyPersistenceFailed: Boolean = false
        private set

    private var latestRoster: List<String> = emptyList()
    private var rosterRevision = 0L
    private var rosterWriteRunning = false
    private val historyWriteJobs = mutableSetOf<Job>()

    /** Serializes roster snapshots and coalesces rapid edits to the newest roster. */
    fun persistRoster(players: List<String>) {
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
                android.util.Log.e("GameplayState", "Could not persist completed round", error)
            }
        }
        historyWriteJobs.add(job)
        job.invokeOnCompletion { historyWriteJobs.remove(job) }
    }

    /** Waits for an in-flight result insert before history is queried. */
    suspend fun awaitHistoryWrite() {
        while (historyWriteJobs.isNotEmpty()) historyWriteJobs.toList().joinAll()
    }

    override fun onCleared() {
        stateScope.cancel()
        super.onCleared()
    }
}
