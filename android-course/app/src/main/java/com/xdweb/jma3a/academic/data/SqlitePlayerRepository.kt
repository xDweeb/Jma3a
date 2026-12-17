package com.xdweb.jma3a.academic.data

import android.content.Context
import com.xdweb.jma3a.academic.data.Jma3aDatabaseHelper.PlayersTable
import com.xdweb.jma3a.academic.setup.PlayerRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Main-safe SQLite implementation of [PlayerRepository] preserving display spelling and order.
 */
class SqlitePlayerRepository(
    private val session: SqlDatabaseSession,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PlayerRepository {

    constructor(
        dbHelper: Jma3aDatabaseHelper,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(AndroidSqlDatabaseSession(dbHelper), ioDispatcher)

    constructor(
        context: Context,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(Jma3aDatabaseHelper(context.applicationContext), ioDispatcher)

    override suspend fun loadPlayers(): List<String> = withContext(ioDispatcher) {
        session.read { tx ->
            tx.query(
                "SELECT ${PlayersTable.COL_DISPLAY_NAME} FROM ${PlayersTable.NAME} ORDER BY ${PlayersTable.COL_POSITION} ASC",
            ) { row ->
                row.getString(PlayersTable.COL_DISPLAY_NAME)
            }
        }
    }

    override suspend fun replacePlayers(players: List<String>) = withContext(ioDispatcher) {
        session.inTransaction { tx ->
            tx.executeUpdateDelete("DELETE FROM ${PlayersTable.NAME}")
            players.forEachIndexed { index, rawName ->
                insertPlayerRow(tx, rawName, index)
            }
        }
    }

    suspend fun addPlayer(rawName: String) = withContext(ioDispatcher) {
        session.inTransaction { tx ->
            val maxPosition = tx.queryFirst(
                "SELECT COALESCE(MAX(${PlayersTable.COL_POSITION}), -1) AS max_pos FROM ${PlayersTable.NAME}",
            ) { row ->
                row.getInt("max_pos")
            } ?: -1
            insertPlayerRow(tx, rawName, maxPosition + 1)
        }
    }

    suspend fun removePlayer(rawName: String): Boolean = withContext(ioDispatcher) {
        val normalized = normalizeName(rawName)
        if (normalized.isEmpty()) return@withContext false

        session.inTransaction { tx ->
            val deleted = tx.executeUpdateDelete(
                "DELETE FROM ${PlayersTable.NAME} WHERE ${PlayersTable.COL_NORMALIZED_NAME} = ?",
                arrayOf(normalized),
            )
            if (deleted > 0) {
                compactPositions(tx)
            }
            deleted > 0
        }
    }

    suspend fun clearPlayers() {
        replacePlayers(emptyList())
    }

    private fun insertPlayerRow(tx: SqlTransaction, rawName: String, position: Int) {
        val displayName = rawName.trim()
        require(displayName.isNotEmpty()) { "Player name must not be blank" }
        val normalized = normalizeName(displayName)
        try {
            tx.executeInsert(
                """
                INSERT INTO ${PlayersTable.NAME} (
                    ${PlayersTable.COL_DISPLAY_NAME},
                    ${PlayersTable.COL_NORMALIZED_NAME},
                    ${PlayersTable.COL_POSITION}
                ) VALUES (?, ?, ?)
                """.trimIndent(),
                arrayOf(displayName, normalized, position),
            )
        } catch (ex: SqlConstraintViolationException) {
            throw IllegalArgumentException("Duplicate player name '$displayName'", ex)
        }
    }

    private fun compactPositions(tx: SqlTransaction) {
        val remaining = tx.query(
            "SELECT ${PlayersTable.COL_ID}, ${PlayersTable.COL_POSITION} FROM ${PlayersTable.NAME} ORDER BY ${PlayersTable.COL_POSITION} ASC",
        ) { row ->
            row.getLong(PlayersTable.COL_ID) to row.getInt(PlayersTable.COL_POSITION)
        }
        remaining.forEachIndexed { targetPos, (rowId, currentPos) ->
            if (currentPos != targetPos) {
                tx.executeUpdateDelete(
                    "UPDATE ${PlayersTable.NAME} SET ${PlayersTable.COL_POSITION} = ? WHERE ${PlayersTable.COL_ID} = ?",
                    arrayOf(targetPos, rowId),
                )
            }
        }
    }

    private fun normalizeName(rawName: String): String =
        rawName.trim().lowercase(Locale.ROOT)
}
