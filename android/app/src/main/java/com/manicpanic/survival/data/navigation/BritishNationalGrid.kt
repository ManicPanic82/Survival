package com.manicpanic.survival.data.navigation

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Converts WGS84 GPS coordinates to a British National Grid reference.
 *
 * Uses the published seven-parameter Helmert transformation followed by the
 * Airy 1830 / Transverse Mercator National Grid projection. This is the
 * approximate OS transformation (about 3 m accuracy), not the full OSTN15
 * rubber-sheet grid. References are therefore limited to 8 digits (10 m
 * square) and must not be treated as survey-grade coordinates.
 *
 * Great Britain only: Northern Ireland uses the Irish National Grid.
 */
object BritishNationalGrid {
    private const val WGS84_A = 6_378_137.0
    private const val WGS84_B = 6_356_752.3141
    private const val AIRY_A = 6_377_563.396
    private const val AIRY_B = 6_356_256.909
    private const val SCALE_FACTOR = 0.9996012717
    private const val LATITUDE_ORIGIN = 49.0 * DEG_TO_RAD
    private const val LONGITUDE_ORIGIN = -2.0 * DEG_TO_RAD
    private const val FALSE_EASTING = 400_000.0
    private const val FALSE_NORTHING = -100_000.0
    private const val DEG_TO_RAD = Math.PI / 180.0
    private const val ARC_SECONDS_TO_RAD = DEG_TO_RAD / 3600.0

    /** Returns a formatted grid reference, or null outside the supported GB grid. */
    fun toGridReference(point: GeoPoint, digits: Int = 6): String? {
        require(digits in setOf(2, 4, 6, 8)) {
            "Grid reference precision must be 2, 4, 6 or 8 digits"
        }
        if (point.latitude !in 49.5..61.5 || point.longitude !in -8.5..2.5) return null
        // Ireland (including Northern Ireland) uses Irish National Grid systems.
        if (isOnIslandOfIreland(point)) return null

        val (easting, northing) = toEastingNorthing(point) ?: return null
        val e100k = floor(easting / 100_000.0).toInt()
        val n100k = floor(northing / 100_000.0).toInt()
        if (e100k !in 0..6 || n100k !in 0..12) return null

        var first = (19 - n100k) - (19 - n100k) % 5 + (e100k + 10) / 5
        var second = (19 - n100k) * 5 % 25 + e100k % 5
        if (first > 7) first++
        if (second > 7) second++
        val square = "${('A'.code + first).toChar()}${('A'.code + second).toChar()}"

        val digitsPerAxis = digits / 2
        val scale = 10.0.pow(digitsPerAxis)
        val eastDigits = floor((easting % 100_000.0) / 100_000.0 * scale)
            .toInt().coerceIn(0, scale.toInt() - 1)
            .toString().padStart(digitsPerAxis, '0')
        val northDigits = floor((northing % 100_000.0) / 100_000.0 * scale)
            .toInt().coerceIn(0, scale.toInt() - 1)
            .toString().padStart(digitsPerAxis, '0')
        return "$square $eastDigits $northDigits"
    }

    private fun isOnIslandOfIreland(point: GeoPoint): Boolean {
        // Coarse coastline polygon, deliberately kept separate from the BNG maths.
        val outline = listOf(
            55.45 to -7.45,
            55.30 to -6.35,
            55.15 to -5.95,
            54.85 to -5.55,
            54.45 to -5.45,
            53.95 to -5.95,
            53.35 to -6.05,
            52.75 to -6.05,
            52.10 to -6.20,
            51.40 to -6.45,
            51.35 to -10.55,
            52.35 to -10.55,
            53.35 to -10.35,
            54.25 to -9.45,
            55.00 to -8.35
        )
        var inside = false
        var previous = outline.lastIndex
        for (current in outline.indices) {
            val (latA, lonA) = outline[current]
            val (latB, lonB) = outline[previous]
            val crosses = (latA > point.latitude) != (latB > point.latitude) &&
                point.longitude < (lonB - lonA) *
                (point.latitude - latA) / (latB - latA) + lonA
            if (crosses) inside = !inside
            previous = current
        }
        return inside
    }

