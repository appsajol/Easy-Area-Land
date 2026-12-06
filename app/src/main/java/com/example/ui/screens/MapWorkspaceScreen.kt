package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Point
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.KmlGeometryType
import com.example.data.LabelColorOption
import com.example.data.MapGroundOverlayModel
import com.example.data.MapLayerType
import com.example.data.UserMapModel
import com.example.data.local.MapOverlayStorage
import com.example.domain.AreaUnit
import com.example.domain.GeoMath
import com.example.domain.GeoOverlayMath
import com.example.domain.GeoPoint
import com.example.domain.UnitRegistry
import com.example.ui.MapSessionState
import com.example.ui.components.DaagLayerDialog
import com.example.ui.components.FloatingMeasurementHud
import com.example.ui.components.GeoImageOverlay
import com.example.ui.components.LayersSheet
import com.example.ui.components.MapOverlayAdjustCard
import com.example.ui.components.MapOverlayManagerSheet
import com.example.ui.components.SaveMeasurementDialog
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateInk600
import com.example.ui.theme.SlateInk900
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TabularReadoutStyle
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.TilesOverlay
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.overlay.Marker as OsmMarker
import org.osmdroid.views.overlay.Polygon as OsmPolygon
import org.osmdroid.views.overlay.Polyline as OsmPolyline

private const val MIN_MAP_ZOOM = 2.0
private const val MAX_MAP_FORCE_ZOOM = 25.0

private val EsriWorldImagerySource: OnlineTileSourceBase = object : OnlineTileSourceBase(
    "EsriWorldImagery",
    1,
    19,
    256,
    "",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"),
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return "${baseUrl}$z/$y/$x"
    }
}

private val EsriReferenceLabelsSource: OnlineTileSourceBase = object : OnlineTileSourceBase(
    "EsriReferenceLabels",
    1,
    19,
    256,
    "",
    arrayOf("https://services.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/"),
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return "${baseUrl}$z/$y/$x"
    }
}

private val EsriWorldTransportationSource: OnlineTileSourceBase = object : OnlineTileSourceBase(
    "EsriWorldTransportation",
    1,
    19,
    256,
    "",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Transportation/MapServer/tile/"),
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return "${baseUrl}$z/$y/$x"
    }
}

private val CartoVoyagerLabelsSource: OnlineTileSourceBase = object : OnlineTileSourceBase(
    "CartoVoyagerLabels",
    1,
    20,
    256,
    ".png",
    arrayOf(
        "https://a.basemaps.cartocdn.com/rastertiles/voyager_only_labels/",
        "https://b.basemaps.cartocdn.com/rastertiles/voyager_only_labels/",
        "https://c.basemaps.cartocdn.com/rastertiles/voyager_only_labels/",
    ),
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return "${baseUrl}$z/$x/$y.png"
    }
}

