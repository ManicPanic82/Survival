package com.manicpanic.survival.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manicpanic.survival.data.maps.HttpTileFetcher
import com.manicpanic.survival.data.maps.MapDownloader
import com.manicpanic.survival.data.maps.MapSettings
import com.manicpanic.survival.data.maps.OfflineMapRepository
import com.manicpanic.survival.data.navigation.BritishNationalGrid
import com.manicpanic.survival.data.navigation.CompassHeading
import com.manicpanic.survival.data.navigation.CompassProvider
import com.manicpanic.survival.data.navigation.GeoMath
import com.manicpanic.survival.data.navigation.GeoPoint
import com.manicpanic.survival.data.navigation.GpxTrackCodec
import com.manicpanic.survival.data.navigation.GpsLocationProvider
import com.manicpanic.survival.data.navigation.NavigationDestination
import com.manicpanic.survival.data.navigation.NavigationSolution
import com.manicpanic.survival.data.navigation.NavigationWaypointStore
import com.manicpanic.survival.data.navigation.NavigationTrack
import com.manicpanic.survival.data.navigation.NavigationTrackStore
import com.manicpanic.survival.data.navigation.NavigationTrackingService
import com.manicpanic.survival.ui.components.MapDownloadDialog
import com.manicpanic.survival.ui.components.OfflineMapView
import com.manicpanic.survival.ui.theme.errorText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Single-screen offline navigation workspace.
 *
 * Works without GPS permission for map browsing; location, compass and
 * destination guidance light up as the corresponding hardware and
 * permissions become available. All processing is on-device.
 */
