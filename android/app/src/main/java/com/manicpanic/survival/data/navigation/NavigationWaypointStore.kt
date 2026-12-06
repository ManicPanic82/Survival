package com.manicpanic.survival.data.navigation

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Small device-local store for user-created waypoints.
 *
 * This deliberately uses a dedicated preferences file so waypoint support
 * does not require a Room schema migration. The store is bounded to prevent
 * unbounded preference growth and never syncs coordinates off-device.
 */
class NavigationWaypointStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun list(): List<NavigationDestination> {
        val raw = preferences.getString(KEY_WAYPOINTS, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val latitude = item.optDouble("latitude", Double.NaN)
                val longitude = item.optDouble("longitude", Double.NaN)
                if (!latitude.isFinite() || !longitude.isFinite() ||
                    latitude !in -90.0..90.0 || longitude !in -180.0..180.0
                ) continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                add(
                    NavigationDestination(
                        id = id,
                        label = item.optString("label", "Waypoint").take(MAX_LABEL_LENGTH),
                        point = GeoPoint(latitude, longitude),
                        notes = item.optString("notes").take(MAX_NOTES_LENGTH)
                    )
                )
            }
        }
    }

    @Synchronized
    fun save(destination: NavigationDestination): Boolean {
        val current = list().filterNot { it.id == destination.id }
        if (current.size >= MAX_WAYPOINTS) return false
        val updated = current + destination.copy(
            label = destination.label.trim().take(MAX_LABEL_LENGTH).ifBlank { "Waypoint" },
            notes = destination.notes.take(MAX_NOTES_LENGTH)
        )
        persist(updated)
        return true
    }

    @Synchronized
    fun delete(id: String) {
        persist(list().filterNot { it.id == id })
    }

    private fun persist(destinations: List<NavigationDestination>) {
        val array = JSONArray()
        destinations.takeLast(MAX_WAYPOINTS).forEach { destination ->
            array.put(
                JSONObject()
                    .put("id", destination.id)
                    .put("label", destination.label)
                    .put("latitude", destination.point.latitude)
                    .put("longitude", destination.point.longitude)
                    .put("notes", destination.notes)
            )
        }
        preferences.edit().putString(KEY_WAYPOINTS, array.toString()).apply()
    }

    companion object {
        const val MAX_WAYPOINTS = 100
        private const val MAX_LABEL_LENGTH = 80
        private const val MAX_NOTES_LENGTH = 500
        private const val PREFERENCES_NAME = "navigation_waypoints"
        private const val KEY_WAYPOINTS = "saved_waypoints"
    }
}
