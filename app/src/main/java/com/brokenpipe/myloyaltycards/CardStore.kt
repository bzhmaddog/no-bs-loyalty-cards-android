package com.brokenpipe.myloyaltycards

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import androidx.core.database.sqlite.transaction
import com.google.zxing.BarcodeFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.Collator
import java.util.UUID

/** [picture] is the user's own image for the card, if they chose one. [uses] counts how often it was opened. */
data class Card(
    val id: Long,
    val name: String,
    val code: ScannedCode,
    val picture: File? = null,
    val uses: Int = 0,
)

/** The [count] cards opened most, most used first. Equally used cards keep their order. */
fun mostUsed(cards: List<Card>, count: Int): List<Card> = cards.sortedByDescending { it.uses }.take(count)

/** Keeps the cards in a local database. A null [databaseName] keeps them in memory only. */
class CardStore(private val context: Context, databaseName: String? = "cards.db") {

    private val helper = object : SQLiteOpenHelper(context, databaseName, null, 3) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE cards (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "name TEXT NOT NULL, " +
                    "content TEXT NOT NULL, " +
                    "format TEXT NOT NULL, " +
                    "picture TEXT, " +
                    "uses INTEGER NOT NULL DEFAULT 0)"
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 2) db.execSQL("ALTER TABLE cards ADD COLUMN picture TEXT")
            if (oldVersion < 3) db.execSQL("ALTER TABLE cards ADD COLUMN uses INTEGER NOT NULL DEFAULT 0")
        }
    }

    private val pictures = File(context.filesDir, "pictures")
    private val mutex = Mutex()
    private val _cards = MutableStateFlow<List<Card>?>(null)

    /** All cards sorted by name, or null until [load] has finished. */
    val cards: StateFlow<List<Card>?> = _cards.asStateFlow()

    suspend fun load() = access { }

    suspend fun add(name: String, code: ScannedCode): Long = access { db ->
        val values = ContentValues().apply {
            put("name", name)
            put("content", code.content)
            put("format", code.format.name)
        }
        db.insertOrThrow("cards", null, values)
    }

    suspend fun rename(id: Long, name: String) {
        access { db ->
            val values = ContentValues().apply { put("name", name) }
            db.update("cards", values, "id = ?", arrayOf(id.toString()))
        }
    }

    /** Call when a card is opened. */
    suspend fun recordUse(id: Long) {
        access { db -> db.execSQL("UPDATE cards SET uses = uses + 1 WHERE id = ?", arrayOf(id)) }
    }

    suspend fun delete(id: Long) {
        access { db ->
            val picture = pictureOf(db, id)
            db.delete("cards", "id = ?", arrayOf(id.toString()))
            picture?.delete()
        }
    }

    /** Copies the image at [source] for the card. Returns false if it can't be read. */
    suspend fun setPicture(id: Long, source: Uri): Boolean = access { db ->
        val copy = copyPicture(context, source, pictures) ?: return@access false
        replacePicture(db, id, copy)
        true
    }

    suspend fun removePicture(id: Long) {
        access { db -> replacePicture(db, id, null) }
    }

    /** Saves all cards to the file at [target]. Returns false if that fails. */
    suspend fun saveBackup(target: Uri): Boolean = access { db ->
        try {
            val output = context.contentResolver.openOutputStream(target, "wt") ?: return@access false
            writeBackup(readAll(db), output)
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    /**
     * Adds the cards in the backup at [source], except those whose code is already here.
     * Returns how many were added, or null if the file isn't a backup.
     */
    suspend fun restoreBackup(source: Uri): Int? = access { db ->
        val written = mutableListOf<File>()
        try {
            val input = context.contentResolver.openInputStream(source) ?: return@access null
            val present = readAll(db).map { it.code }.toSet()
            val missing = readBackup(input).filter { it.code !in present }
            // All or nothing, so a failure can't leave half a backup behind.
            db.transaction {
                missing.forEach { card ->
                    val picture = card.picture?.let { data ->
                        pictures.mkdirs()
                        File(pictures, "${UUID.randomUUID()}.webp").also {
                            written += it
                            it.writeBytes(data)
                        }
                    }
                    val values = ContentValues().apply {
                        put("name", card.name)
                        put("content", card.code.content)
                        put("format", card.code.format.name)
                        put("picture", picture?.name)
                        put("uses", card.uses)
                    }
                    insertOrThrow("cards", null, values)
                }
            }
            missing.size
        } catch (_: IOException) {
            written.forEach { it.delete() }
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun replacePicture(db: SQLiteDatabase, id: Long, picture: File?) {
        val old = pictureOf(db, id)
        val values = ContentValues().apply { put("picture", picture?.name) }
        db.update("cards", values, "id = ?", arrayOf(id.toString()))
        old?.delete()
    }

    private fun pictureOf(db: SQLiteDatabase, id: Long): File? =
        db.rawQuery("SELECT picture FROM cards WHERE id = ?", arrayOf(id.toString())).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0)?.let { File(pictures, it) } else null
        }

    fun close() = helper.close()

    /** Runs [block], then republishes the cards. Not cancellable, so leaving a screen can't lose a change. */
    private suspend fun <T> access(block: (SQLiteDatabase) -> T): T =
        withContext(NonCancellable + Dispatchers.IO) {
            mutex.withLock {
                val db = helper.writableDatabase
                block(db).also { _cards.value = readAll(db) }
            }
        }

    private fun readAll(db: SQLiteDatabase): List<Card> {
        val cards = db.rawQuery("SELECT id, name, content, format, picture, uses FROM cards", null).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val code = ScannedCode(
                        content = cursor.getString(2),
                        format = BarcodeFormat.valueOf(cursor.getString(3)),
                    )
                    val picture = cursor.getString(4)?.let { File(pictures, it) }
                    add(Card(cursor.getLong(0), cursor.getString(1), code, picture, cursor.getInt(5)))
                }
            }
        }
        // Collator ignores case and places accented letters where people expect them.
        val collator = Collator.getInstance()
        return cards.sortedWith { a, b -> collator.compare(a.name, b.name) }
    }
}
