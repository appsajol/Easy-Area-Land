package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PolygonLayer
import com.example.domain.AreaUnit
import com.example.domain.GeoMath
import com.example.domain.GeoPoint
import com.example.domain.PlanarMath
import com.example.domain.PlanarPoint
import com.example.domain.UnitRegistry
import com.example.ui.theme.DaylightIndigoHeaderBrush
import com.example.ui.theme.IndigoLightContainer
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.IndigoTintBorder
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateInk400
import com.example.ui.theme.SlateInk500
import com.example.ui.theme.SlateInk600
import com.example.ui.theme.SlateInk900
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TabularReadoutStyle

@Composable
fun FloatingMeasurementHud(
    isMapMode: Boolean,
    totalAreaSqMeters: Double,
    totalPerimeterMeters: Double,
    allAreaUnits: List<AreaUnit>,
    selectedAreaUnitId: String,
    selectedSecondaryUnitId: String,
    isMarkEnabled: Boolean,
    isSecondaryToolActive: Boolean,
    layerCount: Int,
    canUndo: Boolean,
    canClear: Boolean,
    onSelectAreaUnit: (String) -> Unit,
    onSelectSecondaryUnit: (String) -> Unit,
    onToggleMark: () -> Unit,
    onSecondaryToolClick: () -> Unit,
    onSaveClick: () -> Unit,
    onLayersClick: () -> Unit,
    onAddLayerClick: () -> Unit,
    onUndoClick: () -> Unit,
    onClearClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeAreaUnit = remember(selectedAreaUnitId, allAreaUnits) {
        UnitRegistry.findAreaUnit(selectedAreaUnitId, allAreaUnits.filter { it.isCustom })
    }
    val activeSecondaryUnit = remember(selectedSecondaryUnitId) {
        UnitRegistry.HUD_SECONDARY_UNITS.firstOrNull { it.id == selectedSecondaryUnitId }
            ?: UnitRegistry.HUD_SECONDARY_UNITS.first()
    }

    val convertedArea = UnitRegistry.convertAreaFromSqMeters(totalAreaSqMeters, activeAreaUnit)
    val secondaryValue = if (activeSecondaryUnit.isAreaSqFtOption) {
        UnitRegistry.convertSqFeetFromUnitArea(convertedArea, activeAreaUnit)
    } else {
        UnitRegistry.convertDistanceFromMeters(totalPerimeterMeters, activeSecondaryUnit)
    }
    val secondaryLabel = if (activeSecondaryUnit.isAreaSqFtOption) "SqFt" else "Perim"

    var areaDropdownExpanded by remember { mutableStateOf(false) }
    var secondaryDropdownExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceWhite,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, IndigoTintBorder),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Row 1: Luminous Indigo Readout Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DaylightIndigoHeaderBrush)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Left: Area Value + Unit Dropdown
                Box(modifier = Modifier.weight(1.15f)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { areaDropdownExpanded = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("hud_area_unit_button"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "AREA",
                                style = MaterialTheme.typography.labelSmall,
                                color = IndigoLightContainer,
                                letterSpacing = 0.8.sp,
                            )
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = UnitRegistry.formatCompact(convertedArea),
                                    style = TabularReadoutStyle.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SurfaceWhite,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = activeAreaUnit.symbol,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = IndigoLightContainer,
                                    maxLines = 1,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = "Select area unit",
                                    tint = IndigoLightContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = areaDropdownExpanded,
                        onDismissRequest = { areaDropdownExpanded = false },
                        containerColor = SurfaceWhite,
                    ) {
                        allAreaUnits.forEach { unit ->
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(unit.name, style = MaterialTheme.typography.bodyMedium)
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            unit.symbol,
                                            style = TabularReadoutStyle.copy(
                                                fontSize = 12.sp,
                                                color = IndigoPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                        )
                                    }
                                },
                                onClick = {
                                    onSelectAreaUnit(unit.id)
                                    areaDropdownExpanded = false
                                },
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(30.dp)
                        .background(SurfaceWhite.copy(alpha = 0.25f))
                )

                // Right: Perimeter / SqFt Value + Unit Dropdown
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { secondaryDropdownExpanded = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("hud_secondary_unit_button"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = secondaryLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = IndigoLightContainer,
                                letterSpacing = 0.8.sp,
                            )
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = UnitRegistry.formatCompact(secondaryValue),
                                    style = TabularReadoutStyle.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SurfaceWhite,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = activeSecondaryUnit.symbol,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = IndigoLightContainer,
                                    maxLines = 1,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = "Select perimeter or SqFt unit",
                                    tint = IndigoLightContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = secondaryDropdownExpanded,
                        onDismissRequest = { secondaryDropdownExpanded = false },
                        containerColor = SurfaceWhite,
                    ) {
                        UnitRegistry.HUD_SECONDARY_UNITS.forEach { unit ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (unit.isAreaSqFtOption) "Area in ${unit.name} (${unit.symbol})" else "${unit.name} (${unit.symbol})",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                },
                                onClick = {
                                    onSelectSecondaryUnit(unit.id)
                                    secondaryDropdownExpanded = false
                                },
                            )
                        }
                    }
                }
            }

            // Row 2: Single-Line Action Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // 1. Mark Toggle
                HudIconChip(
                    icon = if (isMarkEnabled) Icons.Rounded.Close else Icons.Rounded.Add,
                    contentDescription = if (isMarkEnabled) "Disable pin marking" else "Enable pin marking",
                    isActive = isMarkEnabled,
                    onClick = onToggleMark,
                    testTag = "hud_mark_toggle",
                )

                // 2. Search (Map) or Calibrate Ruler (Image)
                HudIconChip(
                    icon = if (isMapMode) Icons.Rounded.Search else Icons.Rounded.Straighten,
                    contentDescription = if (isMapMode) "Search location" else "Calibrate scale ruler",
                    isActive = isSecondaryToolActive,
                    onClick = onSecondaryToolClick,
                    testTag = if (isMapMode) "hud_search_button" else "hud_calibrate_button",
                )

                // 3. Save Button
                Surface(
                    onClick = onSaveClick,
                    shape = RoundedCornerShape(10.dp),
                    color = IndigoSoft,
                    modifier = Modifier.testTag("hud_save_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = "Save measurement",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "Save",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = IndigoPrimary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                // 4. Layers Icon Button with Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onLayersClick)
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("hud_layers_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    BadgedBox(
                        badge = {
                            if (layerCount > 0) {
                                Badge(
                                    containerColor = IndigoPrimary,
                                    contentColor = SurfaceWhite,
                                ) {
                                    Text(
                                        text = layerCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Layers,
                            contentDescription = "Layers list",
                            tint = SlateInk900,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // 5. Add Layer Button (Single-line, never wraps)
                Surface(
                    onClick = onAddLayerClick,
                    shape = RoundedCornerShape(10.dp),
                    color = SlateSurfaceVariant,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.testTag("hud_add_layer_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LibraryAdd,
                            contentDescription = "Add layer",
                            tint = SlateInk900,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "Add Layer",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = SlateInk900,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                // 6. Undo
                HudIconChip(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Undo last pin",
                    isActive = false,
                    enabled = canUndo,
                    onClick = onUndoClick,
                    testTag = "hud_undo_button",
                )

                // 7. Clear / Delete
                HudIconChip(
                    icon = Icons.Rounded.DeleteSweep,
                    contentDescription = "Clear all pins",
                    isActive = false,
                    enabled = canClear,
                    tintOverride = if (canClear) RoseDanger else SlateInk400,
                    onClick = onClearClick,
                    testTag = "hud_clear_button",
                )
            }
        }
    }

    editingLayer?.let { target ->
        DaagLayerDialog(
            title = "Edit Plot / Daag Number",
            confirmText = "Update",
            initialDaag = target.daagNumber,
            initialName = target.name,
            onConfirm = { daag, name ->
                editingLayer = null
                onEditLayer?.invoke(target, daag, name)
            },
            onDismiss = { editingLayer = null },
        )
    }
}

@Composable
fun DaagLayerDialog(
    title: String,
    confirmText: String = "Add Layer",
    initialDaag: String = "",
    initialName: String = "",
    onConfirm: (daagNumber: String, plotName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var daagNumber by remember(initialDaag) { mutableStateOf(initialDaag) }
    var plotName by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = { Text(title, color = SlateInk900) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Track this land plot by Daag / Plot number (optional).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateInk600,
                )
                OutlinedTextField(
                    value = daagNumber,
                    onValueChange = { daagNumber = it.take(32) },
                    label = { Text("Daag / Plot No. (e.g. 412 or CS-105)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daag_number_input"),
                )
                OutlinedTextField(
                    value = plotName,
                    onValueChange = { plotName = it.take(60) },
                    label = { Text("Plot Label / Mouza Note") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plot_name_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(daagNumber, plotName) },
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                modifier = Modifier.testTag("confirm_daag_layer_button"),
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun HudIconChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    isActive: Boolean,
    enabled: Boolean = true,
    tintOverride: Color? = null,
    onClick: () -> Unit,
    testTag: String,
) {
    val bgColor = if (isActive) IndigoPrimary else SlateSurfaceVariant
    val iconColor = tintOverride ?: when {
        !enabled -> SlateInk400
        isActive -> SurfaceWhite
        else -> SlateInk900
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        modifier = Modifier
            .size(34.dp)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconColor,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayersSheet(
    isMapMode: Boolean,
    savedLayers: List<PolygonLayer>,
    activeAreaSqMeters: Double,
    activePerimeterMeters: Double,
    activePointCount: Int,
    pixelsPerFoot: Double,
    highlightedLayerId: String?,
    areaUnit: AreaUnit,
    onSelectLayer: (String) -> Unit,
    onDeleteLayer: (String) -> Unit,
    onAddCurrentAsLayer: () -> Unit,
    onDismiss: () -> Unit,
    onEditLayer: ((PolygonLayer, String, String) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val totalAreaSqM = savedLayers.sumOf { it.areaSqMeters } + activeAreaSqMeters
    val totalPerimM = savedLayers.sumOf { it.perimeterMeters } + activePerimeterMeters
    var editingLayer by remember { mutableStateOf<PolygonLayer?>(null) }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Measurement Layers",
                    style = MaterialTheme.typography.headlineSmall,
                    color = SlateInk900,
                )
                if (activePointCount >= 3) {
                    OutlinedButton(
                        onClick = onAddCurrentAsLayer,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("Commit Active", maxLines = 1)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Final Total Summary Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = IndigoSoft,
                border = BorderStroke(1.dp, IndigoLightContainer),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("FINAL TOTAL", style = MaterialTheme.typography.labelSmall, color = IndigoPrimary)
                        Text(
                            text = "${UnitRegistry.formatCompact(UnitRegistry.convertAreaFromSqMeters(totalAreaSqM, areaUnit))} ${areaUnit.symbol}",
                            style = TabularReadoutStyle.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlateInk900,
                            ),
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("TOTAL PERIMETER", style = MaterialTheme.typography.labelSmall, color = SlateInk500)
                        Text(
                            text = "${UnitRegistry.formatCompact(totalPerimM / UnitRegistry.METERS_PER_FOOT)} ft",
                            style = TabularReadoutStyle.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateInk900,
                            ),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (activePointCount > 0) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = SlateSurfaceVariant),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Active Drawing ($activePointCount pins)",
                                style = MaterialTheme.typography.titleSmall,
                                color = IndigoPrimary,
                            )
                            Text(
                                text = "${UnitRegistry.formatCompact(UnitRegistry.convertAreaFromSqMeters(activeAreaSqMeters, areaUnit))} ${areaUnit.symbol} • ${UnitRegistry.formatCompact(activePerimeterMeters / UnitRegistry.METERS_PER_FOOT)} ft",
                                style = TabularReadoutStyle.copy(fontSize = 12.sp, color = SlateInk600),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            if (savedLayers.isEmpty()) {
                Text(
                    text = "No saved layers yet. Tap \"Add Layer\" after drawing a polygon to compare and sum multiple plots.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateInk500,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    itemsIndexed(savedLayers, key = { _, layer -> layer.id }) { _, layer ->
                        val isHighlighted = layer.id == highlightedLayerId
                        val edgeLengthsFt = remember(layer, pixelsPerFoot, isMapMode) {
                            if (isMapMode) {
                                GeoMath.segmentDistancesMeters(
                                    layer.points.map { GeoPoint(it.a, it.b) }
                                ).map { it / UnitRegistry.METERS_PER_FOOT }
                            } else {
                                PlanarMath.segmentDistancesFeet(
                                    layer.points.map { PlanarPoint(it.a, it.b) },
                                    pixelsPerFoot,
                                )
                            }
                        }

                        Card(
                            onClick = { onSelectLayer(layer.id) },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isHighlighted) IndigoSoft else SurfaceWhite,
                            ),
                            border = BorderStroke(
                                width = if (isHighlighted) 1.5.dp else 1.dp,
                                color = if (isHighlighted) IndigoPrimary else SlateBorder,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        val dotColor = remember(layer.colorHex) {
                                            runCatching { Color(android.graphics.Color.parseColor(layer.colorHex)) }
                                                .getOrDefault(IndigoPrimary)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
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
                                                    text = layer.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = SlateInk900,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                text = "${UnitRegistry.formatCompact(UnitRegistry.convertAreaFromSqMeters(layer.areaSqMeters, areaUnit))} ${areaUnit.symbol} (${UnitRegistry.formatCompact(layer.areaSqMeters / UnitRegistry.SQ_METERS_PER_SQ_FOOT)} ft²)",
                                                style = TabularReadoutStyle.copy(fontSize = 12.sp, color = SlateInk600),
                                            )
                                        }
                                    }

                                    if (onEditLayer != null) {
                                        IconButton(
                                            onClick = { editingLayer = layer },
                                            modifier = Modifier.testTag("edit_layer_${layer.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = "Edit Daag number",
                                                tint = IndigoPrimary,
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = { onDeleteLayer(layer.id) },
                                        modifier = Modifier.testTag("delete_layer_${layer.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete layer ${layer.name}",
                                            tint = RoseDanger,
                                        )
                                    }
                                }

                                if (isHighlighted && edgeLengthsFt.isNotEmpty()) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        color = SlateBorder,
                                    )
                                    Text(
                                        text = "Edges (ft): " + edgeLengthsFt.mapIndexed { idx, ft ->
                                            "E${idx + 1}: ${UnitRegistry.formatValue(ft, 1)} ft"
                                        }.joinToString("  •  "),
                                        style = TabularReadoutStyle.copy(fontSize = 11.sp, color = SlateInk600),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingLayer?.let { target ->
        DaagLayerDialog(
            title = "Edit Plot / Daag Number",
            confirmText = "Update",
            initialDaag = target.daagNumber,
            initialName = target.name,
            onConfirm = { daag, name ->
                editingLayer = null
                onEditLayer?.invoke(target, daag, name)
            },
            onDismiss = { editingLayer = null },
        )
    }
}

@Composable
fun DaagLayerDialog(
    title: String,
    confirmText: String = "Add Layer",
    initialDaag: String = "",
    initialName: String = "",
    onConfirm: (daagNumber: String, plotName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var daagNumber by remember(initialDaag) { mutableStateOf(initialDaag) }
    var plotName by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = { Text(title, color = SlateInk900) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Track this land plot by Daag / Plot number (optional).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateInk600,
                )
                OutlinedTextField(
                    value = daagNumber,
                    onValueChange = { daagNumber = it.take(32) },
                    label = { Text("Daag / Plot No. (e.g. 412 or CS-105)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daag_number_input"),
                )
                OutlinedTextField(
                    value = plotName,
                    onValueChange = { plotName = it.take(60) },
                    label = { Text("Plot Label / Mouza Note") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plot_name_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(daagNumber, plotName) },
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                modifier = Modifier.testTag("confirm_daag_layer_button"),
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun SaveMeasurementDialog(
    defaultTitle: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf(defaultTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = { Text("Save Measurement", color = SlateInk900) },
        text = {
            Column {
                Text(
                    "Enter a plot name or Dag number to save this measurement session to Logs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateInk600,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100) },
                    label = { Text("Measurement Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_title_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title) },
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                modifier = Modifier.testTag("confirm_save_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
