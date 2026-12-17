package com.xdweb.jma3a.academic.data

import android.database.Cursor
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteStatement

/**
 * Thrown when a SQLite uniqueness or CHECK constraint is violated.
 */
class SqlConstraintViolationException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

interface SqlRowCursor {
    fun getLong(columnName: String): Long
    fun getInt(columnName: String): Int
    fun getString(columnName: String): String
}

interface SqlTransaction {
    fun execSql(sql: String)
    fun executeUpdateDelete(sql: String, bindArgs: Array<Any?> = emptyArray()): Int
    fun executeInsert(sql: String, bindArgs: Array<Any?> = emptyArray()): Long
    fun <T> query(sql: String, bindArgs: Array<String> = emptyArray(), mapper: (SqlRowCursor) -> T): List<T>
    fun <T> queryFirst(sql: String, bindArgs: Array<String> = emptyArray(), mapper: (SqlRowCursor) -> T): T?
}

interface SqlDatabaseSession {
    fun <T> inTransaction(block: (SqlTransaction) -> T): T
    fun <T> read(block: (SqlTransaction) -> T): T
}

/**
 * Production [SqlDatabaseSession] backed by Android's [Jma3aDatabaseHelper] (`SQLiteOpenHelper`).
 */
internal class AndroidSqlDatabaseSession(
    private val dbHelper: Jma3aDatabaseHelper,
) : SqlDatabaseSession {

    override fun <T> inTransaction(block: (SqlTransaction) -> T): T {
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        return try {
            val result = block(AndroidSqlTransaction(db))
            db.setTransactionSuccessful()
            result
        } finally {
            db.endTransaction()
        }
    }

    override fun <T> read(block: (SqlTransaction) -> T): T =
        block(AndroidSqlTransaction(dbHelper.readableDatabase))
}

private class AndroidSqlTransaction(
    private val db: SQLiteDatabase,
) : SqlTransaction {

    override fun execSql(sql: String) {
        db.execSQL(sql)
    }

    override fun executeUpdateDelete(sql: String, bindArgs: Array<Any?>): Int {
        val stmt = db.compileStatement(sql)
        return try {
            bindArgs(stmt, bindArgs)
            stmt.executeUpdateDelete()
        } catch (ex: SQLiteConstraintException) {
            throw SqlConstraintViolationException(ex.message ?: "SQLite constraint violation", ex)
        } finally {
            stmt.close()
        }
    }

    override fun executeInsert(sql: String, bindArgs: Array<Any?>): Long {
        val stmt = db.compileStatement(sql)
        return try {
            bindArgs(stmt, bindArgs)
            stmt.executeInsert()
        } catch (ex: SQLiteConstraintException) {
            throw SqlConstraintViolationException(ex.message ?: "SQLite constraint violation", ex)
        } finally {
            stmt.close()
        }
    }

    override fun <T> query(
        sql: String,
        bindArgs: Array<String>,
        mapper: (SqlRowCursor) -> T,
    ): List<T> {
        db.rawQuery(sql, bindArgs).use { cursor ->
            val rowCursor = AndroidSqlRowCursor(cursor)
            val rows = mutableListOf<T>()
            while (cursor.moveToNext()) {
                rows.add(mapper(rowCursor))
            }
            return rows
        }
    }

    override fun <T> queryFirst(
        sql: String,
        bindArgs: Array<String>,
        mapper: (SqlRowCursor) -> T,
    ): T? {
        db.rawQuery(sql, bindArgs).use { cursor ->
            return if (cursor.moveToFirst()) mapper(AndroidSqlRowCursor(cursor)) else null
        }
    }

    private fun bindArgs(stmt: SQLiteStatement, bindArgs: Array<Any?>) {
        bindArgs.forEachIndexed { index, arg ->
            val paramIndex = index + 1
            when (arg) {
                null -> stmt.bindNull(paramIndex)
                is String -> stmt.bindString(paramIndex, arg)
                is Int -> stmt.bindLong(paramIndex, arg.toLong())
                is Long -> stmt.bindLong(paramIndex, arg)
                is Boolean -> stmt.bindLong(paramIndex, if (arg) 1L else 0L)
                is Double -> stmt.bindDouble(paramIndex, arg)
                is Float -> stmt.bindDouble(paramIndex, arg.toDouble())
                is ByteArray -> stmt.bindBlob(paramIndex, arg)
                else -> throw IllegalArgumentException("Unsupported SQL bind type: ${arg::class.java.name}")
            }
        }
    }
}

private class AndroidSqlRowCursor(
    private val cursor: Cursor,
) : SqlRowCursor {
    override fun getLong(columnName: String): Long =
        cursor.getLong(cursor.getColumnIndexOrThrow(columnName))

    override fun getInt(columnName: String): Int =
        cursor.getInt(cursor.getColumnIndexOrThrow(columnName))

    override fun getString(columnName: String): String =
        cursor.getString(cursor.getColumnIndexOrThrow(columnName))
}
