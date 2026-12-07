package com.manicpanic.survival.data.maps

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.coroutines.coroutineContext

private fun detectRasterTileFormat(data: ByteArray): String? {
    if (data.size >= 8 &&
        data[0] == 0x89.toByte() && data[1] == 0x50.toByte() &&
        data[2] == 0x4E.toByte() && data[3] == 0x47.toByte() &&
        data[4] == 0x0D.toByte() && data[5] == 0x0A.toByte() &&
        data[6] == 0x1A.toByte() && data[7] == 0x0A.toByte()
    ) return "png"
    if (data.size >= 3 &&
        data[0] == 0xFF.toByte() && data[1] == 0xD8.toByte() &&
        data[2] == 0xFF.toByte()
    ) return "jpg"
    return null
}

/** Fetches a single tile image; injectable for tests. */
fun interface TileFetcher {
    /** Returns image bytes, or null when the tile is unavailable. */
    fun fetch(url: String): ByteArray?
}

/** Default HTTP tile fetcher with timeouts and a project user agent. */
class HttpTileFetcher(private val context: Context) : TileFetcher {

    override fun fetch(url: String): ByteArray? {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return null
        val connection = try {
            URL(url).openConnection() as HttpURLConnection
        } catch (_: Exception) {
            return null
        }
        return try {
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", "${context.packageName} offline-map-downloader")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                null
            } else {
                connection.inputStream.use { stream ->
                    val data = readTileBounded(stream) ?: return null
                    if (detectRasterTileFormat(data) != null) data else null
                }
            }
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun readTileBounded(stream: java.io.InputStream): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            if (output.size() + count > MAX_TILE_BYTES) return null
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 20_000
        const val MAX_TILE_BYTES = 2 * 1024 * 1024
    }
}

/**
 * Downloads a region of XYZ raster tiles into a standard MBTiles archive and
 * registers it in [OfflineMapRepository].
 *
 * The tile source is supplied by the user (self-hosted or explicitly
 * offline-permitted); the downloader never contacts a source on its own.
 */
