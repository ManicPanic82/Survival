package com.manicpanic.survival.data.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for offline navigation math (Haversine, bearing, compass conversion). */
class GeoMathTest {

    @Test
    fun distanceBetweenIdenticalPointsIsZero() {
        val distance = GeoMath.haversineDistanceKm(51.5074, -0.1278, 51.5074, -0.1278)
        assertEquals(0.0, distance, 0.0001)
    }

    @Test
    fun distanceLondonToParisIsApproximately343Km() {
        // London -> Paris great-circle distance is ~343 km
        val distance = GeoMath.haversineDistanceKm(51.5074, -0.1278, 48.8566, 2.3522)
        assertTrue("Expected ~343 km but got $distance", distance in 340.0..346.0)
    }

    @Test
    fun distanceIsSymmetric() {
        val ab = GeoMath.haversineDistanceKm(51.5074, -0.1278, 48.8566, 2.3522)
        val ba = GeoMath.haversineDistanceKm(48.8566, 2.3522, 51.5074, -0.1278)
        assertEquals(ab, ba, 0.0001)
    }

    @Test
    fun bearingDueNorthIsZero() {
        val bearing = GeoMath.initialBearingDegrees(0.0, 0.0, 10.0, 0.0)
        assertEquals(0.0, bearing, 0.0001)
    }

    @Test
    fun bearingDueEastIsNinety() {
        val bearing = GeoMath.initialBearingDegrees(0.0, 0.0, 0.0, 10.0)
        assertEquals(90.0, bearing, 0.0001)
    }

    @Test
    fun bearingDueSouthIsOneEighty() {
        val bearing = GeoMath.initialBearingDegrees(10.0, 0.0, 0.0, 0.0)
        assertEquals(180.0, bearing, 0.0001)
    }

    @Test
    fun bearingLondonToParisIsSouthEast() {
        val bearing = GeoMath.initialBearingDegrees(51.5074, -0.1278, 48.8566, 2.3522)
        assertTrue("Expected SE bearing (~140-160) but got $bearing", bearing in 130.0..170.0)
    }

    @Test
    fun compassPointConversion() {
        assertEquals("N", GeoMath.toCompassPoint(0.0))
        assertEquals("NE", GeoMath.toCompassPoint(45.0))
        assertEquals("E", GeoMath.toCompassPoint(90.0))
        assertEquals("S", GeoMath.toCompassPoint(180.0))
        assertEquals("W", GeoMath.toCompassPoint(270.0))
        assertEquals("N", GeoMath.toCompassPoint(360.0))
    }

    @Test
    fun cardinalConversionWrapsCorrectly() {
        assertEquals("N", GeoMath.toCardinal(350.0))
        assertEquals("N", GeoMath.toCardinal(10.0))
        assertEquals("E", GeoMath.toCardinal(90.0))
        assertEquals("S", GeoMath.toCardinal(180.0))
        assertEquals("W", GeoMath.toCardinal(270.0))
    }

    @Test
    fun locationFixMustBeRecentAndAccurateForLiveGuidance() {
        val now = System.currentTimeMillis()
        val fresh = LocationFix(GeoPoint(51.5, -0.1), 8f, timestampMillis = now - 5_000L)
        val stale = LocationFix(GeoPoint(51.5, -0.1), 8f, timestampMillis = now - 31_000L)
        val inaccurate = LocationFix(GeoPoint(51.5, -0.1), 80f, timestampMillis = now - 5_000L)

        assertTrue(fresh.isFresh(now))
        assertTrue(fresh.isUsable)
        assertTrue(!stale.isFresh(now))
        assertTrue(!stale.isUsable)
        assertTrue(!inaccurate.isUsable)
    }

    @Test
    fun locationFixWithoutReportedAccuracyIsNotUsable() {
        val fix = LocationFix(
            point = GeoPoint(51.5, -0.1),
            accuracyMeters = Float.MAX_VALUE
        )
        assertTrue(!fix.isUsable)
    }

    @Test
    fun formatDistanceOutput() {
        assertEquals("500 m", GeoMath.formatDistance(0.5))
        assertEquals("1.5 km", GeoMath.formatDistance(1.5))
        assertEquals("12 km", GeoMath.formatDistance(12.4))
    }

    @Test
    fun coordinateFormattingUsesHemispheresAndStableDecimals() {
        assertEquals("51.50740° N, 0.12760° W", GeoMath.formatCoordinates(51.5074, -0.1276))
        assertEquals("33.90000° S, 151.20000° E", GeoMath.formatCoordinates(-33.9, 151.2))
    }

    @Test
    fun headingAndDeclinationFormatting() {
        assertEquals("97° E", GeoMath.formatHeading(97f))
        assertEquals("+0.8° E", GeoMath.formatDeclination(0.8f))
        assertEquals("-1.2° W", GeoMath.formatDeclination(-1.2f))
    }
}
