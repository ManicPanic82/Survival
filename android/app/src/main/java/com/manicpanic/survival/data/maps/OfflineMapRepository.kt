package com.manicpanic.survival.data.maps

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.UUID

/**
 * Owns the app-private catalogue of imported offline map archives.
 *
 * Map files are copied from a Storage Access Framework URI into
 * `filesDir/maps`, validated as MBTiles, and never leave the device.
 * No broad storage permission is required.
 */
class OfflineMapRepository(private val context: Context) {

    val mapsDirectory: File
        get() = File(context.filesDir, MAPS_DIRECTORY).apply { if (!exists()) mkdirs() }

    /** All readable map archives, sorted by display name. */
    fun listMaps(): List<OfflineMapMetadata> {
        val files = mapsDirectory.listFiles()?.filter { it.isFile && it.name.endsWith(MBTILES_EXTENSION) }
            .orEmpty()
        val result = files.mapNotNull { readMetadata(it) }.sortedBy { it.displayName.lowercase() }
        android.util.Log.d("OfflineMapRepository", "files=${files.map { it.name }} maps=${result.map { it.id }}")
        return result
    }

    /** Files suitable for MapLibre's local MBTiles tile sources. */
    fun archiveFiles(): List<File> = listMaps().map { it.file }

    /**
     * Copies the bundled worldwide overview map into the catalogue on first use.
     * Safe to call repeatedly; an existing archive is left untouched.
     */
    fun ensureBundledMaps() {
        val target = File(mapsDirectory, WORLD_MAP_ID)
        if (target.isFile && target.length() > 0) return
        val temp = File(mapsDirectory, "$WORLD_MAP_ID.tmp")
        try {
            context.assets.open(WORLD_MAP_ASSET).use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            }
            check(temp.renameTo(target)) { "Could not install the bundled world map" }
        } finally {
            temp.delete()
        }
    }

    /** Reads metadata for one archive, or null when it is not a valid MBTiles file. */
    fun readMetadata(file: File): OfflineMapMetadata? {
        if (!file.isFile) return null
        val reader = MbTilesReader.open(file) ?: return null
        return reader.use {
            if (!it.hasTilesTable()) return@use null
            val metadata = it.metadata()
            val minZoom = metadata.minZoom ?: it.minZoom() ?: 0
            val maxZoom = metadata.maxZoom ?: it.maxZoom() ?: minZoom
            OfflineMapMetadata(
                id = file.name,
                displayName = metadata.name?.takeIf { name -> name.isNotBlank() }
                    ?: file.nameWithoutExtension,
                file = file,
                format = metadata.format ?: "mbtiles",
                bounds = metadata.bounds,
                minZoom = minZoom.coerceAtMost(maxZoom),
                maxZoom = maxZoom.coerceAtLeast(minZoom),
                tileCount = it.tileCount(),
                fileSizeBytes = file.length(),
                attribution = metadata.attribution,
                isBundled = file.name == WORLD_MAP_ID
            )
        }
    }

    /**
     * Copies and validates a map selected through SAF.
     * Returns the imported metadata, or a failure with a user-readable reason.
     */
    fun importMap(uri: Uri): Result<OfflineMapMetadata> = runCatching {
        val temp = File(mapsDirectory, ".import-${UUID.randomUUID()}.tmp")
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: error("Cannot open the selected file")
            stream.use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            }
            importFile(temp).getOrThrow()
        } finally {
            temp.delete()
        }
    }

    /** Validates [file] as an MBTiles archive and moves it into the catalogue. */
    fun importFile(file: File): Result<OfflineMapMetadata> = runCatching {
        require(file.isFile) { "Map file is missing" }
        require(MbTilesReader.hasSqliteHeader(file)) { "Not a valid MBTiles/SQLite file" }
        val base = MbTilesReader.open(file)?.use { reader ->
            require(reader.hasTilesTable()) { "Map archive has no tiles table" }
            sanitizeName(reader.metadata().name ?: file.nameWithoutExtension)
        } ?: error("Cannot read the map database")

        val destination = uniqueFile(base)
        check(file.renameTo(destination)) { "Could not store the map file" }

        readMetadata(destination) ?: error("Imported map could not be read")
    }

    /** Deletes an imported map archive. */
    fun deleteMap(metadata: OfflineMapMetadata): Boolean = metadata.file.delete()

    /** True when at least one coordinate in [bounds] has tiles in [metadata]. */
    fun covers(metadata: OfflineMapMetadata, latitude: Double, longitude: Double): Boolean =
        metadata.covers(latitude, longitude)

    /** Checks both declared bounds and actual tile presence at the coordinate. */
    fun hasTileAt(metadata: OfflineMapMetadata, latitude: Double, longitude: Double): Boolean {
        if (!metadata.covers(latitude, longitude)) return false
        return MbTilesReader.open(metadata.file)?.use {
            it.hasTileAtCoordinate(latitude, longitude)
        } ?: false
    }

    private fun uniqueFile(base: String): File {
        var candidate = File(mapsDirectory, "$base$MBTILES_EXTENSION")
        var index = 1
        while (candidate.exists()) {
            candidate = File(mapsDirectory, "$base-${index++}$MBTILES_EXTENSION")
        }
        return candidate
    }

    private fun sanitizeName(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_', '.')
            .take(60)
        return cleaned.ifBlank { "map" }
    }

    companion object {
        const val MAPS_DIRECTORY = "maps"
        const val MBTILES_EXTENSION = ".mbtiles"
        const val WORLD_MAP_ID = "world-overview.mbtiles"
        const val WORLD_MAP_ASSET = "maps/$WORLD_MAP_ID"
    }
}
