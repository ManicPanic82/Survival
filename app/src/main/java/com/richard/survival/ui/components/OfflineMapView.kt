package com.richard.survival.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.richard.survival.data.maps.OfflineMapMetadata
import com.richard.survival.data.navigation.GeoPoint
import com.richard.survival.data.navigation.NavigationDestination
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * Offline-only MapLibre renderer.
 *
 * Existing MBTiles archives are read directly by MapLibre's native mbtiles://
 * protocol. No network style, tile URL or online fallback is configured.
 * Navigation state remains owned by the existing GPS/track/waypoint services.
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
    headingDegrees: Float? = null,
    accuracyMeters: Float? = null,
    onDestinationSelected: (GeoPoint) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnDestinationSelected = rememberUpdatedState(onDestinationSelected)
    val mapKey = maps.joinToString("|") { it.id }

    key(mapKey) {
        val mapView = remember(context) {
            MapLibre.getInstance(context.applicationContext)
            MapView(context).also { it.onCreate(null) }
        }
        val holder = remember(mapView) {
            MapLibreMapHolder(
                mapView = mapView,
                maps = maps,
                initialCenter = initialCenter,
                attribution = attribution
            )
        }
        val lifecycle = remember(mapView) { MapViewLifecycle(mapView) }

        androidx.compose.runtime.DisposableEffect(lifecycleOwner, lifecycle) {
            val observer = LifecycleEventObserver { _, event ->
                lifecycle.onEvent(event)
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            when {
                lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> {
                    lifecycle.start()
                    lifecycle.resume()
                }
                lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) -> {
                    lifecycle.start()
                }
            }
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                lifecycle.destroy()
            }
        }

        AndroidView(
            modifier = modifier,
            factory = { mapView },
            update = {
                holder.update(
                    userPoint = userPoint,
                    destination = destination,
                    trackPoints = trackPoints,
                    backtrack = backtrack,
                    focusPoint = focusPoint,
                    focusRequestId = focusRequestId,
                    headingDegrees = headingDegrees,
                    accuracyMeters = accuracyMeters,
                    onDestinationSelected = currentOnDestinationSelected.value
                )
            },
            onRelease = { lifecycle.destroy() }
        )
    }
}

