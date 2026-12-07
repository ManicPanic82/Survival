package com.manicpanic.survival.data.navigation

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A timestamped, accuracy-qualified point captured during a recorded walk. */
data class TrackPoint(
    val point: GeoPoint,
    val timestampMillis: Long,
    val accuracyMeters: Float
)

/** A locally stored GPS track. Points are ordered from start to finish. */
data class NavigationTrack(
    val id: String,
    val label: String,
    val points: List<TrackPoint>,
    val isRecording: Boolean
) {
    val distanceMeters: Double
        get() = points.zipWithNext().sumOf { (a, b) ->
            GeoMath.haversineDistanceKm(
                a.point.latitude, a.point.longitude,
                b.point.latitude, b.point.longitude
            ) * 1000.0
        }

    val durationMillis: Long
        get() = if (points.size < 2) 0L else
            (points.last().timestampMillis - points.first().timestampMillis).coerceAtLeast(0L)

    companion object {
        fun new(label: String = "Recorded route"): NavigationTrack =
            NavigationTrack(UUID.randomUUID().toString(), label, emptyList(), true)
    }
}

/**
 * Bounded, private, device-local GPS track storage.
 *
 * Only fresh fixes with accuracy <= 50 m are accepted. Samples are separated
 * by at least 5 m or 10 seconds to reduce GPS jitter and storage use.
 */
class NavigationTrackStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun activeTrack(): NavigationTrack? =
        preferences.getString(KEY_ACTIVE, null)?.let(::decodeTrack)?.copy(isRecording = false)

    @Synchronized
    fun savedTracks(): List<NavigationTrack> {
        val raw = preferences.getString(KEY_SAVED, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                array.optJSONObject(index)?.let { decodeTrack(it.toString()) }?.let(::add)
            }
        }
    }

    /** Resume a draft left paused after the app was closed or the screen was recreated. */
    @Synchronized
    fun resume(): NavigationTrack? = activeTrack()?.copy(isRecording = true)

    @Synchronized
    fun start(label: String = "Recorded route"): NavigationTrack {
        val track = NavigationTrack.new(label.trim().take(MAX_LABEL_LENGTH).ifBlank { "Recorded route" })
        preferences.edit().putString(KEY_ACTIVE, encodeTrack(track)).apply()
        return track
    }

    @Synchronized
    fun append(fix: LocationFix): NavigationTrack? {
        if (!fix.isUsable) return activeTrack()
        val active = activeTrack()?.copy(isRecording = true) ?: return null
        val last = active.points.lastOrNull()
        if (last != null) {
            val elapsed = fix.timestampMillis - last.timestampMillis
            if (elapsed < 0L) return active
            val distance = GeoMath.haversineDistanceKm(
                last.point.latitude, last.point.longitude,
                fix.point.latitude, fix.point.longitude
            ) * 1000.0
            if (distance < MIN_SAMPLE_DISTANCE_METERS && elapsed < MIN_SAMPLE_INTERVAL_MILLIS) {
                return active
            }
        }
        if (active.points.size >= MAX_POINTS_PER_TRACK) return active
        val updated = active.copy(
            points = active.points + TrackPoint(fix.point, fix.timestampMillis, fix.accuracyMeters)
        )
        preferences.edit().putString(KEY_ACTIVE, encodeTrack(updated)).apply()
        return updated
    }

    @Synchronized
    fun finish(): NavigationTrack? {
        val active = activeTrack() ?: return null
        preferences.edit().remove(KEY_ACTIVE).apply()
        if (active.points.size < 2) return active.copy(isRecording = false)
        val saved = (savedTracks().filterNot { it.id == active.id } + active.copy(isRecording = false))
            .takeLast(MAX_SAVED_TRACKS)
        val array = JSONArray()
        saved.forEach { array.put(JSONObject(encodeTrack(it))) }
        preferences.edit().putString(KEY_SAVED, array.toString()).apply()
        return active.copy(isRecording = false)
    }

    /** Add an externally imported GPX track to the bounded local history. */
    @Synchronized
    fun importTrack(track: NavigationTrack): NavigationTrack {
        require(track.points.size in 2..MAX_POINTS_PER_TRACK) {
            "Imported route must contain between 2 and $MAX_POINTS_PER_TRACK points"
        }
        val imported = track.copy(
            id = UUID.randomUUID().toString(),
            label = track.label.trim().take(MAX_LABEL_LENGTH).ifBlank { "Imported route" },
            points = track.points.map { sample ->
                sample.copy(
                    accuracyMeters = sample.accuracyMeters.takeIf {
                        it.isFinite() && it in 0f..LocationFix.MAX_USABLE_ACCURACY_METERS
                    } ?: LocationFix.MAX_USABLE_ACCURACY_METERS
                )
            },
            isRecording = false
        )
        val saved = (savedTracks() + imported).takeLast(MAX_SAVED_TRACKS)
        val array = JSONArray()
        saved.forEach { array.put(JSONObject(encodeTrack(it))) }
        preferences.edit().putString(KEY_SAVED, array.toString()).apply()
        return imported
    }

    @Synchronized
    fun delete(id: String) {
        val array = JSONArray()
        savedTracks().filterNot { it.id == id }.forEach { array.put(JSONObject(encodeTrack(it))) }
        preferences.edit().putString(KEY_SAVED, array.toString()).apply()
    }

    private fun encodeTrack(track: NavigationTrack): String {
        val points = JSONArray()
        track.points.take(MAX_POINTS_PER_TRACK).forEach { point ->
            points.put(
                JSONObject()
                    .put("lat", point.point.latitude)
                    .put("lon", point.point.longitude)
                    .put("time", point.timestampMillis)
                    .put("accuracy", point.accuracyMeters.toDouble())
            )
        }
        return JSONObject()
            .put("id", track.id)
            .put("label", track.label.take(MAX_LABEL_LENGTH))
            .put("points", points)
            .toString()
    }

    private fun decodeTrack(raw: String): NavigationTrack? = runCatching {
        val json = JSONObject(raw)
        val id = json.optString("id").takeIf { it.isNotBlank() } ?: return null
        val points = json.optJSONArray("points") ?: JSONArray()
        val decoded = buildList {
            for (index in 0 until minOf(points.length(), MAX_POINTS_PER_TRACK)) {
                val item = points.optJSONObject(index) ?: continue
                val lat = item.optDouble("lat", Double.NaN)
                val lon = item.optDouble("lon", Double.NaN)
                val time = item.optLong("time", -1L)
                val accuracy = item.optDouble("accuracy", Double.NaN).toFloat()
                if (lat !in -90.0..90.0 || lon !in -180.0..180.0 ||
                    !lat.isFinite() || !lon.isFinite() || time < 0L ||
                    !accuracy.isFinite() || accuracy !in 0f..LocationFix.MAX_USABLE_ACCURACY_METERS
                ) continue
                add(TrackPoint(GeoPoint(lat, lon), time, accuracy))
            }
        }
        NavigationTrack(
            id = id,
            label = json.optString("label", "Recorded route").take(MAX_LABEL_LENGTH),
            points = decoded,
            isRecording = false
        )
    }.getOrNull()

    companion object {
        const val MAX_SAVED_TRACKS = 10
        const val MAX_POINTS_PER_TRACK = 10_000
        const val MIN_SAMPLE_DISTANCE_METERS = 5.0
        const val MIN_SAMPLE_INTERVAL_MILLIS = 10_000L
        private const val MAX_LABEL_LENGTH = 80
        private const val PREFERENCES_NAME = "navigation_tracks"
        private const val KEY_ACTIVE = "active_track"
        private const val KEY_SAVED = "saved_tracks"
    }
}
