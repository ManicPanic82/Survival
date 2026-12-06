package com.manicpanic.survival.data.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for navigation data models and magnetic declination fallback. */
class NavigationModelsTest {

    @Test
    fun geoPointRejectsInvalidLatitude() {
        try {
            GeoPoint(91.0, 0.0)
            org.junit.Assert.fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun geoPointRejectsInvalidLongitude() {
        try {
            GeoPoint(0.0, -181.0)
            org.junit.Assert.fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun locationFixUsabilityThreshold() {
        val good = LocationFix(GeoPoint(51.5, -0.12), accuracyMeters = 10f)
        val poor = LocationFix(GeoPoint(51.5, -0.12), accuracyMeters = 200f)
        assertTrue(good.isUsable)
        assertFalse(poor.isUsable)
    }

    @Test
    fun compassHeadingCalibrationState() {
        val calibrated = CompassHeading(10f, 12f, 2f, accuracy = 1)
        val uncalibrated = CompassHeading(10f, 12f, 2f, accuracy = 3)
        assertTrue(calibrated.isCalibrated)
        assertFalse(uncalibrated.isCalibrated)
    }

    @Test
    fun compassCalibrationTreatsMediumAndHighAsUsable() {
        assertTrue(CompassHeading(0f, 0f, 0f, accuracy = 2).isCalibrated)
        assertTrue(CompassHeading(0f, 0f, 0f, accuracy = 3).isCalibrated)
        assertFalse(CompassHeading(0f, 0f, 0f, accuracy = 1).isCalibrated)
        assertFalse(CompassHeading(0f, 0f, 0f, accuracy = 0).isCalibrated)
    }

    @Test
    fun navigationSolutionFromPoints() {
        val destination = NavigationDestination("shelter", "Hill Shelter", GeoPoint(48.8566, 2.3522))
        val solution = NavigationSolution.from(destination, GeoPoint(51.5074, -0.1278))
        assertTrue(solution.distanceKm in 340.0..346.0)
        assertTrue(solution.bearingDegrees in 130.0..170.0)
        assertEquals("SE", solution.compassPoint)
        assertTrue(solution.distanceLabel.contains("km"))
    }

    @Test
    fun dipoleDeclinationProducesBoundedValue() {
        val dec = MagneticDeclination.dipoleDeclination(51.5, -0.12)
        assertTrue("Declination out of range: $dec", dec in -180f..180f)
    }

    @Test
    fun dipoleDeclinationNearNorthPoleIsLarge() {
        val dec = MagneticDeclination.dipoleDeclination(80.0, 0.0)
        assertTrue("Expected large declination near pole: $dec", kotlin.math.abs(dec) > 1f)
    }
}