@Composable
fun MapWorkspaceScreen(
    state: MapSessionState,
    allAreaUnits: List<AreaUnit>,
    galleryMaps: List<UserMapModel>,
    labelColor: LabelColorOption,
    mapLayerType: MapLayerType,
    overlayStorage: MapOverlayStorage,
    onSelectAreaUnit: (String) -> Unit,
    onSelectSecondaryUnit: (String) -> Unit,
    onToggleMark: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSetSearching: (Boolean) -> Unit,
    onMoveCamera: (Double, Double, Float) -> Unit,
    onCameraIdle: (Double, Double, Float) -> Unit,
    onToggleMapType: () -> Unit,
    onAddPoint: (GeoPoint) -> Unit,
    onMovePoint: (Int, GeoPoint) -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onAddLayer: (String, String) -> Unit,
    onEditLayer: (String, String, String) -> Unit,
    onSelectLayer: (String) -> Unit,
    onDeleteLayer: (String) -> Unit,
    onSaveMeasurement: (String) -> Unit,
    onImportImageOverlay: (Uri) -> Unit,
    onImportKmlKmz: (Uri) -> Unit,
    onOverlayGalleryMap: (UserMapModel) -> Unit,
    onSelectOverlay: (String) -> Unit,
    onUpdateOverlayTransform: (MapGroundOverlayModel, Boolean) -> Unit,
    onToggleOverlayLock: (String) -> Unit,
    onSetOverlayAdjustOpen: (Boolean) -> Unit,
    onFitOverlayToView: () -> Unit,
    onScaleOverlayBy: (Double) -> Unit,
    onRemoveOverlay: (String) -> Unit,
    onConvertKmlToDaagLayers: () -> Unit,
    onClearKmlPlacemarks: () -> Unit,
    onExportKmz: ((File) -> Unit) -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    // Initialize OSMDroid cache inside app cacheDir (zero storage permissions needed)
    remember(context) {
        Configuration.getInstance().apply {
            userAgentValue = "EasyArea/${BuildConfig.VERSION_NAME} (${context.packageName})"
            osmdroidBasePath = File(context.cacheDir, "osmdroid")
            osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
        }
        true
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    @SuppressLint("MissingPermission")
    fun moveToCurrentLocation() {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                onMoveCamera(loc.latitude, loc.longitude, 18f)
            } else {
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                val fallback = lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                if (fallback != null) {
                    onMoveCamera(fallback.latitude, fallback.longitude, 18f)
                } else {
                    onMessage("Waiting for GPS fix...")
                }
            }
        }.addOnFailureListener {
            onMessage("Unable to fetch current GPS location")
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { grants ->
            val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            hasLocationPermission = granted
            if (granted) {
                moveToCurrentLocation()
            } else {
                onMessage("Location permission denied; tap map pins manually")
            }
        }
    )

    val imageOverlayPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) onImportImageOverlay(uri)
        }
    )

    val kmlKmzPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) onImportKmlKmz(uri)
        }
    )

    fun shareExportedKmzFile(file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.google-earth.kmz"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share KMZ Overlay"))
        }.onFailure { err ->
            onMessage(err.localizedMessage ?: "Exported to ${file.name}")
        }
    }

    val isOverlayEditingNow = state.activeOverlay?.let { !it.isLocked && state.isOverlayAdjustOpen } == true
    val latestIsMarkEnabled by rememberUpdatedState(state.isMarkEnabled)
    val latestIsOverlayEditing by rememberUpdatedState(isOverlayEditingNow)
    val latestOnAddPoint by rememberUpdatedState(onAddPoint)
    val latestOnMovePoint by rememberUpdatedState(onMovePoint)
    val latestOnSelectLayer by rememberUpdatedState(onSelectLayer)
    val latestOnCameraIdle by rememberUpdatedState(onCameraIdle)
    val latestOnUpdateOverlay by rememberUpdatedState(onUpdateOverlayTransform)

    var projectionTick by remember { mutableIntStateOf(0) }
    var isDraggingMarker by remember { mutableStateOf(false) }
    var showHybridRoads by remember { mutableStateOf(true) }

    val pinDrawable = remember(context) { createCornerPinDrawable(context) }
    val satelliteLabelsOverlay = remember(context) {
        val provider = MapTileProviderBasic(context, EsriReferenceLabelsSource)
        TilesOverlay(provider, context).apply {
            loadingBackgroundColor = android.graphics.Color.TRANSPARENT
            loadingLineColor = android.graphics.Color.TRANSPARENT
        }
    }
    val satelliteTransportationOverlay = remember(context) {
        val provider = MapTileProviderBasic(context, EsriWorldTransportationSource)
        TilesOverlay(provider, context).apply {
            loadingBackgroundColor = android.graphics.Color.TRANSPARENT
            loadingLineColor = android.graphics.Color.TRANSPARENT
        }
    }
    val cartoLocalLabelsOverlay = remember(context) {
        val provider = MapTileProviderBasic(context, CartoVoyagerLabelsSource)
        TilesOverlay(provider, context).apply {
            loadingBackgroundColor = android.graphics.Color.TRANSPARENT
            loadingLineColor = android.graphics.Color.TRANSPARENT
        }
    }

    val mapView = remember(context) {
        MapView(context).apply {
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
            isFlingEnabled = true
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = MIN_MAP_ZOOM
            maxZoomLevel = MAX_MAP_FORCE_ZOOM
            controller.setZoom(state.cameraZoom.toDouble())
            controller.setCenter(OsmGeoPoint(state.cameraLat, state.cameraLng))

            addMapListener(object : MapListener {
                override fun onScroll(event: ScrollEvent?): Boolean {
                    projectionTick++
                    val center = mapCenter
                    latestOnCameraIdle(center.latitude, center.longitude, zoomLevelDouble.toFloat())
                    return false
                }

                override fun onZoom(event: ZoomEvent?): Boolean {
                    projectionTick++
                    val center = mapCenter
                    latestOnCameraIdle(center.latitude, center.longitude, zoomLevelDouble.toFloat())
                    return false
                }
            })
        }
    }

    val myLocationOverlay = remember(mapView, context) {
        MyLocationNewOverlay(GpsMyLocationProvider(context), mapView)
    }

    val tapEventsOverlay = remember {
        MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: OsmGeoPoint): Boolean {
                if (latestIsMarkEnabled && !latestIsOverlayEditing) {
                    latestOnAddPoint(GeoPoint(p.latitude, p.longitude))
                    return true
                }
                return false
            }

            override fun longPressHelper(p: OsmGeoPoint): Boolean = false
        })
    }

    val overlayBitmaps = remember { mutableStateMapOf<String, Bitmap>() }
    val geoImageOverlayCache = remember { mutableMapOf<String, GeoImageOverlay>() }

    LaunchedEffect(state.groundOverlays) {
        val currentIds = state.groundOverlays.map { it.id }.toSet()
        overlayBitmaps.keys.filter { it !in currentIds }.forEach { removedId ->
            overlayBitmaps.remove(removedId)
        }
        geoImageOverlayCache.keys.filter { it !in currentIds }.forEach { removedId ->
            geoImageOverlayCache.remove(removedId)
        }
        state.groundOverlays.forEach { ov ->
            if (!overlayBitmaps.containsKey(ov.id)) {
                val bmp = overlayStorage.loadOverlayBitmap(ov.imagePath)
                if (bmp != null) {
                    overlayBitmaps[ov.id] = bmp
                }
            }
        }
    }

    // Manage MapView lifecycle cleanly
    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            myLocationOverlay.disableMyLocation()
            mapView.onDetach()
        }
    }

    // Switch free Street (OSM) vs Satellite (Esri World Imagery + Labels)
    LaunchedEffect(mapLayerType) {
        when (mapLayerType) {
            MapLayerType.STANDARD -> {
                mapView.setTileSource(TileSourceFactory.MAPNIK)
            }
            MapLayerType.SATELLITE -> {
                mapView.setTileSource(EsriWorldImagerySource)
            }
        }
        mapView.minZoomLevel = MIN_MAP_ZOOM
        mapView.maxZoomLevel = MAX_MAP_FORCE_ZOOM
        mapView.invalidate()
    }

    // Enable or disable MyLocation dot overlay when location permission changes
    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            myLocationOverlay.enableMyLocation()
        } else {
            myLocationOverlay.disableMyLocation()
        }
    }

    // Synchronize camera movement requests (Search, My Location, Restore Log)
    LaunchedEffect(state.cameraMoveTrigger) {
        if (state.cameraMoveTrigger > 0) {
            mapView.controller.animateTo(
                OsmGeoPoint(state.cameraLat, state.cameraLng),
                state.cameraZoom.toDouble(),
                500L,
            )
            projectionTick++
        }
    }

    // Rebuild OSMDroid vector & ground overlays when geometry, overlays, or tile mode changes (skip full rebuild mid-drag)
    LaunchedEffect(
        state.savedLayers,
        state.activePoints,
        state.highlightedLayerId,
        state.groundOverlays,
        state.activeOverlayId,
        state.isOverlayAdjustOpen,
        state.kmlPlacemarks,
        overlayBitmaps.size,
        mapLayerType,
        showHybridRoads,
        hasLocationPermission,
        isDraggingMarker,
    ) {
        if (isDraggingMarker || geoImageOverlayCache.values.any { it.isActivelyDragging() }) {
            return@LaunchedEffect
        }

        val overlays = mapView.overlays
        overlays.clear()

        if (mapLayerType == MapLayerType.SATELLITE) {
            if (showHybridRoads) {
                overlays.add(satelliteTransportationOverlay)
                overlays.add(cartoLocalLabelsOverlay)
            } else {
                overlays.add(satelliteLabelsOverlay)
            }
        }
        overlays.add(tapEventsOverlay)

        // Ground Image Overlays (JPG / Mouza / KMZ GroundOverlays)
        state.groundOverlays.forEach { ov ->
            val geoOverlay = geoImageOverlayCache.getOrPut(ov.id) {
                GeoImageOverlay(
                    context = context,
                    initialModel = ov,
                    onTransformPreview = { updated -> latestOnUpdateOverlay(updated, false) },
                    onTransformCommit = { updated -> latestOnUpdateOverlay(updated, true) },
                )
            }
            geoOverlay.overlayModel = ov
            geoOverlay.bitmap = overlayBitmaps[ov.id]
            geoOverlay.isInteractiveEdit = (ov.id == state.activeOverlayId) && state.isOverlayAdjustOpen && !ov.isLocked
            overlays.add(geoOverlay)
        }

        // Imported KML / KMZ Placemarks
        state.kmlPlacemarks.forEach { pm ->
            val osmPts = pm.points.map { OsmGeoPoint(it.a, it.b) }
            val pmColor = runCatching { Color(android.graphics.Color.parseColor(pm.colorHex)) }
                .getOrDefault(CyanAccent)
            when (pm.geometryType) {
                KmlGeometryType.POLYGON -> if (osmPts.size >= 3) {
                    overlays.add(
                        OsmPolygon(mapView).apply {
                            points = osmPts
                            fillPaint.color = pmColor.copy(alpha = 0.16f).toArgb()
                            outlinePaint.color = pmColor.toArgb()
                            outlinePaint.strokeWidth = 4f
                            title = pm.name
                        }
                    )
                }
                KmlGeometryType.POLYLINE -> if (osmPts.size >= 2) {
                    overlays.add(
                        OsmPolyline(mapView).apply {
                            setPoints(osmPts)
                            outlinePaint.color = pmColor.toArgb()
                            outlinePaint.strokeWidth = 4.5f
                            title = pm.name
                        }
                    )
                }
                KmlGeometryType.POINT -> if (osmPts.isNotEmpty()) {
                    overlays.add(
                        OsmMarker(mapView).apply {
                            position = osmPts.first()
                            title = pm.name
                            setAnchor(OsmMarker.ANCHOR_CENTER, OsmMarker.ANCHOR_CENTER)
                        }
                    )
                }
            }
        }

        // Saved Layers
        state.savedLayers.forEach { layer ->
            val osmPts = layer.points.map { OsmGeoPoint(it.a, it.b) }
            val layerColor = runCatching {
                Color(android.graphics.Color.parseColor(layer.colorHex))
            }.getOrDefault(IndigoPrimary)
            val isHighlighted = layer.id == state.highlightedLayerId

            if (osmPts.size >= 3) {
                val polygon = OsmPolygon(mapView).apply {
                    points = osmPts
                    fillPaint.color = layerColor.copy(alpha = if (isHighlighted) 0.36f else 0.18f).toArgb()
                    outlinePaint.color = layerColor.toArgb()
                    outlinePaint.strokeWidth = if (isHighlighted) 8f else 4.5f
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                    setOnClickListener { _, _, _ ->
                        latestOnSelectLayer(layer.id)
                        true
                    }
                }
                overlays.add(polygon)
            } else if (osmPts.size == 2) {
                val polyline = OsmPolyline(mapView).apply {
                    setPoints(osmPts)
                    outlinePaint.color = layerColor.toArgb()
                    outlinePaint.strokeWidth = 5f
                }
                overlays.add(polyline)
            }
        }

        // Active Polygon / Polyline
        val activeOsmPts = state.activePoints.map { OsmGeoPoint(it.latitude, it.longitude) }
        val activePolygonOverlay: OsmPolygon? = if (activeOsmPts.size >= 3) {
            OsmPolygon(mapView).apply {
                points = activeOsmPts
                fillPaint.color = IndigoPrimary.copy(alpha = 0.25f).toArgb()
                outlinePaint.color = IndigoPrimary.toArgb()
                outlinePaint.strokeWidth = 6f
                outlinePaint.strokeCap = Paint.Cap.ROUND
                outlinePaint.strokeJoin = Paint.Join.ROUND
            }.also { overlays.add(it) }
        } else {
            null
        }

        val activePolylineOverlay: OsmPolyline? = if (activeOsmPts.size == 2) {
            OsmPolyline(mapView).apply {
                setPoints(activeOsmPts)
                outlinePaint.color = IndigoPrimary.toArgb()
                outlinePaint.strokeWidth = 6f
                outlinePaint.strokeCap = Paint.Cap.ROUND
            }.also { overlays.add(it) }
        } else {
            null
        }

        // Draggable Corner Markers
        val activeMarkers = mutableListOf<OsmMarker>()
        state.activePoints.forEachIndexed { index, pt ->
            val marker = OsmMarker(mapView).apply {
                position = OsmGeoPoint(pt.latitude, pt.longitude)
                setAnchor(OsmMarker.ANCHOR_CENTER, OsmMarker.ANCHOR_CENTER)
                isDraggable = true
                title = "Corner ${index + 1}"
                icon = pinDrawable
                setOnMarkerDragListener(object : OsmMarker.OnMarkerDragListener {
                    override fun onMarkerDragStart(marker: OsmMarker) {
                        isDraggingMarker = true
                    }

                    override fun onMarkerDrag(marker: OsmMarker) {
                        val pos = marker.position
                        val updatedPts = activeMarkers.map { it.position }
                        activePolygonOverlay?.points = updatedPts
                        activePolylineOverlay?.setPoints(updatedPts)
                        latestOnMovePoint(index, GeoPoint(pos.latitude, pos.longitude))
                        projectionTick++
                        mapView.invalidate()
                    }

                    override fun onMarkerDragEnd(marker: OsmMarker) {
                        val pos = marker.position
                        latestOnMovePoint(index, GeoPoint(pos.latitude, pos.longitude))
                        isDraggingMarker = false
                        projectionTick++
                    }
                })
            }
            activeMarkers.add(marker)
            overlays.add(marker)
        }

        if (hasLocationPermission) {
            overlays.add(myLocationOverlay)
        }

        mapView.invalidate()
        projectionTick++
    }

    fun performGeocodeSearch() {
        val query = state.searchQuery.trim()
        if (query.isBlank()) return
        onSetSearching(true)
        scope.launch {
            val resultLatLng = geocodeAddress(context, query)
            onSetSearching(false)
            if (resultLatLng != null) {
                onMoveCamera(resultLatLng.latitude, resultLatLng.longitude, 18f)
            } else {
                onMessage("Location not found for \"$query\"")
            }
        }
    }

    var showLayersSheet by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showOverlaySheet by remember { mutableStateOf(false) }
    var showAddDaagDialog by remember { mutableStateOf(false) }

    val customUnits = remember(allAreaUnits) { allAreaUnits.filter { it.isCustom } }
    val activeAreaUnit = remember(state.selectedAreaUnitId, customUnits) {
        UnitRegistry.findAreaUnit(state.selectedAreaUnitId, customUnits)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
        )

        // Screen-projected midpoint edge distance badges (xx.x ft)
        val currentTick = projectionTick
        val projection = mapView.projection
        if (currentTick >= 0 && projection != null && mapView.width > 0 && mapView.height > 0) {
            val reusablePoint = remember { Point() }
            val activeDistances = GeoMath.segmentDistancesMeters(state.activePoints)
            activeDistances.forEachIndexed { idx, meters ->
                val p1 = state.activePoints[idx]
                val p2 = state.activePoints[(idx + 1) % state.activePoints.size]
                val mid = GeoMath.midpoint(p1, p2)
                projection.toPixels(OsmGeoPoint(mid.latitude, mid.longitude), reusablePoint)
                EdgeDistanceBadge(
                    midpoint = Offset(reusablePoint.x.toFloat(), reusablePoint.y.toFloat()),
                    text = "${UnitRegistry.formatValue(meters / UnitRegistry.METERS_PER_FOOT, 1)} ft",
                    textColor = labelColor.color,
                )
            }

            state.savedLayers.filter { it.id == state.highlightedLayerId }.forEach { layer ->
                val pts = layer.points.map { GeoPoint(it.a, it.b) }
                val dists = GeoMath.segmentDistancesMeters(pts)
                dists.forEachIndexed { idx, meters ->
                    val p1 = pts[idx]
                    val p2 = pts[(idx + 1) % pts.size]
                    val mid = GeoMath.midpoint(p1, p2)
                    projection.toPixels(OsmGeoPoint(mid.latitude, mid.longitude), reusablePoint)
                    EdgeDistanceBadge(
                        midpoint = Offset(reusablePoint.x.toFloat(), reusablePoint.y.toFloat()),
                        text = "${UnitRegistry.formatValue(meters / UnitRegistry.METERS_PER_FOOT, 1)} ft",
                        textColor = labelColor.color,
                    )
                }
            }

            // Daag / Plot Number Badges at Polygon Centroids
            state.savedLayers.forEach { layer ->
                val centroid = GeoOverlayMath.polygonCentroid(layer.points)
                if (centroid != null && layer.points.size >= 3) {
                    projection.toPixels(OsmGeoPoint(centroid.a, centroid.b), reusablePoint)
                    val areaText = UnitRegistry.formatCompact(
                        UnitRegistry.convertAreaFromSqMeters(layer.areaSqMeters, activeAreaUnit)
                    )
                    PolygonLabelBadge(
                        center = Offset(reusablePoint.x.toFloat(), reusablePoint.y.toFloat()),
                        text = "${layer.shortBadgeLabel()} • $areaText ${activeAreaUnit.symbol}",
                        isHighlighted = layer.id == state.highlightedLayerId,
                    )
                }
            }
        }

        // Top Floating 2-Tier HUD + Search Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            FloatingMeasurementHud(
                isMapMode = true,
                totalAreaSqMeters = state.totalAreaSqMeters,
                totalPerimeterMeters = state.totalPerimeterMeters,
                allAreaUnits = allAreaUnits,
                selectedAreaUnitId = state.selectedAreaUnitId,
                selectedSecondaryUnitId = state.selectedSecondaryUnitId,
                isMarkEnabled = state.isMarkEnabled,
                isSecondaryToolActive = state.isSearchOpen,
                layerCount = state.layerCount,
                canUndo = state.activePoints.isNotEmpty(),
                canClear = state.activePoints.isNotEmpty() || state.savedLayers.isNotEmpty(),
                onSelectAreaUnit = onSelectAreaUnit,
                onSelectSecondaryUnit = onSelectSecondaryUnit,
                onToggleMark = onToggleMark,
                onSecondaryToolClick = onToggleSearch,
                onSaveClick = { showSaveDialog = true },
                onLayersClick = { showLayersSheet = true },
                onAddLayerClick = {
                    if (state.activePoints.size >= 3) {
                        showAddDaagDialog = true
                    } else {
                        onAddLayer("", "")
                    }
                },
                onUndoClick = onUndo,
                onClearClick = onClear,
            )

            AnimatedVisibility(visible = state.isSearchOpen) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceWhite,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Search village, city, or address...") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.isSearching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = IndigoPrimary,
                                )
                            } else {
                                IconButton(onClick = { performGeocodeSearch() }) {
                                    Icon(Icons.Rounded.Search, contentDescription = "Go")
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { performGeocodeSearch() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = SurfaceWhite,
                            unfocusedContainerColor = SurfaceWhite,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("map_search_input"),
                    )
                }
            }
        }

        // Bottom Controls Row + Expandable Overlay Adjust Card (never overlap each other)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                // Bottom-Left Attribution + Quick Overlay Adjust Pill
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    val activeOv = state.activeOverlay
                    if (activeOv != null && !state.isOverlayAdjustOpen) {
                        Surface(
                            onClick = { onSetOverlayAdjustOpen(true) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (activeOv.isLocked) EmeraldSoft else IndigoSoft,
                            border = BorderStroke(
                                1.dp,
                                if (activeOv.isLocked) EmeraldSuccess else IndigoPrimary,
                            ),
                            shadowElevation = 4.dp,
                            modifier = Modifier.testTag("reopen_overlay_adjust"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Adjust overlay",
                                    tint = if (activeOv.isLocked) EmeraldSuccess else IndigoPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (activeOv.isLocked) "Overlay Locked" else "Adjust Overlay",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = SlateInk900,
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            runCatching {
                                val gmmIntent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("geo:${state.cameraLat},${state.cameraLng}?z=${state.cameraZoom.roundToInt()}&q=${state.cameraLat},${state.cameraLng}"),
                                )
                                context.startActivity(gmmIntent)
                            }.onFailure {
                                onMessage("No maps app found to open location")
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = SurfaceWhite.copy(alpha = 0.9f),
                        border = BorderStroke(0.5.dp, SlateBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open in Google Maps",
                                tint = IndigoPrimary,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Open in Google Maps",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = IndigoPrimary,
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SurfaceWhite.copy(alpha = 0.88f),
                        border = BorderStroke(0.5.dp, SlateBorder),
                    ) {
                        Text(
                            text = when {
                                mapLayerType == MapLayerType.SATELLITE && showHybridRoads ->
                                    "© Esri + OSM Hybrid"
                                mapLayerType == MapLayerType.SATELLITE ->
                                    "© Esri World Imagery"
                                else ->
                                    "© OpenStreetMap"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateInk600,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                // Right-Side Map Controls: Overlay, Layer Switcher, My Location GPS, Zoom +/-
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Surface(
                        onClick = { showOverlaySheet = true },
                        shape = RoundedCornerShape(12.dp),
                        color = if (state.groundOverlays.isNotEmpty() || state.kmlPlacemarks.isNotEmpty()) IndigoSoft else SurfaceWhite,
                        border = BorderStroke(
                            1.dp,
                            if (state.groundOverlays.isNotEmpty() || state.kmlPlacemarks.isNotEmpty()) IndigoPrimary else SlateBorder,
                        ),
                        shadowElevation = 4.dp,
                        modifier = Modifier.testTag("map_overlay_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "Map overlays and KML/KMZ",
                                tint = IndigoPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            val overlayCount = state.groundOverlays.size + if (state.kmlPlacemarks.isNotEmpty()) 1 else 0
                            Text(
                                text = if (overlayCount > 0) "Overlay ($overlayCount)" else "Overlay",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = SlateInk900,
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            if (mapLayerType == MapLayerType.SATELLITE && showHybridRoads) {
                                showHybridRoads = false
                            } else if (mapLayerType == MapLayerType.SATELLITE) {
                                showHybridRoads = true
                                onToggleMapType()
                            } else {
                                showHybridRoads = true
                                onToggleMapType()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceWhite,
                        border = BorderStroke(1.dp, SlateBorder),
                        shadowElevation = 4.dp,
                        modifier = Modifier.testTag("map_layer_switch"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = "Switch map style",
                                tint = IndigoPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            val styleLabel = when {
                                mapLayerType == MapLayerType.SATELLITE && showHybridRoads -> "Hybrid"
                                mapLayerType == MapLayerType.SATELLITE -> "Satellite"
                                else -> "Street"
                            }
                            Text(
                                text = styleLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = SlateInk900,
                            )
                        }
                    }

                    FilledTonalIconButton(
                        onClick = {
                            if (hasLocationPermission) {
                                moveToCurrentLocation()
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    )
                                )
                            }
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = SurfaceWhite,
                            contentColor = IndigoPrimary,
                        ),
                        modifier = Modifier.testTag("map_my_location"),
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = "My location")
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (state.cameraZoom > 19f) IndigoSoft else SurfaceWhite,
                        border = BorderStroke(1.dp, if (state.cameraZoom > 19f) IndigoPrimary else SlateBorder),
                        shadowElevation = 2.dp,
                    ) {
                        Text(
                            text = if (state.cameraZoom > 19f) {
                                "Force Z${UnitRegistry.formatValue(state.cameraZoom.toDouble(), 1)}"
                            } else {
                                "Z${UnitRegistry.formatValue(state.cameraZoom.toDouble(), 1)}"
                            },
                            style = TabularReadoutStyle.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (state.cameraZoom > 19f) IndigoPrimary else SlateInk600,
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }

                    FilledTonalIconButton(
                        onClick = {
                            val target = (mapView.zoomLevelDouble + 1.0).coerceAtMost(MAX_MAP_FORCE_ZOOM)
                            mapView.controller.zoomTo(target, 200L)
                            projectionTick++
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = SurfaceWhite,
                            contentColor = SlateInk900,
                        ),
                        modifier = Modifier.testTag("map_zoom_in"),
                    ) {
                        Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in")
                    }

                    FilledTonalIconButton(
                        onClick = {
                            val target = (mapView.zoomLevelDouble - 1.0).coerceAtLeast(MIN_MAP_ZOOM)
                            mapView.controller.zoomTo(target, 200L)
                            projectionTick++
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = SurfaceWhite,
                            contentColor = SlateInk900,
                        ),
                        modifier = Modifier.testTag("map_zoom_out"),
                    ) {
                        Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out")
                    }
                }
            }

            AnimatedVisibility(visible = state.activeOverlay != null && state.isOverlayAdjustOpen) {
                state.activeOverlay?.let { ov ->
                    MapOverlayAdjustCard(
                        overlay = ov,
                        onOpacityChange = { alpha, persist ->
                            onUpdateOverlayTransform(ov.copy(opacity = alpha), persist)
                        },
                        onRotationChange = { deg, persist ->
                            onUpdateOverlayTransform(ov.copy(rotationDeg = deg), persist)
                        },
                        onToggleAspectLock = {
                            onUpdateOverlayTransform(ov.copy(aspectLocked = !ov.aspectLocked), true)
                        },
                        onToggleVisibility = {
                            onUpdateOverlayTransform(ov.copy(isVisible = !ov.isVisible), true)
                        },
                        onToggleLock = { onToggleOverlayLock(ov.id) },
                        onScaleBy = onScaleOverlayBy,
                        onFitToView = onFitOverlayToView,
                        onExportKmz = { onExportKmz { shareExportedKmzFile(it) } },
                        onClosePanel = { onSetOverlayAdjustOpen(false) },
                    )
                }
            }
        }
    }

    if (showLayersSheet) {
        LayersSheet(
            isMapMode = true,
            savedLayers = state.savedLayers,
            activeAreaSqMeters = state.activeAreaSqMeters,
            activePerimeterMeters = state.activePerimeterMeters,
            activePointCount = state.activePoints.size,
            pixelsPerFoot = 0.0,
            highlightedLayerId = state.highlightedLayerId,
            areaUnit = activeAreaUnit,
            onSelectLayer = onSelectLayer,
            onDeleteLayer = onDeleteLayer,
            onAddCurrentAsLayer = {
                showLayersSheet = false
                if (state.activePoints.size >= 3) {
                    showAddDaagDialog = true
                } else {
                    onAddLayer("", "")
                }
            },
            onDismiss = { showLayersSheet = false },
            onEditLayer = { layer, daag, name -> onEditLayer(layer.id, daag, name) },
        )
    }

    if (showAddDaagDialog) {
        DaagLayerDialog(
            title = "Add Daag / Plot Layer",
            initialName = "Plot ${state.savedLayers.size + 1}",
            onConfirm = { daag, name ->
                showAddDaagDialog = false
                onAddLayer(daag, name)
            },
            onDismiss = { showAddDaagDialog = false },
        )
    }

    if (showOverlaySheet) {
        MapOverlayManagerSheet(
            groundOverlays = state.groundOverlays,
            activeOverlayId = state.activeOverlayId,
            kmlPlacemarks = state.kmlPlacemarks,
            galleryMaps = galleryMaps,
            hasMeasuredPlots = state.savedLayers.isNotEmpty() || state.activePoints.size >= 3,
            onPickImageOverlay = {
                imageOverlayPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickKmlKmz = {
                kmlKmzPicker.launch(
                    arrayOf(
                        "application/vnd.google-earth.kml+xml",
                        "application/vnd.google-earth.kmz",
                        "application/zip",
                        "text/xml",
                        "*/*",
                    )
                )
            },
            onOverlayGalleryMap = onOverlayGalleryMap,
            onSelectOverlay = onSelectOverlay,
            onToggleOverlayLock = onToggleOverlayLock,
            onRemoveOverlay = onRemoveOverlay,
            onConvertKmlToDaagLayers = onConvertKmlToDaagLayers,
            onClearKmlPlacemarks = onClearKmlPlacemarks,
            onExportKmz = { onExportKmz { shareExportedKmzFile(it) } },
            onDismiss = { showOverlaySheet = false },
        )
    }

    if (showSaveDialog) {
        SaveMeasurementDialog(
            defaultTitle = "GPS Plot Survey",
            onConfirm = { title ->
                showSaveDialog = false
                onSaveMeasurement(title)
            },
            onDismiss = { showSaveDialog = false },
        )
    }
}

private fun createCornerPinDrawable(context: Context): Drawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (22f * density).roundToInt()
    val strokePx = (3f * density).roundToInt()
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setSize(sizePx, sizePx)
        setColor(IndigoPrimary.toArgb())
        setStroke(strokePx, android.graphics.Color.WHITE)
    }
}

private suspend fun geocodeAddress(context: Context, query: String): GeoPoint? {
    // 1. Try Android platform Geocoder if available
    if (Geocoder.isPresent()) {
        val geocoder = Geocoder(context, Locale.getDefault())
        val platformResult: GeoPoint? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocationName(query, 1) { addresses ->
                    val first = addresses.firstOrNull()
                    if (cont.isActive) {
                        cont.resume(first?.let { GeoPoint(it.latitude, it.longitude) })
                    }
                }
            }
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocationName(query, 1)?.firstOrNull()?.let {
                        GeoPoint(it.latitude, it.longitude)
                    }
                }.getOrNull()
            }
        }
        if (platformResult != null) return platformResult
    }

    // 2. Fallback to free OpenStreetMap Nominatim Geocoder
    return withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = URL("https://nominatim.openstreetmap.org/search?format=json&limit=1&q=$encoded")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "EasyArea/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val arr = JSONArray(body)
                    if (arr.length() > 0) {
                        val obj = arr.getJSONObject(0)
                        GeoPoint(obj.getDouble("lat"), obj.getDouble("lon"))
                    } else {
                        null
                    }
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
