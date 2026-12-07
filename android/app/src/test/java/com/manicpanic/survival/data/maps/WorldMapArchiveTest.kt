package com.manicpanic.survival.data.maps

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.osmdroid.tileprovider.modules.MBTilesFileArchive
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.MapTileIndex
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Verifies that the bundled world overview archive is a valid MBTiles file
 * that osmdroid can actually read tiles from (London at zoom 6).
 */
@RunWith(RobolectricTestRunner::class)
class WorldMapArchiveTest {

    @Test
    fun bundledWorldMapServesTilesToOsmdroid() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "world-overview-test.mbtiles")
        context.assets.open("maps/world-overview.mbtiles").use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }

        val metadata = MbTilesReader.open(file)
        assertNotNull(metadata)
        metadata!!.use {
            assertTrue(it.hasTilesTable())
            val meta = it.metadata()
            assertEquals("World Overview", meta.name)
            assertNotNull(meta.bounds)
            assertTrue(meta.bounds!!.contains(51.5074, -0.1276))
            assertTrue(it.hasTile(6, 31, 21))
            assertTrue(it.hasTileAtCoordinate(51.5074, -0.1276))
            assertTrue(!it.hasTileAtCoordinate(90.0, -0.1276))
        }

        val archive = MBTilesFileArchive.getDatabaseFileArchive(file)
        try {
            val source = XYTileSource("offline", 0, 7, 256, "png", emptyArray())
            val stream = archive.getInputStream(source, MapTileIndex.getTileIndex(6, 31, 21))
            assertNotNull("osmdroid could not read the London tile", stream)
            val bytes = stream!!.readBytes()
            assertTrue(bytes.size > 100)
            assertEquals(0x89.toByte(), bytes[0]) // PNG signature
            assertEquals('P'.code.toByte(), bytes[1])

            // MBTiles stores TMS rows; confirm osmdroid reads the same row we wrote.
            val db = android.database.sqlite.SQLiteDatabase.openDatabase(
                file.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY
            )
            fun tileBlob(row: Int): ByteArray = db.rawQuery(
                "SELECT tile_data FROM tiles WHERE zoom_level=6 AND tile_column=31 AND tile_row=?",
                arrayOf(row.toString())
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                cursor.getBlob(0)
            }
            val tmsRow = MapTileMath.xyzYToTmsY(21, 6)
            val expected = tileBlob(tmsRow)
            val xyzRowBlob = tileBlob(21)
            db.close()
            org.junit.Assert.assertArrayEquals(expected, bytes)
            assertTrue("TMS and XYZ rows should differ for this tile", !expected.contentEquals(xyzRowBlob))
        } finally {
            archive.close()
            file.delete()
        }
    }
}