    /** Converts to easting/northing metres using the approximate Helmert datum transform. */
    fun toEastingNorthing(point: GeoPoint): Pair<Double, Double>? {
        val latitude = point.latitude * DEG_TO_RAD
        val longitude = point.longitude * DEG_TO_RAD
        val wgsEccentricitySquared = 1.0 - (WGS84_B * WGS84_B) / (WGS84_A * WGS84_A)
        val sinLat = sin(latitude)
        val cosLat = cos(latitude)
        val nu = WGS84_A / sqrt(1.0 - wgsEccentricitySquared * sinLat * sinLat)

        val x = nu * cosLat * cos(longitude)
        val y = nu * cosLat * sin(longitude)
        val z = (1.0 - wgsEccentricitySquared) * nu * sinLat

        // Inverse of the OSGB36 -> WGS84 position-vector Helmert parameters.
        val tx = -446.448
        val ty = 125.157
        val tz = -542.060
        val rx = -0.1502 * ARC_SECONDS_TO_RAD
        val ry = -0.2470 * ARC_SECONDS_TO_RAD
        val rz = -0.8421 * ARC_SECONDS_TO_RAD
        val scale = 1.0 + 20.4894e-6
        val osgbX = tx + scale * x - rz * y + ry * z
        val osgbY = ty + rz * x + scale * y - rx * z
        val osgbZ = tz - ry * x + rx * y + scale * z

        val airyEccentricitySquared = 1.0 - (AIRY_B * AIRY_B) / (AIRY_A * AIRY_A)
        val p = sqrt(osgbX * osgbX + osgbY * osgbY)
        val airyLongitude = atan2(osgbY, osgbX)
        var airyLatitude = atan2(osgbZ, p * (1.0 - airyEccentricitySquared))
        repeat(10) {
            val airyNu = AIRY_A / sqrt(
                1.0 - airyEccentricitySquared * sin(airyLatitude).pow(2)
            )
            airyLatitude = atan2(
                osgbZ + airyEccentricitySquared * airyNu * sin(airyLatitude),
                p
            )
        }

        val n = (AIRY_A - AIRY_B) / (AIRY_A + AIRY_B)
        val sinAiry = sin(airyLatitude)
        val cosAiry = cos(airyLatitude)
        val tanAiry = sinAiry / cosAiry
        val nuAiry = AIRY_A * SCALE_FACTOR /
            sqrt(1.0 - airyEccentricitySquared * sinAiry * sinAiry)
        val rho = AIRY_A * SCALE_FACTOR * (1.0 - airyEccentricitySquared) /
            (1.0 - airyEccentricitySquared * sinAiry * sinAiry).pow(1.5)
        val etaSquared = nuAiry / rho - 1.0
        val dLat = airyLatitude - LATITUDE_ORIGIN
        val dLon = airyLongitude - LONGITUDE_ORIGIN

        val meridionalArc = AIRY_B * SCALE_FACTOR * (
            (1 + n + 5.0 / 4.0 * n.pow(2) + 5.0 / 4.0 * n.pow(3)) * dLat -
                (3 * n + 3 * n.pow(2) + 21.0 / 8.0 * n.pow(3)) *
                sin(dLat) * cos(airyLatitude + LATITUDE_ORIGIN) +
                (15.0 / 8.0 * n.pow(2) + 15.0 / 8.0 * n.pow(3)) *
                sin(2 * dLat) * cos(2 * (airyLatitude + LATITUDE_ORIGIN)) -
                35.0 / 24.0 * n.pow(3) * sin(3 * dLat) *
                cos(3 * (airyLatitude + LATITUDE_ORIGIN))
        )

        val i = meridionalArc + FALSE_NORTHING
        val ii = nuAiry / 2.0 * sinAiry * cosAiry
        val iii = nuAiry / 24.0 * sinAiry * cosAiry.pow(3) *
            (5.0 - tanAiry.pow(2) + 9.0 * etaSquared + 4.0 * etaSquared.pow(2))
        val iiia = nuAiry / 720.0 * sinAiry * cosAiry.pow(5) *
            (61.0 - 58.0 * tanAiry.pow(2) + tanAiry.pow(4))
        val iv = nuAiry * cosAiry
        val v = nuAiry / 6.0 * cosAiry.pow(3) * (nuAiry / rho - tanAiry.pow(2))
        val vi = nuAiry / 120.0 * cosAiry.pow(5) *
            (5.0 - 18.0 * tanAiry.pow(2) + tanAiry.pow(4) +
                14.0 * etaSquared - 58.0 * tanAiry.pow(2) * etaSquared)

        val northing = i + ii * dLon.pow(2) + iii * dLon.pow(4) + iiia * dLon.pow(6)
        val easting = FALSE_EASTING + iv * dLon + v * dLon.pow(3) + vi * dLon.pow(5)
        if (!easting.isFinite() || !northing.isFinite() ||
            easting !in 0.0..700_000.0 || northing !in 0.0..1_300_000.0
        ) return null
        return easting to northing
    }
}
