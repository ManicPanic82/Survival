package com.manicpanic.survival.data.maps

import android.content.Context

/**
 * Persists the user's chosen regional navigation map.
 *
 * The bundled world overview is always available; this setting records which
 * imported MBTiles archive should be used as the detailed navigation map.
 */
class MapSettings(context: Context) {

    private val preferences =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    /** File name of the selected regional map, or null for world overview only. */
    var regionalMapId: String?
        get() = preferences.getString(KEY_REGIONAL_MAP_ID, null)
        set(value) {
            preferences.edit().apply {
                if (value == null) {
                    remove(KEY_REGIONAL_MAP_ID)
                } else {
                    putString(KEY_REGIONAL_MAP_ID, value)
                }
            }.apply()
        }

    /** Last tile URL template used by the built-in downloader. */
    var lastTileUrl: String
        get() = preferences.getString(KEY_TILE_URL, "") ?: ""
        set(value) = preferences.edit().putString(KEY_TILE_URL, value).apply()

    /** Last map name used by the built-in downloader. */
    var lastMapName: String
        get() = preferences.getString(KEY_MAP_NAME, "Regional map") ?: "Regional map"
        set(value) = preferences.edit().putString(KEY_MAP_NAME, value).apply()

    /** Last attribution used by the built-in downloader. */
    var lastAttribution: String
        get() = preferences.getString(KEY_ATTRIBUTION, "") ?: ""
        set(value) = preferences.edit().putString(KEY_ATTRIBUTION, value).apply()

    companion object {
        private const val NAME = "offline_map_settings"
        private const val KEY_REGIONAL_MAP_ID = "regional_map_id"
        private const val KEY_TILE_URL = "last_tile_url"
        private const val KEY_MAP_NAME = "last_map_name"
        private const val KEY_ATTRIBUTION = "last_attribution"
    }
}
