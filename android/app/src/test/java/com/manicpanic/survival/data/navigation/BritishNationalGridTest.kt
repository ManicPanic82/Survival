package com.manicpanic.survival.data.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BritishNationalGridTest {
    @Test
    fun londonCoordinateConvertsToExpectedSixFigureGridReference() {
        val point = GeoPoint(51.5074, -0.1278)

        assertEquals("TQ 300 803", BritishNationalGrid.toGridReference(point))
    }

    @Test
    fun londonEastingAndNorthingAreCloseToKnownNationalGridPosition() {
        val (easting, northing) = BritishNationalGrid.toEastingNorthing(
            GeoPoint(51.5074, -0.1278)
        )!!

        assertTrue(easting in 530_020.0..530_040.0)
        assertTrue(northing in 180_370.0..180_390.0)
    }

    @Test
    fun northernIrelandIsNotReportedAsBritishNationalGrid() {
        assertNull(BritishNationalGrid.toGridReference(GeoPoint(54.5973, -5.9301)))
    }

    @Test
    fun republicOfIrelandIsNotReportedAsBritishNationalGrid() {
        assertNull(BritishNationalGrid.toGridReference(GeoPoint(53.3498, -6.2603)))
    }

    @Test
    fun westCoastOfScotlandRemainsWithinBritishNationalGridCoverage() {
        assertTrue(BritishNationalGrid.toGridReference(GeoPoint(55.4, -5.8)) != null)
    }

    @Test
    fun coordinatesOutsideGreatBritainReturnNoGridReference() {
        assertNull(BritishNationalGrid.toGridReference(GeoPoint(48.8566, 2.3522)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun unsupportedOneMetrePrecisionIsRejected() {
        BritishNationalGrid.toGridReference(GeoPoint(51.5074, -0.1278), digits = 10)
    }
}
