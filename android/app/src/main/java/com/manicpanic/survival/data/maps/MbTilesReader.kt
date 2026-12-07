package com.manicpanic.survival.data.maps

import android.database.sqlite.SQLiteDatabase
import java.io.Closeable
import java.io.File

/** Metadata read from an MBTiles archive. */
data class MbTilesMetadata(
    val name: String?,
    val format: String?,
    val bounds: GeoBounds?,
    val minZoom: Int?,
    val maxZoom: Int?,
    val attribution: String?
)

/**
 * Minimal read-only MBTiles reader.
 *
 * MBTiles is a SQLite database with a `tiles` table (zoom_level, tile_column,
 * tile_row, tile_data) and an optional `metadata` key/value table. Tile rows
 * use TMS ordering; see [MapTileMath.xyzYToTmsY].
 */
class MbTilesReader private constructor(private val database: SQLiteDatabase) : Closeable {

    fun hasTilesTable(): Boolean =
        database.rawQuery(
            "SELECT name FROM sqlite_master WHERE type='table' AND name='tiles' LIMIT 1",
            null
        ).use { it.moveToFirst() }

    fun metadata(): MbTilesMetadata {
        val values = mutableMapOf<String, String>()
        runCatching {
            database.rawQuery("SELECT name, value FROM metadata", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val key = cursor.getString(0) ?: continue
                    values[key] = cursor.getString(1) ?: continue
                }
            }
        }
        return MbTilesMetadata(
            name = values["name"],
            format = values["format"],
            bounds = GeoBounds.parseMbtilesBounds(values["bounds"]),
            minZoom = values["minzoom"]?.toIntOrNull(),
            maxZoom = values["maxzoom"]?.toIntOrNull(),
            attribution = values["attribution"] ?: values["source"]
        )
    }

    fun minZoom(): Int? = scalarInt("SELECT MIN(zoom_level) FROM tiles")

    fun maxZoom(): Int? = scalarInt("SELECT MAX(zoom_level) FROM tiles")

    fun tileCount(): Long? =
        runCatching {
            database.rawQuery("SELECT COUNT(*) FROM tiles", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            }
        }.getOrNull()

    /** True when the XYZ tile exists in the archive. */
    fun hasTile(zoom: Int, tileX: Int, tileY: Int): Boolean = runCatching {
        val tmsY = MapTileMath.xyzYToTmsY(tileY, zoom)
        database.rawQuery(
            "SELECT 1 FROM tiles WHERE zoom_level=? AND tile_column=? AND tile_row=? LIMIT 1",
            arrayOf(zoom.toString(), tileX.toString(), tmsY.toString())
        ).use { it.moveToFirst() }
    }.getOrDefault(false)

    /** True when at least one stored zoom level has a tile for this WGS84 position. */
    fun hasTileAtCoordinate(latitude: Double, longitude: Double): Boolean {
        if (!MapTileMath.isValidCoordinate(latitude, longitude) ||
            latitude !in -MapTileMath.MAX_MERCATOR_LATITUDE..MapTileMath.MAX_MERCATOR_LATITUDE
        ) return false
        val lowest = minZoom() ?: return false
        val highest = maxZoom() ?: return false
        for (zoom in highest.coerceAtMost(22) downTo lowest.coerceAtLeast(0)) {
            val x = MapTileMath.longitudeToTileX(longitude, zoom)
            val y = MapTileMath.latitudeToTileY(latitude, zoom)
            if (hasTile(zoom, x, y)) return true
        }
        return false
    }

    override fun close() = database.close()

    private fun scalarInt(sql: String): Int? = runCatching {
        database.rawQuery(sql, null).use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getInt(0) else null
        }
    }.getOrNull()

    companion object {
        private const val SQLITE_HEADER = "SQLite format 3\u0000"

        /** True when [file] starts with the SQLite file header. */
        fun hasSqliteHeader(file: File): Boolean {
            if (!file.isFile) return false
            return runCatching {
                file.inputStream().use { stream ->
                    val header = ByteArray(SQLITE_HEADER.length)
                    stream.read(header) == header.size &&
                        String(header, Charsets.US_ASCII) == SQLITE_HEADER
                }
            }.getOrDefault(false)
        }

        /** Opens [file] read-only, returning null when it is not a usable SQLite database. */
        fun open(file: File): MbTilesReader? = try {
            require(file.isFile) { "not a file" }
            MbTilesReader(SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY))
        } catch (error: Throwable) {
            android.util.Log.w("MbTilesReader", "Cannot open $file: ${error.message}", error)
            null
        }
    }
}
