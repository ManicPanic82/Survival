package com.manicpanic.survival.data.maps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoBoundsTest {

    private val london = GeoBounds(north = 51.52, south = 51.49, east = -0.10, west = -0.15)

    @Test
    fun containsCoordinatesInsideAndOutside() {
        assertTrue(london.contains(51.5074, -0.1276))
        assertFalse(london.contains(52.0, -0.1276))
        assertFalse(london.contains(51.5074, 0.5))
        assertTrue(london.contains(51.49, -0.15)) // inclusive edges
    }

    @Test
    fun crossesAntimeridian() {
        val fiji = GeoBounds(north = -16.0, south = -18.0, east = -179.0, west = 179.0)
        assertTrue(fiji.contains(-17.0, 179.5))
        assertTrue(fiji.contains(-17.0, -179.5))
        assertFalse(fiji.contains(-17.0, 0.0))
        assertEquals(180.0, fiji.centerLongitude, 1e-9)
    }

    @Test
    fun parsesMbtilesBoundsInWestSouthEastNorthOrder() {
        val bounds = GeoBounds.parseMbtilesBounds("-0.15,51.49,-0.10,51.52")
        assertNotNull(bounds)
        assertEquals(51.52, bounds!!.north, 1e-9)
        assertEquals(51.49, bounds.south, 1e-9)
        assertEquals(-0.10, bounds.east, 1e-9)
        assertEquals(-0.15, bounds.west, 1e-9)
    }

    @Test
    fun rejectsMalformedBounds() {
        assertNull(GeoBounds.parseMbtilesBounds(null))
        assertNull(GeoBounds.parseMbtilesBounds("1,2,3"))
        assertNull(GeoBounds.parseMbtilesBounds("a,b,c,d"))
        assertNull(GeoBounds.parseMbtilesBounds("0,-91,1,91"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvertedLatitudeRange() {
        GeoBounds(north = 10.0, south = 20.0, east = 1.0, west = 0.0)
    }

    @Test
    fun aroundContainsCenterAndSpansRadius() {
        val bounds = GeoBounds.around(51.5074, -0.1276, radiusKm = 10.0)
        assertTrue(bounds.contains(51.5074, -0.1276))
        assertTrue(bounds.north > 51.5074 && bounds.south < 51.5074)
        assertTrue(bounds.east > -0.1276 && bounds.west < -0.1276)
        // ~10 km north/south => roughly 0.09 degrees of latitude.
        assertEquals(0.09, bounds.north - 51.5074, 0.01)
    }

    @Test
    fun aroundWrapsAcrossAntimeridian() {
        val bounds = GeoBounds.around(0.0, 179.9, radiusKm = 50.0)
        assertTrue(bounds.west > bounds.east)
        assertTrue(bounds.contains(0.0, 179.9))
        assertTrue(bounds.contains(0.0, -179.8))
        assertFalse(bounds.contains(0.0, 0.0))
    }
}
