package com.xdweb.jma3a.academic.integration

import android.content.Context
import com.xdweb.jma3a.academic.data.AppLanguage
import com.xdweb.jma3a.academic.data.ContentValidationException
import com.xdweb.jma3a.academic.data.GameHistoryEntry
import com.xdweb.jma3a.academic.data.Jma3aDatabaseHelper
import com.xdweb.jma3a.academic.data.Jma3aDatabaseHelper.GameHistoryTable
import com.xdweb.jma3a.academic.data.OfflineWordContentRepository
import com.xdweb.jma3a.academic.data.SharedPreferencesSettingsRepository
import com.xdweb.jma3a.academic.data.SqlConstraintViolationException
import com.xdweb.jma3a.academic.data.SqlDatabaseSession
import com.xdweb.jma3a.academic.data.SqlRowCursor
import com.xdweb.jma3a.academic.data.SqlTransaction
import com.xdweb.jma3a.academic.data.SqliteGameHistoryRepository
import com.xdweb.jma3a.academic.game.GameLanguages
import com.xdweb.jma3a.academic.game.GameRound
import com.xdweb.jma3a.academic.game.PlayStyle
import com.xdweb.jma3a.academic.game.PrivateReveal
import com.xdweb.jma3a.academic.game.ResultReason
import com.xdweb.jma3a.academic.game.RevealedRole
import com.xdweb.jma3a.academic.game.RoundPhase
import com.xdweb.jma3a.academic.setup.GameMode
import com.xdweb.jma3a.academic.setup.GameSetup
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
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
import java.util.Random as JavaRandom
import kotlin.random.Random as KotlinRandom
import com.xdweb.jma3a.academic.data.WinningSide as DataWinningSide
import com.xdweb.jma3a.academic.game.WinningSide as GameWinningSide

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@Config(sdk = [28])
class CoreIntegrationTest {

