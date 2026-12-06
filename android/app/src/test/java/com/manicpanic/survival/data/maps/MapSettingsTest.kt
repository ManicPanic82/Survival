package com.manicpanic.survival.data.maps

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MapSettingsTest {

    @Test
    fun regionalMapSelectionPersistsAcrossInstances() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        MapSettings(context).regionalMapId = "region.mbtiles"
        assertEquals("region.mbtiles", MapSettings(context).regionalMapId)
    }

    @Test
    fun clearingRegionalMapRemovesSelection() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = MapSettings(context)
        settings.regionalMapId = "region.mbtiles"
        settings.regionalMapId = null
        assertNull(MapSettings(context).regionalMapId)
    }
}
