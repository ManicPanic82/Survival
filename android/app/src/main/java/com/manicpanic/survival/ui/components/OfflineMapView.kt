package com.manicpanic.survival.ui.components

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.manicpanic.survival.data.maps.OfflineMapMetadata
import com.manicpanic.survival.data.navigation.GeoPoint
import com.manicpanic.survival.data.navigation.NavigationDestination
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.modules.OfflineTileProvider
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.ScaleBarOverlay

/**
 * Offline-only osmdroid map view.
 *
 * Tiles come exclusively from imported MBTiles archives through
 * [OfflineTileProvider]; the download provider is never installed and
 * `useDataConnection` is disabled, so the view cannot fetch from a network.
 */
@Composable
fun OfflineMapView(
    maps: List<OfflineMapMetadata>,
    userPoint: GeoPoint?,
    destination: NavigationDestination?,
    trackPoints: List<GeoPoint> = emptyList(),
    backtrack: Boolean = false,
    focusPoint: GeoPoint?,
    focusRequestId: Int,
    modifier: Modifier = Modifier,
    initialCenter: GeoPoint? = null,
    attribution: String? = null,
    onDestinationSelected: (GeoPoint) -> Unit
) {
    val currentOnDestinationSelected = rememberUpdatedState(onDestinationSelected)
    key(maps.joinToString("|") { it.id }) {
        AndroidView(
            modifier = modifier,
            factory = { context ->
                createMapView(context, maps, initialCenter, attribution) { point ->
                    currentOnDestinationSelected.value(point)
                }.also { holder -> holder.mapView.tag = holder }.mapView
            },
            update = { mapView ->
                val holder = mapView.tag as? OfflineMapHolder ?: return@AndroidView

                holder.userMarker.setVisible(userPoint != null)
                if (userPoint != null) {
                    holder.userMarker.position = OsmGeoPoint(userPoint.latitude, userPoint.longitude)
                }

                holder.destinationMarker.setVisible(destination != null)
                if (destination != null) {
                    holder.destinationMarker.position =
                        OsmGeoPoint(destination.point.latitude, destination.point.longitude)
                }

                holder.trackStartMarker.setVisible(backtrack && trackPoints.isNotEmpty())
                if (backtrack && trackPoints.isNotEmpty()) {
                    val start = trackPoints.first()
                    holder.trackStartMarker.position = OsmGeoPoint(start.latitude, start.longitude)
                }

                val visibleTrack = if (backtrack) trackPoints.asReversed() else trackPoints
                if (visibleTrack.size >= 2) {
                    holder.trackLine.setPoints(
                        visibleTrack.map { OsmGeoPoint(it.latitude, it.longitude) }
                    )
                    holder.trackLine.setVisible(true)
                } else {
                    holder.trackLine.setVisible(false)
                }

                if (userPoint != null && destination != null) {
                    holder.bearingLine.setPoints(
                        listOf(
                            OsmGeoPoint(userPoint.latitude, userPoint.longitude),
                            OsmGeoPoint(destination.point.latitude, destination.point.longitude)
                        )
                    )
                    holder.bearingLine.setVisible(true)
                } else {
                    holder.bearingLine.setVisible(false)
                }

                if (focusPoint != null && focusRequestId != holder.lastFocusRequestId) {
                    holder.lastFocusRequestId = focusRequestId
                    mapView.controller.animateTo(OsmGeoPoint(focusPoint.latitude, focusPoint.longitude))
                }

                mapView.invalidate()
            },
            onRelease = { mapView ->
                (mapView.tag as? OfflineMapHolder)?.let { holder ->
                    // MapView.onDetach() also detaches the tile provider.
                    holder.mapView.onDetach()
                    holder.registerReceiver.destroy()
                }
                mapView.tag = null
            }
        )
    }
}

private class OfflineMapHolder(
    val mapView: MapView,
    val registerReceiver: SimpleRegisterReceiver,
    val userMarker: Marker,
    val destinationMarker: Marker,
    val bearingLine: Polyline,
    val trackLine: Polyline,
    val trackStartMarker: Marker,
    var lastFocusRequestId: Int = Int.MIN_VALUE
)