    private lateinit var context: Context
    private lateinit var contentRepository: OfflineWordContentRepository
    private lateinit var dbFile: File
    private lateinit var sqlSession: IntegrationJdbcSession
    private lateinit var ioExecutor: java.util.concurrent.ExecutorService
    private lateinit var historyRepository: SqliteGameHistoryRepository
    private lateinit var settingsRepository: SharedPreferencesSettingsRepository
    private lateinit var bridge: CoreGameBridge

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        contentRepository = OfflineWordContentRepository.fromAssets(context)
        dbFile = File.createTempFile("core_integration_", ".db")
        sqlSession = IntegrationJdbcSession(dbFile)
        sqlSession.inTransaction { tx ->
            Jma3aDatabaseHelper.applySchemaV1 { sql -> tx.execSql(sql) }
        }
        ioExecutor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "integration-db-io")
        }
        historyRepository = SqliteGameHistoryRepository(sqlSession, ioExecutor.asCoroutineDispatcher())
        settingsRepository = SharedPreferencesSettingsRepository(
            context,
            prefsName = "integration_settings_${System.nanoTime()}",
        )
        bridge = CoreGameBridge(contentRepository, historyRepository, settingsRepository)
    }

    @After
    fun tearDown() {
        sqlSession.close()
        ioExecutor.shutdownNow()
        dbFile.delete()
    }

    @Test
    fun classicRoundUsesRealExportedAssetPreservesAllLocalesAndPersistsHistoryWithoutSecrets() = runBlocking {
        settingsRepository.setLanguage(AppLanguage.FR)
        val setup = GameSetup(
            players = listOf("Rim", "Amal", "Ali"),
            mode = GameMode.CLASSIC,
            includeMrWhite = false,
        )

        val started = bridge.startSession(
            setup = setup,
            playStyle = PlayStyle.QUESTIONS,
            selectedCategories = setOf("food"),
            engineRandom = JavaRandom(7L),
            wordRandom = KotlinRandom(11),
        )

        assertEquals("food", started.payload.categoryId)
        assertNull(started.payload.undercoverWords)
        assertEquals(GameLanguages.codes, started.payload.normalWords.keys)
        assertEquals(setOf("food"), started.session.options.selectedCategories)

        val reveals = revealAll(started.round, bridge.activeLanguageCode())
        assertEquals(1, reveals.count { it.role == RevealedRole.OUTSIDER && it.word == null })
        val expectedFrWord = started.payload.normalWords.getValue("fr")
        assertEquals(2, reveals.count { it.role == RevealedRole.CIVILIAN && it.word == expectedFrWord })

        val civilian = reveals.first { it.role == RevealedRole.CIVILIAN }.player
        started.round.beginVoting()
        voteAllToward(started.round, civilian)

        val outcome = started.round.state.outcome
        assertNotNull(outcome)
        assertEquals(ResultReason.WRONG_VOTE, outcome!!.reason)
        assertEquals(GameWinningSide.HIDDEN, outcome.winner)

        val rowId = bridge.recordCompletedRound(
            session = started.session,
            round = started.round,
            playedAtEpochMillis = 10_000L,
        )
        val persisted = historyRepository.getById(rowId)
        assertNotNull(persisted)
        assertEquals(
            GameHistoryEntry(
                id = rowId,
                playedAtEpochMillis = 10_000L,
                mode = GameMode.CLASSIC,
                playerCount = 3,
                winningSide = DataWinningSide.HIDDEN,
                resultReason = ResultReason.WRONG_VOTE.name,
                selectedCategoryId = "food",
                mrWhiteInvolved = false,
            ),
            persisted,
        )

        assertNoSecretsInDatabase(started.payload.normalWords.values, emptyList(), setup.players)
    }

    @Test
    fun undercoverRoundWithMultipleCategoriesAndTiePersistsTieOutcome() = runBlocking {
        val setup = GameSetup(
            players = listOf("Rim", "Amal", "Ali", "Jad"),
            mode = GameMode.UNDERCOVER,
            includeMrWhite = false,
        )
        val chosenCategories = setOf("animals", "sport")

        val started = bridge.startSession(
            setup = setup,
            playStyle = PlayStyle.ONE_WORD,
            selectedCategories = chosenCategories,
            engineRandom = JavaRandom(19L),
            wordRandom = KotlinRandom(23),
        )

        assertTrue(started.payload.categoryId in chosenCategories)
        assertEquals(chosenCategories, started.session.options.selectedCategories)
        assertEquals(GameLanguages.codes, started.payload.normalWords.keys)
        val undercoverWords = started.payload.undercoverWords
        assertNotNull(undercoverWords)
        assertEquals(GameLanguages.codes, undercoverWords!!.keys)

        for (lang in GameLanguages.codes) {
            assertTrue(started.payload.normalWords.getValue(lang) != undercoverWords.getValue(lang))
        }

        val reveals = revealAll(started.round, "en")
        assertEquals(1, reveals.count { it.word == undercoverWords.getValue("en") })
        assertEquals(3, reveals.count { it.word == started.payload.normalWords.getValue("en") })

        // Construct a 2-2 tie: Rim & Amal vote Ali/Jad, Ali & Jad vote Rim/Amal -> 2-2 tie between Rim and Ali.
        started.round.beginVoting()
        started.round.submitVote("Rim", "Ali")
        started.round.submitVote("Amal", "Ali")
        started.round.submitVote("Ali", "Rim")
        started.round.submitVote("Jad", "Rim")

        val outcome = started.round.state.outcome
        assertNotNull(outcome)
        assertEquals(ResultReason.TIE, outcome!!.reason)
        assertNull(outcome.winner)
        assertEquals(0, started.session.score.group)
        assertEquals(0, started.session.score.hidden)

        val rowId = bridge.recordCompletedRound(started.session, started.round, playedAtEpochMillis = 20_000L)
        val saved = historyRepository.getById(rowId)
        assertEquals(DataWinningSide.TIE, saved?.winningSide)
        assertEquals(ResultReason.TIE.name, saved?.resultReason)
        assertFalse(saved!!.mrWhiteInvolved)

        assertNoSecretsInDatabase(
            started.payload.normalWords.values,
            undercoverWords.values,
            setup.players,
        )
    }

    @Test
    fun mrWhiteRoundSupportsGlobalNormalizationGuessingAndReplay() = runBlocking {
        val setup = GameSetup(
            players = listOf("Ari", "Bela", "Cem", "Dana"),
            mode = GameMode.UNDERCOVER,
            includeMrWhite = true,
        )

        val started = bridge.startSession(
            setup = setup,
            playStyle = PlayStyle.QUESTIONS,
            selectedCategories = setOf("global"),
            engineRandom = JavaRandom(12L),
            wordRandom = KotlinRandom(31),
        )

        // "global" must normalize to emptySet() for RoundOptions while drawing a concrete category.
        assertEquals(emptySet<String>(), started.session.options.selectedCategories)
        assertTrue(contentRepository.getCategories().any { it.id == started.payload.categoryId })

        val reveals = revealAll(started.round, "ar")
        val mrWhitePlayer = reveals.single { it.role == RevealedRole.MR_WHITE }.player
        assertNull(reveals.single { it.role == RevealedRole.MR_WHITE }.word)

        started.round.beginVoting()
        voteAllToward(started.round, mrWhitePlayer)
        assertEquals(RoundPhase.MR_WHITE_GUESS, started.round.state.phase)

        val exactArabicWord = started.payload.normalWords.getValue("ar")
        started.round.submitMrWhiteGuess(exactArabicWord, "ar")

        val outcome = started.round.state.outcome!!
        assertEquals(ResultReason.MR_WHITE_CORRECT, outcome.reason)
        assertEquals(GameWinningSide.HIDDEN, outcome.winner)
        assertEquals(1, started.session.score.hidden)

        val firstId = bridge.recordCompletedRound(started.session, started.round, playedAtEpochMillis = 30_000L)
        val firstSaved = historyRepository.getById(firstId)!!
        assertEquals(DataWinningSide.HIDDEN, firstSaved.winningSide)
        assertTrue(firstSaved.mrWhiteInvolved)

        // Replay using the same session and record a second round with Group victory.
        val replayed = bridge.replayRound(started.session, wordRandom = KotlinRandom(37))
        val replayedReveals = revealAll(replayed.round, "it")
        val replayedMrWhite = replayedReveals.single { it.role == RevealedRole.MR_WHITE }.player
        replayed.round.beginVoting()
        voteAllToward(replayed.round, replayedMrWhite)
        replayed.round.submitMrWhiteGuess("parola_completamente_sbagliata_xyz", "it")

        assertEquals(ResultReason.MR_WHITE_WRONG, replayed.round.state.outcome?.reason)
        assertEquals(1, started.session.score.group)
        assertEquals(1, started.session.score.hidden)

        val secondId = bridge.recordCompletedRound(replayed.session, replayed.round, playedAtEpochMillis = 40_000L)
        val newestFirst = historyRepository.listNewestFirst()
        assertEquals(listOf(secondId, firstId), newestFirst.map { it.id })
        assertEquals(DataWinningSide.GROUP, newestFirst.first().winningSide)

        assertNoSecretsInDatabase(
            started.payload.normalWords.values + replayed.payload.normalWords.values,
            started.payload.undercoverWords!!.values + replayed.payload.undercoverWords!!.values,
            setup.players,
        )
    }

    @Test
    fun normalizesCategorySelectionsAndRejectsInvalidCategoriesOrLocaleMaps() {
        assertEquals(emptySet<String>(), bridge.normalizeSelectedCategories(emptyList()))
        assertEquals(emptySet<String>(), bridge.normalizeSelectedCategories(listOf("global")))
        assertEquals(emptySet<String>(), bridge.normalizeSelectedCategories(listOf("global", "food")))
        assertEquals(setOf("food", "sport"), bridge.normalizeSelectedCategories(listOf("food", "sport", "food")))

        assertThrows(ContentValidationException::class.java) {
            bridge.normalizeSelectedCategories(listOf("global", "unknown_category"))
        }
        assertThrows(ContentValidationException::class.java) {
            bridge.normalizeSelectedCategories(listOf("  "))
        }

        val validSelection = contentRepository.selectUndercoverPair(listOf("food"), KotlinRandom(5))
        val validPayload = validSelection.toWordPayload()
        assertEquals(GameLanguages.codes, validPayload.normalWords.keys)
        assertEquals(GameLanguages.codes, validPayload.undercoverWords?.keys)

        assertThrows(IllegalArgumentException::class.java) {
            validSelection.copy(normalWords = validSelection.normalWords - "it").toWordPayload()
        }
        assertThrows(IllegalArgumentException::class.java) {
            validSelection.copy(undercoverWords = validSelection.undercoverWords!! - "ar").toWordPayload()
        }
    }

    private fun revealAll(round: GameRound, language: String): List<PrivateReveal> {
        val reveals = mutableListOf<PrivateReveal>()
        while (round.state.phase == RoundPhase.REVEAL) {
            reveals.add(round.showCurrentReveal(language))
            round.advanceReveal()
        }
        return reveals
    }

    private fun voteAllToward(round: GameRound, primaryTarget: String) {
        val players = round.state.players
        val fallbackTarget = players.first { it != primaryTarget }
        for (voter in players) {
            val target = if (voter == primaryTarget) fallbackTarget else primaryTarget
            round.submitVote(voter, target)
        }
    }

    private fun assertNoSecretsInDatabase(
        normalWords: Collection<String>,
        undercoverWords: Collection<String>,
        players: Collection<String>,
    ) {
        val dumpedRows = sqlSession.read { tx ->
            tx.query(
                """
                SELECT ${GameHistoryTable.COL_MODE},
                       ${GameHistoryTable.COL_WINNING_SIDE},
                       ${GameHistoryTable.COL_RESULT_REASON},
                       ${GameHistoryTable.COL_SELECTED_CATEGORY_ID}
                FROM ${GameHistoryTable.NAME}
                """.trimIndent(),
            ) { row ->
                listOf(
                    row.getString(GameHistoryTable.COL_MODE),
                    row.getString(GameHistoryTable.COL_WINNING_SIDE),
                    row.getString(GameHistoryTable.COL_RESULT_REASON),
                    row.getString(GameHistoryTable.COL_SELECTED_CATEGORY_ID),
                ).joinToString("|")
            }
        }
        val sensitiveValues = (normalWords + undercoverWords + players).toSet()
        for (rowText in dumpedRows) {
            for (secret in sensitiveValues) {
                assertFalse(
                    "Persisted history row '$rowText' must not leak secret/player '$secret'",
                    rowText.contains(secret),
                )
            }
        }
    }
}

