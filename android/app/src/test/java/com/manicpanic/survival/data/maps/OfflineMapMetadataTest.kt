package com.manicpanic.survival.data.maps

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class OfflineMapMetadataTest {

    private fun metadata(bounds: GeoBounds?) = OfflineMapMetadata(
        id = "test.mbtiles",
        displayName = "Test",
        file = File("test.mbtiles"),
        format = "png",
        bounds = bounds,
        minZoom = 0,
        maxZoom = 7,
        tileCount = 1,
        fileSizeBytes = 1
    )

    @Test
    fun coverageLabelUsesPerBoundHemispheres() {
        val label = metadata(
            GeoBounds(north = 51.0, south = 50.0, east = 1.0, west = -5.0)
        ).coverageLabel
        assertEquals("50.000° N..51.000° N, 5.000° W..1.000° E", label)
    }

    @Test
    fun coverageLabelHandlesSouthernHemisphere() {
        val label = metadata(
            GeoBounds(north = -30.0, south = -33.0, east = 151.0, west = 149.0)
        ).coverageLabel
        assertEquals("33.000° S..30.000° S, 149.000° E..151.000° E", label)
    }

    @Test
    fun coverageLabelWithoutBoundsIsExplicit() {
        assertEquals("Coverage unknown", metadata(null).coverageLabel)
    }
}
