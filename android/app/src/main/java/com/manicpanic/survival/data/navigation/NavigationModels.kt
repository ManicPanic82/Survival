package com.manicpanic.survival.data.navigation

/**
 * Data models for the offline Map & Navigation feature.
 *
 * All models are device-local: no location data is transmitted off-device,
 * and no Google Play Services dependency is required.
 */

/** A geographic coordinate (WGS84) with optional altitude. */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double? = null
) {
    init {
        require(latitude in -90.0..90.0) { "latitude must be in -90..90" }
        require(longitude in -180.0..180.0) { "longitude must be in -180..180" }
    }
}

/** A GPS/GNSS position fix with accuracy metadata. */
data class LocationFix(
    val point: GeoPoint,
    val accuracyMeters: Float,
    val bearingDegrees: Float? = null,
    val speedMetersPerSecond: Float? = null,
    val timestampMillis: Long = System.currentTimeMillis()
) {
    /** Age of this fix, clamped to zero if the device clock moved backwards. */
    fun ageMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (nowMillis - timestampMillis).coerceAtLeast(0L)

    /** A fix older than 30 seconds is retained for display but not trusted for live guidance. */
    fun isFresh(nowMillis: Long = System.currentTimeMillis()): Boolean =
        timestampMillis <= nowMillis && ageMillis(nowMillis) <= MAX_FIX_AGE_MILLIS

    /** True only when the fix is both recent and accurate enough for navigation. */
    val isUsable: Boolean
        get() = accuracyMeters.isFinite() &&
            accuracyMeters in 0f..MAX_USABLE_ACCURACY_METERS &&
            isFresh()

    companion object {
        const val MAX_USABLE_ACCURACY_METERS = 50f
        const val MAX_FIX_AGE_MILLIS = 30_000L
    }
}

/** A compass reading with true/magnetic heading and declination. */
data class CompassHeading(
    val magneticHeadingDegrees: Float,
    val trueHeadingDegrees: Float,
    val magneticDeclinationDegrees: Float,
    val accuracy: Int? = null,
    val timestampMillis: Long = System.currentTimeMillis()
) {
    val isCalibrated: Boolean get() = accuracy == null || accuracy <= SENSOR_STATUS_ACCURACY_MEDIUM

    companion object {
        /** SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM */
        const val SENSOR_STATUS_ACCURACY_MEDIUM = 2
    }
}

/** A destination (waypoint) used for bearing navigation. */
data class NavigationDestination(
    val id: String,
    val label: String,
    val point: GeoPoint,
    val notes: String = ""
)

/** Result of calculating navigation to a destination. */
data class NavigationSolution(
    val destination: NavigationDestination,
    val distanceKm: Double,
    val bearingDegrees: Double,
    val compassPoint: String,
    val distanceLabel: String
) {
    companion object {
        fun from(
            destination: NavigationDestination,
            from: GeoPoint
        ): NavigationSolution {
            val distance = GeoMath.haversineDistanceKm(
                from.latitude, from.longitude,
                destination.point.latitude, destination.point.longitude
            )
            val bearing = GeoMath.initialBearingDegrees(
                from.latitude, from.longitude,
                destination.point.latitude, destination.point.longitude
            )
            return NavigationSolution(
                destination = destination,
                distanceKm = distance,
                bearingDegrees = bearing,
                compassPoint = GeoMath.toCompassPoint(bearing),
                distanceLabel = GeoMath.formatDistance(distance)
            )
        }
    }
}

/** High-level states for the navigation UI. */
sealed class NavigationState {
    data object Initializing : NavigationState()
    data object LocationPermissionRequired : NavigationState()
    data object GpsUnavailable : NavigationState()
    data object CompassUnavailable : NavigationState()
    data class Ready(
        val fix: LocationFix,
        val heading: CompassHeading?,
        val solution: NavigationSolution?
    ) : NavigationState()
}