private fun createMapView(
    context: Context,
    maps: List<OfflineMapMetadata>,
    initialCenter: GeoPoint?,
    attribution: String?,
    onDestinationSelected: (GeoPoint) -> Unit
): OfflineMapHolder {
    Configuration.getInstance().apply {
        osmdroidBasePath = java.io.File(context.filesDir, "osmdroid")
        osmdroidTileCache = java.io.File(context.filesDir, "osmdroid-tiles")
        userAgentValue = context.packageName
    }

    val archives = maps.map { it.file }.toTypedArray()
    Log.d(
        "OfflineMapView",
        "archives: " + maps.joinToString {
            "${it.id} size=${it.file.length()} tiles=${it.tileCount} zoom=${it.minZoom}..${it.maxZoom}"
        }
    )
    val minZoom = maps.minOfOrNull { it.minZoom } ?: 0
    val maxZoom = maps.maxOfOrNull { it.maxZoom } ?: 19
    val bounds = maps.firstNotNullOfOrNull { it.bounds }
    val centerLat = initialCenter?.latitude ?: bounds?.centerLatitude ?: 0.0
    val centerLon = initialCenter?.longitude ?: bounds?.centerLongitude ?: 0.0
    val primary = maps.firstOrNull()
    val initialZoom = if (initialCenter != null && primary != null) {
        primary.maxZoom.coerceAtMost(6).coerceAtLeast(primary.minZoom)
    } else {
        ((minZoom + maxZoom) / 2).coerceIn(minZoom, maxZoom)
    }

    val mapView = MapView(context)
    mapView.setUseDataConnection(false)
    mapView.setMultiTouchControls(true)
    mapView.setBuiltInZoomControls(true)
    mapView.setTilesScaledToDpi(true)

    val registerReceiver = SimpleRegisterReceiver(context)
    val tileProvider = OfflineTileProvider(registerReceiver, archives)
    mapView.setTileProvider(tileProvider)
    mapView.setTileSource(
        XYTileSource(
            "offline",
            minZoom,
            maxZoom,
            256,
            "png",
            emptyArray()
        )
    )
    try {
        val archive = org.osmdroid.tileprovider.modules.MBTilesFileArchive
            .getDatabaseFileArchive(archives.first())
        val bytes = archive.getInputStream(
            XYTileSource("offline", minZoom, maxZoom, 256, "png", emptyArray()),
            org.osmdroid.util.MapTileIndex.getTileIndex(6, 31, 21)
        )?.use { it.readBytes() }
        Log.d("OfflineMapView", "direct tile read: ${bytes?.size} bytes")
        archive.close()
    } catch (error: Throwable) {
        Log.w("OfflineMapView", "direct tile read failed", error)
    }
    mapView.setMinZoomLevel(minZoom.toDouble())
    mapView.setMaxZoomLevel(maxZoom.toDouble())
    mapView.controller.setZoom(initialZoom.toDouble())
    mapView.controller.setCenter(OsmGeoPoint(centerLat, centerLon))

    val userMarker = Marker(mapView).apply {
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        setIcon(dot(Color.rgb(0x1E, 0x88, 0xE5), 26))
        title = "You"
        setVisible(false)
    }
    val destinationMarker = Marker(mapView).apply {
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        setIcon(dot(Color.rgb(0xE5, 0x39, 0x35), 30))
        title = "Destination"
        setVisible(false)
    }
    val bearingLine = Polyline(mapView).apply {
        outlinePaint.color = Color.rgb(0xE5, 0x39, 0x35)
        outlinePaint.strokeWidth = 6f
        setGeodesic(false)
        setVisible(false)
    }
    val trackLine = Polyline(mapView).apply {
        outlinePaint.color = Color.rgb(0x00, 0x78, 0xD4)
        outlinePaint.strokeWidth = 7f
        setGeodesic(false)
        setVisible(false)
        title = "Recorded GPS track"
    }
    val trackStartMarker = Marker(mapView).apply {
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        setIcon(dot(Color.rgb(0x2E, 0x7D, 0x32), 30))
        title = "Recorded route start · return point"
        setVisible(false)
    }
    val scaleBar = ScaleBarOverlay(mapView).apply {
        setAlignBottom(true)
        setAlignRight(true)
    }
    val copyright = CopyrightOverlay(context).apply {
        setAlignBottom(true)
        setAlignRight(false)
        setOffset(8, 8)
        setCopyrightNotice(attribution ?: "Map attribution unavailable")
    }
    val events = MapEventsOverlay(object : MapEventsReceiver {
        override fun singleTapConfirmedHelper(p: OsmGeoPoint): Boolean = false

        override fun longPressHelper(p: OsmGeoPoint): Boolean {
            onDestinationSelected(GeoPoint(p.latitude, p.longitude))
            return true
        }
    })

    mapView.overlays.add(trackLine)
    mapView.overlays.add(trackStartMarker)
    mapView.overlays.add(bearingLine)
    mapView.overlays.add(userMarker)
    mapView.overlays.add(destinationMarker)
    mapView.overlays.add(scaleBar)
    mapView.overlays.add(copyright)
    mapView.overlays.add(events)

    return OfflineMapHolder(
        mapView = mapView,
        registerReceiver = registerReceiver,
        userMarker = userMarker,
        destinationMarker = destinationMarker,
        bearingLine = bearingLine,
        trackLine = trackLine,
        trackStartMarker = trackStartMarker
    )
}

private fun dot(color: Int, sizePx: Int): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(color)
    setStroke(sizePx / 8, Color.WHITE)
    setSize(sizePx, sizePx)
}
