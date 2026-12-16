package com.xdweb.jma3a.academic.data

import android.content.Context
import com.xdweb.jma3a.academic.data.Jma3aDatabaseHelper.GameHistoryTable
import com.xdweb.jma3a.academic.setup.GameMode
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet
import java.sql.SQLException
import java.sql.Statement
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@Config(sdk = [28])
class SqlitePersistenceTest {

    private lateinit var dbFile: File
    private lateinit var session: JdbcSqliteDatabaseSession
    private lateinit var ioExecutor: java.util.concurrent.ExecutorService
    private lateinit var playerRepository: SqlitePlayerRepository
    private lateinit var historyRepository: SqliteGameHistoryRepository

    @Before
    fun setUp() {
        dbFile = File.createTempFile("test_jma3a_", ".db")
        session = JdbcSqliteDatabaseSession(dbFile)
        session.inTransaction { tx ->
            Jma3aDatabaseHelper.applySchemaV1 { sql -> tx.execSql(sql) }
        }
        ioExecutor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "test-db-io")
        }
        val dispatcher = ioExecutor.asCoroutineDispatcher()
        playerRepository = SqlitePlayerRepository(session, dispatcher)
        historyRepository = SqliteGameHistoryRepository(session, dispatcher)
    }

    @After
    fun tearDown() {
        session.close()
        ioExecutor.shutdownNow()
        dbFile.delete()
    }

    @Test
    fun playersPreserveOrderDisplaySpellingAndCrud() = runBlocking {
        assertEquals(emptyList<String>(), playerRepository.loadPlayers())

        val initial = listOf("Rim", "أمل", "Jean-Luc", "YOUSSEF")
        playerRepository.replacePlayers(initial)
        assertEquals(initial, playerRepository.loadPlayers())

        playerRepository.addPlayer("Sofia")
        assertEquals(listOf("Rim", "أمل", "Jean-Luc", "YOUSSEF", "Sofia"), playerRepository.loadPlayers())

        assertTrue(playerRepository.removePlayer("jean-luc"))
        assertFalse(playerRepository.removePlayer("Unknown"))
        assertEquals(listOf("Rim", "أمل", "YOUSSEF", "Sofia"), playerRepository.loadPlayers())

        playerRepository.replacePlayers(emptyList())
        assertEquals(emptyList<String>(), playerRepository.loadPlayers())
    }

    @Test
    fun replacePlayersRollsBackTransactionOnDuplicateOrBlank() = runBlocking {
        val validRoster = listOf("Rim", "Ali", "Jad")
        playerRepository.replacePlayers(validRoster)

        var duplicateFailed = false
        try {
            playerRepository.replacePlayers(listOf("Nadia", "nadia", "Omar"))
        } catch (_: IllegalArgumentException) {
            duplicateFailed = true
        }
        assertTrue("Expected duplicate name rejection", duplicateFailed)
        assertEquals(validRoster, playerRepository.loadPlayers())

        var blankFailed = false
        try {
            playerRepository.replacePlayers(listOf("Nadia", "   "))
        } catch (_: IllegalArgumentException) {
            blankFailed = true
        }
        assertTrue("Expected blank name rejection", blankFailed)
        assertEquals(validRoster, playerRepository.loadPlayers())
    }

    @Test
    fun databaseOperationsRunOffCallerThread() = runBlocking {
        val callerThreadName = Thread.currentThread().name
        val trackingExecutor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "dedicated-io-worker")
        }
        try {
            val dispatcher = trackingExecutor.asCoroutineDispatcher()
            val repo = SqlitePlayerRepository(session, dispatcher)
            repo.replacePlayers(listOf("Amina", "Karim", "Lina"))
            val workerThreadName = trackingExecutor.submit<String> {
                Thread.currentThread().name
            }.get()
            assertTrue(workerThreadName != callerThreadName)
            assertEquals(listOf("Amina", "Karim", "Lina"), repo.loadPlayers())
        } finally {
            trackingExecutor.shutdownNow()
        }
    }

    @Test
    fun gameHistorySupportsCrudAndNewestFirstOrdering() = runBlocking {
        val olderId = historyRepository.insert(
            GameHistoryEntry(
                playedAtEpochMillis = 1_000L,
                mode = GameMode.CLASSIC,
                playerCount = 4,
                winningSide = WinningSide.GROUP,
                resultReason = "caughtClassic",
                selectedCategoryId = "food",
                mrWhiteInvolved = false,
            ),
        )
        val newestId = historyRepository.insert(
            GameHistoryEntry(
                playedAtEpochMillis = 3_000L,
                mode = GameMode.UNDERCOVER,
                playerCount = 5,
                winningSide = WinningSide.HIDDEN,
                resultReason = "mrWhiteCorrect",
                selectedCategoryId = "moroccanCulture",
                mrWhiteInvolved = true,
            ),
        )
        val middleId = historyRepository.insert(
            GameHistoryEntry(
                playedAtEpochMillis = 2_000L,
                mode = GameMode.UNDERCOVER,
                playerCount = 4,
                winningSide = WinningSide.TIE,
                resultReason = "tie",
                selectedCategoryId = "animals",
                mrWhiteInvolved = false,
            ),
        )

        val ordered = historyRepository.listNewestFirst()
        assertEquals(listOf(newestId, middleId, olderId), ordered.map { it.id })
        assertEquals(listOf(newestId, middleId), historyRepository.listNewestFirst(limit = 2).map { it.id })

        val fetched = historyRepository.getById(newestId)
        assertNotNull(fetched)
        assertEquals(GameMode.UNDERCOVER, fetched!!.mode)
        assertEquals(5, fetched.playerCount)
        assertEquals(WinningSide.HIDDEN, fetched.winningSide)
        assertEquals("mrWhiteCorrect", fetched.resultReason)
        assertEquals("moroccanCulture", fetched.selectedCategoryId)
        assertTrue(fetched.mrWhiteInvolved)

        val updated = historyRepository.update(
            fetched.copy(winningSide = WinningSide.GROUP, resultReason = "mrWhiteWrong"),
        )
        assertTrue(updated)
        assertEquals(WinningSide.GROUP, historyRepository.getById(newestId)?.winningSide)

        assertTrue(historyRepository.deleteById(middleId))
        assertNull(historyRepository.getById(middleId))
        assertEquals(listOf(newestId, olderId), historyRepository.listNewestFirst().map { it.id })

        assertEquals(2, historyRepository.clearAll())
        assertEquals(emptyList<GameHistoryEntry>(), historyRepository.listNewestFirst())
    }

    @Test
    fun gameHistorySchemaOmitsSecretWordsAndValidatesConstraints() = runBlocking {
        val columns = session.read { tx ->
            tx.query("PRAGMA table_info(${GameHistoryTable.NAME})") { row ->
                row.getString("name")
            }
        }
        assertFalse(columns.any { it.contains("word") || it.contains("player_name") || it.contains("role") })

        var rejectedSmallRoster = false
        try {
            historyRepository.insert(
                GameHistoryEntry(
                    playedAtEpochMillis = 1_000L,
                    mode = GameMode.CLASSIC,
                    playerCount = 2,
                    winningSide = WinningSide.GROUP,
                    resultReason = "caughtClassic",
                    selectedCategoryId = "food",
                ),
            )
        } catch (_: IllegalArgumentException) {
            rejectedSmallRoster = true
        }
        assertTrue(rejectedSmallRoster)

        var rejectedMrWhiteClassic = false
        try {
            historyRepository.insert(
                GameHistoryEntry(
                    playedAtEpochMillis = 1_000L,
                    mode = GameMode.CLASSIC,
                    playerCount = 4,
                    winningSide = WinningSide.GROUP,
                    resultReason = "caughtClassic",
                    selectedCategoryId = "food",
                    mrWhiteInvolved = true,
                ),
            )
        } catch (_: IllegalArgumentException) {
            rejectedMrWhiteClassic = true
        }
        assertTrue(rejectedMrWhiteClassic)
    }

    @Test
    fun databaseHelperConfiguresSchemaVersionAndUpgradeIdempotently() {
        val context: Context = RuntimeEnvironment.getApplication()
        val helper = Jma3aDatabaseHelper(context, databaseName = "helper_meta_check.db")
        assertEquals("helper_meta_check.db", helper.databaseName)
        SqlitePlayerRepository(context)
        SqliteGameHistoryRepository(context)
        helper.close()

        val freshFile = File.createTempFile("test_upgrade_", ".db")
        val freshSession = JdbcSqliteDatabaseSession(freshFile)
        try {
            freshSession.inTransaction { tx ->
                Jma3aDatabaseHelper.applyUpgrade(0, Jma3aDatabaseHelper.DATABASE_VERSION) { sql ->
                    tx.execSql(sql)
                }
                Jma3aDatabaseHelper.applyUpgrade(0, Jma3aDatabaseHelper.DATABASE_VERSION) { sql ->
                    tx.execSql(sql)
                }
            }
            val tables = freshSession.read { tx ->
                tx.query(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name IN ('players', 'game_history') ORDER BY name",
                ) { row -> row.getString("name") }
            }
            assertEquals(listOf("game_history", "players"), tables)
        } finally {
            freshSession.close()
            freshFile.delete()
        }
    }
}

