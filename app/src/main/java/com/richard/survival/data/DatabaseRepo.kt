package com.richard.survival.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.Cursor
import android.util.Log
import java.io.File

/**
 * Corpus store: sqlite DB copied from app assets to filesDir on first open.
 *
 * Schema (produced by scripts/prepare_corpus.py):
 *   chunks(id INTEGER PRIMARY KEY AUTOINCREMENT, source TEXT, title TEXT, body TEXT)
 *   meta(key TEXT PRIMARY KEY, value TEXT)
 */
object DatabaseRepo {
    private const val DB_NAME = "corpus.db"
    private const val TAG = "DatabaseRepo"

    private val lock = Any()
    private var db: SQLiteDatabase? = null

    fun open(context: Context): Boolean {
        synchronized(lock) {
            closeLocked()
            try {
                val target = File(context.filesDir, DB_NAME)
                val needCopy = !target.exists() || target.length() != assetSize(context, DB_NAME)
                if (needCopy) {
                    context.assets.open(DB_NAME).use { input ->
                        target.parentFile?.mkdirs()
                        input.copyTo(target.outputStream())
                    }
                }
                db = SQLiteDatabase.openOrCreateDatabase(target, null)
                return true
            } catch (e: Exception) {
                Log.e(TAG, "open failed: ${e.message}")
                return false
            }
        }
    }

    fun isOpen(): Boolean = synchronized(lock) { db?.isOpen == true }

    fun chunkCount(): Int =
        safeQuery<Int>("SELECT COUNT(*) FROM chunks", emptyArray(), 0) { c -> c.getInt(0) } ?: 0

    fun allChunks(): List<Chunk> {
        val out = mutableListOf<Chunk>()
        safeQuery<Unit>(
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
        safeQuery("SELECT value FROM meta WHERE key = ?", arrayOf(key), null) { c -> c.getString(0) }

    fun metaAll(): Map<String, String> {
        val out = linkedMapOf<String, String>()
        safeQuery<Unit>("SELECT key, value FROM meta ORDER BY key", emptyArray(), Unit) { c ->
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
        val d = db ?: return default
        return try {
            d.rawQuery(sql, args).use { c -> body(c) ?: default }
        } catch (e: Exception) {
            Log.e(TAG, "query failed: ${e.message}")
            default
        }
    }

    private fun assetSize(context: Context, name: String): Long =
        context.assets.open(name).use { it.available().toLong() }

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
