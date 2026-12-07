package com.manicpanic.survival.data.navigation

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NavigationTrackStoreTest {
    private lateinit var context: Context
    private lateinit var store: NavigationTrackStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("navigation_tracks", Context.MODE_PRIVATE)
            .edit().clear().commit()
        store = NavigationTrackStore(context)
    }

    @Test
    fun activeRecordingSurvivesStoreRecreation() {
        store.start()
        val now = System.currentTimeMillis()
        store.append(LocationFix(GeoPoint(51.5, -0.1), 5f, timestampMillis = now))

        val restored = NavigationTrackStore(context).activeTrack()
        assertNotNull(restored)
        assertEquals(1, restored!!.points.size)
        assertFalse(restored.isRecording)
        assertTrue(NavigationTrackStore(context).resume()!!.isRecording)
    }

    @Test
    fun unfinishedTrackIsPausedUntilExplicitlyResumed() {
        store.start()
        val now = System.currentTimeMillis()
        store.append(LocationFix(GeoPoint(51.5, -0.1), 5f, timestampMillis = now))

        val restoredStore = NavigationTrackStore(context)
        assertFalse(restoredStore.activeTrack()!!.isRecording)
        assertTrue(restoredStore.resume()!!.isRecording)
    }

    @Test
    fun rejectsUnusableFixesAndFiltersGpsJitter() {
        store.start()
        val now = System.currentTimeMillis()
        val first = LocationFix(GeoPoint(51.5, -0.1), 5f, timestampMillis = now - 20_000L)
        val jitter = LocationFix(GeoPoint(51.500001, -0.1), 5f, timestampMillis = now - 19_000L)
        val inaccurate = LocationFix(GeoPoint(51.51, -0.1), 80f, timestampMillis = now - 1_000L)

        store.append(first)
        store.append(jitter)
        store.append(inaccurate)

        assertEquals(1, store.activeTrack()!!.points.size)
    }

    @Test
    fun acceptsASeparatedFixAndCalculatesTrackDistance() {
        store.start()
        val now = System.currentTimeMillis()
        store.append(LocationFix(GeoPoint(51.5, -0.1), 5f, timestampMillis = now - 20_000L))
        val updated = store.append(
            LocationFix(GeoPoint(51.5002, -0.1), 5f, timestampMillis = now - 9_000L)
        )

        assertEquals(2, updated!!.points.size)
        assertTrue(updated.distanceMeters > 20.0)
        assertTrue(updated.durationMillis >= 11_000L)
    }

    @Test
    fun finishPersistsCompletedTrackAndClearsActiveRecording() {
        store.start("Walk")
        val now = System.currentTimeMillis()
        store.append(LocationFix(GeoPoint(51.5, -0.1), 5f, timestampMillis = now - 20_000L))
        store.append(LocationFix(GeoPoint(51.5002, -0.1), 5f, timestampMillis = now - 9_000L))

        val completed = store.finish()

        assertNotNull(completed)
        assertFalse(completed!!.isRecording)
        assertNull(store.activeTrack())
        assertEquals("Walk", store.savedTracks().single().label)
        assertEquals(2, store.savedTracks().single().points.size)
    }

    @Test
    fun completedTracksCanBeDeleted() {
        store.start()
        val now = System.currentTimeMillis()
        store.append(LocationFix(GeoPoint(51.5, -0.1), 5f, timestampMillis = now - 20_000L))
        store.append(LocationFix(GeoPoint(51.5002, -0.1), 5f, timestampMillis = now - 9_000L))
        val completed = store.finish()!!

        store.delete(completed.id)

        assertTrue(store.savedTracks().isEmpty())
    }

    @Test
    fun importedTrackIsSavedLocallyAndMarkedAsNotRecording() {
        val imported = NavigationTrack(
            id = "external-id",
            label = "Imported GPX",
            points = listOf(
                TrackPoint(GeoPoint(51.5, -0.1), 1_700_000_000_000L, 50f),
                TrackPoint(GeoPoint(51.5002, -0.1), 1_700_000_010_000L, 50f)
            ),
            isRecording = true
        )

        val saved = store.importTrack(imported)

        assertFalse(saved.isRecording)
        assertTrue(saved.id != "external-id")
        assertEquals("Imported GPX", store.savedTracks().single().label)
        assertEquals(2, store.savedTracks().single().points.size)
    }


    @Test
    fun resumedServiceSessionContinuesTheSamePersistedTrack() {
        store.start("Background walk")
        val now = System.currentTimeMillis()
        store.append(LocationFix(GeoPoint(51.5, -0.1), 5f, timestampMillis = now - 20_000L))

        val restartedStore = NavigationTrackStore(context)
        val resumed = restartedStore.resume()!!
        val updated = restartedStore.append(
            LocationFix(GeoPoint(51.5002, -0.1), 5f, timestampMillis = now - 9_000L)
        )

        assertEquals(resumed.id, updated!!.id)
        assertEquals(2, updated.points.size)
        assertEquals("Background walk", restartedStore.activeTrack()!!.label)
    }

    @Test
    fun onePointRecordingIsNotAddedToSavedHistory() {
        store.start()
        store.append(LocationFix(GeoPoint(51.5, -0.1), 5f))
        store.finish()

        assertTrue(store.savedTracks().isEmpty())
    }
}
