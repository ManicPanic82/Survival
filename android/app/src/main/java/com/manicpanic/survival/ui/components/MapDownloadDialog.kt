package com.manicpanic.survival.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.manicpanic.survival.ui.theme.errorText
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.manicpanic.survival.data.maps.GeoBounds
import com.manicpanic.survival.data.maps.MapDownloader
import com.manicpanic.survival.data.maps.OfflineMapMetadata
import com.manicpanic.survival.data.maps.TilePlan
import com.manicpanic.survival.data.navigation.GeoPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Dialog for downloading a region of XYZ raster tiles from a user-supplied
 * tile source into the offline map catalogue.
 */
@Composable
fun MapDownloadDialog(
    downloader: MapDownloader,
    initialCenter: GeoPoint?,
    initialSource: MapDownloader.Source,
    onDismiss: () -> Unit,
    onSourceChanged: (MapDownloader.Source) -> Unit,
    onCompleted: (OfflineMapMetadata) -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(initialSource.name) }
    var url by remember { mutableStateOf(initialSource.urlTemplate) }
    var attribution by remember { mutableStateOf(initialSource.attribution) }
    var offlinePermissionConfirmed by remember { mutableStateOf(false) }
    var latitude by remember { mutableStateOf(initialCenter?.latitude?.toString() ?: "51.5074") }
    var longitude by remember { mutableStateOf(initialCenter?.longitude?.toString() ?: "-0.1276") }
    var radiusKm by remember { mutableStateOf("10") }
    var minZoom by remember { mutableStateOf("10") }
    var maxZoom by remember { mutableStateOf("14") }
    var progress by remember { mutableStateOf<MapDownloader.Event.Progress?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }

    val lat = latitude.toDoubleOrNull()
    val lon = longitude.toDoubleOrNull()
    val radius = radiusKm.toDoubleOrNull()
    val minZ = minZoom.toIntOrNull()
    val maxZ = maxZoom.toIntOrNull()
    val bounds = if (lat != null && lon != null && radius != null && radius > 0 &&
        lat in -90.0..90.0 && lon in -180.0..180.0
    ) {
        GeoBounds.around(lat, lon, radius)
    } else {
        null
    }
    val tileCount = if (bounds != null && minZ != null && maxZ != null &&
        minZ in 0..maxZ && maxZ <= MapDownloader.MAX_ZOOM
    ) {
        TilePlan.count(bounds, minZ, maxZ)
    } else {
        null
    }
    val templateValid = TilePlan.isValidTemplate(url)
    val candidateSource = MapDownloader.Source(
        name = name.trim().ifBlank { "Regional map" },
        urlTemplate = url.trim(),
        attribution = attribution.trim(),
        offlineUseConfirmed = offlinePermissionConfirmed
    )
    val sourceValid = MapDownloader.isValidSource(candidateSource)
    val canDownload = job == null && bounds != null && tileCount != null &&
        tileCount in 1..MapDownloader.MAX_TILES && templateValid && sourceValid

    fun startDownload() {
        val area = bounds ?: return
        val source = MapDownloader.Source(
            name = name.trim().ifBlank { "Regional map" },
            urlTemplate = url.trim(),
            attribution = attribution.trim(),
            offlineUseConfirmed = offlinePermissionConfirmed
        )
        onSourceChanged(source)
        error = null
        progress = MapDownloader.Event.Progress(0, 0, tileCount ?: 0)
        job = scope.launch {
            downloader.download(
                MapDownloader.Request(source, area, minZ ?: 0, maxZ ?: 0)
            ).collect { event ->
                when (event) {
                    is MapDownloader.Event.Progress -> progress = event
                    is MapDownloader.Event.Completed -> {
                        progress = null
                        job = null
                        onCompleted(event.metadata)
                    }
                    is MapDownloader.Event.Failed -> {
                        progress = null
                        job = null
                        error = event.message
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (job == null) onDismiss() },
        title = { Text("Download regional map") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Download tiles from an XYZ tile server you run or that permits offline use.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Tile URL template") },
                    placeholder = { Text("https://your-server/{z}/{x}/{y}.png") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Map name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = attribution,
                    onValueChange = { attribution = it },
                    label = { Text("Attribution (shown on the map)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(
                        checked = offlinePermissionConfirmed,
                        onCheckedChange = { offlinePermissionConfirmed = it }
                    )
                    Text(
                        "I have permission to download and store this source for offline use",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (attribution.isBlank()) {
                    Text(
                        "Attribution is required and will be shown on the map.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.errorText
                    )
                }
                val httpAuthority = url.removePrefix("http://").substringBefore('/').substringBefore('?').lowercase()
                val isLoopbackHttp = httpAuthority == "localhost" ||
                    httpAuthority.startsWith("localhost:") ||
                    httpAuthority == "127.0.0.1" ||
                    httpAuthority.startsWith("127.0.0.1:") ||
                    httpAuthority == "[::1]" ||
                    httpAuthority.startsWith("[::1]:")
                if (url.startsWith("http://", ignoreCase = true) && !isLoopbackHttp) {
                    Text(
                        "Use HTTPS for external sources. HTTP is allowed only for local development servers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.errorText
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latitude,
                        onValueChange = { latitude = it },
                        label = { Text("Latitude") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = longitude,
                        onValueChange = { longitude = it },
                        label = { Text("Longitude") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = radiusKm,
                        onValueChange = { radiusKm = it },
                        label = { Text("Radius km") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minZoom,
                        onValueChange = { minZoom = it },
                        label = { Text("Min zoom") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxZoom,
                        onValueChange = { maxZoom = it },
                        label = { Text("Max zoom") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                when {
                    !templateValid -> Text(
                        "Enter an HTTPS URL containing {z}, {x} and {y}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.errorText
                    )
                    tileCount == null -> Text(
                        "Enter a valid centre, radius and zoom range.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.errorText
                    )
                    tileCount > MapDownloader.MAX_TILES -> Text(
                        "%,d tiles is too many for one download (limit %,d). Reduce the area or zoom range."
                            .format(tileCount, MapDownloader.MAX_TILES),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.errorText
                    )
                    tileCount > 10_000 -> Text(
                        "%,d tiles will be downloaded. This may take a while and use significant storage."
                            .format(tileCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.errorText
                    )
                    else -> Text(
                        "%,d tiles to download.".format(tileCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    "The public OpenStreetMap tile server (tile.openstreetmap.org) does not permit bulk/offline downloads. Use a provider that explicitly permits caching or your own server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                progress?.let { current ->
                    LinearProgressIndicator(
                        progress = { current.fraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "%d / %d tiles".format(current.completed, current.total) +
                            if (current.failed > 0) "  (%d failed)".format(current.failed) else "",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                error?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.errorText
                    )
                }
            }
        },
        confirmButton = {
            if (job != null) {
                TextButton(onClick = {
                    job?.cancel()
                    job = null
                    progress = null
                }) { Text("Cancel download") }
            } else {
                Button(onClick = ::startDownload, enabled = canDownload) {
                    Text("Download")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = job == null) { Text("Close") }
        }
    )
}
