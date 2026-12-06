package com.manicpanic.survival.data.navigation

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NavigationWaypointStoreTest {
    private lateinit var store: NavigationWaypointStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("navigation_waypoints", Context.MODE_PRIVATE)
            .edit().clear().commit()
        store = NavigationWaypointStore(context)
    }

    @Test
    fun savedWaypointSurvivesStoreRecreation() {
        val waypoint = NavigationDestination(
            id = "camp",
            label = "Camp",
            point = GeoPoint(51.5, -0.12),
            notes = "Water nearby"
        )

        assertTrue(store.save(waypoint))
        assertEquals(listOf(waypoint), NavigationWaypointStore(
            ApplicationProvider.getApplicationContext()
        ).list())
    }

    @Test
    fun savingSameIdUpdatesRatherThanDuplicates() {
        store.save(NavigationDestination("camp", "Old name", GeoPoint(51.5, -0.12)))
        store.save(NavigationDestination("camp", "New name", GeoPoint(51.6, -0.13)))

        val saved = store.list()
        assertEquals(1, saved.size)
        assertEquals("New name", saved.single().label)
        assertEquals(51.6, saved.single().point.latitude, 0.000001)
    }

    @Test
    fun deleteRemovesWaypoint() {
        store.save(NavigationDestination("camp", "Camp", GeoPoint(51.5, -0.12)))
        store.delete("camp")

        assertTrue(store.list().isEmpty())
    }

    @Test
    fun storeEnforcesMaximumWaypointCount() {
        repeat(NavigationWaypointStore.MAX_WAYPOINTS) { index ->
            assertTrue(
                store.save(
                    NavigationDestination(
                        id = "point-$index",
                        label = "Point $index",
                        point = GeoPoint(50.0 + index / 1000.0, -1.0)
                    )
                )
            )
        }

        assertFalse(
            store.save(
                NavigationDestination("overflow", "Overflow", GeoPoint(52.0, -1.0))
            )
        )
        assertEquals(NavigationWaypointStore.MAX_WAYPOINTS, store.list().size)
    }
}
