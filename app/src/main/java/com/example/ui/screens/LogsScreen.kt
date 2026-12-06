package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShapeLine
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.example.data.MeasurementMode
import com.example.data.PolygonLayer
import com.example.data.SavedMeasurementModel
import com.example.domain.AreaUnit
import com.example.domain.SurveyFileCodec
import com.example.domain.UnitRegistry
import com.example.ui.components.ExportReportSheet
import com.example.ui.theme.DaylightScreenBrush
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateInk400
import com.example.ui.theme.SlateInk500
import com.example.ui.theme.SlateInk600
import com.example.ui.theme.SlateInk900
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TabularReadoutStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogsScreen(
    measurements: List<SavedMeasurementModel>,
    allAreaUnits: List<AreaUnit>,
    preferredUnitId: String,
    onViewDetails: (SavedMeasurementModel) -> Unit,
    onImportGeoLayers: (List<PolygonLayer>) -> Unit,
    onDeleteMeasurement: (String) -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var modeFilter by remember { mutableStateOf<MeasurementMode?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var exportingMeasurement by remember { mutableStateOf<SavedMeasurementModel?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    val content = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                        }.getOrDefault("")
                    }
                    SurveyFileCodec.importGeoLayers(content, uri.lastPathSegment.orEmpty())
                        .onSuccess { layers -> onImportGeoLayers(layers) }
                        .onFailure { onMessage(it.localizedMessage ?: "Failed to import GIS file") }
                }
            }
        }
    )

    val filtered = remember(measurements, modeFilter, searchQuery) {
        val q = searchQuery.trim()
        measurements.filter { item ->
            val matchesMode = modeFilter == null || item.mode == modeFilter
            val matchesQuery = q.isBlank() ||
                item.title.contains(q, ignoreCase = true) ||
                item.layers.any {
                    it.daagNumber.contains(q, ignoreCase = true) ||
                        it.name.contains(q, ignoreCase = true)
                }
            matchesMode && matchesQuery
        }
    }

    val customUnits = remember(allAreaUnits) { allAreaUnits.filter { it.isCustom } }
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DaylightScreenBrush)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Saved Measurement Logs",
                    style = MaterialTheme.typography.headlineSmall,
                    color = SlateInk900,
                )
                Text(
                    text = "Restore plots, export PDF reports, or import GIS files",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateInk500,
                )
            }
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("*/*")) },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("logs_import_gis_button"),
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Import", maxLines = 1)
            }
        }

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search logs by title or Daag number...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceWhite,
                unfocusedContainerColor = SurfaceWhite,
                focusedBorderColor = IndigoPrimary,
                unfocusedBorderColor = SlateBorder,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("logs_search_input"),
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = modeFilter == null,
                onClick = { modeFilter = null },
                label = { Text("All (${measurements.size})") },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = SurfaceWhite,
                    labelColor = SlateInk600,
                    selectedContainerColor = IndigoPrimary,
                    selectedLabelColor = SurfaceWhite,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = modeFilter == null,
                    borderColor = SlateBorder,
                    selectedBorderColor = IndigoPrimary,
                ),
            )
            MeasurementMode.entries.forEach { mode ->
                val count = measurements.count { it.mode == mode }
                FilterChip(
                    selected = modeFilter == mode,
                    onClick = { modeFilter = if (modeFilter == mode) null else mode },
                    label = { Text("${mode.name.lowercase().replaceFirstChar { it.uppercase() }} ($count)") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = SurfaceWhite,
                        labelColor = SlateInk600,
                        selectedContainerColor = IndigoPrimary,
                        selectedLabelColor = SurfaceWhite,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = modeFilter == mode,
                        borderColor = SlateBorder,
                        selectedBorderColor = IndigoPrimary,
                    ),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = IndigoSoft,
                        modifier = Modifier.size(64.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = IndigoPrimary,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = if (measurements.isEmpty()) "No Saved Measurements Yet" else "No Matching Logs",
                        style = MaterialTheme.typography.titleMedium,
                        color = SlateInk900,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap Save in Image, Map, or Shapes mode to store plots and restore them here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateInk500,
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(filtered, key = { it.id }) { item ->
                    var expanded by remember(item.id) { mutableStateOf(false) }
                    val displayUnit = remember(item.preferredUnitId, preferredUnitId, customUnits) {
                        UnitRegistry.findAreaUnit(item.preferredUnitId.ifBlank { preferredUnitId }, customUnits)
                    }
                    val areaValue = UnitRegistry.convertAreaFromSqMeters(item.totalAreaSqMeters, displayUnit)
                    val sqFtValue = item.totalAreaSqMeters / UnitRegistry.SQ_METERS_PER_SQ_FOOT
                    val perimFt = item.totalPerimeterMeters / UnitRegistry.METERS_PER_FOOT

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                        border = BorderStroke(1.dp, SlateBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("log_card_${item.id}"),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = IndigoSoft,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = when (item.mode) {
                                                    MeasurementMode.MAP -> Icons.Rounded.Map
                                                    MeasurementMode.IMAGE -> Icons.Rounded.PhotoLibrary
                                                    MeasurementMode.SHAPE -> Icons.Rounded.ShapeLine
                                                },
                                                contentDescription = null,
                                                tint = IndigoPrimary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = item.mode.name,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = IndigoPrimary,
                                            )
                                        }
                                    }

                                    Spacer(Modifier.width(8.dp))

                                    Icon(
                                        imageVector = if (item.syncedToCloud) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                        contentDescription = if (item.syncedToCloud) "Synced to cloud" else "Stored locally",
                                        tint = if (item.syncedToCloud) EmeraldSuccess else SlateInk400,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }

                                IconButton(
                                    onClick = { onDeleteMeasurement(item.id) },
                                    modifier = Modifier.testTag("delete_log_${item.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete ${item.title}",
                                        tint = RoseDanger,
                                    )
                                }
                            }

                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = SlateInk900,
                            )
                            Text(
                                text = dateFormatter.format(Date(item.updatedAtMillis)),
                                style = MaterialTheme.typography.labelMedium,
                                color = SlateInk500,
                            )

                            Spacer(Modifier.height(10.dp))

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SlateSurfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text("TOTAL AREA", style = MaterialTheme.typography.labelSmall, color = SlateInk500)
                                        Text(
                                            text = "${UnitRegistry.formatCompact(areaValue)} ${displayUnit.symbol}",
                                            style = TabularReadoutStyle.copy(
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = SlateInk900,
                                            ),
                                        )
                                        Text(
                                            text = "${UnitRegistry.formatCompact(sqFtValue)} ft²",
                                            style = TabularReadoutStyle.copy(fontSize = 11.sp, color = SlateInk600),
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("PERIMETER", style = MaterialTheme.typography.labelSmall, color = SlateInk500)
                                        Text(
                                            text = "${UnitRegistry.formatCompact(perimFt)} ft",
                                            style = TabularReadoutStyle.copy(
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SlateInk900,
                                            ),
                                        )
                                        if (item.mode == MeasurementMode.IMAGE && item.calibrationPxPerFoot > 0.0) {
                                            Text(
                                                text = "Scale: ${UnitRegistry.formatValue(item.calibrationPxPerFoot, 2)} px/ft",
                                                style = TabularReadoutStyle.copy(fontSize = 11.sp, color = IndigoPrimary),
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = { expanded = !expanded },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text("Layers (${item.layers.size})")
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(
                                        onClick = { exportingMeasurement = item },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier.testTag("export_log_${item.id}"),
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Export PDF or CAD", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("PDF/CAD")
                                    }

                                    if (item.mode != MeasurementMode.SHAPE) {
                                        Button(
                                            onClick = { onViewDetails(item) },
                                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier.testTag("view_details_${item.id}"),
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Open")
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(visible = expanded) {
                                Column(modifier = Modifier.padding(top = 10.dp)) {
                                    HorizontalDivider(color = SlateBorder)
                                    Spacer(Modifier.height(8.dp))
                                    item.layers.forEachIndexed { idx, layer ->
                                        val layerArea = UnitRegistry.convertAreaFromSqMeters(layer.areaSqMeters, displayUnit)
                                        val layerPerimFt = layer.perimeterMeters / UnitRegistry.METERS_PER_FOOT
                                        val dotColor = remember(layer.colorHex) {
                                            runCatching { Color(android.graphics.Color.parseColor(layer.colorHex)) }
                                                .getOrDefault(IndigoPrimary)
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                if (layer.daagNumber.isNotBlank()) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = IndigoSoft,
                                                        modifier = Modifier.padding(end = 6.dp),
                                                    ) {
                                                        Text(
                                                            text = "Daag ${layer.daagNumber}",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = IndigoPrimary,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = layer.name.ifBlank { "Layer ${idx + 1}" },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = SlateInk900,
                                                )
                                            }
                                            Text(
                                                text = "${UnitRegistry.formatCompact(layerArea)} ${displayUnit.symbol} • ${UnitRegistry.formatValue(layerPerimFt, 1)} ft",
                                                style = TabularReadoutStyle.copy(fontSize = 12.sp, color = SlateInk600),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val targetLog = exportingMeasurement
    if (targetLog != null) {
        val logUnit = remember(targetLog, customUnits) {
            UnitRegistry.findAreaUnit(targetLog.preferredUnitId.ifBlank { preferredUnitId }, customUnits)
        }
        ExportReportSheet(
            defaultTitle = targetLog.title,
            mode = targetLog.mode,
            layers = targetLog.layers,
            areaUnit = logUnit,
            pixelsPerFoot = targetLog.calibrationPxPerFoot,
            onMessage = onMessage,
            onDismiss = { exportingMeasurement = null },
        )
    }
}
