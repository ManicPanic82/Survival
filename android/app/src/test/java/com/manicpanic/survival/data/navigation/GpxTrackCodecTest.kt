package com.manicpanic.survival.data.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
class GpxTrackCodecTest {
    @Test
    fun exportedTrackCanBeImportedWithoutLosingCoordinatesOrTimes() {
        val original = NavigationTrack(
            id = "original",
            label = "Coastal walk & return",
            points = listOf(
                TrackPoint(GeoPoint(51.5074, -0.1278, 12.5), 1_700_000_000_000L, 4f),
                TrackPoint(GeoPoint(51.5080, -0.1260, 13.0), 1_700_000_012_000L, 5f)
            ),
            isRecording = false
        )
        val output = ByteArrayOutputStream()

        GpxTrackCodec.write(original, output)
        val imported = GpxTrackCodec.read(ByteArrayInputStream(output.toByteArray()))

        assertEquals(original.label, imported.label)
        assertEquals(2, imported.points.size)
        assertEquals(original.points[0].point.latitude, imported.points[0].point.latitude, 0.0000001)
        assertEquals(original.points[0].point.longitude, imported.points[0].point.longitude, 0.0000001)
        assertEquals(original.points[0].point.altitude, imported.points[0].point.altitude)
        assertEquals(original.points[0].timestampMillis, imported.points[0].timestampMillis)
        assertFalse(imported.isRecording)
    }

    @Test
    fun importsGpxRoutePointsAsAViewableTrack() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <rte><name>Footpath</name>
                <rtept lat="51.5" lon="-0.1"/>
                <rtept lat="51.6" lon="-0.2"/>
              </rte>
            </gpx>
        """.trimIndent()

        val imported = GpxTrackCodec.read(ByteArrayInputStream(xml.toByteArray()))

        assertEquals("Footpath", imported.label)
        assertEquals(2, imported.points.size)
        assertTrue(imported.points[1].timestampMillis >= imported.points[0].timestampMillis)
    }

    @Test
    fun rejectsWaypointOnlyAndMalformedDocuments() {
        val waypointsOnly = """<gpx version="1.1" creator="test"><wpt lat="51.5" lon="-0.1"/></gpx>"""
        val malformed = """<not-gpx><trkpt lat="51.5" lon="-0.1"/></not-gpx>"""

        assertThrows(IllegalArgumentException::class.java) {
            GpxTrackCodec.read(ByteArrayInputStream(waypointsOnly.toByteArray()))
        }
        assertThrows(IllegalArgumentException::class.java) {
            GpxTrackCodec.read(ByteArrayInputStream(malformed.toByteArray()))
        }
    }

    @Test
    fun rejectsOutOfRangePointsAndKeepsOnlyValidCoordinates() {
        val xml = """
            <gpx version="1.1" creator="test">
              <trk><trkseg>
                <trkpt lat="91" lon="0"/>
                <trkpt lat="51.5" lon="-0.1"/>
                <trkpt lat="51.6" lon="-0.2"/>
              </trkseg></trk>
            </gpx>
        """.trimIndent()

        val imported = GpxTrackCodec.read(ByteArrayInputStream(xml.toByteArray()))

        assertEquals(2, imported.points.size)
        assertEquals(51.5, imported.points.first().point.latitude, 0.000001)
    }

    @Test
    fun refusesDisconnectedTrackSegmentsInsteadOfDrawingAFalseShortcut() {
        val xml = """
            <gpx version="1.1" creator="test">
              <trk>
                <trkseg><trkpt lat="51.5" lon="-0.1"/></trkseg>
                <trkseg><trkpt lat="51.6" lon="-0.2"/></trkseg>
              </trk>
            </gpx>
        """.trimIndent()

        assertThrows(IllegalArgumentException::class.java) {
            GpxTrackCodec.read(ByteArrayInputStream(xml.toByteArray()))
        }
    }

    @Test
    fun refusesTracksThatCannotBeExported() {
        val onePoint = NavigationTrack(
            id = "short",
            label = "Short",
            points = listOf(TrackPoint(GeoPoint(51.5, -0.1), 1L, 5f)),
            isRecording = false
        )

        assertThrows(IllegalArgumentException::class.java) {
            GpxTrackCodec.write(onePoint, ByteArrayOutputStream())
        }
    }
}
