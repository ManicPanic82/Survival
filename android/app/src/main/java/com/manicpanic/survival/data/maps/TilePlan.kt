package com.manicpanic.survival.data.maps

import java.net.URL

/**
 * Plans which XYZ tiles cover a geographic area for a zoom range.
 *
 * Pure Kotlin so the downloader's tile arithmetic can be unit-tested
 * without Android or network access.
 */
object TilePlan {

    data class Tile(val zoom: Int, val x: Int, val y: Int)

    data class ZoomRange(val zoom: Int, val x: IntRange, val y: IntRange) {
        val count: Long
            get() = (x.last - x.first + 1).toLong() * (y.last - y.first + 1).toLong()
    }

    /** Tiles intersecting [bounds] at one [zoom] (two ranges when crossing the antimeridian). */
    fun ranges(bounds: GeoBounds, zoom: Int): List<ZoomRange> {
        val longitudeRanges = if (bounds.west <= bounds.east) {
            listOf(bounds.west to bounds.east)
        } else {
            listOf(bounds.west to 180.0, -180.0 to bounds.east)
        }
        val y0 = MapTileMath.latitudeToTileY(bounds.north, zoom)
        val y1 = MapTileMath.latitudeToTileY(bounds.south, zoom)
        return longitudeRanges.map { (west, east) ->
            val x0 = MapTileMath.longitudeToTileX(west, zoom)
            val x1 = MapTileMath.longitudeToTileX(east, zoom)
            ZoomRange(zoom, x0..x1, y0..y1)
        }
    }

    /** Total number of tiles in the zoom range. */
    fun count(bounds: GeoBounds, minZoom: Int, maxZoom: Int): Long =
        (minZoom..maxZoom).sumOf { zoom -> ranges(bounds, zoom).sumOf { it.count } }

    /** Lazily enumerates every tile in the zoom range. */
    fun tiles(bounds: GeoBounds, minZoom: Int, maxZoom: Int): Sequence<Tile> = sequence {
        for (zoom in minZoom..maxZoom) {
            for (range in ranges(bounds, zoom)) {
                for (y in range.y) {
                    for (x in range.x) {
                        yield(Tile(zoom, x, y))
                    }
                }
            }
        }
    }

    /**
     * Expands an XYZ URL template. Supports `{z}`, `{x}`, `{y}` and `{-y}`
     * (TMS row), case-insensitively.
     */
    fun url(template: String, tile: Tile): String = template
        .replace("{z}", tile.zoom.toString(), ignoreCase = true)
        .replace("{x}", tile.x.toString(), ignoreCase = true)
        .replace("{-y}", MapTileMath.xyzYToTmsY(tile.y, tile.zoom).toString(), ignoreCase = true)
        .replace("{y}", tile.y.toString(), ignoreCase = true)

    /** True when the template has z/x/y placeholders. */
    fun isValidTemplate(template: String): Boolean {
        val lower = template.lowercase()
        if (!lower.contains("{z}") || !lower.contains("{x}") ||
            (!lower.contains("{y}") && !lower.contains("{-y}"))
        ) return false
        val expanded = template
            .replace("{z}", "0", ignoreCase = true)
            .replace("{x}", "0", ignoreCase = true)
            .replace("{-y}", "0", ignoreCase = true)
            .replace("{y}", "0", ignoreCase = true)
        val url = runCatching { URL(expanded) }.getOrNull() ?: return false
        val host = url.host.lowercase().removePrefix("[").removeSuffix("]")
        if (host.isBlank()) return false
        return url.protocol.equals("https", ignoreCase = true) ||
            (url.protocol.equals("http", ignoreCase = true) &&
                host in setOf("localhost", "127.0.0.1", "::1"))
    }
}
