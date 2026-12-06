package com.manicpanic.survival.data.navigation

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Magnetic declination calculation for compass true-north correction.
 *
 * Uses the platform [android.hardware.GeomagneticField] when available
 * (API 30+) via reflection, with a pure-Kotlin dipole approximation fallback
 * so the app works on API 29 and in unit tests without Android framework.
 *
 * Declination is the angle between magnetic north and true north — the
 * correction needed to convert a compass reading to a true-north bearing.
 */
object MagneticDeclination {

    /**
     * Returns declination in degrees (positive = east of true north).
     *
     * @param latitude WGS84 latitude in degrees
     * @param longitude WGS84 longitude in degrees
     * @param altitudeMeters altitude in metres (approximate is fine)
     * @param timeMillis timestamp; the field drifts slowly over years
     */
    fun declinationAt(
        latitude: Double,
        longitude: Double,
        altitudeMeters: Double = 0.0,
        timeMillis: Long = System.currentTimeMillis()
    ): Float = platformDeclination(latitude, longitude, altitudeMeters, timeMillis)
        ?: dipoleDeclination(latitude, longitude)

    /**
     * Attempts to use the platform class via reflection so this code compiles
     * and runs across API levels (the class moved packages in API 30).
     */
    private fun platformDeclination(
        latitude: Double,
        longitude: Double,
        altitudeMeters: Double,
        timeMillis: Long
    ): Float? = try {
        val clazz = Class.forName("android.hardware.GeomagneticField")
        val constructor = clazz.getConstructor(
            Float::class.javaPrimitiveType,
            Float::class.javaPrimitiveType,
            Float::class.javaPrimitiveType,
            Long::class.javaPrimitiveType
        )
        val field = constructor.newInstance(
            latitude.toFloat(), longitude.toFloat(), altitudeMeters.toFloat(), timeMillis
        )
        val method = clazz.getMethod("getDeclination")
        (method.invoke(field) as? Number)?.toFloat()
    } catch (_: Throwable) {
        null
    }

    /**
     * Simplified centred-dipole approximation.
     *
     * This is NOT survey-grade but yields a reasonable approximation
     * (within a few degrees for mid-latitudes) and requires no platform
     * dependencies. Used only when GeomagneticField is unavailable.
     */
    fun dipoleDeclination(latitude: Double, longitude: Double): Float {
        // Geomagnetic pole approximate location (2020 epoch), moving slowly.
        val poleLat = 80.65
        val poleLon = -72.68
        val latRad = Math.toRadians(latitude)
        val lonRad = Math.toRadians(longitude)
        val poleLatRad = Math.toRadians(poleLat)
        val dLon = Math.toRadians(longitude - poleLon)

        // Great-circle bearing from point to the north magnetic pole gives a
        // rough estimate of magnetic north direction relative to true north.
        val y = sin(dLon) * cos(poleLatRad)
        val x = cos(latRad) * sin(poleLatRad) - sin(latRad) * cos(poleLatRad) * cos(dLon)
        val bearingToPole = Math.toDegrees(kotlin.math.atan2(y, x))

        // Declination is the bearing to magnetic north, wrapped to -180..180.
        var declination = bearingToPole
        while (declination > 180) declination -= 360
        while (declination < -180) declination += 360
        return declination.toFloat()
    }
}
