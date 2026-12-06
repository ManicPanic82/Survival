package com.manicpanic.survival.data.maps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MapTileMathTest {

    @Test
    fun tileCountMatchesZoomGrid() {
        assertEquals(1, MapTileMath.tileCount(0))
        assertEquals(1024, MapTileMath.tileCount(10))
        assertEquals(1 shl 20, MapTileMath.tileCount(20))
    }

    @Test
    fun longitudeRoundTripsWithinOneTile() {
        val zoom = 12
        val tileWidth = 360.0 / MapTileMath.tileCount(zoom)
        for (longitude in listOf(-179.9, -0.1276, 0.0, 13.405, 179.9)) {
            val tile = MapTileMath.longitudeToTileX(longitude, zoom)
            val west = MapTileMath.tileXToLongitude(tile, zoom, 0.0)
            val east = MapTileMath.tileXToLongitude(tile, zoom, 1.0)
            assertTrue("$longitude not in [$west,$east]", longitude >= west && longitude <= east)
            assertEquals(tileWidth, east - west, 1e-9)
        }
    }

    @Test
    fun latitudeRoundTripsWithinOneTile() {
        val zoom = 12
        for (latitude in listOf(-60.0, -0.12, 0.0, 51.5074, 60.0)) {
            val tile = MapTileMath.latitudeToTileY(latitude, zoom)
            val north = MapTileMath.tileYToLatitude(tile, zoom, 0.0)
            val south = MapTileMath.tileYToLatitude(tile, zoom, 1.0)
            assertTrue("$latitude not in [$south,$north]", latitude <= north && latitude >= south)
        }
    }

    @Test
    fun latitudeIsClampedAtMercatorLimit() {
        assertEquals(0, MapTileMath.latitudeToTileY(89.9, 5))
        assertEquals(MapTileMath.tileCount(5) - 1, MapTileMath.latitudeToTileY(-89.9, 5))
    }

    @Test
    fun tmsConversionIsAnInvolution() {
        for (zoom in 0..16) {
            val maxRow = MapTileMath.tileCount(zoom) - 1
            for (row in listOf(0, 1, maxRow / 2, maxRow)) {
                assertEquals(row, MapTileMath.tmsYToXyzY(MapTileMath.xyzYToTmsY(row, zoom), zoom))
            }
        }
    }

    @Test
    fun metersPerPixelHalvesPerZoomAndShrinksTowardsPoles() {
        val equator12 = MapTileMath.metersPerPixel(0.0, 12)
        assertEquals(equator12 / 2.0, MapTileMath.metersPerPixel(0.0, 13), 1e-9)
        assertTrue(MapTileMath.metersPerPixel(60.0, 12) < equator12)
    }

    @Test
    fun zoomForBoundsFitsRequestedTileBudget() {
        val bounds = GeoBounds(north = 51.52, south = 51.49, east = -0.10, west = -0.15)
        val zoom = MapTileMath.zoomForBounds(bounds, maxTiles = 4)
        val xSpan = MapTileMath.longitudeToTileX(bounds.east, zoom) -
            MapTileMath.longitudeToTileX(bounds.west, zoom) + 1
        val ySpan = MapTileMath.latitudeToTileY(bounds.south, zoom) -
            MapTileMath.latitudeToTileY(bounds.north, zoom) + 1
        assertTrue(xSpan <= 4 && ySpan <= 4)
        // The chosen zoom is the smallest that fits the budget.
        if (zoom > 0) {
            val coarser = zoom - 1
            val coarserX = MapTileMath.longitudeToTileX(bounds.east, coarser) -
                MapTileMath.longitudeToTileX(bounds.west, coarser) + 1
            val coarserY = MapTileMath.latitudeToTileY(bounds.south, coarser) -
                MapTileMath.latitudeToTileY(bounds.north, coarser) + 1
            assertTrue(coarserX > 4 || coarserY > 4)
        }
    }

    @Test
    fun coordinateValidationRejectsOutOfRangeAndNaN() {
        assertTrue(MapTileMath.isValidCoordinate(51.5, -0.12))
        assertFalse(MapTileMath.isValidCoordinate(91.0, 0.0))
        assertFalse(MapTileMath.isValidCoordinate(0.0, 181.0))
        assertFalse(MapTileMath.isValidCoordinate(Double.NaN, 0.0))
    }

    @Test
    fun mercatorLimitDetection() {
        assertFalse(MapTileMath.isNearMercatorLimit(51.5))
        assertTrue(MapTileMath.isNearMercatorLimit(89.0))
        assertTrue(abs(MapTileMath.MAX_MERCATOR_LATITUDE - 85.05112878) < 1e-8)
    }
}