private class MapLibreMapHolder(
    private val mapView: MapView,
    private val maps: List<OfflineMapMetadata>,
    initialCenter: GeoPoint?,
    private val attribution: String?
) {
    private var map: MapLibreMap? = null
    private var userSource: GeoJsonSource? = null
    private var destinationSource: GeoJsonSource? = null
    private var trackSource: GeoJsonSource? = null
    private var trackStartSource: GeoJsonSource? = null
    private var bearingSource: GeoJsonSource? = null
    private var accuracySource: GeoJsonSource? = null
    private var headingSource: GeoJsonSource? = null
    private var latestUserPoint: GeoPoint? = null
    private var latestDestination: NavigationDestination? = null
    private var latestTrackPoints: List<GeoPoint> = emptyList()
    private var latestBacktrack = false
    private var latestHeadingDegrees: Float? = null
    private var latestAccuracyMeters: Float? = null
    private var latestFocusPoint: GeoPoint? = null
    private var latestFocusRequestId = Int.MIN_VALUE
    private var appliedFocusRequestId = Int.MIN_VALUE
    private var destinationCallback: (GeoPoint) -> Unit = {}

    init {
        val regional = maps.firstOrNull { !it.isBundled }
        val primary = regional ?: maps.firstOrNull()
        val center = initialCenter ?: primary?.bounds?.let {
            GeoPoint(it.centerLatitude, it.centerLongitude)
        } ?: GeoPoint(0.0, 0.0)
        val minZoom = primary?.minZoom?.toDouble() ?: 0.0
        val maxZoom = primary?.maxZoom?.toDouble() ?: 7.0
        val preferredZoom = if (regional != null) 12.0 else 4.0
        val zoom = preferredZoom.coerceIn(minZoom, maxZoom)

        mapView.getMapAsync { loadedMap ->
            map = loadedMap
            loadedMap.uiSettings.isCompassEnabled = true
            loadedMap.uiSettings.isAttributionEnabled = true
            loadedMap.uiSettings.isLogoEnabled = true
            loadedMap.addOnMapLongClickListener { point ->
                destinationCallback(GeoPoint(point.latitude, point.longitude))
                true
            }
            loadedMap.setStyle(Style.Builder().fromJson(createOfflineStyle(maps))) { style ->
                installNavigationLayers(style)
                val scaleBar = MapScaleBarView(mapView.context)
                val density = mapView.resources.displayMetrics.density
                mapView.addView(
                    scaleBar,
                    FrameLayout.LayoutParams(
                        (156 * density).toInt(),
                        (48 * density).toInt(),
                        Gravity.TOP or Gravity.START
                    ).apply {
                        leftMargin = (8 * density).toInt()
                        topMargin = (8 * density).toInt()
                    }
                )
                loadedMap.addOnCameraIdleListener {
                    loadedMap.cameraPosition.target?.let { target ->
                        scaleBar.update(
                            loadedMap.projection.getMetersPerPixelAtLatitude(target.latitude)
                        )
                    }
                }
                val zoomControls = MapZoomControls(mapView.context) { zoomIn ->
                    loadedMap.animateCamera(
                        if (zoomIn) CameraUpdateFactory.zoomIn() else CameraUpdateFactory.zoomOut()
                    )
                }
                mapView.addView(
                    zoomControls,
                    FrameLayout.LayoutParams(
                        (44 * density).toInt(),
                        (88 * density).toInt(),
                        Gravity.END or Gravity.CENTER_VERTICAL
                    ).apply {
                        rightMargin = (8 * density).toInt()
                    }
                )
                loadedMap.moveCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder()
                            .target(LatLng(center.latitude, center.longitude))
                            .zoom(zoom)
                            .build()
                    )
                )
                loadedMap.cameraPosition.target?.let { target ->
                    scaleBar.update(
                        loadedMap.projection.getMetersPerPixelAtLatitude(target.latitude)
                    )
                }
                updateOverlays()
                applyFocusIfChanged()
            }
        }
    }

    fun update(
        userPoint: GeoPoint?,
        destination: NavigationDestination?,
        trackPoints: List<GeoPoint>,
        backtrack: Boolean,
        focusPoint: GeoPoint?,
        focusRequestId: Int,
        headingDegrees: Float?,
        accuracyMeters: Float?,
        onDestinationSelected: (GeoPoint) -> Unit
    ) {
        latestUserPoint = userPoint
        latestDestination = destination
        latestTrackPoints = trackPoints
        latestBacktrack = backtrack
        latestFocusPoint = focusPoint
        latestFocusRequestId = focusRequestId
        latestHeadingDegrees = headingDegrees
        latestAccuracyMeters = accuracyMeters
        destinationCallback = onDestinationSelected
        updateOverlays()
        applyFocusIfChanged()
    }

    private fun installNavigationLayers(style: Style) {
        userSource = GeoJsonSource(SOURCE_USER, EMPTY_FEATURE_COLLECTION).also { style.addSource(it) }
        destinationSource = GeoJsonSource(SOURCE_DESTINATION, EMPTY_FEATURE_COLLECTION).also { style.addSource(it) }
        trackSource = GeoJsonSource(SOURCE_TRACK, EMPTY_FEATURE_COLLECTION).also { style.addSource(it) }
        trackStartSource = GeoJsonSource(SOURCE_TRACK_START, EMPTY_FEATURE_COLLECTION).also { style.addSource(it) }
        bearingSource = GeoJsonSource(SOURCE_BEARING, EMPTY_FEATURE_COLLECTION).also { style.addSource(it) }
        accuracySource = GeoJsonSource(SOURCE_ACCURACY, EMPTY_FEATURE_COLLECTION)
            .also { style.addSource(it) }
        headingSource = GeoJsonSource(SOURCE_HEADING, EMPTY_FEATURE_COLLECTION)
            .also { style.addSource(it) }

        style.addLayer(
            LineLayer(LAYER_TRACK, SOURCE_TRACK).apply {
                setProperties(
                    PropertyFactory.lineColor(Color.rgb(0x00, 0x78, 0xD4)),
                    PropertyFactory.lineWidth(4.5f),
                    PropertyFactory.lineCap("round"),
                    PropertyFactory.lineJoin("round")
                )
            }
        )
        style.addLayer(
            LineLayer(LAYER_BEARING, SOURCE_BEARING).apply {
                setProperties(
                    PropertyFactory.lineColor(Color.rgb(0xE5, 0x39, 0x35)),
                    PropertyFactory.lineWidth(2.5f)
                )
            }
        )
        style.addLayer(circleLayer(LAYER_TRACK_START, SOURCE_TRACK_START, Color.rgb(0x2E, 0x7D, 0x32), 8f))
        style.addLayer(
            FillLayer(LAYER_ACCURACY, SOURCE_ACCURACY).apply {
                setProperties(
                    PropertyFactory.fillColor(Color.rgb(0x1E, 0x88, 0xE5)),
                    PropertyFactory.fillOpacity(0.16f)
                )
            }
        )
        style.addLayer(
            LineLayer(LAYER_ACCURACY_OUTLINE, SOURCE_ACCURACY).apply {
                setProperties(
                    PropertyFactory.lineColor(Color.rgb(0x1E, 0x88, 0xE5)),
                    PropertyFactory.lineWidth(1.5f)
                )
            }
        )
        style.addLayer(
            LineLayer(LAYER_HEADING, SOURCE_HEADING).apply {
                setProperties(
                    PropertyFactory.lineColor(Color.rgb(0xFF, 0xA0, 0x00)),
                    PropertyFactory.lineWidth(3f),
                    PropertyFactory.lineCap("round")
                )
            }
        )
        style.addLayer(circleLayer(LAYER_USER, SOURCE_USER, Color.rgb(0x1E, 0x88, 0xE5), 7f))
        style.addLayer(circleLayer(LAYER_DESTINATION, SOURCE_DESTINATION, Color.rgb(0xE5, 0x39, 0x35), 8f))
    }

    private fun circleLayer(id: String, source: String, color: Int, radius: Float) =
        CircleLayer(id, source).apply {
            setProperties(
                PropertyFactory.circleColor(color),
                PropertyFactory.circleRadius(radius),
                PropertyFactory.circleStrokeColor(Color.WHITE),
                PropertyFactory.circleStrokeWidth(2f)
            )
        }

    private fun updateOverlays() {
        if (map == null || userSource == null) return

        userSource?.setGeoJson(pointCollection(latestUserPoint))
        destinationSource?.setGeoJson(pointCollection(latestDestination?.point))
        trackStartSource?.setGeoJson(
            pointCollection(if (latestBacktrack) latestTrackPoints.firstOrNull() else null)
        )
        val visibleTrack = if (latestBacktrack) latestTrackPoints.asReversed() else latestTrackPoints
        trackSource?.setGeoJson(lineCollection(visibleTrack))
        bearingSource?.setGeoJson(
            lineCollection(
                if (latestUserPoint != null && latestDestination != null) {
                    listOf(latestUserPoint!!, latestDestination!!.point)
                } else {
                    emptyList()
                }
            )
        )
        accuracySource?.setGeoJson(
            accuracyCollection(latestUserPoint, latestAccuracyMeters)
        )
        headingSource?.setGeoJson(
            headingCollection(latestUserPoint, latestHeadingDegrees)
        )
    }

    private fun applyFocusIfChanged() {
        val target = latestFocusPoint ?: return
        if (latestFocusRequestId == appliedFocusRequestId) return
        val loadedMap = map ?: return
        appliedFocusRequestId = latestFocusRequestId
        loadedMap.animateCamera(
            CameraUpdateFactory.newLatLng(LatLng(target.latitude, target.longitude))
        )
    }

    private fun createOfflineStyle(archives: List<OfflineMapMetadata>): String {
        val sources = JSONObject()
        val layers = JSONArray()
        layers.put(
            JSONObject()
                .put("id", "background")
                .put("type", "background")
                .put("paint", JSONObject().put("background-color", "#e8e5dc"))
        )

        // Draw the low-zoom world overview first, then the detailed regional archive.
        val ordered = archives.sortedBy { if (it.isBundled) 0 else 1 }
        ordered.forEach { metadata ->
            val sourceId = if (metadata.isBundled) "world-tiles" else "regional-tiles"
            val source = JSONObject()
                .put("type", "raster")
                .put("tiles", JSONArray().put("mbtiles://${metadata.file.absolutePath}"))
                .put("tileSize", 256)
                .put("minzoom", metadata.minZoom)
                .put("maxzoom", metadata.maxZoom)
            source.put(
                "attribution",
                metadata.attribution?.takeIf { it.isNotBlank() }
                    ?: attribution?.takeIf { it.isNotBlank() }
                    ?: "Attribution unavailable for ${metadata.displayName}"
            )
            sources.put(sourceId, source)
            layers.put(
                JSONObject()
                    .put("id", "${sourceId}-layer")
                    .put("type", "raster")
                    .put("source", sourceId)
                    .put("paint", JSONObject().put("raster-opacity", 1.0))
            )
        }

        return JSONObject()
            .put("version", 8)
            .put("name", "Survival offline map")
            .put("sources", sources)
            .put("layers", layers)
            .toString()
    }

    companion object {
        private const val SOURCE_USER = "survival-user"
        private const val SOURCE_DESTINATION = "survival-destination"
        private const val SOURCE_TRACK = "survival-track"
        private const val SOURCE_TRACK_START = "survival-track-start"
        private const val SOURCE_BEARING = "survival-bearing"
        private const val SOURCE_ACCURACY = "survival-gps-accuracy"
        private const val SOURCE_HEADING = "survival-device-heading"
        private const val LAYER_USER = "survival-user-layer"
        private const val LAYER_DESTINATION = "survival-destination-layer"
        private const val LAYER_TRACK = "survival-track-layer"
        private const val LAYER_TRACK_START = "survival-track-start-layer"
        private const val LAYER_BEARING = "survival-bearing-layer"
        private const val LAYER_ACCURACY = "survival-gps-accuracy-fill"
        private const val LAYER_ACCURACY_OUTLINE = "survival-gps-accuracy-outline"
        private const val LAYER_HEADING = "survival-device-heading-layer"
        private const val EMPTY_FEATURE_COLLECTION = """{"type":"FeatureCollection","features":[]}"""

        private const val EARTH_RADIUS_METRES = 6_371_008.8
        private const val ACCURACY_CIRCLE_SEGMENTS = 48
        private const val HEADING_RAY_METRES = 100.0

        private fun pointCollection(point: GeoPoint?): String {
            val features = JSONArray()
            if (point != null) {
                features.put(
                    JSONObject()
                        .put("type", "Feature")
                        .put(
                            "geometry",
                            JSONObject()
                                .put("type", "Point")
                                .put("coordinates", JSONArray().put(point.longitude).put(point.latitude))
                        )
                        .put("properties", JSONObject())
                )
            }
            return JSONObject()
                .put("type", "FeatureCollection")
                .put("features", features)
                .toString()
        }

        private fun lineCollection(points: List<GeoPoint>): String {
            if (points.size < 2) return EMPTY_FEATURE_COLLECTION
            val coordinates = JSONArray()
            points.forEach { point ->
                coordinates.put(JSONArray().put(point.longitude).put(point.latitude))
            }
            val feature = JSONObject()
                .put("type", "Feature")
                .put(
                    "geometry",
                    JSONObject()
                        .put("type", "LineString")
                        .put("coordinates", coordinates)
                )
                .put("properties", JSONObject())
            return JSONObject()
                .put("type", "FeatureCollection")
                .put("features", JSONArray().put(feature))
                .toString()
        }

        private fun destinationPoint(
            origin: GeoPoint,
            distanceMetres: Double,
            bearingDegrees: Double
        ): GeoPoint {
            val angularDistance = distanceMetres / EARTH_RADIUS_METRES
            val bearing = Math.toRadians(bearingDegrees)
            val latitude = Math.toRadians(origin.latitude)
            val longitude = Math.toRadians(origin.longitude)

            val destinationLatitude = kotlin.math.asin(
                kotlin.math.sin(latitude) * kotlin.math.cos(angularDistance) +
                    kotlin.math.cos(latitude) * kotlin.math.sin(angularDistance) *
                    kotlin.math.cos(bearing)
            )

            val destinationLongitude = longitude + kotlin.math.atan2(
                kotlin.math.sin(bearing) * kotlin.math.sin(angularDistance) *
                    kotlin.math.cos(latitude),
                kotlin.math.cos(angularDistance) -
                    kotlin.math.sin(latitude) * kotlin.math.sin(destinationLatitude)
            )

            val normalisedLongitude =
                (Math.toDegrees(destinationLongitude) + 540.0) % 360.0 - 180.0

            return GeoPoint(
                Math.toDegrees(destinationLatitude),
                normalisedLongitude
            )
        }

        private fun accuracyCollection(
            center: GeoPoint?,
            accuracyMetres: Float?
        ): String {
            if (center == null || accuracyMetres == null ||
                !accuracyMetres.isFinite() || accuracyMetres <= 0f
            ) return EMPTY_FEATURE_COLLECTION

            val ring = JSONArray()

            for (index in 0..ACCURACY_CIRCLE_SEGMENTS) {
                val bearing = index * 360.0 / ACCURACY_CIRCLE_SEGMENTS
                val point = destinationPoint(center, accuracyMetres.toDouble(), bearing)
                ring.put(JSONArray().put(point.longitude).put(point.latitude))
            }

            val polygonCoordinates = JSONArray().put(ring)

            val feature = JSONObject()
                .put("type", "Feature")
                .put(
                    "geometry",
                    JSONObject()
                        .put("type", "Polygon")
                        .put("coordinates", polygonCoordinates)
                )
                .put("properties", JSONObject())

            return JSONObject()
                .put("type", "FeatureCollection")
                .put("features", JSONArray().put(feature))
                .toString()
        }

        private fun headingCollection(
            origin: GeoPoint?,
            headingDegrees: Float?
        ): String {
            if (origin == null || headingDegrees == null ||
                !headingDegrees.isFinite()
            ) return EMPTY_FEATURE_COLLECTION

            val endpoint = destinationPoint(
                origin,
                HEADING_RAY_METRES,
                headingDegrees.toDouble()
            )

            return lineCollection(listOf(origin, endpoint))
        }
    }
}

 

