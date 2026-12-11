package com.richard.survival.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import java.io.File
import java.io.IOException

/**
 * Corpus store: sqlite DB copied from app assets to filesDir on first open.
 *
 * Schema (produced by scripts/prepare_corpus.py):
 *   chunks(id INTEGER PRIMARY KEY AUTOINCREMENT, source TEXT, title TEXT, body TEXT)
 *   meta(key TEXT PRIMARY KEY, value TEXT)
 *
 * The DB is opened read-only: the app never mutates the bundled corpus.
 */
object DatabaseRepo {
    private const val DB_NAME = "corpus.db"
    private const val TAG = "DatabaseRepo"

    private val lock = Any()
    private var db: SQLiteDatabase? = null

    fun open(context: Context): Boolean = synchronized(lock) {
        closeLocked()
        val target = File(context.filesDir, DB_NAME)
        var opened = false
        for (attempt in 0 until 2) {
            try {
                ensureCopied(context, target)
                db = SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY)
                opened = true
                break
            } catch (e: Exception) {
                Log.e(TAG, "open failed (attempt ${attempt + 1}): ${e.message}")
                closeLocked()
                // A truncated copy can happen if the process died mid-copy: drop and retry once.
                target.delete()
            }
        }
        opened
    }

    fun close() = synchronized(lock) { closeLocked() }

    fun isOpen(): Boolean = synchronized(lock) { db?.isOpen == true }

    fun chunkCount(): Int =
        safeQuery("SELECT COUNT(*) FROM chunks", emptyArray(), 0) { c -> c.getInt(0) } ?: 0

    fun allChunks(): List<Chunk> {
        val out = mutableListOf<Chunk>()
        safeQuery(
            sql = "SELECT id, source, title, body FROM chunks ORDER BY source, id",
            args = emptyArray(),
            default = Unit,
        ) { c ->
            while (c.moveToNext()) {
                out.add(Chunk(c.getInt(0), c.getString(1), c.getString(2), c.getString(3)))
            }
        }
        return out
    }

    fun chunkById(id: Int): Chunk? =
        safeQuery("SELECT id, source, title, body FROM chunks WHERE id = ?", arrayOf(id.toString()), null) { c ->
            if (c.moveToNext()) Chunk(c.getInt(0), c.getString(1), c.getString(2), c.getString(3)) else null
        }

    fun meta(key: String): String? =
        safeQuery("SELECT value FROM meta WHERE key = ?", arrayOf(key), null) { c ->
            if (c.moveToNext()) c.getString(0) else null
        }

    fun metaAll(): Map<String, String> {
        val out = linkedMapOf<String, String>()
        safeQuery("SELECT key, value FROM meta ORDER BY key", emptyArray(), Unit) { c ->
            while (c.moveToNext()) {
                out[c.getString(0)] = c.getString(1)
            }
        }
        return out
    }

    private fun <T> safeQuery(
        sql: String,
        args: Array<String>,
        default: T?,
        body: (Cursor) -> T?,
    ): T? {
        val d = synchronized(lock) { db } ?: return default
        return try {
            d.rawQuery(sql, args).use { c -> body(c) ?: default }
        } catch (e: Exception) {
            Log.e(TAG, "query failed: ${e.message}")
            default
        }
    }

    private fun ensureCopied(context: Context, target: File) {
        if (target.exists() && target.length() == assetSize(context)) return
        val tmp = File(target.parentFile, "$DB_NAME.tmp")
        try {
            context.assets.open(DB_NAME).use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            target.delete()
            if (!tmp.renameTo(target)) throw IOException("could not move $tmp to $target")
        } finally {
            tmp.delete()
        }
    }

    /**
     * Length of the bundled asset. `noCompress` keeps corpus.db stored, so openFd gives the
     * exact length; when it is compressed (or missing) return -1 to force a fresh copy.
     */
    private fun assetSize(context: Context): Long = try {
        context.assets.openFd(DB_NAME).use { it.length }
    } catch (e: Exception) {
        -1L
    }

    private fun closeLocked() {
        try {
            db?.takeIf { it.isOpen }?.close()
        } catch (e: Exception) {
            Log.w(TAG, "close failed: ${e.message}")
        } finally {
            db = null
        }
    }
}
