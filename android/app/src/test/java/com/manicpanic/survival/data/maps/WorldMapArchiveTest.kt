package com.manicpanic.survival.data.maps

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Verifies that the bundled world overview archive is a valid MBTiles file
 * and that the production reader can locate and validate London's tile.
 */
@RunWith(RobolectricTestRunner::class)
class WorldMapArchiveTest {

    @Test
    fun bundledWorldMapServesLondonTileThroughMbTilesReader() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "world-overview-test.mbtiles")

        try {
            context.assets.open("maps/world-overview.mbtiles").use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }

            assertTrue("Bundled archive should have a SQLite header",
                MbTilesReader.hasSqliteHeader(file))

            val reader = MbTilesReader.open(file)
            assertNotNull("Bundled MBTiles archive should open", reader)

            reader!!.use {
                assertTrue("Archive should contain a tiles table", it.hasTilesTable())

                val metadata = it.metadata()
                assertEquals("World Overview", metadata.name)
                assertNotNull("Archive should declare geographic bounds", metadata.bounds)
                assertTrue(
                    "Archive bounds should include London",
                    metadata.bounds!!.contains(51.5074, -0.1276)
                )

                assertTrue("Archive should contain tiles", (it.tileCount() ?: 0L) > 0L)
                assertTrue("Archive should contain the London zoom 6 tile",
                    it.hasTile(6, 31, 21))
                assertTrue(
                    "Reader should locate London by geographic coordinate",
                    it.hasTileAtCoordinate(51.5074, -0.1276)
                )
                assertTrue(
                    "Reader should reject latitude outside the valid WGS84 range",
                    !it.hasTileAtCoordinate(90.0, -0.1276)
                )
            }

            // Independently verify that the reader's XYZ lookup maps to the
            // correct TMS row stored in the MBTiles SQLite database.
            val database = SQLiteDatabase.openDatabase(
                file.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            )

            database.use { db ->
                fun tileBlob(row: Int): ByteArray =
                    db.rawQuery(
                        """
                        SELECT tile_data FROM tiles
                        WHERE zoom_level = 6
                          AND tile_column = 31
                          AND tile_row = ?
                        """.trimIndent(),
                        arrayOf(row.toString())
                    ).use { cursor ->
                        assertTrue("Expected tile row $row to exist", cursor.moveToFirst())
                        cursor.getBlob(0)
                    }

                val tmsRow = MapTileMath.xyzYToTmsY(21, 6)
                val expected = tileBlob(tmsRow)
                val xyzRowBlob = tileBlob(21)

                assertTrue("London tile should contain image data", expected.size > 100)
                assertEquals("Tile should be a PNG image", 0x89.toByte(), expected[0])
                assertEquals('P'.code.toByte(), expected[1])

                assertTrue(
                    "TMS and XYZ rows should differ for this tile",
                    !expected.contentEquals(xyzRowBlob)
                )
            }
        } finally {
            file.delete()
        }
    }
}