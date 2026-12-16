package com.xdweb.jma3a.academic.data

import android.content.Context
import com.xdweb.jma3a.academic.data.Jma3aDatabaseHelper.GameHistoryTable
import com.xdweb.jma3a.academic.setup.GameMode
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class WinningSide {
    GROUP,
    HIDDEN,
    TIE,
}

/**
 * Completed round summary persisted without storing secret words or per-player roles.
 */
data class GameHistoryEntry(
    val id: Long = 0L,
    val playedAtEpochMillis: Long,
    val mode: GameMode,
    val playerCount: Int,
    val winningSide: WinningSide,
    val resultReason: String,
    val selectedCategoryId: String,
    val mrWhiteInvolved: Boolean = false,
)

interface GameHistoryRepository {
    suspend fun insert(entry: GameHistoryEntry): Long
    suspend fun getById(id: Long): GameHistoryEntry?
    suspend fun listNewestFirst(limit: Int? = null): List<GameHistoryEntry>
    suspend fun update(entry: GameHistoryEntry): Boolean
    suspend fun deleteById(id: Long): Boolean
    suspend fun clearAll(): Int
}

/**
 * Main-safe SQLite repository for completed-game history CRUD ordered newest-first.
 */
class SqliteGameHistoryRepository(
    private val session: SqlDatabaseSession,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : GameHistoryRepository {

    constructor(
        dbHelper: Jma3aDatabaseHelper,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(AndroidSqlDatabaseSession(dbHelper), ioDispatcher)

    constructor(
        context: Context,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(Jma3aDatabaseHelper(context.applicationContext), ioDispatcher)

    override suspend fun insert(entry: GameHistoryEntry): Long = withContext(ioDispatcher) {
        validateEntry(entry)
        session.inTransaction { tx ->
            tx.executeInsert(
                """
                INSERT INTO ${GameHistoryTable.NAME} (
                    ${GameHistoryTable.COL_PLAYED_AT_EPOCH_MS},
                    ${GameHistoryTable.COL_MODE},
                    ${GameHistoryTable.COL_PLAYER_COUNT},
                    ${GameHistoryTable.COL_WINNING_SIDE},
                    ${GameHistoryTable.COL_RESULT_REASON},
                    ${GameHistoryTable.COL_SELECTED_CATEGORY_ID},
                    ${GameHistoryTable.COL_MR_WHITE_INVOLVED}
                ) VALUES (?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(
                    entry.playedAtEpochMillis,
                    entry.mode.name,
                    entry.playerCount,
                    entry.winningSide.name,
                    entry.resultReason.trim(),
                    entry.selectedCategoryId.trim(),
                    if (entry.mrWhiteInvolved) 1 else 0,
                ),
            )
        }
    }

    override suspend fun getById(id: Long): GameHistoryEntry? = withContext(ioDispatcher) {
        if (id <= 0L) return@withContext null
        session.read { tx ->
            tx.queryFirst(
                "SELECT $SELECT_COLUMNS FROM ${GameHistoryTable.NAME} WHERE ${GameHistoryTable.COL_ID} = ? LIMIT 1",
                arrayOf(id.toString()),
                ::mapRow,
            )
        }
    }

    override suspend fun listNewestFirst(limit: Int?): List<GameHistoryEntry> = withContext(ioDispatcher) {
        if (limit != null) {
            require(limit > 0) { "Limit must be positive when specified" }
        }
        session.read { tx ->
            val sql = buildString {
                append("SELECT $SELECT_COLUMNS FROM ${GameHistoryTable.NAME} ")
                append("ORDER BY ${GameHistoryTable.COL_PLAYED_AT_EPOCH_MS} DESC, ${GameHistoryTable.COL_ID} DESC")
                if (limit != null) {
                    append(" LIMIT ?")
                }
            }
            val args = if (limit != null) arrayOf(limit.toString()) else emptyArray()
            tx.query(sql, args, ::mapRow)
        }
    }

    override suspend fun update(entry: GameHistoryEntry): Boolean = withContext(ioDispatcher) {
        require(entry.id > 0L) { "Cannot update GameHistoryEntry without a positive id" }
        validateEntry(entry)
        session.inTransaction { tx ->
            val affected = tx.executeUpdateDelete(
                """
                UPDATE ${GameHistoryTable.NAME} SET
                    ${GameHistoryTable.COL_PLAYED_AT_EPOCH_MS} = ?,
                    ${GameHistoryTable.COL_MODE} = ?,
                    ${GameHistoryTable.COL_PLAYER_COUNT} = ?,
                    ${GameHistoryTable.COL_WINNING_SIDE} = ?,
                    ${GameHistoryTable.COL_RESULT_REASON} = ?,
                    ${GameHistoryTable.COL_SELECTED_CATEGORY_ID} = ?,
                    ${GameHistoryTable.COL_MR_WHITE_INVOLVED} = ?
                WHERE ${GameHistoryTable.COL_ID} = ?
                """.trimIndent(),
                arrayOf(
                    entry.playedAtEpochMillis,
                    entry.mode.name,
                    entry.playerCount,
                    entry.winningSide.name,
                    entry.resultReason.trim(),
                    entry.selectedCategoryId.trim(),
                    if (entry.mrWhiteInvolved) 1 else 0,
                    entry.id,
                ),
            )
            affected > 0
        }
    }

    override suspend fun deleteById(id: Long): Boolean = withContext(ioDispatcher) {
        if (id <= 0L) return@withContext false
        session.inTransaction { tx ->
            val affected = tx.executeUpdateDelete(
                "DELETE FROM ${GameHistoryTable.NAME} WHERE ${GameHistoryTable.COL_ID} = ?",
                arrayOf(id),
            )
            affected > 0
        }
    }

    override suspend fun clearAll(): Int = withContext(ioDispatcher) {
        session.inTransaction { tx ->
            tx.executeUpdateDelete("DELETE FROM ${GameHistoryTable.NAME}")
        }
    }

    private fun validateEntry(entry: GameHistoryEntry) {
        require(entry.playedAtEpochMillis > 0L) { "playedAtEpochMillis must be positive" }
        require(entry.playerCount >= 3) { "playerCount must be at least 3" }
        require(entry.resultReason.isNotBlank()) { "resultReason must not be blank" }
        require(entry.selectedCategoryId.isNotBlank()) { "selectedCategoryId must not be blank" }
        if (entry.mrWhiteInvolved) {
            require(entry.mode == GameMode.UNDERCOVER && entry.playerCount >= 4) {
                "Mr White requires UNDERCOVER mode and at least 4 players"
            }
        }
    }

    private fun mapRow(row: SqlRowCursor): GameHistoryEntry = GameHistoryEntry(
        id = row.getLong(GameHistoryTable.COL_ID),
        playedAtEpochMillis = row.getLong(GameHistoryTable.COL_PLAYED_AT_EPOCH_MS),
        mode = GameMode.valueOf(row.getString(GameHistoryTable.COL_MODE)),
        playerCount = row.getInt(GameHistoryTable.COL_PLAYER_COUNT),
        winningSide = WinningSide.valueOf(row.getString(GameHistoryTable.COL_WINNING_SIDE)),
        resultReason = row.getString(GameHistoryTable.COL_RESULT_REASON),
        selectedCategoryId = row.getString(GameHistoryTable.COL_SELECTED_CATEGORY_ID),
        mrWhiteInvolved = row.getInt(GameHistoryTable.COL_MR_WHITE_INVOLVED) != 0,
    )

    private companion object {
        val SELECT_COLUMNS = listOf(
            GameHistoryTable.COL_ID,
            GameHistoryTable.COL_PLAYED_AT_EPOCH_MS,
            GameHistoryTable.COL_MODE,
            GameHistoryTable.COL_PLAYER_COUNT,
            GameHistoryTable.COL_WINNING_SIDE,
            GameHistoryTable.COL_RESULT_REASON,
            GameHistoryTable.COL_SELECTED_CATEGORY_ID,
            GameHistoryTable.COL_MR_WHITE_INVOLVED,
        ).joinToString(", ")
    }
}
