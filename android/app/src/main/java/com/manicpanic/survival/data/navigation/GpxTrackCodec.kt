package com.manicpanic.survival.data.navigation

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.UUID

/**
 * Reads and writes GPX 1.1 tracks and routes.
 * GPX coordinates use the WGS84 datum.
 */
object GpxTrackCodec {
    private const val GPX_NAMESPACE = "http://www.topografix.com/GPX/1/1"
    private const val MAX_IMPORT_BYTES = 10 * 1024 * 1024

    fun write(track: NavigationTrack, output: OutputStream) {
        require(track.points.size >= 2) { "A GPX track needs at least two points" }
        require(track.points.size <= NavigationTrackStore.MAX_POINTS_PER_TRACK) {
            "Track exceeds the point limit"
        }

        val serializer = Xml.newSerializer()
        serializer.setOutput(output, "UTF-8")
        serializer.startDocument("UTF-8", true)
        serializer.setPrefix("", GPX_NAMESPACE)
        serializer.startTag(GPX_NAMESPACE, "gpx")
        serializer.attribute("", "version", "1.1")
        serializer.attribute("", "creator", "Survival Android")
        serializer.startTag(GPX_NAMESPACE, "trk")
        serializer.startTag(GPX_NAMESPACE, "name")
        serializer.text(track.label.take(80).ifBlank { "Recorded route" })
        serializer.endTag(GPX_NAMESPACE, "name")
        serializer.startTag(GPX_NAMESPACE, "trkseg")
        track.points.forEach { sample ->
            serializer.startTag(GPX_NAMESPACE, "trkpt")
            serializer.attribute("", "lat", sample.point.latitude.toString())
            serializer.attribute("", "lon", sample.point.longitude.toString())
            sample.point.altitude?.takeIf { it.isFinite() }?.let { altitude ->
                serializer.startTag(GPX_NAMESPACE, "ele")
                serializer.text(altitude.toString())
                serializer.endTag(GPX_NAMESPACE, "ele")
            }
            serializer.startTag(GPX_NAMESPACE, "time")
            serializer.text(Instant.ofEpochMilli(sample.timestampMillis).toString())
            serializer.endTag(GPX_NAMESPACE, "time")
            serializer.endTag(GPX_NAMESPACE, "trkpt")
        }
        serializer.endTag(GPX_NAMESPACE, "trkseg")
        serializer.endTag(GPX_NAMESPACE, "trk")
        serializer.endTag(GPX_NAMESPACE, "gpx")
        serializer.endDocument()
        serializer.flush()
    }

    fun read(input: InputStream, fallbackLabel: String = "Imported route"): NavigationTrack {
        val buffer = ByteArray(8 * 1024)
        val output = ByteArrayOutputStream()
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(output.size() + count <= MAX_IMPORT_BYTES) { "GPX file is larger than 10 MB" }
            output.write(buffer, 0, count)
        }
        val bytes = output.toByteArray()

        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        parser.setInput(bytes.inputStream(), "UTF-8")

        val points = ArrayList<TrackPoint>()
        var label = fallbackLabel.take(80).ifBlank { "Imported route" }
        var rootSeen = false
        var previousTimestamp = System.currentTimeMillis()

        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            when (parser.name.substringAfter(':')) {
                "gpx" -> {
                    require(parser.namespace.isNullOrBlank() || parser.namespace == GPX_NAMESPACE) {
                        "Unsupported GPX namespace"
                    }
                    rootSeen = true
                }
                "trk", "rte" -> require(points.isEmpty()) {
                    "GPX contains multiple routes or tracks; import one route at a time"
                }
                "trkseg" -> require(points.isEmpty()) {
                    "GPX contains multiple track segments; import a single continuous segment"
                }
                "name" -> if (points.isEmpty()) {
                    val candidate = parser.nextText().trim().take(80)
                    if (candidate.isNotBlank()) label = candidate
                }
                "trkpt", "rtept" -> {
                    require(rootSeen) { "Not a GPX document" }
                    require(points.size < NavigationTrackStore.MAX_POINTS_PER_TRACK) {
                        "GPX contains more than the point limit"
                    }
                    val latitude = parser.getAttributeValue(null, "lat")?.toDoubleOrNull()
                    val longitude = parser.getAttributeValue(null, "lon")?.toDoubleOrNull()
                    var timestamp = previousTimestamp + 1_000L
                    var altitude: Double? = null
                    val pointDepth = parser.depth
                    while (parser.next() != XmlPullParser.END_DOCUMENT) {
                        if (parser.eventType == XmlPullParser.END_TAG && parser.depth == pointDepth) break
                        if (parser.eventType == XmlPullParser.START_TAG) {
                            when (parser.name.substringAfter(':')) {
                                "time" -> {
                                    val raw = parser.nextText().trim()
                                    timestamp = try {
                                        Instant.parse(raw).toEpochMilli()
                                    } catch (_: DateTimeParseException) {
                                        previousTimestamp + 1_000L
                                    } catch (_: NumberFormatException) {
                                        previousTimestamp + 1_000L
                                    }
                                }
                                "ele" -> altitude = parser.nextText().trim().toDoubleOrNull()
                            }
                        }
                    }
                    if (latitude != null && longitude != null &&
                        latitude.isFinite() && longitude.isFinite() &&
                        latitude in -90.0..90.0 && longitude in -180.0..180.0
                    ) {
                        points += TrackPoint(
                            GeoPoint(latitude, longitude, altitude?.takeIf { it.isFinite() }),
                            timestamp.coerceAtLeast(0L),
                            50f
                        )
                        previousTimestamp = timestamp.coerceAtLeast(0L)
                    }
                }
            }
        }

        require(rootSeen) { "Not a GPX document" }
        require(points.size >= 2) { "GPX file must contain at least two valid track or route points" }
        return NavigationTrack(UUID.randomUUID().toString(), label, points, false)
    }
}