class MapDownloader(
    private val repository: OfflineMapRepository,
    private val fetcher: TileFetcher
) {

    data class Source(
        val name: String,
        val urlTemplate: String,
        val attribution: String = "",
        val offlineUseConfirmed: Boolean = false
    )

    data class Request(
        val source: Source,
        val bounds: GeoBounds,
        val minZoom: Int,
        val maxZoom: Int
    ) {
        init {
            require(minZoom in 0..MAX_ZOOM) { "minZoom out of range" }
            require(maxZoom in minZoom..MAX_ZOOM) { "maxZoom out of range" }
            require(TilePlan.isValidTemplate(source.urlTemplate)) { "invalid tile URL template" }
            MapDownloader.validateSource(source)
        }
    }

    sealed interface Event {
        data class Progress(val completed: Int, val failed: Int, val total: Long) : Event {
            val fraction: Float
                get() = if (total <= 0) 0f else (completed / total.toFloat()).coerceIn(0f, 1f)
        }

        data class Completed(val metadata: OfflineMapMetadata) : Event

        data class Failed(val message: String) : Event
    }

    /** Streams progress while downloading; cancel the collection to abort and clean up. */
    fun download(request: Request): Flow<Event> = flow {
        val total = TilePlan.count(request.bounds, request.minZoom, request.maxZoom)
        require(total in 1..MAX_TILES) {
            "Too many tiles ($total). Limit is $MAX_TILES; reduce the area or zoom range."
        }

        val temp = File(repository.mapsDirectory, ".download-${UUID.randomUUID()}.mbtiles")
        var database: SQLiteDatabase? = null
        var finished = false
        try {
            database = SQLiteDatabase.openOrCreateDatabase(temp, null)
            database.execSQL("CREATE TABLE metadata (name TEXT, value TEXT)")
            database.execSQL(
                "CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, " +
                    "tile_row INTEGER, tile_data BLOB)"
            )
            database.execSQL(
                "CREATE UNIQUE INDEX tile_index ON tiles (zoom_level, tile_column, tile_row)"
            )
            database.beginTransaction()

            val metadata = mapOf(
                "name" to request.source.name.ifBlank { "Downloaded map" },
                "format" to "png",
                "bounds" to "${request.bounds.west},${request.bounds.south}," +
                    "${request.bounds.east},${request.bounds.north}",
                "minzoom" to request.minZoom.toString(),
                "maxzoom" to request.maxZoom.toString(),
                "type" to "basemap",
                "attribution" to request.source.attribution
            )
            metadata.forEach { (key, value) ->
                database.execSQL("INSERT INTO metadata VALUES (?, ?)", arrayOf(key, value))
            }

            val insert = database.compileStatement(
                "INSERT OR REPLACE INTO tiles VALUES (?, ?, ?, ?)"
            )
            var completed = 0
            var failed = 0
            var downloadedFormat: String? = null
            emit(Event.Progress(0, 0, total))

            for (tile in TilePlan.tiles(request.bounds, request.minZoom, request.maxZoom)) {
                coroutineContext.ensureActive()
                val data = fetcher.fetch(TilePlan.url(request.source.urlTemplate, tile))
                val format = data?.let(::detectRasterTileFormat)
                if (data == null || format == null ||
                    (downloadedFormat != null && downloadedFormat != format)
                ) {
                    failed++
                } else {
                    downloadedFormat = format
                    insert.clearBindings()
                    insert.bindLong(1, tile.zoom.toLong())
                    insert.bindLong(2, tile.x.toLong())
                    insert.bindLong(3, MapTileMath.xyzYToTmsY(tile.y, tile.zoom).toLong())
                    insert.bindBlob(4, data)
                    insert.executeInsert()
                    completed++
                }
                val done = completed + failed
                if (done % PROGRESS_INTERVAL == 0) {
                    emit(Event.Progress(completed, failed, total))
                }
            }

            if (failed > 0) {
                database.endTransaction()
                database.close()
                database = null
                emit(
                    Event.Failed(
                        "Download incomplete: $failed of $total tiles failed. " +
                            "No partial map was saved. Retry with a reliable connection."
                    )
                )
                return@flow
            }

            database.execSQL(
                "UPDATE metadata SET value=? WHERE name='format'",
                arrayOf(downloadedFormat ?: "png")
            )
            database.setTransactionSuccessful()
            database.endTransaction()
            database.close()
            database = null

            if (completed.toLong() != total) {
                emit(Event.Failed("Tile count mismatch. No map was saved."))
                return@flow
            }

            val imported = repository.importFile(temp)
            finished = true
            emit(Event.Progress(completed, failed, total))
            imported.onSuccess { emit(Event.Completed(it)) }
                .onFailure { emit(Event.Failed(it.message ?: "Could not register the downloaded map")) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            emit(Event.Failed(error.message ?: "Download failed"))
        } finally {
            runCatching { database?.close() }
            if (!finished) temp.delete()
        }
    }.flowOn(Dispatchers.IO)

    companion object {
        const val MAX_ZOOM = 22
        const val MAX_TILES = 50_000L
        private const val PROGRESS_INTERVAL = 25

        fun isValidSource(source: Source): Boolean = runCatching {
            validateSource(source)
        }.isSuccess

        private fun validateSource(source: Source) {
            require(source.offlineUseConfirmed) {
                "Confirm that the tile provider permits offline downloads"
            }
            require(source.attribution.isNotBlank()) { "Map attribution is required" }
            val expanded = source.urlTemplate
                .replace("{z}", "0", ignoreCase = true)
                .replace("{x}", "0", ignoreCase = true)
                .replace("{-y}", "0", ignoreCase = true)
                .replace("{y}", "0", ignoreCase = true)
            val url = URL(expanded)
            val host = url.host.lowercase().removePrefix("[").removeSuffix("]")
            require(host.isNotBlank()) { "Tile source host is missing" }
            val secure = url.protocol.equals("https", ignoreCase = true)
            val loopbackDevelopment = url.protocol.equals("http", ignoreCase = true) &&
                host in setOf("localhost", "127.0.0.1", "::1")
            require(secure || loopbackDevelopment) {
                "Tile sources must use HTTPS (HTTP is allowed only for loopback development servers)"
            }
            require(host != "tile.openstreetmap.org" &&
                !host.endsWith(".tile.openstreetmap.org")
            ) {
                "The public OpenStreetMap tile service does not permit bulk offline downloads"
            }
        }
    }
}
