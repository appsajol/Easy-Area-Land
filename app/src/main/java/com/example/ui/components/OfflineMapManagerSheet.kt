package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MapLayerType
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateInk500
import com.example.ui.theme.SlateInk600
import com.example.ui.theme.SlateInk900
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SurfaceWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.cachemanager.CacheManager
import org.osmdroid.views.MapView
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineMapManagerSheet(
    mapView: MapView,
    activeLayerType: MapLayerType,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val cacheManager = remember(mapView) { CacheManager(mapView) }
    val bbox = remember(mapView) { mapView.boundingBox }

    var minZoom by remember { mutableFloatStateOf(14f) }
    var maxZoom by remember { mutableFloatStateOf(18f) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadedTiles by remember { mutableIntStateOf(0) }
    var totalTiles by remember { mutableIntStateOf(0) }

    val estTiles = remember(bbox, minZoom, maxZoom) {
        val minZ = minZoom.roundToInt().coerceIn(2, 20)
        val maxZ = maxZoom.roundToInt().coerceIn(minZ, 20)
        runCatching { cacheManager.possibleTilesInArea(bbox, minZ, maxZ) }.getOrDefault(0)
    }

    val mbtilesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            val osmdroidDir = Configuration.getInstance().osmdroidBasePath
                                ?: File(context.cacheDir, "osmdroid")
                            if (!osmdroidDir.exists()) osmdroidDir.mkdirs()
                            val dest = File(osmdroidDir, "imported_${System.currentTimeMillis()}.mbtiles")
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                FileOutputStream(dest).use { out -> input.copyTo(out) }
                            } ?: error("Unable to read archive")
                            dest.name
                        }
                    }
                    result.onSuccess { name ->
                        mapView.invalidate()
                        onMessage("Imported offline archive $name")
                    }.onFailure { err ->
                        onMessage(err.localizedMessage ?: "Failed to import MBTiles")
                    }
                }
            }
        }
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = IndigoPrimary)
                Spacer(Modifier.width(8.dp))
                Text("Offline Map & Satellite Cache", style = MaterialTheme.typography.headlineSmall, color = SlateInk900)
            }
            Text(
                text = "Download visible area tiles for no-signal rural fieldwork or import .mbtiles / .sqlite archives.",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateInk500,
            )

            Spacer(Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = IndigoSoft,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Active Layer: ${activeLayerType.label}",
                        style = MaterialTheme.typography.titleSmall,
                        color = SlateInk900,
                    )
                    Text(
                        text = "Estimated tiles for current screen: $estTiles tiles",
                        style = MaterialTheme.typography.labelMedium,
                        color = IndigoPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Text("Min Zoom: ${minZoom.roundToInt()}", style = MaterialTheme.typography.labelLarge, color = SlateInk900)
            Slider(
                value = minZoom,
                onValueChange = {
                    minZoom = it
                    if (maxZoom < it) maxZoom = it
                },
                valueRange = 11f..17f,
                colors = SliderDefaults.colors(thumbColor = IndigoPrimary, activeTrackColor = IndigoPrimary),
            )

            Text("Max Zoom: ${maxZoom.roundToInt()}", style = MaterialTheme.typography.labelLarge, color = SlateInk900)
            Slider(
                value = maxZoom,
                onValueChange = {
                    maxZoom = it
                    if (minZoom > it) minZoom = it
                },
                valueRange = 14f..19f,
                colors = SliderDefaults.colors(thumbColor = IndigoPrimary, activeTrackColor = IndigoPrimary),
            )

            if (isDownloading) {
                Spacer(Modifier.height(8.dp))
                val progress = if (totalTiles > 0) (downloadedTiles.toFloat() / totalTiles.toFloat()).coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(
                    progress = { progress },
                    color = IndigoPrimary,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Caching tiles: $downloadedTiles / ${totalTiles.coerceAtLeast(1)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateInk600,
                )
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = {
                    if (estTiles > 2500) {
                        onMessage("Area too large ($estTiles tiles). Zoom in slightly before caching.")
                        return@Button
                    }
                    isDownloading = true
                    totalTiles = estTiles
                    downloadedTiles = 0
                    val minZ = minZoom.roundToInt()
                    val maxZ = maxZoom.roundToInt()
                    cacheManager.downloadAreaAsync(
                        context,
                        bbox,
                        minZ,
                        maxZ,
                        object : CacheManager.CacheManagerCallback {
                            override fun onTaskComplete() {
                                isDownloading = false
                                onMessage("Offline map tiles cached successfully")
                            }

                            override fun onTaskFailed(errors: Int) {
                                isDownloading = false
                                onMessage("Offline cache finished with $errors failed tiles")
                            }

                            override fun updateProgress(progress: Int, currentZoomLevel: Int, zoomMin: Int, zoomMax: Int) {
                                downloadedTiles = progress
                            }

                            override fun downloadStarted() {
                                isDownloading = true
                            }

                            override fun setPossibleTilesInArea(total: Int) {
                                totalTiles = total
                            }
                        }
                    )
                },
                enabled = !isDownloading,
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("download_offline_tiles_button"),
            ) {
                Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Download Area Offline")
            }

            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { mbtilesPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("import_mbtiles_button"),
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import .mbtiles")
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                val tileDir = Configuration.getInstance().osmdroidTileCache
                                runCatching { tileDir?.deleteRecursively() }
                            }
                            onMessage("Offline tile cache cleared")
                        }
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseDanger),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clear Cache")
                }
            }
        }
    }
}
