package com.manicpanic.survival.data.maps

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MapDownloaderTest {

    private fun pngBytes(): ByteArray =
        byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    private fun jpegBytes(): ByteArray =
        byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())

    @Test
    fun downloadsTilesAndRegistersMbtilesArchive() {
        runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = OfflineMapRepository(context)
        val requested = mutableListOf<String>()
        val downloader = MapDownloader(repository) { url ->
            requested.add(url)
            pngBytes()
        }
        val bounds = GeoBounds.around(51.5074, -0.1276, 0.5)
        val source = MapDownloader.Source(
            name = "Downloaded Test",
            urlTemplate = "https://tiles.test/{z}/{x}/{y}.png",
            attribution = "Test attribution",
            offlineUseConfirmed = true
        )

        val events = downloader.download(
            MapDownloader.Request(source, bounds, minZoom = 9, maxZoom = 10)
        ).toList()

        val expected = TilePlan.count(bounds, 9, 10)
        val completed = events.filterIsInstance<MapDownloader.Event.Completed>().single()
        assertEquals(expected, requested.size.toLong())
        assertEquals(expected, completed.metadata.tileCount)
        assertEquals("Downloaded Test", completed.metadata.displayName)
        assertEquals("Test attribution", completed.metadata.attribution)
        assertEquals("png", completed.metadata.format)
        assertEquals(bounds, completed.metadata.bounds)
        assertTrue(events.any { it is MapDownloader.Event.Progress })
        assertTrue(requested.all { it.startsWith("https://tiles.test/") })

        completed.metadata.file.delete()
        }
    }

    @Test
    fun recordsJpegFormatForJpegTileSources() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repository = OfflineMapRepository(context)
            val source = MapDownloader.Source(
                "JPEG map", "https://tiles.test/{z}/{x}/{y}.jpg",
                "Test attribution", true
            )
            val events = MapDownloader(repository) { jpegBytes() }.download(
                MapDownloader.Request(source, GeoBounds.around(51.5, -0.12, 0.5), 9, 9)
            ).toList()
            val completed = events.filterIsInstance<MapDownloader.Event.Completed>().single()
            assertEquals("jpg", completed.metadata.format)
            completed.metadata.file.delete()
        }
    }

    @Test
    fun rejectsMixedPngAndJpegTilesInsteadOfWritingWrongFormatMetadata() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repository = OfflineMapRepository(context)
            val before = repository.listMaps().map { it.id }.toSet()
            var calls = 0
            val downloader = MapDownloader(repository) {
                calls++
                if (calls == 1) pngBytes() else jpegBytes()
            }
            val source = MapDownloader.Source(
                "Mixed formats", "https://tiles.test/{z}/{x}/{y}.png",
                "Test attribution", true
            )
            val events = downloader.download(
                MapDownloader.Request(source, GeoBounds.around(51.5, -0.12, 5.0), 12, 12)
            ).toList()

            assertTrue(events.any { it is MapDownloader.Event.Failed })
            assertTrue(events.none { it is MapDownloader.Event.Completed })
            assertEquals(before, repository.listMaps().map { it.id }.toSet())
        }
    }

    @Test
    fun rejectsSourcesWithoutPermissionAttributionOrHttps() {
        assertTrue(!MapDownloader.isValidSource(
            MapDownloader.Source("No consent", "https://tiles.test/{z}/{x}/{y}.png", "Attribution")
        ))
        assertTrue(!MapDownloader.isValidSource(
            MapDownloader.Source("No attribution", "https://tiles.test/{z}/{x}/{y}.png", offlineUseConfirmed = true)
        ))
        assertTrue(!MapDownloader.isValidSource(
            MapDownloader.Source("HTTP", "http://tiles.test/{z}/{x}/{y}.png", "Attribution", true)
        ))
        assertTrue(!MapDownloader.isValidSource(
            MapDownloader.Source("Public OSM", "https://a.tile.openstreetmap.org/{z}/{x}/{y}.png", "© OpenStreetMap contributors", true)
        ))
        assertTrue(MapDownloader.isValidSource(
            MapDownloader.Source("Permitted source", "https://tiles.test/{z}/{x}/{y}.png", "Provider attribution", true)
        ))
        assertTrue(MapDownloader.isValidSource(
            MapDownloader.Source("Local test server", "http://127.0.0.1:8765/{z}/{x}/{y}.png", "Local test", true)
        ))
    }

    @Test
    fun partialDownloadDoesNotRegisterAnIncompleteArchive() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repository = OfflineMapRepository(context)
            val before = repository.listMaps().map { it.id }.toSet()
            var calls = 0
            val downloader = MapDownloader(repository) {
                calls++
                if (calls == 1) pngBytes() else null
            }
            val source = MapDownloader.Source(
                "Partial", "https://tiles.test/{z}/{x}/{y}.png",
                "Test attribution", true
            )
            val events = downloader.download(
                MapDownloader.Request(source, GeoBounds.around(51.5, -0.12, 5.0), 12, 12)
            ).toList()

            assertTrue(events.any { it is MapDownloader.Event.Failed && it.message.contains("No partial map was saved") })
            assertTrue(events.none { it is MapDownloader.Event.Completed })
            assertEquals(before, repository.listMaps().map { it.id }.toSet())
            assertTrue(repository.mapsDirectory.listFiles().orEmpty().none { it.name.startsWith(".download-") })
        }
    }

    @Test
    fun allFailedTilesReportFailureAndLeaveNoArchive() {
        runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = OfflineMapRepository(context)
        val before = repository.listMaps().map { it.id }.toSet()
        val downloader = MapDownloader(repository) { null }
        val source = MapDownloader.Source(
            "Broken", "https://tiles.test/{z}/{x}/{y}.png",
            attribution = "Test attribution", offlineUseConfirmed = true
        )

        val events = downloader.download(
            MapDownloader.Request(source, GeoBounds.around(51.5, -0.12, 0.5), 9, 9)
        ).toList()

        assertTrue(events.filterIsInstance<MapDownloader.Event.Failed>().isNotEmpty())
        assertTrue(events.none { it is MapDownloader.Event.Completed })
        assertEquals(before, repository.listMaps().map { it.id }.toSet())
        assertTrue(
            repository.mapsDirectory.listFiles().orEmpty().none { it.name.startsWith(".download-") }
        )
        }
    }
}
