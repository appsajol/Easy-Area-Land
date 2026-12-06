package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GeoRefControlPoint
import com.example.data.MeasurementMode
import com.example.data.PolygonLayer
import com.example.data.export.PdfReportGenerator
import com.example.domain.AreaUnit
import com.example.domain.GeoHomographyTransform
import com.example.domain.GeoPoint
import com.example.domain.PlanarPoint
import com.example.domain.PlotSplitter
import com.example.domain.SplitGeoPart
import com.example.domain.SplitPlanarPart
import com.example.domain.SurveyFileCodec
import com.example.domain.UnitRegistry
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateInk500
import com.example.ui.theme.SlateInk600
import com.example.ui.theme.SlateInk900
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TabularReadoutStyle
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlotSplitSheet(
    isMapMode: Boolean,
    geoPolygon: List<GeoPoint>,
    planarPolygon: List<PlanarPoint>,
    pixelsPerFoot: Double,
    areaUnit: AreaUnit,
    onApplyGeoParts: (List<SplitGeoPart>) -> Unit,
    onApplyPlanarParts: (List<SplitPlanarPart>) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var splitModeEqual by remember { mutableStateOf(true) }
    var equalPartsCount by remember { mutableIntStateOf(2) }
    var targetAreaText by remember { mutableStateOf("10") }
    var angleDegrees by remember { mutableFloatStateOf(0f) }

    val geoResult = remember(isMapMode, geoPolygon, splitModeEqual, equalPartsCount, targetAreaText, angleDegrees) {
        if (!isMapMode || geoPolygon.size < 3) null
        else if (splitModeEqual) {
            PlotSplitter.splitGeoEqual(geoPolygon, equalPartsCount, angleDegrees.toDouble())
        } else {
            val targetVal = targetAreaText.toDoubleOrNull() ?: 0.0
            val targetSqM = targetVal * areaUnit.sqMetersFactor
            PlotSplitter.splitGeoByTargetArea(geoPolygon, targetSqM, angleDegrees.toDouble())
        }
    }

    val effectivePlanarPxPerFt = remember(pixelsPerFoot) {
        if (pixelsPerFoot > 0.0) pixelsPerFoot else 10.0
    }
    val planarResult = remember(isMapMode, planarPolygon, effectivePlanarPxPerFt, splitModeEqual, equalPartsCount, targetAreaText, angleDegrees) {
        if (isMapMode || planarPolygon.size < 3) null
        else if (splitModeEqual) {
            PlotSplitter.splitPlanarEqual(planarPolygon, equalPartsCount, angleDegrees.toDouble(), effectivePlanarPxPerFt)
        } else {
            val targetVal = targetAreaText.toDoubleOrNull() ?: 0.0
            val targetSqM = targetVal * areaUnit.sqMetersFactor
            PlotSplitter.splitPlanarByTargetArea(planarPolygon, targetSqM, angleDegrees.toDouble(), effectivePlanarPxPerFt)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = IndigoPrimary)
                Spacer(Modifier.width(8.dp))
                Text("Plot Splitting / Partition", style = MaterialTheme.typography.headlineSmall, color = SlateInk900)
            }
            Text(
                text = "Divide active polygon into equal shares or cut an exact area slice",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateInk500,
            )

            Spacer(Modifier.height(12.dp))

            val hasPolygon = if (isMapMode) geoPolygon.size >= 3 else planarPolygon.size >= 3
            if (!hasPolygon) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SlateSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Draw an active polygon with at least 3 pins first before splitting.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateInk600,
                        modifier = Modifier.padding(14.dp),
                    )
                }
                return@Column
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = splitModeEqual,
                    onClick = { splitModeEqual = true },
                    label = { Text("Equal Parts") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IndigoPrimary,
                        selectedLabelColor = SurfaceWhite,
                    ),
                )
                FilterChip(
                    selected = !splitModeEqual,
                    onClick = { splitModeEqual = false },
                    label = { Text("Exact Target Area") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IndigoPrimary,
                        selectedLabelColor = SurfaceWhite,
                    ),
                )
            }

            Spacer(Modifier.height(10.dp))

            if (splitModeEqual) {
                Text("Number of Parts: $equalPartsCount", style = MaterialTheme.typography.labelLarge, color = SlateInk900)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (2..6).forEach { count ->
                        FilterChip(
                            selected = equalPartsCount == count,
                            onClick = { equalPartsCount = count },
                            label = { Text("$count") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IndigoPrimary,
                                selectedLabelColor = SurfaceWhite,
                            ),
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = targetAreaText,
                    onValueChange = { targetAreaText = it },
                    label = { Text("Cut Slice (${areaUnit.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = "Divider Cut Angle: ${angleDegrees.roundToInt()}°",
                style = MaterialTheme.typography.labelLarge,
                color = SlateInk900,
            )
            Slider(
                value = angleDegrees,
                onValueChange = { angleDegrees = it },
                valueRange = 0f..180f,
                colors = SliderDefaults.colors(thumbColor = IndigoPrimary, activeTrackColor = IndigoPrimary),
            )

            Spacer(Modifier.height(8.dp))

            val previewParts: List<Triple<String, Double, Double>> = if (isMapMode) {
                geoResult?.parts?.map { Triple(it.label, it.areaSqMeters, it.perimeterMeters) }.orEmpty()
            } else {
                planarResult?.parts?.map { Triple(it.label, it.areaSqMeters, it.perimeterMeters) }.orEmpty()
            }

            if (previewParts.isEmpty()) {
                Text(
                    text = "Adjust target area (must be smaller than total polygon area) or angle.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = RoseDanger,
                )
            } else {
                previewParts.forEach { (label, areaSqM, perimM) ->
                    val valUnit = UnitRegistry.convertAreaFromSqMeters(areaSqM, areaUnit)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateSurfaceVariant),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(label, style = MaterialTheme.typography.titleSmall, color = SlateInk900)
                            Text(
                                text = "${UnitRegistry.formatCompact(valUnit)} ${areaUnit.symbol} • ${UnitRegistry.formatValue(perimM / UnitRegistry.METERS_PER_FOOT, 1)} ft",
                                style = TabularReadoutStyle.copy(fontSize = 12.sp, color = IndigoPrimary, fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = {
                    if (isMapMode && geoResult != null) {
                        onApplyGeoParts(geoResult.parts)
                        onDismiss()
                    } else if (!isMapMode && planarResult != null) {
                        onApplyPlanarParts(planarResult.parts)
                        onDismiss()
                    }
                },
                enabled = previewParts.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apply_plot_split_button"),
            ) {
                Text("Apply Split as Layers")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExportReportSheet(
    defaultTitle: String,
    mode: MeasurementMode,
    layers: List<PolygonLayer>,
    areaUnit: AreaUnit,
    pixelsPerFoot: Double,
    geoHomography: GeoHomographyTransform? = null,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf(defaultTitle.ifBlank { "Survey Plot" }) }
    var mouzaName by remember { mutableStateOf("") }
    var dagNumber by remember { mutableStateOf("") }
    var khatianNumber by remember { mutableStateOf("") }

    var pendingFileToSave by remember { mutableStateOf<File?>(null) }
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
        onResult = { destUri ->
            val src = pendingFileToSave
            pendingFileToSave = null
            if (destUri != null && src != null) {
                scope.launch {
                    PdfReportGenerator.copyFileToUri(context, src, destUri)
                        .onSuccess { onMessage("PDF report saved") }
                        .onFailure { onMessage("Failed to save PDF") }
                }
            }
        }
    )

    val saveCadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
        onResult = { destUri ->
            val src = pendingFileToSave
            pendingFileToSave = null
            if (destUri != null && src != null) {
                scope.launch {
                    PdfReportGenerator.copyFileToUri(context, src, destUri)
                        .onSuccess { onMessage("Exported file saved") }
                        .onFailure { onMessage("Failed to save exported file") }
                }
            }
        }
    )

    val hasGeoCoords = mode == MeasurementMode.MAP || geoHomography != null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = IndigoPrimary)
                Spacer(Modifier.width(8.dp))
                Text("PDF Report & GIS / CAD Export", style = MaterialTheme.typography.headlineSmall, color = SlateInk900)
            }
            Text(
                text = "Generate print-ready A4 plot report or export for QGIS / AutoCAD",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateInk500,
            )

            Spacer(Modifier.height(12.dp))

            if (layers.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SlateSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Draw a plot (3+ pins) or select a saved log before exporting.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateInk600,
                        modifier = Modifier.padding(14.dp),
                    )
                }
                return@Column
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("Report Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dagNumber,
                    onValueChange = { dagNumber = it.take(30) },
                    label = { Text("Dag No.") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = khatianNumber,
                    onValueChange = { khatianNumber = it.take(30) },
                    label = { Text("Khatian No.") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = mouzaName,
                onValueChange = { mouzaName = it.take(50) },
                label = { Text("Mouza / JL Name (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(14.dp))
            Text("Print-Ready A4 PDF Report", style = MaterialTheme.typography.titleSmall, color = SlateInk900)
            Spacer(Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        scope.launch {
                            PdfReportGenerator.generatePlotReportPdf(
                                context = context,
                                title = title,
                                dagNumber = dagNumber,
                                khatianNumber = khatianNumber,
                                mouzaName = mouzaName,
                                mode = mode,
                                layers = layers,
                                selectedAreaUnit = areaUnit,
                                pixelsPerFoot = pixelsPerFoot,
                            ).onSuccess { file ->
                                PdfReportGenerator.shareFile(context, file, "application/pdf", "Share Survey PDF")
                            }.onFailure {
                                onMessage(it.localizedMessage ?: "PDF generation failed")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_pdf_button"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share PDF")
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            PdfReportGenerator.generatePlotReportPdf(
                                context = context,
                                title = title,
                                dagNumber = dagNumber,
                                khatianNumber = khatianNumber,
                                mouzaName = mouzaName,
                                mode = mode,
                                layers = layers,
                                selectedAreaUnit = areaUnit,
                                pixelsPerFoot = pixelsPerFoot,
                            ).onSuccess { file ->
                                pendingFileToSave = file
                                val cleanName = title.trim().ifBlank { "EasyArea_Report" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
                                savePdfLauncher.launch("${cleanName}.pdf")
                            }.onFailure {
                                onMessage(it.localizedMessage ?: "PDF generation failed")
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save PDF")
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = SlateBorder)
            Spacer(Modifier.height(12.dp))

            Text("GIS & AutoCAD Vector Formats", style = MaterialTheme.typography.titleSmall, color = SlateInk900)
            if (!hasGeoCoords) {
                Text(
                    text = "Tip: Apply 4-Point Geo-Referencing on Image or use GPS Map mode for GPX/KML coordinates.",
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateInk500,
                )
            }
            Spacer(Modifier.height(8.dp))

            fun exportAndAct(ext: String, mime: String, saveDirect: Boolean, contentBuilder: () -> String) {
                scope.launch {
                    val clean = title.trim().ifBlank { "EasyArea_Export" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
                    val content = contentBuilder()
                    PdfReportGenerator.writeTextAndGetFile(context, "exports", "${clean}.$ext", content)
                        .onSuccess { file ->
                            if (saveDirect) {
                                pendingFileToSave = file
                                saveCadLauncher.launch("${clean}.$ext")
                            } else {
                                PdfReportGenerator.shareFile(context, file, mime, "Share .$ext")
                            }
                        }
                        .onFailure { onMessage(it.localizedMessage ?: "Export failed") }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        exportAndAct("dxf", "application/dxf", false) {
                            SurveyFileCodec.exportDxf(title, mode, layers, pixelsPerFoot, geoHomography)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("export_dxf_button"),
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share AutoCAD (.dxf)")
                }

                OutlinedButton(
                    onClick = {
                        exportAndAct("geojson", "application/geo+json", false) {
                            SurveyFileCodec.exportGeoJson(title, mode, layers, pixelsPerFoot, geoHomography)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("export_geojson_button"),
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share GeoJSON")
                }

                OutlinedButton(
                    enabled = hasGeoCoords,
                    onClick = {
                        val geoLayers = toGeoLayers(mode, layers, geoHomography)
                        exportAndAct("gpx", "application/gpx+xml", false) {
                            SurveyFileCodec.exportGpx(title, geoLayers)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text("Share GPX")
                }

                OutlinedButton(
                    enabled = hasGeoCoords,
                    onClick = {
                        val geoLayers = toGeoLayers(mode, layers, geoHomography)
                        exportAndAct("kml", "application/vnd.google-earth.kml+xml", false) {
                            SurveyFileCodec.exportKml(title, geoLayers)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text("Share KML")
                }

                OutlinedButton(
                    onClick = {
                        exportAndAct("dxf", "application/dxf", true) {
                            SurveyFileCodec.exportDxf(title, mode, layers, pixelsPerFoot, geoHomography)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save .dxf to Phone")
                }
            }
        }
    }
}

private fun toGeoLayers(
    mode: MeasurementMode,
    layers: List<PolygonLayer>,
    geoHomography: GeoHomographyTransform?,
): List<PolygonLayer> {
    if (mode == MeasurementMode.MAP || geoHomography == null) return layers
    return layers.map { layer ->
        layer.copy(
            points = layer.points.map { pt ->
                val geo = geoHomography.pixelToGeo(PlanarPoint(pt.a, pt.b))
                pt.copy(a = geo.latitude, b = geo.longitude)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeoReferencingSheet(
    controlPoints: List<GeoRefControlPoint>,
    activeTransform: GeoHomographyTransform?,
    mapCenterLat: Double,
    mapCenterLng: Double,
    onToggleTapMode: () -> Unit,
    onUpdatePointCoords: (Int, Double, Double) -> Unit,
    onClearPoints: () -> Unit,
    onApplyAlignment: () -> Boolean,
    onOpenOnMap: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PinDrop, contentDescription = null, tint = IndigoPrimary)
                Spacer(Modifier.width(8.dp))
                Text("4-Point Geo-Referencing", style = MaterialTheme.typography.headlineSmall, color = SlateInk900)
            }
            Text(
                text = "Align skewed Mouza/blueprint scans to true WGS84 GPS coordinates using 4 corner pins.",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateInk500,
            )

            Spacer(Modifier.height(10.dp))

            if (activeTransform != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldSoft,
                    border = BorderStroke(1.dp, EmeraldSuccess),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Perspective Homography Active • RMSE ${UnitRegistry.formatValue(activeTransform.rmseMeters, 2)} m",
                        style = MaterialTheme.typography.labelLarge,
                        color = SlateInk900,
                        modifier = Modifier.padding(10.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        onToggleTapMode()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Pick Pins on Sheet (${controlPoints.size}/4)")
                }
                if (controlPoints.isNotEmpty()) {
                    TextButton(onClick = onClearPoints) {
                        Text("Clear", color = RoseDanger)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (controlPoints.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SlateSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Tap \"Pick Pins on Sheet\" and tap 4 spread-out corners on your Mouza image, then enter their real Lat/Lng coordinates below.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateInk600,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else {
                controlPoints.forEachIndexed { idx, cp ->
                    var latStr by remember(idx, cp.latitude) { mutableStateOf(String.format("%.6f", cp.latitude)) }
                    var lngStr by remember(idx, cp.longitude) { mutableStateOf(String.format("%.6f", cp.longitude)) }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateSurfaceVariant),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Corner P${idx + 1} (${cp.pixelX.roundToInt()}, ${cp.pixelY.roundToInt()} px)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = IndigoPrimary,
                                )
                                TextButton(
                                    onClick = {
                                        latStr = String.format("%.6f", mapCenterLat)
                                        lngStr = String.format("%.6f", mapCenterLng)
                                        onUpdatePointCoords(idx, mapCenterLat, mapCenterLng)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text("Use Map Center", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = latStr,
                                    onValueChange = {
                                        latStr = it
                                        val la = it.toDoubleOrNull()
                                        val ln = lngStr.toDoubleOrNull()
                                        if (la != null && ln != null) onUpdatePointCoords(idx, la, ln)
                                    },
                                    label = { Text("Latitude") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = lngStr,
                                    onValueChange = {
                                        lngStr = it
                                        val la = latStr.toDoubleOrNull()
                                        val ln = it.toDoubleOrNull()
                                        if (la != null && ln != null) onUpdatePointCoords(idx, la, ln)
                                    },
                                    label = { Text("Longitude") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        if (onApplyAlignment()) {
                            onDismiss()
                        }
                    },
                    enabled = controlPoints.size == 4,
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("apply_georef_button"),
                ) {
                    Text("Align (4 Points)")
                }

                if (activeTransform != null) {
                    OutlinedButton(
                        onClick = {
                            onOpenOnMap()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("View on Map")
                    }
                }
            }
        }
    }
}