/**
 * Real SQLite 3.x [SqlDatabaseSession] backed by sqlite-jdbc so SQL DDL, constraints,
 * parameterized queries, and transaction rollbacks run identically on ARM64 and x86_64 hosts.
 */
private class JdbcSqliteDatabaseSession(dbFile: File) : SqlDatabaseSession {
    private val connection: Connection = DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}")

    @Synchronized
    override fun <T> inTransaction(block: (SqlTransaction) -> T): T {
        val previousAutoCommit = connection.autoCommit
        connection.autoCommit = false
        return try {
            val result = block(JdbcSqlTransaction(connection))
            connection.commit()
            result
        } catch (ex: Throwable) {
            try {
                connection.rollback()
            } catch (_: SQLException) {
            }
            throw ex
        } finally {
            connection.autoCommit = previousAutoCommit
        }
    }

    @Synchronized
    override fun <T> read(block: (SqlTransaction) -> T): T = block(JdbcSqlTransaction(connection))

    fun close() {
        connection.close()
    }
}

private class JdbcSqlTransaction(
    private val connection: Connection,
) : SqlTransaction {

    override fun execSql(sql: String) {
        connection.createStatement().use { stmt ->
            stmt.execute(sql)
        }
    }

    override fun executeUpdateDelete(sql: String, bindArgs: Array<Any?>): Int {
        return try {
            connection.prepareStatement(sql).use { stmt ->
                bindArgs(stmt, bindArgs)
                stmt.executeUpdate()
            }
        } catch (ex: SQLException) {
            if (isConstraintViolation(ex)) {
                throw SqlConstraintViolationException(ex.message ?: "SQLite constraint violation", ex)
            }
            throw ex
        }
    }

    override fun executeInsert(sql: String, bindArgs: Array<Any?>): Long {
        return try {
            connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS).use { stmt ->
                bindArgs(stmt, bindArgs)
                stmt.executeUpdate()
                stmt.generatedKeys.use { keys ->
                    if (keys.next()) keys.getLong(1) else -1L
                }
            }
        } catch (ex: SQLException) {
            if (isConstraintViolation(ex)) {
                throw SqlConstraintViolationException(ex.message ?: "SQLite constraint violation", ex)
            }
            throw ex
        }
    }

    override fun <T> query(
        sql: String,
        bindArgs: Array<String>,
        mapper: (SqlRowCursor) -> T,
    ): List<T> {
        connection.prepareStatement(sql).use { stmt ->
            bindArgs.forEachIndexed { idx, value -> stmt.setString(idx + 1, value) }
            stmt.executeQuery().use { rs ->
                val cursor = JdbcSqlRowCursor(rs)
                val rows = mutableListOf<T>()
                while (rs.next()) {
                    rows.add(mapper(cursor))
                }
                return rows
            }
        }
    }

    override fun <T> queryFirst(
        sql: String,
        bindArgs: Array<String>,
        mapper: (SqlRowCursor) -> T,
    ): T? {
        connection.prepareStatement(sql).use { stmt ->
            bindArgs.forEachIndexed { idx, value -> stmt.setString(idx + 1, value) }
            stmt.executeQuery().use { rs ->
                return if (rs.next()) mapper(JdbcSqlRowCursor(rs)) else null
            }
        }
    }

    private fun bindArgs(stmt: java.sql.PreparedStatement, bindArgs: Array<Any?>) {
        bindArgs.forEachIndexed { index, arg ->
            val paramIndex = index + 1
            when (arg) {
                null -> stmt.setNull(paramIndex, java.sql.Types.NULL)
                is String -> stmt.setString(paramIndex, arg)
                is Int -> stmt.setInt(paramIndex, arg)
                is Long -> stmt.setLong(paramIndex, arg)
                is Boolean -> stmt.setInt(paramIndex, if (arg) 1 else 0)
                is Double -> stmt.setDouble(paramIndex, arg)
                is Float -> stmt.setFloat(paramIndex, arg)
                is ByteArray -> stmt.setBytes(paramIndex, arg)
                else -> throw IllegalArgumentException("Unsupported SQL bind type: ${arg::class.java.name}")
            }
        }
    }

    private fun isConstraintViolation(ex: SQLException): Boolean =
        ex.errorCode == 19 || (ex.message?.contains("SQLITE_CONSTRAINT", ignoreCase = true) == true)
}

private class JdbcSqlRowCursor(
    private val rs: ResultSet,
) : SqlRowCursor {
    override fun getLong(columnName: String): Long = rs.getLong(columnName)
    override fun getInt(columnName: String): Int = rs.getInt(columnName)
    override fun getString(columnName: String): String = rs.getString(columnName)
}
