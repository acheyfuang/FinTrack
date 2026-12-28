package com.arnonnut.fintrack

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** [reply] is null until the message has been sent. */
data class Entry(
    val id: Long,
    val time: Long,
    val app: String,
    val title: String,
    val text: String,
    val reply: String?
) {
    val message get() = "$title\n$text"
}

class Inbox private constructor(context: Context) :
    SQLiteOpenHelper(context, "inbox.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE entry (id INTEGER PRIMARY KEY AUTOINCREMENT, time INTEGER NOT NULL, " +
                "app TEXT NOT NULL, title TEXT NOT NULL, text TEXT NOT NULL, reply TEXT)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun add(app: String, title: String, text: String): Long {
        val values = ContentValues().apply {
            put("time", System.currentTimeMillis())
            put("app", app)
            put("title", title)
            put("text", text)
        }
        val id = writableDatabase.insertOrThrow("entry", null, values)
        // keep the last 20, plus anything not sent yet
        writableDatabase.execSQL(
            "DELETE FROM entry WHERE reply IS NOT NULL AND id NOT IN " +
                "(SELECT id FROM entry ORDER BY id DESC LIMIT $KEEP)"
        )
        changes.update { it + 1 }
        return id
    }

    fun setReply(id: Long, reply: String?) {
        val values = ContentValues().apply { put("reply", reply) }
        writableDatabase.update("entry", values, "id = ?", arrayOf(id.toString()))
        changes.update { it + 1 }
    }

    fun find(id: Long): Entry? =
        query("SELECT * FROM entry WHERE id = $id").firstOrNull()

    fun latest(): List<Entry> =
        query("SELECT * FROM entry ORDER BY id DESC LIMIT $KEEP")

    // "no" = wrong KEY
    fun unsent(): List<Entry> =
        query("SELECT * FROM entry WHERE reply IS NULL OR reply = 'no' ORDER BY id")

    private fun query(sql: String): List<Entry> =
        readableDatabase.rawQuery(sql, null).use { cursor ->
            generateSequence { if (cursor.moveToNext()) cursor.toEntry() else null }.toList()
        }

    private fun Cursor.toEntry() = Entry(
        id = getLong(0),
        time = getLong(1),
        app = getString(2),
        title = getString(3),
        text = getString(4),
        reply = getString(5)
    )

    companion object {
        private const val KEEP = 20

        // the screen reloads when this changes
        val changes = MutableStateFlow(0)

        private var instance: Inbox? = null

        @Synchronized
        fun get(context: Context): Inbox =
            instance ?: Inbox(context.applicationContext).also { instance = it }
    }
}
