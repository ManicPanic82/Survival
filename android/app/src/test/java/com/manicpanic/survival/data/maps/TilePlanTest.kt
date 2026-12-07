package com.manicpanic.survival.data.maps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TilePlanTest {

    private val london = GeoBounds(north = 51.52, south = 51.49, east = -0.10, west = -0.15)

    @Test
    fun rangesCoverExpectedTileExtents() {
        val zoom = 12
        val ranges = TilePlan.ranges(london, zoom)
        assertEquals(1, ranges.size)
        val range = ranges[0]
        assertEquals(MapTileMath.longitudeToTileX(london.west, zoom), range.x.first)
        assertEquals(MapTileMath.longitudeToTileX(london.east, zoom), range.x.last)
        assertEquals(MapTileMath.latitudeToTileY(london.north, zoom), range.y.first)
        assertEquals(MapTileMath.latitudeToTileY(london.south, zoom), range.y.last)
    }

    @Test
    fun countGrowsWithZoomLevel() {
        assertTrue(TilePlan.count(london, 13, 13) > TilePlan.count(london, 12, 12))
    }

    @Test
    fun tilesSequenceMatchesCount() {
        val expected = TilePlan.count(london, 11, 13)
        assertEquals(expected, TilePlan.tiles(london, 11, 13).count().toLong())
    }

    @Test
    fun antimeridianSplitsIntoTwoRanges() {
        val fiji = GeoBounds(north = -16.0, south = -18.0, east = -179.0, west = 179.0)
        assertEquals(2, TilePlan.ranges(fiji, 10).size)
    }

    @Test
    fun urlSubstitutesZoomColumnAndRow() {
        val tile = TilePlan.Tile(zoom = 12, x = 100, y = 200)
        assertEquals(
            "https://tiles.test/12/100/200.png",
            TilePlan.url("https://tiles.test/{z}/{x}/{y}.png", tile)
        )
        val tmsRow = (1 shl 12) - 1 - 200
        assertEquals(
            "https://tiles.test/12/100/$tmsRow.png",
            TilePlan.url("https://tiles.test/{Z}/{X}/{-Y}.png", tile)
        )
    }

    @Test
    fun validatesUrlTemplates() {
        assertTrue(TilePlan.isValidTemplate("https://host/{z}/{x}/{y}.png"))
        assertFalse(TilePlan.isValidTemplate("http://host/tiles?z={z}&x={x}&y={y}"))
        assertTrue(TilePlan.isValidTemplate("http://127.0.0.1:8765/{z}/{x}/{y}.png"))
        assertTrue(TilePlan.isValidTemplate("https://host/{z}/{x}/{-y}.png"))
        assertFalse(TilePlan.isValidTemplate("https://host/{z}/{x}.png"))
        assertFalse(TilePlan.isValidTemplate("file:///sdcard/{z}/{x}/{y}.png"))
        assertFalse(TilePlan.isValidTemplate(""))
    }
}
