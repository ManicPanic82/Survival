package com.richard.survival.data.navigation

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import java.util.Locale
import kotlin.math.abs

/**
 * Geographic math utilities for offline navigation.
 *
 * Implements the core calculations required by the Map & Navigation feature:
 *  - Haversine great-circle distance between two WGS84 coordinates
 *  - Initial great-circle bearing between two coordinates
 *  - Cardinal direction conversion (bearing degrees -> compass point)
 *
 * All functions are pure and depend only on device-side computation —
 * no network, no Google Play Services, no location tracking. Location data
 * never leaves the device.
 */
object GeoMath {

    /** Mean Earth radius in kilometres (WGS84). */
    const val EARTH_RADIUS_KM = 6371.0088

    /** Cardinal directions indexed by 45-degree sectors starting at North. */
    private val CARDINAL_DIRECTIONS = listOf(
        "N", "NE", "E", "SE", "S", "SW", "W", "NW"
    )

    /**
     * Computes the great-circle distance between two coordinates using the
     * Haversine formula.
     *
     * @return distance in kilometres
     */
    fun haversineDistanceKm(
        fromLat: Double,
        fromLon: Double,
        toLat: Double,
        toLon: Double
    ): Double {
        val dLat = Math.toRadians(toLat - fromLat)
        val dLon = Math.toRadians(toLon - fromLon)
        val lat1Rad = Math.toRadians(fromLat)
        val lat2Rad = Math.toRadians(toLat)

        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1Rad) * cos(lat2Rad) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_KM * c
    }

    /**
     * Computes the initial bearing (forward azimuth) from one coordinate to
     * another, in degrees clockwise from true north (0..360).
     */
    fun initialBearingDegrees(
        fromLat: Double,
        fromLon: Double,
        toLat: Double,
        toLon: Double
    ): Double {
        val lat1Rad = Math.toRadians(fromLat)
        val lat2Rad = Math.toRadians(toLat)
        val dLonRad = Math.toRadians(toLon - fromLon)

        val y = sin(dLonRad) * cos(lat2Rad)
        val x = cos(lat1Rad) * sin(lat2Rad) -
            sin(lat1Rad) * cos(lat2Rad) * cos(dLonRad)

        val bearing = Math.toDegrees(atan2(y, x))
        return (bearing + 360.0) % 360.0
    }

    /**
     * Converts a bearing in degrees to a 16-point compass label.
     * e.g. 0 -> "N", 45 -> "NE", 90 -> "E", 337.5 -> "NNW".
     */
    fun toCompassPoint(bearingDegrees: Double): String {
        val normalized = ((bearingDegrees % 360.0) + 360.0) % 360.0
        val sector = (normalized / 22.5).toInt() % 16
        val points = listOf(
            "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE",
            "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"
        )
        return points[sector]
    }

    /**
     * Converts a bearing in degrees to a coarse 8-point cardinal label.
     */
    fun toCardinal(bearingDegrees: Double): String {
        val normalized = ((bearingDegrees % 360.0) + 360.0) % 360.0
        val sector = ((normalized + 22.5) / 45.0).toInt() % 8
        return CARDINAL_DIRECTIONS[sector]
    }

    /**
     * Formats a coordinate with hemisphere suffixes and a locale-stable
     * decimal separator, e.g. `51.50740° N, 0.12760° W`.
     */
    fun formatCoordinates(latitude: Double, longitude: Double): String = "%.5f° %s, %.5f° %s".format(
        Locale.US,
        abs(latitude), if (latitude >= 0) "N" else "S",
        abs(longitude), if (longitude >= 0) "E" else "W"
    )

    /** Formats a heading with its cardinal direction, e.g. `97° E`. */
    fun formatHeading(degrees: Float): String =
        "%.0f° %s".format(Locale.US, degrees, toCardinal(degrees.toDouble()))

    /** Formats magnetic declination with its hemisphere, e.g. `+0.8° E`. */
    fun formatDeclination(degrees: Float): String =
        "%+.1f° %s".format(Locale.US, degrees, if (degrees >= 0) "E" else "W")

    /**
     * Formats a distance in kilometres into a human-readable string.
     */
    fun formatDistance(distanceKm: Double): String = when {
        distanceKm < 1.0 -> "${(distanceKm * 1000).toInt()} m"
        distanceKm < 10.0 -> String.format(Locale.US, "%.1f km", distanceKm)
        else -> "${distanceKm.toInt()} km"
    }
}