/** Accessible plus/minus controls for map zoom. */
private class MapZoomControls(
    context: Context,
    onZoom: (zoomIn: Boolean) -> Unit
) : LinearLayout(context) {
    /** Constructor for layout tooling; the app uses the [onZoom] variant. */
    constructor(context: Context) : this(context, {})

    init {
        orientation = VERTICAL
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 8f * resources.displayMetrics.density
            setColor(Color.WHITE)
            setStroke((1f * resources.displayMetrics.density).toInt(), 0xFFB0B0B0.toInt())
        }
        elevation = 3f * resources.displayMetrics.density

        addView(zoomButton("+", "Zoom in") { onZoom(true) })
        addView(zoomButton("−", "Zoom out") { onZoom(false) })
    }

    private fun zoomButton(
        label: String,
        description: String,
        action: () -> Unit
    ) = TextView(context).apply {
        text = label
        contentDescription = description
        textSize = 24f
        setTextColor(Color.DKGRAY)
        gravity = Gravity.CENTER
        isClickable = true
        isFocusable = true
        setOnClickListener { action() }
        layoutParams = LayoutParams(
            LayoutParams.MATCH_PARENT,
            (44 * resources.displayMetrics.density).toInt()
        )
    }
}


/** A compact metric scale bar updated whenever the map camera becomes idle. */
private class MapScaleBarView(context: Context) : android.view.View(context) {
    private val density = resources.displayMetrics.density
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xDDF8F8F4.toInt()
        style = Paint.Style.FILL
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        strokeWidth = 2f * density
        style = Paint.Style.STROKE
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 12f * density
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private var barWidth = 0f
    private var label = ""

