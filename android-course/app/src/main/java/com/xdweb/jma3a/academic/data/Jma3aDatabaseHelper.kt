package com.xdweb.jma3a.academic.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * SQLite schema and migration manager for player roster and completed-game history.
 */
class Jma3aDatabaseHelper(
    context: Context,
    databaseName: String = DEFAULT_DATABASE_NAME,
    databaseVersion: Int = DATABASE_VERSION,
) : SQLiteOpenHelper(context.applicationContext, databaseName, null, databaseVersion) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        applySchemaV1 { sql -> db.execSQL(sql) }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        applyUpgrade(oldVersion, newVersion) { sql -> db.execSQL(sql) }
    }

    object PlayersTable {
        const val NAME = "players"
        const val COL_ID = "id"
        const val COL_DISPLAY_NAME = "display_name"
        const val COL_NORMALIZED_NAME = "normalized_name"
        const val COL_POSITION = "position"
    }

    object GameHistoryTable {
        const val NAME = "game_history"
        const val COL_ID = "id"
        const val COL_PLAYED_AT_EPOCH_MS = "played_at_epoch_ms"
        const val COL_MODE = "mode"
        const val COL_PLAYER_COUNT = "player_count"
        const val COL_WINNING_SIDE = "winning_side"
        const val COL_RESULT_REASON = "result_reason"
        const val COL_SELECTED_CATEGORY_ID = "selected_category_id"
        const val COL_MR_WHITE_INVOLVED = "mr_white_involved"
        const val IDX_PLAYED_AT = "idx_game_history_played_at"
    }

    companion object {
        const val DEFAULT_DATABASE_NAME = "jma3a_academic.db"
        const val DATABASE_VERSION = 1

        val SCHEMA_V1_STATEMENTS: List<String> = listOf(
            """
            CREATE TABLE IF NOT EXISTS ${PlayersTable.NAME} (
                ${PlayersTable.COL_ID} INTEGER PRIMARY KEY AUTOINCREMENT,
                ${PlayersTable.COL_DISPLAY_NAME} TEXT NOT NULL,
                ${PlayersTable.COL_NORMALIZED_NAME} TEXT NOT NULL UNIQUE,
                ${PlayersTable.COL_POSITION} INTEGER NOT NULL UNIQUE
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS ${GameHistoryTable.NAME} (
                ${GameHistoryTable.COL_ID} INTEGER PRIMARY KEY AUTOINCREMENT,
                ${GameHistoryTable.COL_PLAYED_AT_EPOCH_MS} INTEGER NOT NULL,
                ${GameHistoryTable.COL_MODE} TEXT NOT NULL,
                ${GameHistoryTable.COL_PLAYER_COUNT} INTEGER NOT NULL CHECK (${GameHistoryTable.COL_PLAYER_COUNT} >= 3),
                ${GameHistoryTable.COL_WINNING_SIDE} TEXT NOT NULL,
                ${GameHistoryTable.COL_RESULT_REASON} TEXT NOT NULL,
                ${GameHistoryTable.COL_SELECTED_CATEGORY_ID} TEXT NOT NULL,
                ${GameHistoryTable.COL_MR_WHITE_INVOLVED} INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
            """
            CREATE INDEX IF NOT EXISTS ${GameHistoryTable.IDX_PLAYED_AT}
            ON ${GameHistoryTable.NAME} (
                ${GameHistoryTable.COL_PLAYED_AT_EPOCH_MS} DESC,
                ${GameHistoryTable.COL_ID} DESC
            )
            """.trimIndent(),
        )

        fun applySchemaV1(execSql: (String) -> Unit) {
            SCHEMA_V1_STATEMENTS.forEach(execSql)
        }

        fun applyUpgrade(oldVersion: Int, newVersion: Int, execSql: (String) -> Unit) {
            var version = oldVersion
            if (version < 1 && newVersion >= 1) {
                applySchemaV1(execSql)
                version = 1
            }
            // Future incremental migrations belong here (e.g., if (version < 2 && newVersion >= 2) ...).
        }
    }
}
