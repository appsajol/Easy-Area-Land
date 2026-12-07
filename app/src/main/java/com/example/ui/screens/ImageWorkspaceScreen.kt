package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Paint as AndroidPaint
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.LabelColorOption
import com.example.data.MeasurementMode
import com.example.data.MeasurementPoint
import com.example.data.PolygonLayer
import com.example.data.UserMapModel
import com.example.data.local.MapImageStorage
import com.example.domain.AreaUnit
import com.example.domain.GeoMath
import com.example.domain.GeoOverlayMath
import com.example.domain.PinAdjustMath
import com.example.domain.PlanarMath
import com.example.domain.PlanarPoint
import com.example.domain.SplitPlanarPart
import com.example.domain.UnitRegistry
import com.example.ui.ImageSessionState
import com.example.ui.components.ExportReportSheet
import com.example.ui.components.FloatingMeasurementHud
import com.example.ui.components.GeoReferencingSheet
import com.example.ui.components.LayersSheet
import com.example.ui.components.OcrScannerSheet
import com.example.ui.components.PlotSplitSheet
import com.example.ui.components.SaveMeasurementDialog
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DaylightScreenBrush
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.IndigoTintBorder
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateInk500
import com.example.ui.theme.SlateInk600
import com.example.ui.theme.SlateInk900
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TabularReadoutStyle
import kotlin.math.asin
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val MIN_IMAGE_ZOOM = 0.25f
private const val MAX_IMAGE_ZOOM = 250f

private fun clampImageScreenOrigin(
    rawOrigin: Offset,
    scaledW: Float,
    scaledH: Float,
    containerW: Float,
    containerH: Float,
): Offset {
    val margin = 64f
    val minX = min(margin - scaledW, containerW - margin)
    val maxX = max(margin - scaledW, containerW - margin)
    val minY = min(margin - scaledH, containerH - margin)
    val maxY = max(margin - scaledH, containerH - margin)
    return Offset(
        x = rawOrigin.x.coerceIn(minX, maxX),
        y = rawOrigin.y.coerceIn(minY, maxY),
    )
}