@Composable
fun MapNavigationScreen() {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val locationProvider = remember { GpsLocationProvider(context) }
    val compassProvider = remember { CompassProvider(context) }
    val mapRepository = remember { OfflineMapRepository(context) }
    val mapSettings = remember { MapSettings(context) }
    val waypointStore = remember { NavigationWaypointStore(context) }
    val trackStore = remember { NavigationTrackStore(context) }
    val mapDownloader = remember {
        MapDownloader(mapRepository, HttpTileFetcher(context.applicationContext))
    }
    val scope = rememberCoroutineScope()

    var permissionGranted by remember { mutableStateOf(locationProvider.hasPermission()) }
    var permissionDenied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionGranted = results.values.any { it } || locationProvider.hasPermission()
        permissionDenied = !permissionGranted
    }

    // Re-check after returning from the system permission dialog or app settings.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = locationProvider.hasPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val locationFlow = remember(permissionGranted) {
        if (permissionGranted) locationProvider.observeLocation() else emptyFlow()
    }
    val initialFix = remember { locationProvider.lastKnownFix() }
    val fix by locationFlow.collectAsStateWithLifecycle(initialValue = initialFix)

    val heading by remember {
        compassProvider.observeHeading {
            fix?.let { it2 -> CompassProvider.declinationAt(it2.point.latitude, it2.point.longitude) } ?: 0f
        }
    }.collectAsStateWithLifecycle(initialValue = null)

    var maps by remember { mutableStateOf(mapRepository.listMaps()) }
    var regionalMapHasTile by remember { mutableStateOf<Boolean?>(null) }
    var selectedMapId by remember { mutableStateOf<String?>(null) }
    var regionalMapId by remember { mutableStateOf(mapSettings.regionalMapId) }
    var bootstrapping by remember { mutableStateOf(true) }
    var mapMenuExpanded by remember { mutableStateOf(false) }
    var showDownloadDialog by remember { mutableStateOf(false) }
    var importMessage by remember { mutableStateOf<String?>(null) }
    var savedWaypoints by remember { mutableStateOf(waypointStore.list()) }
    var waypointsMenuExpanded by remember { mutableStateOf(false) }
    var activeTrack by remember {
        mutableStateOf(trackStore.activeTrack()?.copy(isRecording = NavigationTrackingService.isRunning()))
    }
    var savedTracks by remember { mutableStateOf(trackStore.savedTracks()) }
    var selectedTrack by remember { mutableStateOf<NavigationTrack?>(null) }
    var exportingTrack by remember { mutableStateOf<NavigationTrack?>(null) }
    var tracksMenuExpanded by remember { mutableStateOf(false) }
    var backtracking by remember { mutableStateOf(false) }

    fun beginBackgroundTracking() {
        if (!locationProvider.hasPermission()) {
            importMessage = "Location permission is required to record a route"
            return
        }
        try {
            if (trackStore.activeTrack() == null) trackStore.start() else trackStore.resume()
            androidx.core.content.ContextCompat.startForegroundService(
                context,
                Intent(context, NavigationTrackingService::class.java)
                    .setAction(NavigationTrackingService.ACTION_START)
            )
            activeTrack = trackStore.activeTrack()?.copy(isRecording = true)
            selectedTrack = null
            backtracking = false
            importMessage = "Background route recording started. Keep the notification visible while tracking."
        } catch (error: Exception) {
            activeTrack = trackStore.activeTrack()
            importMessage = "Could not start background tracking: ${error.message ?: "unknown error"}"
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginBackgroundTracking()
        } else {
            importMessage = "Notification permission is needed to show the ongoing route-recording control"
        }
    }

    fun requestBackgroundTracking() {
        if (Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            beginBackgroundTracking()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val running = NavigationTrackingService.isRunning()
                activeTrack = trackStore.activeTrack()?.copy(isRecording = running)
                savedTracks = trackStore.savedTracks()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (maps.none { it.isBundled }) {
            withContext(Dispatchers.IO) { runCatching { mapRepository.ensureBundledMaps() } }
            maps = mapRepository.listMaps()
        }
        // Drop a saved regional selection whose file no longer exists.
        if (regionalMapId != null && maps.none { it.id == regionalMapId && !it.isBundled }) {
            regionalMapId = null
            mapSettings.regionalMapId = null
        }
        selectedMapId = regionalMapId
            ?: maps.firstOrNull { it.isBundled }?.id
            ?: maps.firstOrNull()?.id
        bootstrapping = false
    }

    val selectedMap = maps.firstOrNull { it.id == selectedMapId } ?: maps.firstOrNull()
    val worldMap = maps.firstOrNull { it.isBundled }
    val regionalMap = maps.firstOrNull { it.id == regionalMapId && !it.isBundled }
    val renderMaps = buildList {
        selectedMap?.let { add(it) }
        worldMap?.takeIf { it.id != selectedMap?.id }?.let { add(it) }
    }
    val attribution = renderMaps
        .map { map ->
            map.attribution?.takeIf { it.isNotBlank() }
                ?: "Attribution unavailable for ${map.displayName}"
        }
        .distinct()
        .joinToString(" · ")
        .ifBlank { "Map attribution unavailable" }

    LaunchedEffect(regionalMap?.id, fix?.point?.latitude, fix?.point?.longitude) {
        val map = regionalMap
        val point = fix?.point
        regionalMapHasTile = null
        if (map != null && point != null) {
            regionalMapHasTile = withContext(Dispatchers.IO) {
                mapRepository.hasTileAt(map, point.latitude, point.longitude)
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            importMessage = "Importing map…"
            val result = withContext(Dispatchers.IO) { mapRepository.importMap(uri) }
            result.onSuccess { imported ->
                maps = mapRepository.listMaps()
                selectedMapId = imported.id
                regionalMapId = imported.id
                mapSettings.regionalMapId = imported.id
                importMessage = "Imported ${imported.displayName}"
            }.onFailure { error ->
                importMessage = "Import failed: ${error.message ?: "unknown error"}"
            }
        }
    }

    var destination by remember { mutableStateOf<NavigationDestination?>(null) }
    var focusPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var focusRequestId by remember { mutableIntStateOf(0) }
    fun focusOn(point: GeoPoint?) {
        focusPoint = point
        focusRequestId++
    }

    val gpxImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            importMessage = "Importing GPX route…"
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        GpxTrackCodec.read(stream, uri.lastPathSegment?.substringAfterLast('/') ?: "Imported route")
                    } ?: error("Could not open the selected file")
                }
            }
            result.onSuccess { parsed ->
                val saved = withContext(Dispatchers.IO) { trackStore.importTrack(parsed) }
                savedTracks = withContext(Dispatchers.IO) { trackStore.savedTracks() }
                selectedTrack = saved
                backtracking = false
                focusOn(saved.points.first().point)
                importMessage = "Imported GPX route: ${saved.label}"
            }.onFailure { error ->
                importMessage = "GPX import failed: ${error.message ?: "invalid file"}"
            }
        }
    }

    val gpxExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/gpx+xml")
    ) { uri ->
        val track = exportingTrack
        if (uri != null && track != null) scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        GpxTrackCodec.write(track, stream)
                    } ?: error("Could not create the selected file")
                }
            }
            importMessage = result.fold(
                onSuccess = { "Exported GPX route: ${track.label}" },
                onFailure = { "GPX export failed: ${it.message ?: "could not write file"}" }
            )
        }
        exportingTrack = null
    }

    // Centre the map on the first usable position fix, but only once.
    var didAutoCenter by remember { mutableStateOf(false) }
    LaunchedEffect(fix) {
        val point = fix?.point
        if (!didAutoCenter && point != null && fix?.isUsable == true) {
            didAutoCenter = true
            focusOn(point)
        }
    }

    // Tick so fix age and staleness stay live even when no new fixes arrive.
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(permissionGranted) {
        if (permissionGranted) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }
    val gpsAgeSeconds = fix?.let { ((nowMillis - it.timestampMillis).coerceAtLeast(0L) / 1000L) }
    val currentFix = fix
    val gpsStatus = when {
        !permissionGranted -> "Permission required"
        currentFix == null ->
            if (locationProvider.isLocationAvailable()) "Waiting for GPS fix" else "Location services off"
        gpsAgeSeconds != null && gpsAgeSeconds > 30L -> "Last fix is stale"
        currentFix.accuracyMeters > 50f -> "Weak accuracy"
        else -> "Position acquired"
    }

    // The foreground service owns GPS sampling so recording continues while the
    // activity is backgrounded. Refresh the on-screen breadcrumb from its store.
    LaunchedEffect(fix?.timestampMillis) {
        val running = NavigationTrackingService.isRunning()
        activeTrack = withContext(Dispatchers.IO) {
            trackStore.activeTrack()?.copy(isRecording = running)
        }
        if (!running) {
            savedTracks = withContext(Dispatchers.IO) { trackStore.savedTracks() }
        }
    }

    val solution = remember(fix, destination) {
        val userPoint = fix?.point
        val target = destination
        if (userPoint != null && target != null && fix?.isUsable == true) NavigationSolution.from(target, userPoint) else null
    }
    val turnLabel = remember(solution, heading) {
        val sol = solution ?: return@remember null
        val hdg = heading ?: return@remember null
        val diff = ((sol.bearingDegrees - hdg.trueHeadingDegrees + 540.0) % 360.0) - 180.0
        when {
            abs(diff) < 10.0 -> "on bearing"
            diff > 0.0 -> "turn %.0f° right".format(abs(diff))
            else -> "turn %.0f° left".format(abs(diff))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Map & Navigation",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (maps.isNotEmpty()) "MAP ●" else "MAP ○",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!permissionGranted) {
            PermissionBanner(
                permanentlyDenied = permissionDenied &&
                    activity?.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) == false,
                onGrant = {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                },
                onOpenSettings = { context.openAppSettings() }
            )
        }

        // Offline map panel
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = 220.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            if (selectedMap != null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    OfflineMapView(
                        maps = renderMaps,
                        userPoint = fix?.point,
                        destination = destination,
                        trackPoints = (selectedTrack ?: activeTrack)?.points?.map { it.point } ?: emptyList(),
                        backtrack = backtracking,
                        focusPoint = focusPoint,
                        focusRequestId = focusRequestId,
                        modifier = Modifier.fillMaxSize(),
                        initialCenter = fix?.point,
                        headingDegrees = heading?.trueHeadingDegrees,
                        accuracyMeters = fix?.accuracyMeters,
                        onDestinationSelected = { point ->
                            destination = NavigationDestination(
                                id = "map-${point.latitude}-${point.longitude}",
                                label = "Map point",
                                point = point
                            )
                        }
                    )
                    Text(
                        text = attribution,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = if (bootstrapping) "Preparing offline world map…" else "No offline map installed",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!bootstrapping) {
                            Text(
                                text = "Import an MBTiles map file to view it here. Navigation stays fully offline.",
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
                                Text("Import map")
                            }
                        }
                    }
                }
            }
        }

        // Pinned instrument strip: the core navigation readout always stays visible.
        NavigationInstrumentStrip(
            gpsStatus = gpsStatus,
            gpsAgeSeconds = gpsAgeSeconds,
            accuracyMeters = fix?.accuracyMeters,
            heading = heading,
            compassAvailable = compassProvider.isCompassAvailable(),
            solution = solution,
            turnLabel = turnLabel,
            recording = activeTrack?.isRecording == true,
            trackSummary = activeTrack?.let { track ->
                if (track.points.size < 2) {
                    "Recording · waiting for GPS samples"
                } else {
                    "Recording · ${track.points.size} pts · " +
                        GeoMath.formatDistance(track.distanceMeters / 1000.0)
                }
            }
        )

        // Lower panel: capped and scrollable so the map always keeps usable height
        // on small screens instead of collapsing to zero.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 150.dp)
                .verticalScroll(rememberScrollState())
        ) {

        // Map controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    focusOn(
                        fix?.point ?: selectedMap?.bounds?.let {
                            GeoPoint(it.centerLatitude, it.centerLongitude)
                        }
                    )
                }
            ) { Text("Locate") }

            OutlinedButton(
                onClick = { destination = null },
                enabled = destination != null
            ) { Text("Clear") }

            Box {
                TextButton(onClick = { mapMenuExpanded = true }) {
                    Text(
                        regionalMap?.displayName ?: "Set regional map",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DropdownMenu(
                    expanded = mapMenuExpanded,
                    onDismissRequest = { mapMenuExpanded = false }
                ) {
                    maps.forEach { map ->
                        val isRegional = !map.isBundled && map.id == regionalMapId
                        DropdownMenuItem(
                            text = {
                                Text(
                                    (if (isRegional) "✓ " else "") + map.displayName +
                                        if (map.isBundled) "  (world overview)" else ""
                                )
                            },
                            onClick = {
                                selectedMapId = map.id
                                regionalMapId = if (map.isBundled) null else map.id
                                mapSettings.regionalMapId = regionalMapId
                                mapMenuExpanded = false
                            }
                        )
                    }
                    if (maps.isNotEmpty()) HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Import regional map…") },
                        onClick = {
                            mapMenuExpanded = false
                            importLauncher.launch(arrayOf("*/*"))
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Download map…") },
                        onClick = {
                            mapMenuExpanded = false
                            showDownloadDialog = true
                        }
                    )
                    val removable = selectedMap?.takeIf { !it.isBundled }
                    if (removable != null) {
                        DropdownMenuItem(
                            text = { Text("Remove ${removable.displayName}") },
                            onClick = {
                                mapMenuExpanded = false
                                destination = null
                                importMessage = null
                                selectedMapId = maps.firstOrNull { it.isBundled }?.id
                                if (regionalMapId == removable.id) {
                                    regionalMapId = null
                                    mapSettings.regionalMapId = null
                                }
                                scope.launch {
                                    // Let the map view release its archive handles first.
                                    withFrameNanos { }
                                    withFrameNanos { }
                                    val deleted = withContext(Dispatchers.IO) {
                                        mapRepository.deleteMap(removable)
                                    }
                                    maps = mapRepository.listMaps()
                                    if (!deleted && maps.any { it.id == removable.id }) {
                                        importMessage =
                                            "Could not remove ${removable.displayName}; it is still in use."
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        // GPS route recording and reverse breadcrumb navigation.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activeTrack?.isRecording == true) {
                Button(
                    onClick = {
                        scope.launch {
                            val finished = withContext(Dispatchers.IO) { trackStore.finish() }
                            context.startService(
                                Intent(context, NavigationTrackingService::class.java)
                                    .setAction(NavigationTrackingService.ACTION_STOP)
                            )
                            activeTrack = null
                            savedTracks = withContext(Dispatchers.IO) { trackStore.savedTracks() }
                            selectedTrack = finished?.takeIf { it.points.size >= 2 }
                            backtracking = false
                            importMessage = if (finished != null && finished.points.size >= 2) {
                                "Route saved on this device"
                            } else {
                                "Route was too short to save. Record at least two good GPS points."
                            }
                        }
                    }
                ) { Text("Stop recording") }
            } else if (activeTrack != null) {
                OutlinedButton(
                    onClick = {
                        if (fix?.isUsable == true) {
                            requestBackgroundTracking()
                        } else {
                            importMessage = "A fresh GPS fix with accuracy of 50 m or better is needed to resume recording"
                        }
                    },
                    enabled = permissionGranted
                ) { Text("Resume route") }
            } else {
                OutlinedButton(
                    onClick = {
                        if (fix?.isUsable == true) {
                            requestBackgroundTracking()
                        } else {
                            importMessage = "A fresh GPS fix with accuracy of 50 m or better is needed to record"
                        }
                    },
                    enabled = permissionGranted
                ) { Text("Record route") }
            }

            Box {
                TextButton(
                    onClick = { tracksMenuExpanded = true },
                    enabled = savedTracks.isNotEmpty()
                ) { Text("Routes (${savedTracks.size})") }
                DropdownMenu(
                    expanded = tracksMenuExpanded,
                    onDismissRequest = { tracksMenuExpanded = false }
                ) {
                    savedTracks.asReversed().forEach { track ->
                        DropdownMenuItem(
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(track.label)
                                    Text(
                                        "${track.points.size} points · ${GeoMath.formatDistance(track.distanceMeters / 1000.0)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = {
                                selectedTrack = track
                                backtracking = false
                                tracksMenuExpanded = false
                                track.points.firstOrNull()?.point?.let(::focusOn)
                            },
                            trailingIcon = {
                                TextButton(
                                    onClick = {
                                        trackStore.delete(track.id)
                                        savedTracks = trackStore.savedTracks()
                                        if (selectedTrack?.id == track.id) {
                                            selectedTrack = null
                                            backtracking = false
                                        }
                                    }
                                ) { Text("Delete") }
                            }
                        )
                    }
                }
            }

            TextButton(
                onClick = {
                    backtracking = !backtracking
                    selectedTrack?.points?.lastOrNull()?.point?.let(::focusOn)
                },
                enabled = selectedTrack != null && selectedTrack!!.points.size >= 2
            ) { Text(if (backtracking) "Show forward" else "Backtrack") }
        }
        activeTrack?.let { track ->
            val trackSummary = if (track.points.size < 2) {
                "Waiting for GPS samples"
            } else {
                "${track.points.size} points · ${GeoMath.formatDistance(track.distanceMeters / 1000.0)}"
            }
            val status = when {
                track.points.size >= NavigationTrackStore.MAX_POINTS_PER_TRACK ->
                    "Track point limit reached · stop to save"
                track.isRecording -> "Recording · $trackSummary"
                else -> "Paused route · $trackSummary"
            }
            Text(
                status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (backtracking && selectedTrack != null) {
            Text(
                "Backtrack follows the recorded breadcrumb line in reverse. It is not a turn-by-turn route or a safety guarantee.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = { gpxImportLauncher.launch(arrayOf("application/gpx+xml", "application/gpx", "application/xml", "text/xml", "*/*")) }
            ) { Text("Import GPX") }
            OutlinedButton(
                onClick = {
                    val track = selectedTrack
                    if (track != null) {
                        exportingTrack = track
                        val safeName = track.label.replace(Regex("[^A-Za-z0-9._-]"), "_").take(48)
                        gpxExportLauncher.launch("${safeName.ifBlank { "survival-route" }}.gpx")
                    }
                },
                enabled = selectedTrack?.points?.size?.let { it >= 2 } == true
            ) { Text("Export selected GPX") }
        }

        // Saved waypoints are stored locally and remain available offline.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    destination?.let { selected ->
                        val label = if (selected.label == "Map point") {
                            "Waypoint ${savedWaypoints.size + 1}"
                        } else {
                            selected.label
                        }
                        val saved = waypointStore.save(selected.copy(label = label))
                        savedWaypoints = waypointStore.list()
                        importMessage = if (saved) {
                            "Saved $label on this device"
                        } else {
                            "Waypoint limit reached (${NavigationWaypointStore.MAX_WAYPOINTS})"
                        }
                    }
                },
                enabled = destination != null
            ) { Text("Save waypoint") }

            Box {
                TextButton(
                    onClick = { waypointsMenuExpanded = true },
                    enabled = savedWaypoints.isNotEmpty()
                ) { Text("Saved (${savedWaypoints.size})") }
                DropdownMenu(
                    expanded = waypointsMenuExpanded,
                    onDismissRequest = { waypointsMenuExpanded = false }
                ) {
                    savedWaypoints.forEach { waypoint ->
                        DropdownMenuItem(
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(waypoint.label)
                                    Text(
                                        GeoMath.formatCoordinates(
                                            waypoint.point.latitude,
                                            waypoint.point.longitude
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = {
                                destination = waypoint
                                focusOn(waypoint.point)
                                waypointsMenuExpanded = false
                            },
                            trailingIcon = {
                                TextButton(
                                    onClick = {
                                        waypointStore.delete(waypoint.id)
                                        savedWaypoints = waypointStore.list()
                                        if (destination?.id == waypoint.id) destination = null
                                        importMessage = "Removed ${waypoint.label}"
                                    }
                                ) { Text("Delete") }
                            }
                        )
                    }
                }
            }
        }

        // Navigation information panel
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompassDial(
                    headingDegrees = heading?.trueHeadingDegrees,
                    targetBearingDegrees = solution?.bearingDegrees
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        gpsStatus,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (gpsStatus == "Position acquired") MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    fix?.let { current ->
                        InfoRow("Accuracy", "±%.0f m".format(current.accuracyMeters))
                        val age = gpsAgeSeconds ?: 0L
                        InfoRow("Fix age", if (age < 60L) "${age}s ago" else "${age / 60L} min ago")
                        InfoRow("Position", GeoMath.formatCoordinates(current.point.latitude, current.point.longitude))
                        InfoRow(
                            "OS grid reference",
                            if (!current.isUsable) {
                                "Waiting for an accurate GPS fix"
                            } else {
                                BritishNationalGrid.toGridReference(current.point)
                                    ?: "Outside British National Grid coverage"
                            }
                        )
                    }
                    InfoRow(
                        "Compass",
                        heading?.let {
                            "%.0f° %s true".format(it.trueHeadingDegrees, GeoMath.toCardinal(it.trueHeadingDegrees.toDouble()))
                        } ?: if (compassProvider.isCompassAvailable()) "Waiting for sensors" else "No compass sensor"
                    )
                    heading?.let { InfoRow("Magnetic", GeoMath.formatHeading(it.magneticHeadingDegrees)) }
                    heading?.let {
                        InfoRow("Calibration", if (it.accuracy == null) "Checking" else if (it.isCalibrated) "Good" else "Move phone in a figure-eight")
                    }
                    heading?.let { InfoRow("Declination", GeoMath.formatDeclination(it.magneticDeclinationDegrees)) }
                    val activeDestination = destination
                    if (activeDestination == null) {
                        Text(
                            "Long-press the map to set a waypoint",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            activeDestination.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (solution != null) {
                            InfoRow("Distance", "${solution.distanceLabel} direct")
                            InfoRow("Bearing", "%.0f° %s".format(solution.bearingDegrees, solution.compassPoint))
                        } else {
                            Text("Waiting for a usable position fix", style = MaterialTheme.typography.bodySmall)
                        }
                        turnLabel?.let { InfoRow("Direction", it) }
                        TextButton(onClick = { destination = null }) { Text("Clear waypoint") }
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                InfoRow("Regional map", regionalMap?.displayName ?: "Not selected")
                regionalMap?.let { InfoRow("Coverage", it.coverageLabel) }
                if (regionalMap != null && regionalMap.attribution.isNullOrBlank()) {
                    Text(
                        "This map has no attribution in its metadata. Check the provider's licence before relying on or sharing it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.errorText
                    )
                }
                val point = fix?.point
                if (regionalMap != null && point != null &&
                    (!regionalMap.covers(point.latitude, point.longitude) || regionalMapHasTile == false)
                ) {
                    Text(
                        "No downloaded regional tile covers this position. The world overview may be shown instead.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.errorText
                    )
                }
                importMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Text(
            text = "OS grid references are approximate 6-figure conversions. Confirm critical positions against your map. Location stays on this device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        }
    }

    if (showDownloadDialog) {
        MapDownloadDialog(
            downloader = mapDownloader,
            initialCenter = fix?.point ?: selectedMap?.bounds?.let {
                GeoPoint(it.centerLatitude, it.centerLongitude)
            },
            initialSource = MapDownloader.Source(
                name = mapSettings.lastMapName,
                urlTemplate = mapSettings.lastTileUrl,
                attribution = mapSettings.lastAttribution
            ),
            onDismiss = { showDownloadDialog = false },
            onSourceChanged = { source ->
                mapSettings.lastMapName = source.name
                mapSettings.lastTileUrl = source.urlTemplate
                mapSettings.lastAttribution = source.attribution
            },
            onCompleted = { downloaded ->
                maps = mapRepository.listMaps()
                selectedMapId = downloaded.id
                regionalMapId = downloaded.id
                mapSettings.regionalMapId = downloaded.id
                importMessage = "Downloaded ${downloaded.displayName}"
                showDownloadDialog = false
            }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun PermissionBanner(
    permanentlyDenied: Boolean,
    onGrant: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Location permission is needed for GPS position, compass declination and bearing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onGrant) { Text("Grant location access") }
                if (permanentlyDenied) {
                    TextButton(onClick = onOpenSettings) { Text("Open settings") }
                }
            }
        }
    }
}

@Composable
private fun NavigationInstrumentStrip(
    gpsStatus: String,
    gpsAgeSeconds: Long?,
    accuracyMeters: Float?,
    heading: CompassHeading?,
    compassAvailable: Boolean,
    solution: NavigationSolution?,
    turnLabel: String?,
    recording: Boolean,
    trackSummary: String?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    gpsStatus,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (gpsStatus == "Position acquired") {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Text(
                    listOfNotNull(
                        accuracyMeters?.let { "±%.0f m".format(it) },
                        gpsAgeSeconds?.let { if (it < 60L) "${it}s" else "${it / 60L} min" }
                    ).joinToString(" · ").ifBlank { "no fix" },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    heading?.let { "HDG ${GeoMath.formatHeading(it.trueHeadingDegrees)}" }
                        ?: if (compassAvailable) "Compass waiting" else "No compass",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    solution?.let {
                        "${GeoMath.formatHeading(it.bearingDegrees.toFloat())} · ${it.distanceLabel}"
                    } ?: "No destination",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (solution != null) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            when {
                turnLabel != null -> Text(
                    "Turn: $turnLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                recording -> Text(
                    trackSummary ?: "Recording",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Context.openAppSettings() {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null)
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
}

@Composable
private fun CompassDial(
    headingDegrees: Float?,
    targetBearingDegrees: Double?
) {
    val ring = MaterialTheme.colorScheme.outline
    val needle = MaterialTheme.colorScheme.errorText
    val target = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val centreColor = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier.padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(132.dp).padding(4.dp)) {
            val radius = size.minDimension * 0.46f
            val centre = Offset(size.width / 2f, size.height / 2f)
            drawCircle(ring, radius, style = Stroke(width = 2.dp.toPx()))
            for (tick in 0 until 36) {
                rotate(tick * 10f - (headingDegrees ?: 0f), pivot = centre) {
                    val major = tick % 3 == 0
                    val outer = radius * 0.91f
                    val inner = radius * if (major) 0.73f else 0.83f
                    drawLine(
                        color = if (tick == 0) needle else muted,
                        start = Offset(centre.x, centre.y - outer),
                        end = Offset(centre.x, centre.y - inner),
                        strokeWidth = if (major) 2.dp.toPx() else 1.dp.toPx()
                    )
                }
            }
            drawLine(
                color = needle,
                start = Offset(centre.x, centre.y + radius * 0.12f),
                end = Offset(centre.x, centre.y - radius * 0.68f),
                strokeWidth = 4.dp.toPx()
            )
            if (headingDegrees != null && targetBearingDegrees != null) {
                rotate((targetBearingDegrees.toFloat() - headingDegrees), pivot = centre) {
                    drawLine(
                        color = target,
                        start = Offset(centre.x, centre.y + radius * 0.12f),
                        end = Offset(centre.x, centre.y - radius * 0.88f),
                        strokeWidth = 3.dp.toPx()
                    )
                }
            }
            drawCircle(centreColor, radius = 4.dp.toPx(), center = centre)
        }
        Column(
            modifier = Modifier.size(124.dp).padding(vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text("N", color = needle, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(
                headingDegrees?.let { "%.0f°".format(it) } ?: "—",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