private class IntegrationJdbcSession(dbFile: File) : SqlDatabaseSession {
    private val connection: Connection = DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}")

    @Synchronized
    override fun <T> inTransaction(block: (SqlTransaction) -> T): T {
        val prev = connection.autoCommit
        connection.autoCommit = false
        return try {
            val result = block(IntegrationJdbcTx(connection))
            connection.commit()
            result
        } catch (ex: Throwable) {
            try {
                connection.rollback()
            } catch (_: SQLException) {
            }
            throw ex
        } finally {
            connection.autoCommit = prev
        }
    }

    @Synchronized
    override fun <T> read(block: (SqlTransaction) -> T): T = block(IntegrationJdbcTx(connection))

    fun close() {
        connection.close()
    }
}

private class IntegrationJdbcTx(
    private val connection: Connection,
) : SqlTransaction {

    override fun execSql(sql: String) {
        connection.createStatement().use { it.execute(sql) }
    }

    override fun executeUpdateDelete(sql: String, bindArgs: Array<Any?>): Int {
        return try {
            connection.prepareStatement(sql).use { stmt ->
                bindArgs(stmt, bindArgs)
                stmt.executeUpdate()
            }
        } catch (ex: SQLException) {
            if (ex.errorCode == 19) throw SqlConstraintViolationException(ex.message ?: "Constraint", ex)
            throw ex
        }
    }

    override fun executeInsert(sql: String, bindArgs: Array<Any?>): Long {
        return try {
            connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS).use { stmt ->
                bindArgs(stmt, bindArgs)
                stmt.executeUpdate()
                stmt.generatedKeys.use { keys -> if (keys.next()) keys.getLong(1) else -1L }
            }
        } catch (ex: SQLException) {
            if (ex.errorCode == 19) throw SqlConstraintViolationException(ex.message ?: "Constraint", ex)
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
                val cursor = IntegrationJdbcCursor(rs)
                val rows = mutableListOf<T>()
                while (rs.next()) rows.add(mapper(cursor))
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
                return if (rs.next()) mapper(IntegrationJdbcCursor(rs)) else null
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
}

private class IntegrationJdbcCursor(private val rs: ResultSet) : SqlRowCursor {
    override fun getLong(columnName: String): Long = rs.getLong(columnName)
    override fun getInt(columnName: String): Int = rs.getInt(columnName)
    override fun getString(columnName: String): String = rs.getString(columnName)
}