@Composable
fun ImageWorkspaceScreen(
    state: ImageSessionState,
    activeMap: UserMapModel?,
    galleryMaps: List<UserMapModel>,
    allAreaUnits: List<AreaUnit>,
    labelColor: LabelColorOption,
    imageStorage: MapImageStorage,
    mapCenterLat: Double,
    mapCenterLng: Double,
    onOpenGallery: () -> Unit,
    onSelectMap: (UserMapModel) -> Unit,
    onUploadMap: (String, Uri) -> Unit,
    onDeleteMap: (UserMapModel) -> Unit,
    onSelectAreaUnit: (String) -> Unit,
    onSelectSecondaryUnit: (String) -> Unit,
    onToggleMark: () -> Unit,
    onToggleCalibrate: () -> Unit,
    onToggleGeoRef: () -> Unit,
    onUpdateGeoRefCoords: (Int, Double, Double) -> Unit,
    onClearGeoRef: () -> Unit,
    onApplyGeoRef: () -> Boolean,
    onOpenGeoRefOnMap: () -> Unit,
    onApplySplitParts: (List<SplitPlanarPart>) -> Unit,
    onCanvasTap: (PlanarPoint) -> Unit,
    onMovePoint: (Int, PlanarPoint) -> Unit,
    onInsertPoint: (Int, PlanarPoint) -> Unit,
    onRemovePoint: (Int) -> Unit,
    onMoveCalibrationPoint: (Int, PlanarPoint) -> Unit,
    onMoveGeoRefPoint: (Int, PlanarPoint) -> Unit,
    onEditLayerPins: (String) -> Unit,
    onConfirmCalibration: (Double) -> Unit,
    onDismissCalibration: () -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onAddLayer: () -> Unit,
    onEditLayer: (PolygonLayer, String, String) -> Unit,
    onSelectLayer: (String) -> Unit,
    onDeleteLayer: (String) -> Unit,
    onSaveMeasurement: (String) -> Unit,
    onMessage: (String) -> Unit,
) {
    var pendingUploadUri by remember { mutableStateOf<Uri?>(null) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                pendingUploadUri = uri
            }
        }
    )

    if (pendingUploadUri != null) {
        var mapTitle by remember {
            val customCount = galleryMaps.count { !it.isBuiltIn }
            mutableStateOf("Blueprint ${customCount + 1}")
        }
        AlertDialog(
            onDismissRequest = { pendingUploadUri = null },
            containerColor = SurfaceWhite,
            title = { Text("Name Your Map", color = SlateInk900) },
            text = {
                OutlinedTextField(
                    value = mapTitle,
                    onValueChange = { mapTitle = it.take(80) },
                    label = { Text("Map / Mouza Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uri = pendingUploadUri
                        pendingUploadUri = null
                        if (uri != null) onUploadMap(mapTitle, uri)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                ) {
                    Text("Import & Compress")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUploadUri = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (state.showGallery || activeMap == null) {
        MouzaGalleryView(
            maps = galleryMaps,
            selectedMapId = state.selectedMapId,
            onSelectMap = onSelectMap,
            onUploadClick = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDeleteMap = onDeleteMap,
        )
        return
    }

    var showLayersSheet by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveDefaultTitle by remember { mutableStateOf("${activeMap.name.substringBefore(" (")} Plot") }
    var showGeoRefSheet by remember { mutableStateOf(false) }
    var showSplitSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showOcrSheet by remember { mutableStateOf(false) }
    var bitmap by remember(activeMap.id, activeMap.localFilePath) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(activeMap.id, activeMap.localFilePath) {
        bitmap = if (activeMap.isBuiltIn) {
            imageStorage.loadBuiltInBitmap()
        } else {
            activeMap.localFilePath?.let { imageStorage.loadLocalBitmap(it) }
        }
    }

    var scale by remember(activeMap.id) { mutableFloatStateOf(1f) }
    var panOffset by remember(activeMap.id) { mutableStateOf(Offset.Zero) }
    var selectedPinIndex by remember(activeMap.id) { mutableStateOf<Int?>(null) }
    var draggingPinIndex by remember(activeMap.id) { mutableStateOf<Int?>(null) }
    var draggingCalIndex by remember(activeMap.id) { mutableStateOf<Int?>(null) }
    var draggingGeoRefIndex by remember(activeMap.id) { mutableStateOf<Int?>(null) }

    LaunchedEffect(state.activePoints.size, state.isCalibrating, state.isGeoRefMode) {
        if (state.isCalibrating || state.isGeoRefMode) {
            selectedPinIndex = null
        } else {
            val sel = selectedPinIndex
            if (sel != null && sel !in state.activePoints.indices) {
                selectedPinIndex = state.activePoints.indices.lastOrNull()
            }
        }
    }

    val customUnits = remember(allAreaUnits) { allAreaUnits.filter { it.isCustom } }
    val activeAreaUnit = remember(state.selectedAreaUnitId, customUnits) {
        UnitRegistry.findAreaUnit(state.selectedAreaUnitId, customUnits)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
    ) {
        val density = LocalDensity.current
        val containerW = with(density) { maxWidth.toPx() }
        val containerH = with(density) { maxHeight.toPx() }

        val bmp = bitmap
        if (bmp == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = IndigoPrimary)
            }
        } else {
            val imgW = bmp.width.toFloat().coerceAtLeast(1f)
            val imgH = bmp.height.toFloat().coerceAtLeast(1f)
            val baseScale = min(containerW / imgW, containerH / imgH) * 0.94f
            val baseOffsetX = (containerW - imgW * baseScale) / 2f
            val baseOffsetY = (containerH - imgH * baseScale) / 2f + with(density) { 42.dp.toPx() }

            val latestBaseScale by rememberUpdatedState(baseScale)
            val latestBaseOffset by rememberUpdatedState(Offset(baseOffsetX, baseOffsetY))
            val latestContainerSize by rememberUpdatedState(containerW to containerH)
            val latestImgSize by rememberUpdatedState(imgW to imgH)
            val latestScale by rememberUpdatedState(scale)
            val latestCanTap by rememberUpdatedState(state.isMarkEnabled || state.isCalibrating || state.isGeoRefMode)
            val latestOnCanvasTap by rememberUpdatedState(onCanvasTap)
            val latestActivePoints by rememberUpdatedState(state.activePoints)
            val latestOnMovePoint by rememberUpdatedState(onMovePoint)
            val latestOnInsertPoint by rememberUpdatedState(onInsertPoint)
            val latestCalPoints by rememberUpdatedState(state.calibrationPoints)
            val latestOnMoveCalPoint by rememberUpdatedState(onMoveCalibrationPoint)
            val latestGeoRefPoints by rememberUpdatedState(state.geoRefControlPoints)
            val latestOnMoveGeoRefPoint by rememberUpdatedState(onMoveGeoRefPoint)

            fun imageToScreen(pt: PlanarPoint): Offset {
                val effectiveScale = baseScale * scale
                return Offset(
                    x = baseOffsetX + panOffset.x + pt.x.toFloat() * effectiveScale,
                    y = baseOffsetY + panOffset.y + pt.y.toFloat() * effectiveScale,
                )
            }

            fun screenToImage(screen: Offset): PlanarPoint {
                val effectiveScale = (latestBaseScale * scale).coerceAtLeast(0.0001f)
                val origin = latestBaseOffset
                val (w, h) = latestImgSize
                val x = ((screen.x - origin.x - panOffset.x) / effectiveScale).toDouble()
                    .coerceIn(0.0, w.toDouble())
                val y = ((screen.y - origin.y - panOffset.y) / effectiveScale).toDouble()
                    .coerceIn(0.0, h.toDouble())
                return PlanarPoint(x, y)
            }

            fun applyZoomAtAnchor(zoomFactorInput: Float, anchor: Offset, panDelta: Offset = Offset.Zero) {
                val oldScale = scale
                val newScale = (oldScale * zoomFactorInput).coerceIn(MIN_IMAGE_ZOOM, MAX_IMAGE_ZOOM)
                val zoomRatio = newScale / oldScale
                val origin = latestBaseOffset
                val oldScreenOrigin = origin + panOffset
                val rawScreenOrigin = anchor - (anchor - panDelta - oldScreenOrigin) * zoomRatio
                val (cw, ch) = latestContainerSize
                val (iw, ih) = latestImgSize
                val clampedOrigin = clampImageScreenOrigin(
                    rawOrigin = rawScreenOrigin,
                    scaledW = iw * latestBaseScale * newScale,
                    scaledH = ih * latestBaseScale * newScale,
                    containerW = cw,
                    containerH = ch,
                )
                panOffset = clampedOrigin - origin
                scale = newScale
            }

            // Deep-Zoom & Pan Canvas + Tap Gesture Layer
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .pointerInput(activeMap.id) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            applyZoomAtAnchor(
                                zoomFactorInput = zoom,
                                anchor = centroid,
                                panDelta = pan,
                            )
                        }
                    }
                    .pointerInput(activeMap.id, state.isMarkEnabled, state.isCalibrating, state.isGeoRefMode) {
                        detectTapGestures(
                            onDoubleTap = if (state.isMarkEnabled || state.isCalibrating || state.isGeoRefMode) {
                                null
                            } else {
                                { tapOffset ->
                                    if (scale >= 24f) {
                                        scale = 1f
                                        panOffset = Offset.Zero
                                    } else {
                                        applyZoomAtAnchor(zoomFactorInput = 3f, anchor = tapOffset)
                                    }
                                }
                            },
                            onTap = { tapOffset ->
                                if (latestCanTap) {
                                    latestOnCanvasTap(screenToImage(tapOffset))
                                }
                            },
                        )
                    }
            ) {
                // Rendered Blueprint Image (scaled via GPU graphicsLayer so layout bounds never clamp deep zoom)
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = activeMap.name,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .size(
                            width = with(density) { (imgW * baseScale).toDp() },
                            height = with(density) { (imgH * baseScale).toDp() },
                        )
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0f)
                            translationX = baseOffsetX + panOffset.x
                            translationY = baseOffsetY + panOffset.y
                            scaleX = scale
                            scaleY = scale
                        },
                )

                // Vector Polygons & Calibration Line
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Saved Layers
                    state.savedLayers.forEach { layer ->
                        val pts = layer.points.map { imageToScreen(PlanarPoint(it.a, it.b)) }
                        val layerColor = runCatching {
                            Color(android.graphics.Color.parseColor(layer.colorHex))
                        }.getOrDefault(IndigoPrimary)
                        val isHighlighted = layer.id == state.highlightedLayerId

                        if (pts.size >= 2) {
                            val path = Path().apply {
                                moveTo(pts.first().x, pts.first().y)
                                pts.drop(1).forEach { lineTo(it.x, it.y) }
                                if (pts.size >= 3) close()
                            }
                            if (pts.size >= 3) {
                                drawPath(
                                    path = path,
                                    color = layerColor.copy(alpha = if (isHighlighted) 0.34f else 0.18f),
                                )
                            }
                            drawPath(
                                path = path,
                                color = layerColor,
                                style = Stroke(
                                    width = if (isHighlighted) 6f else 3.5f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }
                    }

                    // Active Polygon
                    val activeScreenPts = state.activePoints.map { imageToScreen(it) }
                    if (activeScreenPts.size >= 2) {
                        val path = Path().apply {
                            moveTo(activeScreenPts.first().x, activeScreenPts.first().y)
                            activeScreenPts.drop(1).forEach { lineTo(it.x, it.y) }
                            if (activeScreenPts.size >= 3) close()
                        }
                        if (activeScreenPts.size >= 3) {
                            drawPath(path = path, color = IndigoPrimary.copy(alpha = 0.24f))
                        }
                        drawPath(
                            path = path,
                            color = IndigoPrimary,
                            style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }

                    // Calibration Ruler Line
                    val calScreenPts = state.calibrationPoints.map { imageToScreen(it) }
                    if (calScreenPts.size == 2) {
                        drawLine(
                            color = AmberWarning,
                            start = calScreenPts[0],
                            end = calScreenPts[1],
                            strokeWidth = 6f,
                            cap = StrokeCap.Round,
                        )
                    }
                    calScreenPts.forEach { pt ->
                        drawCircle(color = SurfaceWhite, radius = 14f, center = pt)
                        drawCircle(color = AmberWarning, radius = 10f, center = pt)
                    }

                    // 4-Point Geo-Referencing Control Pins
                    state.geoRefControlPoints.forEach { cp ->
                        val gPt = imageToScreen(PlanarPoint(cp.pixelX, cp.pixelY))
                        drawCircle(color = SurfaceWhite, radius = 15f, center = gPt)
                        drawCircle(color = CyanAccent, radius = 11f, center = gPt)
                    }
                }

                // Floating Edge Distance Labels (in ft)
                val activeDistances = when {
                    state.geoHomography != null && state.activePoints.size >= 2 -> GeoMath.segmentDistancesMeters(
                        state.activePoints.map { state.geoHomography.pixelToGeo(it) }
                    ).map { it / UnitRegistry.METERS_PER_FOOT }
                    state.pixelsPerFoot > 0.0 -> PlanarMath.segmentDistancesFeet(
                        state.activePoints,
                        state.pixelsPerFoot,
                    )
                    else -> emptyList()
                }
                if (activeDistances.isNotEmpty()) {
                    val labelLiftPx = with(density) { 20.dp.toPx() }
                    activeDistances.forEachIndexed { idx, ft ->
                        val p1 = imageToScreen(state.activePoints[idx])
                        val p2 = imageToScreen(state.activePoints[(idx + 1) % state.activePoints.size])
                        EdgeDistanceBadge(
                            midpoint = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f - labelLiftPx),
                            text = "${UnitRegistry.formatValue(ft, 1)} ft",
                            textColor = labelColor.color,
                        )
                    }
                }

                // Polygon Plot / Daag Name Badges at centroids
                state.savedLayers.filter { it.points.size >= 3 }.forEach { layer ->
                    val centroid = GeoOverlayMath.polygonCentroid(layer.points) ?: return@forEach
                    val screenCenter = imageToScreen(PlanarPoint(centroid.a, centroid.b))
                    val badge = layer.shortBadgeLabel()
                    if (badge.isNotBlank()) {
                        EdgeDistanceBadge(
                            midpoint = screenCenter,
                            text = badge,
                            textColor = labelColor.color,
                        )
                    }
                }

                if (state.pixelsPerFoot > 0.0 || state.geoHomography != null) {
                    state.savedLayers.filter { it.id == state.highlightedLayerId }.forEach { layer ->
                        val pts = layer.points.map { PlanarPoint(it.a, it.b) }
                        val dists = if (state.geoHomography != null) {
                            GeoMath.segmentDistancesMeters(
                                pts.map { state.geoHomography.pixelToGeo(it) }
                            ).map { it / UnitRegistry.METERS_PER_FOOT }
                        } else {
                            PlanarMath.segmentDistancesFeet(pts, state.pixelsPerFoot)
                        }
                        dists.forEachIndexed { idx, ft ->
                            val p1 = imageToScreen(pts[idx])
                            val p2 = imageToScreen(pts[(idx + 1) % pts.size])
                            EdgeDistanceBadge(
                                midpoint = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f),
                                text = "${UnitRegistry.formatValue(ft, 1)} ft",
                                textColor = labelColor.color,
                            )
                        }
                    }
                }

                // Edge Midpoint '+' Handles (tap or drag to insert a new corner)
                if (state.activePoints.size >= 2 && !state.isCalibrating && !state.isGeoRefMode) {
                    val minEdgePx = with(density) { 46.dp.toPx() }
                    val halfBoxPx = with(density) { 24.dp.toPx() }
                    val edgeCount = if (state.activePoints.size >= 3) state.activePoints.size else state.activePoints.size - 1
                    for (edgeIdx in 0 until edgeCount) {
                        val p1 = state.activePoints[edgeIdx]
                        val p2 = state.activePoints[(edgeIdx + 1) % state.activePoints.size]
                        val s1 = imageToScreen(p1)
                        val s2 = imageToScreen(p2)
                        if (hypot(s2.x - s1.x, s2.y - s1.y) >= minEdgePx) {
                            val midScreen = Offset((s1.x + s2.x) / 2f, (s1.y + s2.y) / 2f)
                            Box(
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            (midScreen.x - halfBoxPx).roundToInt(),
                                            (midScreen.y - halfBoxPx).roundToInt(),
                                        )
                                    }
                                    .size(48.dp)
                                    .pointerInput(edgeIdx, activeMap.id) {
                                        detectTapGestures(
                                            onTap = {
                                                val pts = latestActivePoints
                                                if (edgeIdx in pts.indices && pts.size >= 2) {
                                                    val next = (edgeIdx + 1) % pts.size
                                                    val mid = PinAdjustMath.planarMidpoint(pts[edgeIdx], pts[next])
                                                    val insertIdx = edgeIdx + 1
                                                    latestOnInsertPoint(insertIdx, mid)
                                                    selectedPinIndex = insertIdx
                                                }
                                            }
                                        )
                                    }
                                    .pointerInput(edgeIdx, activeMap.id) {
                                        var insertedIdx = -1
                                        detectDragGestures(
                                            onDragStart = {
                                                val pts = latestActivePoints
                                                if (edgeIdx in pts.indices && pts.size >= 2) {
                                                    val next = (edgeIdx + 1) % pts.size
                                                    val mid = PinAdjustMath.planarMidpoint(pts[edgeIdx], pts[next])
                                                    insertedIdx = edgeIdx + 1
                                                    latestOnInsertPoint(insertedIdx, mid)
                                                    selectedPinIndex = insertedIdx
                                                    draggingPinIndex = insertedIdx
                                                }
                                            },
                                            onDragEnd = {
                                                insertedIdx = -1
                                                draggingPinIndex = null
                                            },
                                            onDragCancel = {
                                                insertedIdx = -1
                                                draggingPinIndex = null
                                            },
                                        ) { change, dragAmount ->
                                            change.consume()
                                            val idxToMove = insertedIdx
                                            if (idxToMove < 0) return@detectDragGestures
                                            val effScale = (latestBaseScale * latestScale).coerceAtLeast(0.0001f)
                                            val (w, h) = latestImgSize
                                            val current = latestActivePoints.getOrNull(idxToMove) ?: return@detectDragGestures
                                            val updated = PinAdjustMath.nudgePlanarPoint(
                                                point = current,
                                                dx = (dragAmount.x / effScale).toDouble(),
                                                dy = (dragAmount.y / effScale).toDouble(),
                                                maxWidth = w.toDouble(),
                                                maxHeight = h.toDouble(),
                                            )
                                            latestOnMovePoint(idxToMove, updated)
                                        }
                                    }
                                    .testTag("image_midpoint_$edgeIdx"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(SurfaceWhite.copy(alpha = 0.92f))
                                        .border(1.5.dp, IndigoPrimary, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Insert corner pin on edge ${edgeIdx + 1}",
                                        tint = IndigoPrimary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Draggable Vertex Pins for Active Polygon (48dp target + stale-free state)
                val pinHalfBoxPx = with(density) { 24.dp.toPx() }
                state.activePoints.forEachIndexed { index, pt ->
                    val screenPt = imageToScreen(pt)
                        val isSelected = selectedPinIndex == index
                    val isDragging = draggingPinIndex == index
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (screenPt.x - pinHalfBoxPx).roundToInt(),
                                    (screenPt.y - pinHalfBoxPx).roundToInt(),
                                )
                            }
                            .size(48.dp)
                            .pointerInput(index, activeMap.id) {
                                detectTapGestures(
                                    onTap = {
                                        selectedPinIndex = if (selectedPinIndex == index) null else index
                                    }
                                )
                            }
                            .pointerInput(index, activeMap.id) {
                                detectDragGestures(
                                    onDragStart = {
                                        selectedPinIndex = index
                                        draggingPinIndex = index
                                    },
                                    onDragEnd = { draggingPinIndex = null },
                                    onDragCancel = { draggingPinIndex = null },
                                ) { change, dragAmount ->
                                    change.consume()
                                    val effScale = (latestBaseScale * latestScale).coerceAtLeast(0.0001f)
                                    val (w, h) = latestImgSize
                                    val current = latestActivePoints.getOrNull(index) ?: return@detectDragGestures
                                    val updated = PinAdjustMath.nudgePlanarPoint(
                                        point = current,
                                        dx = (dragAmount.x / effScale).toDouble(),
                                        dy = (dragAmount.y / effScale).toDouble(),
                                        maxWidth = w.toDouble(),
                                        maxHeight = h.toDouble(),
                                    )
                                    latestOnMovePoint(index, updated)
                                }
                            }
                            .testTag("image_pin_$index"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            // Selected corner renders a crisp Emerald green vertex dot right at the corner
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(SurfaceWhite)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF16A34A)),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(21.dp)
                                    .clip(CircleShape)
                                    .background(SurfaceWhite)
                                    .padding(2.5.dp)
                                    .clip(CircleShape)
                                    .background(IndigoPrimary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = (index + 1).toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = SurfaceWhite,
                                )
                            }
                        }
                    }
                }

                // Selected Pin Teardrop Drag Handle (below vertex) + Quick Red 'X' Delete Button
                val selIdxForHandle = selectedPinIndex
                if (selIdxForHandle != null &&
                    selIdxForHandle in state.activePoints.indices &&
                    !state.isCalibrating &&
                    !state.isGeoRefMode
                ) {
                    val selScreenPt = imageToScreen(state.activePoints[selIdxForHandle])
                    val handleWidthPx = with(density) { 48.dp.toPx() }
                    val tipYInBoxPx = with(density) { 2.dp.toPx() }

                    // Two-tone Teardrop Drag Handle pointing UP to the green vertex dot
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (selScreenPt.x - handleWidthPx / 2f).roundToInt(),
                                    (selScreenPt.y - tipYInBoxPx).roundToInt(),
                                )
                            }
                            .size(width = 48.dp, height = 52.dp)
                            .pointerInput(selIdxForHandle, activeMap.id) {
                                detectDragGestures(
                                    onDragStart = { draggingPinIndex = selIdxForHandle },
                                    onDragEnd = { draggingPinIndex = null },
                                    onDragCancel = { draggingPinIndex = null },
                                ) { change, dragAmount ->
                                    change.consume()
                                    val effScale = (latestBaseScale * latestScale).coerceAtLeast(0.0001f)
                                    val (w, h) = latestImgSize
                                    val current = latestActivePoints.getOrNull(selIdxForHandle) ?: return@detectDragGestures
                                    val updated = PinAdjustMath.nudgePlanarPoint(
                                        point = current,
                                        dx = (dragAmount.x / effScale).toDouble(),
                                        dy = (dragAmount.y / effScale).toDouble(),
                                        maxWidth = w.toDouble(),
                                        maxHeight = h.toDouble(),
                                    )
                                    latestOnMovePoint(selIdxForHandle, updated)
                                }
                            }
                            .testTag("image_pin_teardrop_handle"),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val tipX = size.width / 2f
                            val tipY = tipYInBoxPx
                            val cy = tipY + 26.dp.toPx()
                            val r = 15.dp.toPx()
                            val sinA = (r / (26.dp.toPx())).coerceIn(-0.99f, 0.99f)
                            val cosA = sqrt((1f - sinA * sinA).coerceAtLeast(0f))
                            val alphaDeg = Math.toDegrees(asin(sinA.toDouble())).toFloat()
                            val rightTanX = tipX + r * cosA
                            val tanY = cy - r * sinA

                            val teardropPath = Path().apply {
                                moveTo(tipX, tipY)
                                lineTo(rightTanX, tanY)
                                arcTo(
                                    rect = androidx.compose.ui.geometry.Rect(
                                        left = tipX - r,
                                        top = cy - r,
                                        right = tipX + r,
                                        bottom = cy + r,
                                    ),
                                    startAngleDegrees = -alphaDeg,
                                    sweepAngleDegrees = 180f + 2f * alphaDeg,
                                    forceMoveTo = false,
                                )
                                close()
                            }

                            clipPath(teardropPath) {
                                drawRect(
                                    color = Color(0xFF94A3B8),
                                    topLeft = Offset(tipX - r - 4f, tipY - 2f),
                                    size = androidx.compose.ui.geometry.Size(r + 4f, cy - tipY + r + 6f),
                                )
                                drawRect(
                                    color = Color(0xFF262A30),
                                    topLeft = Offset(tipX, tipY - 2f),
                                    size = androidx.compose.ui.geometry.Size(r + 4f, cy - tipY + r + 6f),
                                )
                            }
                            drawPath(
                                path = teardropPath,
                                color = Color(0xFF1E293B),
                                style = Stroke(width = 1.2.dp.toPx()),
                            )
                            drawCircle(
                                color = SurfaceWhite,
                                radius = 5.5.dp.toPx(),
                                center = Offset(tipX, cy),
                            )
                        }
                    }

                    // Quick Red 'X' Delete Button next to the teardrop handle (hidden mid-drag)
                    if (draggingPinIndex != selIdxForHandle) {
                        val delOffsetXPx = with(density) { 33.dp.toPx() }
                        val delOffsetYPx = with(density) { 24.dp.toPx() }
                        val delHalfBoxPx = with(density) { 24.dp.toPx() }
                        val delScreenX = if (selScreenPt.x + delOffsetXPx + with(density) { 20.dp.toPx() } > containerW) {
                            selScreenPt.x - delOffsetXPx
                        } else {
                            selScreenPt.x + delOffsetXPx
                        }
                        val delScreenY = selScreenPt.y + delOffsetYPx

                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (delScreenX - delHalfBoxPx).roundToInt(),
                                        (delScreenY - delHalfBoxPx).roundToInt(),
                                    )
                                }
                                .size(48.dp)
                                .clickable {
                                    onRemovePoint(selIdxForHandle)
                                    selectedPinIndex = null
                                }
                                .testTag("image_pin_quick_delete"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444))
                                    .border(1.5.dp, SurfaceWhite, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Delete selected pin",
                                    tint = SurfaceWhite,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // Draggable Calibration Pins (when calibrating)
                if (state.isCalibrating) {
                    state.calibrationPoints.forEachIndexed { index, pt ->
                        val screenPt = imageToScreen(pt)
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (screenPt.x - pinHalfBoxPx).roundToInt(),
                                        (screenPt.y - pinHalfBoxPx).roundToInt(),
                                    )
                                }
                                .size(48.dp)
                                .pointerInput(index, activeMap.id) {
                                    detectDragGestures(
                                        onDragStart = { draggingCalIndex = index },
                                        onDragEnd = { draggingCalIndex = null },
                                        onDragCancel = { draggingCalIndex = null },
                                    ) { change, dragAmount ->
                                        change.consume()
                                        val effScale = (latestBaseScale * latestScale).coerceAtLeast(0.0001f)
                                        val (w, h) = latestImgSize
                                        val current = latestCalPoints.getOrNull(index) ?: return@detectDragGestures
                                        val updated = PinAdjustMath.nudgePlanarPoint(
                                            point = current,
                                            dx = (dragAmount.x / effScale).toDouble(),
                                            dy = (dragAmount.y / effScale).toDouble(),
                                            maxWidth = w.toDouble(),
                                            maxHeight = h.toDouble(),
                                        )
                                        latestOnMoveCalPoint(index, updated)
                                    }
                                },
                        )
                    }
                }

                // Draggable 4-Pt GeoRef Control Pins (when GeoRef mode active)
                if (state.isGeoRefMode) {
                    state.geoRefControlPoints.forEachIndexed { index, cp ->
                        val screenPt = imageToScreen(PlanarPoint(cp.pixelX, cp.pixelY))
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (screenPt.x - pinHalfBoxPx).roundToInt(),
                                        (screenPt.y - pinHalfBoxPx).roundToInt(),
                                    )
                                }
                                .size(48.dp)
                                .pointerInput(index, activeMap.id) {
                                    detectDragGestures(
                                        onDragStart = { draggingGeoRefIndex = index },
                                        onDragEnd = { draggingGeoRefIndex = null },
                                        onDragCancel = { draggingGeoRefIndex = null },
                                    ) { change, dragAmount ->
                                        change.consume()
                                        val effScale = (latestBaseScale * latestScale).coerceAtLeast(0.0001f)
                                        val (w, h) = latestImgSize
                                        val current = latestGeoRefPoints.getOrNull(index) ?: return@detectDragGestures
                                        val updated = PinAdjustMath.nudgePlanarPoint(
                                            point = PlanarPoint(current.pixelX, current.pixelY),
                                            dx = (dragAmount.x / effScale).toDouble(),
                                            dy = (dragAmount.y / effScale).toDouble(),
                                            maxWidth = w.toDouble(),
                                            maxHeight = h.toDouble(),
                                        )
                                        latestOnMoveGeoRefPoint(index, updated)
                                    }
                                },
                        )
                    }
                }

                // 2.6x Circular Magnifier Loupe with Precision Red Crosshair while actively dragging any pin
                val loupeTargetPoint: PlanarPoint? = when {
                    draggingPinIndex != null -> state.activePoints.getOrNull(draggingPinIndex!!)
                    draggingCalIndex != null -> state.calibrationPoints.getOrNull(draggingCalIndex!!)
                    draggingGeoRefIndex != null -> state.geoRefControlPoints.getOrNull(draggingGeoRefIndex!!)?.let {
                        PlanarPoint(it.pixelX, it.pixelY)
                    }
                    else -> null
                }
                if (loupeTargetPoint != null) {
                    val bitmapPaint = remember {
                        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG)
                    }
                    val boundaryPaint = remember(density) {
                        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                            style = AndroidPaint.Style.STROKE
                            color = android.graphics.Color.parseColor("#2563EB")
                            strokeCap = AndroidPaint.Cap.ROUND
                            strokeJoin = AndroidPaint.Join.ROUND
                        }
                    }
                    val targetScreen = imageToScreen(loupeTargetPoint)
                    val effScale = (baseScale * scale).coerceAtLeast(0.0001f)
                    val loupeScale = effScale * 2.6f

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val loupeR = 64.dp.toPx()
                        val margin = 12.dp.toPx()
                        val loupeCx = targetScreen.x.coerceIn(
                            loupeR + margin,
                            (size.width - loupeR - margin).coerceAtLeast(loupeR + margin),
                        )
                        val preferredTopY = targetScreen.y - loupeR - 42.dp.toPx()
                        val minTopAllowed = 138.dp.toPx()
                        val loupeCy = if (preferredTopY - loupeR >= minTopAllowed || preferredTopY - loupeR >= margin) {
                            preferredTopY.coerceAtLeast(loupeR + margin)
                        } else {
                            (targetScreen.y + loupeR + 56.dp.toPx()).coerceAtMost(size.height - loupeR - margin)
                        }

                        // Soft drop shadow
                        drawCircle(
                            color = Color(0x330F172A),
                            radius = loupeR + 2.dp.toPx(),
                            center = Offset(loupeCx, loupeCy + 3.dp.toPx()),
                        )

                        val circlePath = Path().apply {
                            addOval(
                                androidx.compose.ui.geometry.Rect(
                                    left = loupeCx - loupeR,
                                    top = loupeCy - loupeR,
                                    right = loupeCx + loupeR,
                                    bottom = loupeCy + loupeR,
                                )
                            )
                        }

                        clipPath(circlePath) {
                            drawRect(color = Color(0xFFF1F5F9))

                            val native = drawContext.canvas.nativeCanvas
                            native.save()
                            native.translate(loupeCx, loupeCy)
                            native.scale(loupeScale, loupeScale)
                            native.translate(-loupeTargetPoint.x.toFloat(), -loupeTargetPoint.y.toFloat())
                            native.drawBitmap(bmp, 0f, 0f, bitmapPaint)

                            // Draw live polygon / calibration lines scaled cleanly inside the loupe
                            boundaryPaint.strokeWidth = 2.5.dp.toPx() / loupeScale
                            val linePts = when {
                                state.isCalibrating -> state.calibrationPoints
                                else -> state.activePoints
                            }
                            if (linePts.size >= 2) {
                                val edgeCount = if (!state.isCalibrating && linePts.size >= 3) linePts.size else linePts.size - 1
                                for (i in 0 until edgeCount) {
                                    val a = linePts[i]
                                    val b = linePts[(i + 1) % linePts.size]
                                    native.drawLine(
                                        a.x.toFloat(),
                                        a.y.toFloat(),
                                        b.x.toFloat(),
                                        b.y.toFloat(),
                                        boundaryPaint,
                                    )
                                }
                            }
                            native.restore()

                            // Red precision crosshair with dark outline and center gap
                            val gap = 6.dp.toPx()
                            val reach = loupeR - 8.dp.toPx()
                            val darkW = 3.2.dp.toPx()
                            val redW = 1.6.dp.toPx()
                            val darkCol = Color(0xFF1E293B)
                            val redCol = Color(0xFFEF4444)

                            drawLine(darkCol, Offset(loupeCx - reach, loupeCy), Offset(loupeCx - gap, loupeCy), darkW, StrokeCap.Round)
                            drawLine(darkCol, Offset(loupeCx + gap, loupeCy), Offset(loupeCx + reach, loupeCy), darkW, StrokeCap.Round)
                            drawLine(darkCol, Offset(loupeCx, loupeCy - reach), Offset(loupeCx, loupeCy - gap), darkW, StrokeCap.Round)
                            drawLine(darkCol, Offset(loupeCx, loupeCy + gap), Offset(loupeCx, loupeCy + reach), darkW, StrokeCap.Round)

                            drawLine(redCol, Offset(loupeCx - reach, loupeCy), Offset(loupeCx - gap, loupeCy), redW, StrokeCap.Round)
                            drawLine(redCol, Offset(loupeCx + gap, loupeCy), Offset(loupeCx + reach, loupeCy), redW, StrokeCap.Round)
                            drawLine(redCol, Offset(loupeCx, loupeCy - reach), Offset(loupeCx, loupeCy - gap), redW, StrokeCap.Round)
                            drawLine(redCol, Offset(loupeCx, loupeCy + gap), Offset(loupeCx, loupeCy + reach), redW, StrokeCap.Round)
                            drawCircle(redCol, radius = 1.8.dp.toPx(), center = Offset(loupeCx, loupeCy))
                        }

                        drawCircle(
                            color = SurfaceWhite,
                            radius = loupeR,
                            center = Offset(loupeCx, loupeCy),
                            style = Stroke(width = 3.2.dp.toPx()),
                        )
                        drawCircle(
                            color = Color(0xFF94A3B8),
                            radius = loupeR + 1.5.dp.toPx(),
                            center = Offset(loupeCx, loupeCy),
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                }
            }
        }

        // Top Floating 2-Tier HUD + Scale Status Pill
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            FloatingMeasurementHud(
                isMapMode = false,
                totalAreaSqMeters = state.totalAreaSqMeters,
                totalPerimeterMeters = state.totalPerimeterMeters,
                allAreaUnits = allAreaUnits,
                selectedAreaUnitId = state.selectedAreaUnitId,
                selectedSecondaryUnitId = state.selectedSecondaryUnitId,
                isMarkEnabled = state.isMarkEnabled && !state.isCalibrating && !state.isGeoRefMode,
                isSecondaryToolActive = state.isCalibrating,
                layerCount = state.layerCount,
                canUndo = state.activePoints.isNotEmpty() || state.calibrationPoints.isNotEmpty() || state.geoRefControlPoints.isNotEmpty(),
                canClear = state.activePoints.isNotEmpty() || state.savedLayers.isNotEmpty() || state.geoRefControlPoints.isNotEmpty(),
                onSelectAreaUnit = onSelectAreaUnit,
                onSelectSecondaryUnit = onSelectSecondaryUnit,
                onToggleMark = onToggleMark,
                onSecondaryToolClick = onToggleCalibrate,
                onSaveClick = {
                    saveDefaultTitle = "${activeMap.name.substringBefore(" (")} Plot"
                    showSaveDialog = true
                },
                onLayersClick = { showLayersSheet = true },
                onAddLayerClick = onAddLayer,
                onUndoClick = onUndo,
                onClearClick = onClear,
            )

            Spacer(Modifier.height(8.dp))

            // Scale Calibration / GeoRef Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = if (state.isGeoRefMode) {
                        { showGeoRefSheet = true }
                    } else onToggleCalibrate,
                    shape = RoundedCornerShape(999.dp),
                    color = when {
                        state.isCalibrating || state.isGeoRefMode -> AmberSoft
                        state.geoHomography != null || state.pixelsPerFoot > 0.0 -> EmeraldSoft
                        else -> AmberSoft
                    },
                    border = BorderStroke(
                        1.dp,
                        if (!state.isCalibrating && !state.isGeoRefMode && (state.geoHomography != null || state.pixelsPerFoot > 0.0)) {
                            EmeraldSuccess
                        } else AmberWarning
                    ),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .testTag("calibration_status_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (state.isGeoRefMode || state.geoHomography != null) Icons.Rounded.PinDrop else Icons.Rounded.Straighten,
                            contentDescription = "Scale status",
                            tint = SlateInk900,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        val statusText = when {
                            state.isGeoRefMode ->
                                "Tap 4 corners (${state.geoRefControlPoints.size}/4) • Tap here to Align"
                            state.geoHomography != null ->
                                "4-Pt GeoRef Active (RMSE ${UnitRegistry.formatValue(state.geoHomography.rmseMeters, 1)}m)"
                            state.isCalibrating ->
                                "Tap Point ${state.calibrationPoints.size + 1}/2 on scale bar (1 Chain = 66 ft)"
                            state.pixelsPerFoot > 0.0 ->
                                "Scale: ${UnitRegistry.formatValue(state.pixelsPerFoot, 2)} px/ft"
                            else ->
                                "Not calibrated • Tap Ruler (1 Chain = 66 ft)"
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = SlateInk900,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))

                // Active Map Badge / Gallery Button
                Surface(
                    onClick = onOpenGallery,
                    shape = RoundedCornerShape(999.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.dp, SlateBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier.testTag("open_gallery_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Collections,
                            contentDescription = "Open map gallery",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Gallery",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = IndigoPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Bottom-Right Canvas Controls (Force Zoom readout, Zoom In, Zoom Out, Fit-to-Screen, Close Map)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (scale > 1.05f) IndigoSoft else SurfaceWhite,
                border = BorderStroke(1.dp, if (scale > 1.05f) IndigoPrimary else SlateBorder),
                shadowElevation = 2.dp,
            ) {
                Text(
                    text = if (scale > 1.05f) {
                        "Force ${UnitRegistry.formatValue(scale.toDouble(), 1)}x"
                    } else {
                        "${UnitRegistry.formatValue(scale.toDouble(), 1)}x"
                    },
                    style = TabularReadoutStyle.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (scale > 1.05f) IndigoPrimary else SlateInk600,
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }

            FilledTonalIconButton(
                onClick = {
                    val bmpNow = bitmap ?: return@FilledTonalIconButton
                    val w = bmpNow.width.toFloat().coerceAtLeast(1f)
                    val h = bmpNow.height.toFloat().coerceAtLeast(1f)
                    val bScale = min(containerW / w, containerH / h) * 0.94f
                    val origin = Offset(
                        (containerW - w * bScale) / 2f,
                        (containerH - h * bScale) / 2f + with(density) { 42.dp.toPx() },
                    )
                    val oldScale = scale
                    val newScale = (oldScale * 1.6f).coerceIn(MIN_IMAGE_ZOOM, MAX_IMAGE_ZOOM)
                    val zoomRatio = newScale / oldScale
                    val center = Offset(containerW / 2f, containerH / 2f)
                    val rawScreenOrigin = center - (center - (origin + panOffset)) * zoomRatio
                    panOffset = clampImageScreenOrigin(
                        rawOrigin = rawScreenOrigin,
                        scaledW = w * bScale * newScale,
                        scaledH = h * bScale * newScale,
                        containerW = containerW,
                        containerH = containerH,
                    ) - origin
                    scale = newScale
                },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = SurfaceWhite,
                    contentColor = SlateInk900,
                ),
                modifier = Modifier.testTag("image_zoom_in"),
            ) {
                Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in")
            }

            FilledTonalIconButton(
                onClick = {
                    val bmpNow = bitmap ?: return@FilledTonalIconButton
                    val w = bmpNow.width.toFloat().coerceAtLeast(1f)
                    val h = bmpNow.height.toFloat().coerceAtLeast(1f)
                    val bScale = min(containerW / w, containerH / h) * 0.94f
                    val origin = Offset(
                        (containerW - w * bScale) / 2f,
                        (containerH - h * bScale) / 2f + with(density) { 42.dp.toPx() },
                    )
                    val oldScale = scale
                    val newScale = (oldScale / 1.6f).coerceIn(MIN_IMAGE_ZOOM, MAX_IMAGE_ZOOM)
                    val zoomRatio = newScale / oldScale
                    val center = Offset(containerW / 2f, containerH / 2f)
                    val rawScreenOrigin = center - (center - (origin + panOffset)) * zoomRatio
                    panOffset = clampImageScreenOrigin(
                        rawOrigin = rawScreenOrigin,
                        scaledW = w * bScale * newScale,
                        scaledH = h * bScale * newScale,
                        containerW = containerW,
                        containerH = containerH,
                    ) - origin
                    scale = newScale
                },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = SurfaceWhite,
                    contentColor = SlateInk900,
                ),
                modifier = Modifier.testTag("image_zoom_out"),
            ) {
                Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out")
            }

            FilledTonalIconButton(
                onClick = {
                    scale = 1f
                    panOffset = Offset.Zero
                },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = SurfaceWhite,
                    contentColor = IndigoPrimary,
                ),
                modifier = Modifier.testTag("image_fit_screen"),
            ) {
                Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Fit to screen")
            }

            Surface(
                onClick = onOpenGallery,
                shape = RoundedCornerShape(12.dp),
                color = SurfaceWhite,
                border = BorderStroke(1.dp, SlateBorder),
                shadowElevation = 4.dp,
                modifier = Modifier.testTag("image_close_map"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close map",
                        tint = RoseDanger,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Close Map",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = SlateInk900,
                    )
                }
            }
        }

        // Bottom-Left Pro Mouza Survey Action Chips
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 14.dp, end = 88.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
                ImageProActionChip(
                    icon = Icons.Rounded.PinDrop,
                    label = "4-Pt GeoRef",
                    active = state.isGeoRefMode || state.geoHomography != null,
                    testTag = "image_georef_chip",
                    onClick = { showGeoRefSheet = true },
                )
                ImageProActionChip(
                    icon = Icons.Rounded.ContentCut,
                    label = "Split",
                    active = showSplitSheet,
                    testTag = "image_split_chip",
                    onClick = { showSplitSheet = true },
                )
                ImageProActionChip(
                    icon = Icons.Rounded.PictureAsPdf,
                    label = "PDF/CAD",
                    active = showExportSheet,
                    testTag = "image_export_chip",
                    onClick = { showExportSheet = true },
                )
            ImageProActionChip(
                icon = Icons.Rounded.DocumentScanner,
                label = "OCR",
                active = showOcrSheet,
                testTag = "image_ocr_chip",
                onClick = { showOcrSheet = true },
            )
        }
    }

    // Calibration Distance Input Dialog
    if (state.pendingCalibrationPixelDist != null) {
        var feetInput by remember { mutableStateOf("660") }
        AlertDialog(
            onDismissRequest = onDismissCalibration,
            containerColor = SurfaceWhite,
            title = { Text("Calibrate Map Scale", color = SlateInk900) },
            text = {
                Column {
                    Text(
                        text = "Enter the real-world length in feet between your two tapped points.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateInk600,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Hint: 1 Chain = 66 ft, 10 Chains = 660 ft",
                        style = MaterialTheme.typography.labelMedium,
                        color = IndigoPrimary,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = feetInput,
                        onValueChange = { feetInput = it },
                        label = { Text("Reference Distance (ft)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calibration_feet_input"),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("66" to "1 Ch", "330" to "5 Ch", "660" to "10 Ch").forEach { (ft, label) ->
                            OutlinedButton(
                                onClick = { feetInput = ft },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text("$ft ft ($label)", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ft = feetInput.toDoubleOrNull() ?: 0.0
                        onConfirmCalibration(ft)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                    modifier = Modifier.testTag("confirm_calibration_button"),
                ) {
                    Text("Apply Scale")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCalibration) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showLayersSheet) {
        LayersSheet(
            isMapMode = false,
            savedLayers = state.savedLayers,
            activeAreaSqMeters = state.activeAreaSqMeters,
            activePerimeterMeters = state.activePerimeterMeters,
            activePointCount = state.activePoints.size,
            pixelsPerFoot = state.pixelsPerFoot,
            highlightedLayerId = state.highlightedLayerId,
            areaUnit = activeAreaUnit,
            onSelectLayer = onSelectLayer,
            onDeleteLayer = onDeleteLayer,
            onAddCurrentAsLayer = onAddLayer,
            onDismiss = { showLayersSheet = false },
            onEditLayer = onEditLayer,
            onEditLayerPins = { layerId ->
                selectedPinIndex = null
                onEditLayerPins(layerId)
            },
        )
    }

    if (showGeoRefSheet) {
        GeoReferencingSheet(
            controlPoints = state.geoRefControlPoints,
            activeTransform = state.geoHomography,
            mapCenterLat = mapCenterLat,
            mapCenterLng = mapCenterLng,
            onToggleTapMode = onToggleGeoRef,
            onUpdatePointCoords = onUpdateGeoRefCoords,
            onClearPoints = onClearGeoRef,
            onApplyAlignment = onApplyGeoRef,
            onOpenOnMap = onOpenGeoRefOnMap,
            onDismiss = { showGeoRefSheet = false },
        )
    }

    if (showSplitSheet) {
        PlotSplitSheet(
            isMapMode = false,
            geoPolygon = emptyList(),
            planarPolygon = state.activePoints,
            pixelsPerFoot = state.pixelsPerFoot,
            areaUnit = activeAreaUnit,
            onApplyGeoParts = {},
            onApplyPlanarParts = onApplySplitParts,
            onDismiss = { showSplitSheet = false },
        )
    }

    if (showExportSheet) {
        val exportLayers = remember(state.savedLayers, state.activePoints) {
            buildList {
                addAll(state.savedLayers)
                if (state.activePoints.size >= 3) {
                    add(
                        PolygonLayer(
                            id = "active_export",
                            name = "Mouza Plot",
                            colorHex = "#4F46E5",
                            areaSqMeters = state.activeAreaSqMeters,
                            perimeterMeters = state.activePerimeterMeters,
                            points = state.activePoints.map { MeasurementPoint(it.x, it.y) },
                        )
                    )
                }
            }
        }
        ExportReportSheet(
            defaultTitle = "${activeMap.name.substringBefore(" (")} Survey",
            mode = MeasurementMode.IMAGE,
            layers = exportLayers,
            areaUnit = activeAreaUnit,
            pixelsPerFoot = state.pixelsPerFoot,
            geoHomography = state.geoHomography,
            onMessage = onMessage,
            onDismiss = { showExportSheet = false },
        )
    }

    if (showOcrSheet) {
        OcrScannerSheet(
            onApplyExtractedTitle = { scanned ->
                saveDefaultTitle = scanned
                showSaveDialog = true
            },
            onMessage = onMessage,
            onDismiss = { showOcrSheet = false },
        )
    }

    if (showSaveDialog) {
        SaveMeasurementDialog(
            defaultTitle = saveDefaultTitle,
            onConfirm = { title ->
                showSaveDialog = false
                onSaveMeasurement(title)
            },
            onDismiss = { showSaveDialog = false },
        )
    }
}

@Composable
private fun ImageProActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (active) IndigoPrimary else SurfaceWhite,
        border = BorderStroke(1.dp, if (active) IndigoPrimary else SlateBorder),
        shadowElevation = 3.dp,
        modifier = Modifier.testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) SurfaceWhite else IndigoPrimary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (active) SurfaceWhite else SlateInk900,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun EdgeDistanceBadge(
    midpoint: Offset,
    text: String,
    textColor: Color,
) {
    val bgColor = if (textColor == Color(0xFFFFFFFF) || textColor == Color(0xFFFACC15)) {
        Color(0xCC0F172A)
    } else {
        Color(0xEBFFFFFF)
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
        shadowElevation = 2.dp,
        modifier = Modifier.offset {
            IntOffset((midpoint.x - 42f).roundToInt(), (midpoint.y - 20f).roundToInt())
        },
    ) {
        Text(
            text = text,
            style = TabularReadoutStyle.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
            ),
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun MouzaGalleryView(
    maps: List<UserMapModel>,
    selectedMapId: String,
    onSelectMap: (UserMapModel) -> Unit,
    onUploadClick: () -> Unit,
    onDeleteMap: (UserMapModel) -> Unit,
) {
    val customCount = maps.count { !it.isBuiltIn }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DaylightScreenBrush)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Mouza & Blueprint Maps",
                    style = MaterialTheme.typography.headlineSmall,
                    color = SlateInk900,
                )
                Text(
                    text = "Calibrate scale bars and trace plots on survey sheets",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateInk500,
                )
            }
            Button(
                onClick = onUploadClick,
                enabled = customCount < 3,
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.testTag("upload_map_button"),
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Upload ($customCount/3)", maxLines = 1)
            }
        }

        Spacer(Modifier.height(14.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(maps, key = { it.id }) { map ->
                val isSelected = map.id == selectedMapId
                Card(
                    onClick = { onSelectMap(map) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) IndigoPrimary else IndigoTintBorder.copy(alpha = 0.7f),
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gallery_map_${map.id}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(IndigoSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (map.isBuiltIn) {
                                AsyncImage(
                                    model = "file:///android_asset/${MapImageStorage.BUILTIN_JOYRA_ASSET}",
                                    contentDescription = map.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else if (!map.localFilePath.isNullOrBlank()) {
                                AsyncImage(
                                    model = map.localFilePath,
                                    contentDescription = map.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(Icons.Rounded.Map, contentDescription = null, tint = IndigoPrimary)
                            }
                        }

                        Spacer(Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = map.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SlateInk900,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (map.isBuiltIn) {
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = IndigoSoft,
                                    ) {
                                        Text(
                                            text = "Default",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = IndigoPrimary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${map.widthPx} × ${map.heightPx} px",
                                style = TabularReadoutStyle.copy(fontSize = 12.sp, color = SlateInk500),
                            )
                            Spacer(Modifier.height(4.dp))
                            val scaleLabel = if (map.calibrationPxPerFoot > 0.0) {
                                "Calibrated: ${UnitRegistry.formatValue(map.calibrationPxPerFoot, 2)} px/ft"
                            } else {
                                "Calibration needed on open"
                            }
                            Text(
                                text = scaleLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (map.calibrationPxPerFoot > 0.0) EmeraldSuccess else AmberWarning,
                            )
                        }

                        if (!map.isBuiltIn) {
                            IconButton(
                                onClick = { onDeleteMap(map) },
                                modifier = Modifier.testTag("delete_map_${map.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete ${map.name}",
                                    tint = RoseDanger,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
