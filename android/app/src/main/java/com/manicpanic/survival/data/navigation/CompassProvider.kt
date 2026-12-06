package com.manicpanic.survival.data.navigation

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Digital compass using the accelerometer + magnetometer sensors.
 *
 * Applies magnetic declination via [GeomagneticField] so that the displayed
 * heading is true-north relative when location is available, and exposes
 * both magnetic and true headings. No Play Services dependency.
 */
class CompassProvider(context: Context) {

    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    /** True when both required sensors are present. */
    fun isCompassAvailable(): Boolean = accelerometer != null && magnetometer != null

    /** Streams compass headings. Emits nothing if sensors are unavailable. */
    fun observeHeading(declinationProvider: () -> Float = { 0f }): Flow<CompassHeading> = callbackFlow {
        val manager = sensorManager
        val accel = accelerometer
        val magnet = magnetometer
        if (manager == null || accel == null || magnet == null) {
            close()
            return@callbackFlow
        }

        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var gravitySet = false
        var geomagneticSet = false
        var sensorAccuracy: Int? = null

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, 3)
                        gravitySet = true
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                        geomagneticSet = true
                    }
                }
                if (!gravitySet || !geomagneticSet) return

                val rotationMatrix = FloatArray(9)
                val inclinationMatrix = FloatArray(9)
                val success = SensorManager.getRotationMatrix(
                    rotationMatrix, inclinationMatrix, gravity, geomagnetic
                )
                if (!success) return

                val orientation = FloatArray(3)
                SensorManager.getOrientation(rotationMatrix, orientation)
                // orientation[0] is azimuth (magnetic north), radians, -PI..PI
                val magneticDegrees = Math.toDegrees(orientation[0].toDouble()).toFloat()
                val magneticNormalized = (magneticDegrees + 360f) % 360f
                val declination = declinationProvider()
                val trueNormalized = (magneticNormalized + declination + 360f) % 360f

                trySend(
                    CompassHeading(
                        magneticHeadingDegrees = magneticNormalized,
                        trueHeadingDegrees = trueNormalized,
                        magneticDeclinationDegrees = declination,
                        accuracy = sensorAccuracy
                    )
                ).isSuccess
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                sensorAccuracy = accuracy
            }
        }

        val accelRate = manager.getSensorList(Sensor.TYPE_ACCELEROMETER).firstOrNull()?.let {
            SENSOR_DELAY
        } ?: SENSOR_DELAY
        manager.registerListener(listener, accel, accelRate)
        manager.registerListener(listener, magnet, SENSOR_DELAY)

        awaitClose { manager.unregisterListener(listener) }
    }

    companion object {
        private const val SENSOR_DELAY = SensorManager.SENSOR_DELAY_UI

        /** Calculates magnetic declination for a location and time. */
        fun declinationAt(latitude: Double, longitude: Double, location: Location? = null): Float =
            MagneticDeclination.declinationAt(
                latitude,
                longitude,
                location?.altitude ?: 0.0,
                System.currentTimeMillis()
            )
    }
}