    fun update(metersPerPixel: Double) {
        if (!metersPerPixel.isFinite() || metersPerPixel <= 0.0) return
        val targetWidth = 96f * density
        val targetDistance = targetWidth * metersPerPixel
        val distance = niceDistance(targetDistance)
        barWidth = (distance / metersPerPixel).toFloat().coerceIn(24f * density, targetWidth)
        label = if (distance >= 1_000.0) {
            "${formatNumber(distance / 1_000.0)} km"
        } else {
            "${formatNumber(distance)} m"
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val left = 8f * density
        val top = 4f * density
        val right = width - 4f * density
        val bottom = height - 4f * density
        canvas.drawRoundRect(left, top, right, bottom, 6f * density, 6f * density, backgroundPaint)
        if (label.isBlank() || barWidth <= 0f) return

        canvas.drawText(label, left + 4f * density, top + 15f * density, textPaint)
        val lineStart = left + 4f * density
        val lineEnd = lineStart + barWidth
        val lineY = bottom - 8f * density
        canvas.drawLine(lineStart, lineY, lineEnd, lineY, linePaint)
        canvas.drawLine(lineStart, lineY - 4f * density, lineStart, lineY + 1f * density, linePaint)
        canvas.drawLine(lineEnd, lineY - 4f * density, lineEnd, lineY + 1f * density, linePaint)
    }

    private fun niceDistance(target: Double): Double {
        val magnitude = 10.0.pow(floor(log10(target)))
        val fraction = target / magnitude
        val nice = when {
            fraction >= 5.0 -> 5.0
            fraction >= 2.0 -> 2.0
            else -> 1.0
        }
        return nice * magnitude
    }

    private fun formatNumber(value: Double): String =
        if (value >= 10.0 || value % 1.0 == 0.0) "%.0f".format(value) else "%.1f".format(value)
}


private class MapViewLifecycle(private val mapView: MapView) {
    private var started = false
    private var resumed = false
    private var destroyed = false

    fun onEvent(event: Lifecycle.Event) {
        when (event) {
            Lifecycle.Event.ON_START -> start()
            Lifecycle.Event.ON_RESUME -> resume()
            Lifecycle.Event.ON_PAUSE -> pause()
            Lifecycle.Event.ON_STOP -> stop()
            Lifecycle.Event.ON_DESTROY -> destroy()
            else -> Unit
        }
    }

    fun start() {
        if (!started && !destroyed) {
            mapView.onStart()
            started = true
        }
    }

    fun resume() {
        if (!destroyed) {
            start()
            if (!resumed) {
                mapView.onResume()
                resumed = true
            }
        }
    }

    private fun pause() {
        if (resumed && !destroyed) {
            mapView.onPause()
            resumed = false
        }
    }

    private fun stop() {
        pause()
        if (started && !destroyed) {
            mapView.onStop()
            started = false
        }
    }

    fun destroy() {
        if (!destroyed) {
            stop()
            mapView.onDestroy()
            destroyed = true
        }
    }
}
