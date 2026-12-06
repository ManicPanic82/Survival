package com.manicpanic.survival.data.navigation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * GPS/GNSS positioning using the platform LocationManager — deliberately
 * avoids any Google Play Services dependency. Location data stays on-device.
 */
class GpsLocationProvider(private val context: Context) {

    private val locationManager: LocationManager? =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    /** True when the app has been granted a fine or coarse location permission. */
    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

    /** True when at least one location provider is enabled. */
    fun isLocationAvailable(): Boolean = locationManager?.let { manager ->
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).any { provider ->
            runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
        }
    } ?: false

    /** Streams location fixes. Call only after [hasPermission] returns true. */
    fun observeLocation(): Flow<LocationFix> = callbackFlow {
        val manager = locationManager
        if (manager == null || !hasPermission()) {
            close()
            return@callbackFlow
        }

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                trySend(location.toLocationFix()).isSuccess
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }

        var registered = false
        for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            val enabled = runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
            if (!enabled) continue
            try {
                manager.requestLocationUpdates(provider, MIN_TIME_MS, MIN_DISTANCE_METERS, listener, Looper.getMainLooper())
                registered = true
            } catch (_: SecurityException) {
                // Permission was revoked between check and registration.
            }
        }

        if (!registered) close()

        awaitClose {
            runCatching { manager.removeUpdates(listener) }
        }
    }

    /** Returns the last known fix, if one is available and permission is granted. */
    fun lastKnownFix(): LocationFix? {
        if (!hasPermission()) return null
        val manager = locationManager ?: return null
        return listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { provider ->
                try {
                    manager.getLastKnownLocation(provider)
                } catch (_: SecurityException) {
                    null
                }
            }
            .maxByOrNull { it.time }
            ?.toLocationFix()
    }

    private fun Location.toLocationFix(): LocationFix = LocationFix(
        point = GeoPoint(latitude, longitude, if (hasAltitude()) altitude else null),
        accuracyMeters = if (hasAccuracy()) accuracy else Float.MAX_VALUE,
        bearingDegrees = if (hasBearing()) bearing else null,
        speedMetersPerSecond = if (hasSpeed()) speed else null,
        timestampMillis = time
    )

    companion object {
        const val MIN_TIME_MS = 2_000L
        const val MIN_DISTANCE_METERS = 5f
    }
}
