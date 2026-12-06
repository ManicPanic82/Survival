package com.manicpanic.survival.data.maps

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sinh
import kotlin.math.tan

/**
 * Web-Mercator (XYZ / slippy-map) tile math used by the offline map viewer.
 *
 * MBTiles stores tile rows in TMS order (origin at the south-west corner),
 * while XYZ tile schemes use the north-west origin. [xyzYToTmsY] converts
 * between the two.
 *
 * All functions are pure and unit-testable without Android.
 */
object MapTileMath {

    const val TILE_SIZE_PX = 256

    /** Earth's equatorial circumference in metres (WGS84). */
    const val EARTH_CIRCUMFERENCE_METERS = 40_075_016.686

    /** Latitude limit of the Web-Mercator projection. */
    const val MAX_MERCATOR_LATITUDE = 85.05112878

    /** Number of tiles along one axis at [zoom]. */
    fun tileCount(zoom: Int): Int = 1 shl zoom

    /** Longitude (degrees) to XYZ tile column. */
    fun longitudeToTileX(longitude: Double, zoom: Int): Int {
        val n = tileCount(zoom)
        val x = floor((longitude.coerceIn(-180.0, 180.0) + 180.0) / 360.0 * n).toInt()
        return x.coerceIn(0, n - 1)
    }

    /** Latitude (degrees) to XYZ tile row (north-west origin). */
    fun latitudeToTileY(latitude: Double, zoom: Int): Int {
        val n = tileCount(zoom)
        val lat = latitude.coerceIn(-MAX_MERCATOR_LATITUDE, MAX_MERCATOR_LATITUDE)
        val latRad = Math.toRadians(lat)
        val y = floor((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n).toInt()
        return y.coerceIn(0, n - 1)
    }

    /** Converts an XYZ row to the TMS row stored in MBTiles. */
    fun xyzYToTmsY(y: Int, zoom: Int): Int = tileCount(zoom) - 1 - y

    /** Converts a TMS row (MBTiles) to an XYZ row. */
    fun tmsYToXyzY(y: Int, zoom: Int): Int = tileCount(zoom) - 1 - y

    /** Longitude of a tile column at [fraction] (0..1) across the tile. */
    fun tileXToLongitude(x: Int, zoom: Int, fraction: Double = 0.5): Double {
        val n = tileCount(zoom)
        return (x + fraction) / n * 360.0 - 180.0
    }

    /** Latitude of an XYZ tile row at [fraction] (0..1) down the tile. */
    fun tileYToLatitude(y: Int, zoom: Int, fraction: Double = 0.5): Double {
        val n = tileCount(zoom)
        val yf = y + fraction
        val latRad = atan(sinh(PI * (1.0 - 2.0 * yf / n)))
        return Math.toDegrees(latRad)
    }

    /** Ground resolution in metres per screen pixel at [latitude] and [zoom]. */
    fun metersPerPixel(latitude: Double, zoom: Int): Double {
        val latRad = Math.toRadians(latitude.coerceIn(-MAX_MERCATOR_LATITUDE, MAX_MERCATOR_LATITUDE))
        return EARTH_CIRCUMFERENCE_METERS * cos(latRad) / (TILE_SIZE_PX.toDouble() * tileCount(zoom))
    }

    /** Ground length in metres of one tile edge at [latitude] and [zoom]. */
    fun tileEdgeMeters(latitude: Double, zoom: Int): Double =
        metersPerPixel(latitude, zoom) * TILE_SIZE_PX

    /** Smallest zoom whose tile grid covers [bounds] within [maxTiles] tiles. */
    fun zoomForBounds(bounds: GeoBounds, maxTiles: Int = 4): Int {
        for (zoom in 0..22) {
            val xSpan = longitudeToTileX(bounds.east, zoom) - longitudeToTileX(bounds.west, zoom) + 1
            val ySpan = latitudeToTileY(bounds.south, zoom) - latitudeToTileY(bounds.north, zoom) + 1
            if (xSpan <= maxTiles && ySpan <= maxTiles) return zoom
        }
        return 22
    }

    /** Sanity check that a lat/lon pair is a finite, valid WGS84 coordinate. */
    fun isValidCoordinate(latitude: Double, longitude: Double): Boolean =
        latitude.isFinite() && longitude.isFinite() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0

    /** Surfaces a hint when a latitude sits in an area where Mercator is distorted. */
    fun isNearMercatorLimit(latitude: Double): Boolean =
        kotlin.math.abs(latitude) > MAX_MERCATOR_LATITUDE
}
