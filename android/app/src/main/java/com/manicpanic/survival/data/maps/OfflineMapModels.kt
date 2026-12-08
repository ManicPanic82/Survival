package com.manicpanic.survival.data.maps

import java.io.File

/**
 * Geographic bounding box in WGS84 degrees.
 *
 * MBTiles metadata stores bounds as `west,south,east,north`. Boxes that cross
 * the antimeridian (west > east) are supported by [contains].
 */
data class GeoBounds(
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double
) {
    init {
        require(north in -90.0..90.0 && south in -90.0..90.0) { "latitude out of range" }
        require(east in -180.0..180.0 && west in -180.0..180.0) { "longitude out of range" }
        require(north >= south) { "north must be >= south" }
    }

    /** True when the coordinate falls inside the box (antimeridian aware). */
    fun contains(latitude: Double, longitude: Double): Boolean {
        if (latitude !in south..north) return false
        return if (west <= east) {
            longitude in west..east
        } else {
            longitude >= west || longitude <= east
        }
    }

    val centerLatitude: Double get() = (north + south) / 2.0

    val centerLongitude: Double
        get() = if (west <= east) {
            (west + east) / 2.0
        } else {
            val mid = (west + east + 360.0) / 2.0
            if (mid > 180.0) mid - 360.0 else mid
        }

    companion object {
        private const val KM_PER_DEGREE_LATITUDE = 111.32

        /** Builds a box of [radiusKm] around a coordinate (clamped to Mercator limits). */
        fun around(latitude: Double, longitude: Double, radiusKm: Double): GeoBounds {
            require(latitude in -90.0..90.0) { "latitude out of range" }
            require(longitude in -180.0..180.0) { "longitude out of range" }
            require(radiusKm > 0) { "radius must be positive" }
            val deltaLat = radiusKm / KM_PER_DEGREE_LATITUDE
            val cosLat = kotlin.math.cos(Math.toRadians(latitude)).coerceAtLeast(0.01)
            val deltaLon = radiusKm / (KM_PER_DEGREE_LATITUDE * cosLat)
            return GeoBounds(
                north = (latitude + deltaLat).coerceAtMost(85.0),
                south = (latitude - deltaLat).coerceAtLeast(-85.0),
                east = normalizeLongitude(longitude + deltaLon),
                west = normalizeLongitude(longitude - deltaLon)
            )
        }

        private fun normalizeLongitude(longitude: Double): Double {
            var value = longitude
            while (value > 180.0) value -= 360.0
            while (value < -180.0) value += 360.0
            return value
        }

        /**
         * Parses an MBTiles bounds string (`west,south,east,north`).
         * Returns null when the value is malformed or out of range.
         */
        fun parseMbtilesBounds(value: String?): GeoBounds? {
            val parts = value?.split(',')?.map { it.trim() } ?: return null
            if (parts.size != 4) return null
            val numbers = parts.map { it.toDoubleOrNull() ?: return null }
            return runCatching {
                GeoBounds(north = numbers[3], south = numbers[1], east = numbers[2], west = numbers[0])
            }.getOrNull()
        }
    }
}

/** A locally stored offline map file and its metadata. */
data class OfflineMapMetadata(
    val id: String,
    val displayName: String,
    val file: File,
    val format: String,
    val bounds: GeoBounds?,
    val minZoom: Int,
    val maxZoom: Int,
    val tileCount: Long?,
    val fileSizeBytes: Long,
    val attribution: String? = null,
    val isBundled: Boolean = false
) {
    /** True when the coordinate is inside this map's declared coverage. */
    fun covers(latitude: Double, longitude: Double): Boolean =
        bounds?.contains(latitude, longitude) ?: true

    val coverageLabel: String
        get() = bounds?.let { b ->
            "${formatLatitude(b.south)}..${formatLatitude(b.north)}, " +
                "${formatLongitude(b.west)}..${formatLongitude(b.east)}"
        } ?: "Coverage unknown"

    private fun formatLatitude(value: Double): String = "%.3f° %s".format(
        java.util.Locale.US, kotlin.math.abs(value), if (value >= 0) "N" else "S"
    )

    private fun formatLongitude(value: Double): String = "%.3f° %s".format(
        java.util.Locale.US, kotlin.math.abs(value), if (value >= 0) "E" else "W"
    )
}
