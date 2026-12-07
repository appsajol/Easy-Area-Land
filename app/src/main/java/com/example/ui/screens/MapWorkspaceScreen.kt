package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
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
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.GnssFixInfo
import com.example.data.KmlGeometryType
import com.example.data.LabelColorOption
import com.example.data.MapGroundOverlayModel
import com.example.data.MapLayerType
import com.example.data.MeasurementMode
import com.example.data.MeasurementPoint
import com.example.data.PolygonLayer
import com.example.data.UserMapModel
import com.example.data.WalkMeasureConfig
import com.example.data.bluetooth.BluetoothNmeaClient
import com.example.data.bluetooth.BtStreamEvent
import com.example.data.local.MapOverlayStorage
import com.example.domain.AreaUnit
import com.example.domain.GeoMath
import com.example.domain.GeoOverlayMath
import com.example.domain.GeoPoint
import com.example.domain.SplitGeoPart
import com.example.domain.SurveyFileCodec
import com.example.domain.UnitRegistry
import com.example.ui.MapSessionState
import com.example.ui.components.ExportReportSheet
import com.example.ui.components.FloatingMeasurementHud
import com.example.ui.components.GeoImageOverlay
import com.example.ui.components.LayersSheet
import com.example.ui.components.LocalInWindowPicker
import com.example.ui.components.MapOverlayAdjustCard
import com.example.ui.components.PickerOption
import com.example.ui.components.MapOverlayManagerSheet
import com.example.ui.components.OcrScannerSheet
import com.example.ui.components.OfflineMapManagerSheet
import com.example.ui.components.PinEditOverlay
import com.example.ui.components.PlotSplitSheet
import com.example.ui.components.SaveMeasurementDialog
import com.example.ui.components.WalkGnssPanel
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateInk600
import com.example.ui.theme.SlateInk900
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TabularReadoutStyle
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
import org.osmdroid.views.overlay.gestures.RotationGestureOverlay
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs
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

private val EsriTransportationSource: OnlineTileSourceBase = object : OnlineTileSourceBase(
    "EsriWorldTransportation",
    1,
    19,
    256,
    "",
    arrayOf("https://services.arcgisonline.com/ArcGIS/rest/services/Reference/World_Transportation/MapServer/tile/"),
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return "${baseUrl}$z/$y/$x"
    }
}

private val CartoVoyagerSource: OnlineTileSourceBase = object : OnlineTileSourceBase(
    "CartoVoyager",
    1,
    19,
    256,
    ".png",
    arrayOf(
        "https://a.basemaps.cartocdn.com/rastertiles/voyager/",
        "https://b.basemaps.cartocdn.com/rastertiles/voyager/",
        "https://c.basemaps.cartocdn.com/rastertiles/voyager/",
    ),
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return "${baseUrl}$z/$x/$y.png"
    }
}

private val OpenTopoMapSource: OnlineTileSourceBase = object : OnlineTileSourceBase(
    "OpenTopoMap",
    1,
    17,
    256,
    ".png",
    arrayOf(
        "https://a.tile.opentopomap.org/",
        "https://b.tile.opentopomap.org/",
        "https://c.tile.opentopomap.org/",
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
    onSelectMapType: (MapLayerType) -> Unit,
    onAddPoint: (GeoPoint) -> Unit,
    onMovePoint: (Int, GeoPoint) -> Unit,
    onInsertPoint: (Int, GeoPoint) -> Unit,
    onRemovePoint: (Int) -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onAddLayer: () -> Unit,
    onEditLayer: (PolygonLayer, String, String) -> Unit,
    onSelectLayer: (String) -> Unit,
    onDeleteLayer: (String) -> Unit,
    onEditLayerPins: (String) -> Unit,
    onApplySplitParts: (List<SplitGeoPart>) -> Unit,
    onImportGeoLayers: (List<PolygonLayer>) -> Unit,
    onSaveMeasurement: (String) -> Unit,
    onImportImageOverlay: (Uri, String?) -> Unit,
    onImportKmlKmz: (Uri) -> Unit,
    onOverlayGalleryMap: (UserMapModel) -> Unit,
    onSelectOverlay: (String) -> Unit,
    onUpdateOverlayTransform: (MapGroundOverlayModel, Boolean) -> Unit,
    onToggleOverlayLock: (String) -> Unit,
    onSetOverlayAdjustOpen: (Boolean) -> Unit,
    onFitOverlayToView: (Double, Double, Double, Double) -> Unit,
    onScaleOverlayBy: (Double) -> Unit,
    onRemoveOverlay: (String) -> Unit,
    onConvertKmlToDaagLayers: () -> Unit,
    onClearKmlPlacemarks: () -> Unit,
    onExportKmz: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val inWindowPicker = LocalInWindowPicker.current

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

    val latestIsMarkEnabled by rememberUpdatedState(state.isMarkEnabled)
    val latestOnAddPoint by rememberUpdatedState(onAddPoint)
    val latestOnMovePoint by rememberUpdatedState(onMovePoint)
    val latestOnInsertPoint by rememberUpdatedState(onInsertPoint)
    val latestOnRemovePoint by rememberUpdatedState(onRemovePoint)
    val latestOnSelectLayer by rememberUpdatedState(onSelectLayer)
    val latestOnCameraIdle by rememberUpdatedState(onCameraIdle)
    val latestOnUpdateOverlayTransform by rememberUpdatedState(onUpdateOverlayTransform)

    var projectionTick by remember { mutableIntStateOf(0) }
    var isDraggingMarker by remember { mutableStateOf(false) }
    var selectedPinIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(state.activePoints.size) {
        val sel = selectedPinIndex
        if (sel != null && sel !in state.activePoints.indices) {
            selectedPinIndex = state.activePoints.indices.lastOrNull()
        }
    }

    val overlayBitmaps = remember { mutableStateMapOf<String, Bitmap>() }
    val geoOverlayInstances = remember { mutableMapOf<String, GeoImageOverlay>() }

    LaunchedEffect(state.groundOverlays) {
        val activeIds = state.groundOverlays.map { it.id }.toSet()
        overlayBitmaps.keys.toList().filter { it !in activeIds }.forEach { overlayBitmaps.remove(it) }
        geoOverlayInstances.keys.toList().filter { it !in activeIds }.forEach { geoOverlayInstances.remove(it) }
        state.groundOverlays.forEach { ov ->
            if (!overlayBitmaps.containsKey(ov.id)) {
                overlayStorage.loadOverlayBitmap(ov.imagePath)?.let { bmp ->
                    overlayBitmaps[ov.id] = bmp
                }
            }
        }
    }

    val pinDrawable = remember(context) { createCornerPinDrawable(context) }
    val activeGeometryHolder = remember {
        object {
            var polygon: OsmPolygon? = null
            var polyline: OsmPolyline? = null
        }
    }
    val pinEditOverlay = remember(context) {
        PinEditOverlay(
            context = context,
            onMovePoint = { idx, geo ->
                latestOnMovePoint(idx, geo)
                projectionTick++
            },
            onInsertPoint = { idx, geo ->
                latestOnInsertPoint(idx, geo)
                projectionTick++
            },
            onDeletePoint = { idx ->
                latestOnRemovePoint(idx)
                projectionTick++
            },
            onSelectPin = { idx ->
                selectedPinIndex = idx
            },
            onDragStateChanged = { dragging ->
                isDraggingMarker = dragging
            },
            onRequestPolygonRedraw = { pts ->
                val osmPts = pts.map { OsmGeoPoint(it.latitude, it.longitude) }
                if (osmPts.size >= 3) {
                    val poly = activeGeometryHolder.polygon
                    if (poly != null) {
                        poly.points = osmPts
                    } else {
                        activeGeometryHolder.polyline?.setPoints(osmPts + osmPts.first())
                    }
                } else if (osmPts.size == 2) {
                    activeGeometryHolder.polyline?.setPoints(osmPts)
                }
            },
        )
    }
    val satelliteLabelsOverlay = remember(context) {
        val provider = MapTileProviderBasic(context, EsriReferenceLabelsSource)
        TilesOverlay(provider, context).apply {
            loadingBackgroundColor = android.graphics.Color.TRANSPARENT
            loadingLineColor = android.graphics.Color.TRANSPARENT
        }
    }
    val esriTransportOverlay = remember(context) {
        val provider = MapTileProviderBasic(context, EsriTransportationSource)
        TilesOverlay(provider, context).apply {
            loadingBackgroundColor = android.graphics.Color.TRANSPARENT
            loadingLineColor = android.graphics.Color.TRANSPARENT
        }
    }

    var mapOrientationDeg by remember { mutableFloatStateOf(0f) }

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
                    mapOrientationDeg = mapOrientation
                    val center = mapCenter
                    latestOnCameraIdle(center.latitude, center.longitude, zoomLevelDouble.toFloat())
                    return false
                }

                override fun onZoom(event: ZoomEvent?): Boolean {
                    projectionTick++
                    mapOrientationDeg = mapOrientation
                    val center = mapCenter
                    latestOnCameraIdle(center.latitude, center.longitude, zoomLevelDouble.toFloat())
                    return false
                }
            })
        }
    }

    val rotationGestureOverlay = remember(mapView) {
        RotationGestureOverlay(mapView).apply { isEnabled = true }
    }

    val myLocationOverlay = remember(mapView, context) {
        MyLocationNewOverlay(GpsMyLocationProvider(context), mapView)
    }

    val tapEventsOverlay = remember {
        MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: OsmGeoPoint): Boolean {
                if (latestIsMarkEnabled) {
                    latestOnAddPoint(GeoPoint(p.latitude, p.longitude))
                    return true
                }
                return false
            }

            override fun longPressHelper(p: OsmGeoPoint): Boolean = false
        })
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

    // Switch across all 5 free GIS tile sources
    LaunchedEffect(mapLayerType) {
        when (mapLayerType) {
            MapLayerType.STANDARD -> mapView.setTileSource(TileSourceFactory.MAPNIK)
            MapLayerType.SATELLITE -> mapView.setTileSource(EsriWorldImagerySource)
            MapLayerType.ESRI_TRANSPORT -> mapView.setTileSource(EsriWorldImagerySource)
            MapLayerType.CARTO_VOYAGER -> mapView.setTileSource(CartoVoyagerSource)
            MapLayerType.OPEN_TOPO -> mapView.setTileSource(OpenTopoMapSource)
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

    // Rebuild OSMDroid vector & ground image overlays when geometry, layers, overlays, or tile mode changes (skip full rebuild mid-drag)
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
        hasLocationPermission,
        isDraggingMarker,
    ) {
        val anyOverlayDragging = geoOverlayInstances.values.any { it.isActivelyDragging() }
        if (isDraggingMarker || anyOverlayDragging) return@LaunchedEffect

        val overlays = mapView.overlays
        overlays.clear()

        when (mapLayerType) {
            MapLayerType.SATELLITE -> overlays.add(satelliteLabelsOverlay)
            MapLayerType.ESRI_TRANSPORT -> overlays.add(esriTransportOverlay)
            else -> Unit
        }
        overlays.add(rotationGestureOverlay)
        overlays.add(tapEventsOverlay)

        // Interactive Ground Overlays (JPG/PNG Mouza Maps & KMZ GroundOverlays)
        state.groundOverlays.forEach { ov ->
            val instance = geoOverlayInstances.getOrPut(ov.id) {
                GeoImageOverlay(
                    context = context,
                    initialModel = ov,
                    onTransformPreview = { updated ->
                        latestOnUpdateOverlayTransform(updated, false)
                    },
                    onTransformCommit = { updated ->
                        latestOnUpdateOverlayTransform(updated, true)
                    },
                )
            }
            instance.overlayModel = ov
            instance.bitmap = overlayBitmaps[ov.id]
            instance.isInteractiveEdit = (ov.id == state.activeOverlayId && state.isOverlayAdjustOpen && !ov.isLocked)
            overlays.add(instance)
        }

        // Imported KML/KMZ Vector Features (Polygons, Polylines, Points)
        state.kmlPlacemarks.forEach { pm ->
            val osmPts = pm.points.map { OsmGeoPoint(it.a, it.b) }
            val pmColor = runCatching {
                Color(android.graphics.Color.parseColor(pm.colorHex))
            }.getOrDefault(Color(0xFF0EA5E9))
            when (pm.geometryType) {
                KmlGeometryType.POLYGON -> if (osmPts.size >= 3) {
                    overlays.add(
                        OsmPolygon(mapView).apply {
                            points = osmPts
                            title = pm.name
                            fillPaint.color = pmColor.copy(alpha = 0.16f).toArgb()
                            outlinePaint.color = pmColor.toArgb()
                            outlinePaint.strokeWidth = 3.5f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                        }
                    )
                }
                KmlGeometryType.POLYLINE -> if (osmPts.size >= 2) {
                    overlays.add(
                        OsmPolyline(mapView).apply {
                            setPoints(osmPts)
                            title = pm.name
                            outlinePaint.color = pmColor.toArgb()
                            outlinePaint.strokeWidth = 4.5f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                        }
                    )
                }
                KmlGeometryType.POINT -> if (osmPts.isNotEmpty()) {
                    overlays.add(
                        OsmMarker(mapView).apply {
                            position = osmPts.first()
                            title = if (pm.daagNumber.isNotBlank()) "Daag ${pm.daagNumber}" else pm.name
                            setAnchor(OsmMarker.ANCHOR_CENTER, OsmMarker.ANCHOR_CENTER)
                            icon = pinDrawable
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

        activeGeometryHolder.polygon = activePolygonOverlay
        activeGeometryHolder.polyline = activePolylineOverlay

        // Interactive 1-finger Corner Pins & Edge Midpoint '+' Handles
        pinEditOverlay.updatePoints(state.activePoints, selectedPinIndex)
        overlays.add(pinEditOverlay)

        if (hasLocationPermission) {
            overlays.add(myLocationOverlay)
        }

        mapView.invalidate()
        projectionTick++
    }

    LaunchedEffect(selectedPinIndex, state.activePoints) {
        if (!pinEditOverlay.isActivelyDragging()) {
            pinEditOverlay.updatePoints(state.activePoints, selectedPinIndex)
            mapView.invalidate()
        }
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
    var saveDefaultTitle by remember { mutableStateOf("GPS Plot Survey") }
    var showWalkGnssPanel by remember { mutableStateOf(false) }
    var showSplitSheet by remember { mutableStateOf(false) }
    var showOfflineSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showOcrSheet by remember { mutableStateOf(false) }
    var showOverlayManagerSheet by remember { mutableStateOf(false) }

    var walkConfig by remember { mutableStateOf(WalkMeasureConfig()) }
    var latestGnssFix by remember { mutableStateOf<GnssFixInfo?>(null) }
    var isAveragingCorner by remember { mutableStateOf(false) }
    val averagingBuffer = remember { mutableStateListOf<GnssFixInfo>() }
    var btStreamJob by remember { mutableStateOf<Job?>(null) }

    val latestWalkConfig by rememberUpdatedState(walkConfig)
    val latestActivePoints by rememberUpdatedState(state.activePoints)

    fun processIncomingFix(fix: GnssFixInfo) {
        latestGnssFix = fix
        val cfg = latestWalkConfig
        if (isAveragingCorner) {
            averagingBuffer.add(fix)
            if (averagingBuffer.size >= 5) {
                val avgLat = averagingBuffer.map { it.latitude }.average()
                val avgLng = averagingBuffer.map { it.longitude }.average()
                averagingBuffer.clear()
                isAveragingCorner = false
                onAddPoint(GeoPoint(avgLat, avgLng))
                onMoveCamera(avgLat, avgLng, mapView.zoomLevelDouble.toFloat().coerceAtLeast(18.5f))
                onMessage("Averaged 5 GNSS fixes & pinned corner")
            }
            return
        }
        if (cfg.isWalking && cfg.autoDropEnabled && fix.accuracyMeters <= cfg.maxAccuracyMeters) {
            val pt = GeoPoint(fix.latitude, fix.longitude)
            val prev = latestActivePoints.lastOrNull()
            if (prev == null || GeoMath.haversineDistanceMeters(prev, pt) >= cfg.minStepMeters) {
                onAddPoint(pt)
            }
        }
    }

    // Stream FusedLocation updates while Walk panel or GNSS averaging is active
    DisposableEffect(context, hasLocationPermission, walkConfig.isWalking, showWalkGnssPanel, walkConfig.useExternalRtk, isAveragingCorner) {
        if (!hasLocationPermission || walkConfig.useExternalRtk || (!walkConfig.isWalking && !showWalkGnssPanel && !isAveragingCorner)) {
            onDispose { }
        } else {
            val fused = LocationServices.getFusedLocationProviderClient(context)
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1200L)
                .setMinUpdateIntervalMillis(800L)
                .build()
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    processIncomingFix(
                        GnssFixInfo(
                            latitude = loc.latitude,
                            longitude = loc.longitude,
                            accuracyMeters = loc.accuracy,
                            sourceLabel = "Phone GPS",
                            fixQualityLabel = if (loc.accuracy <= 6f) "High Accuracy" else "Standard GPS",
                            timestampMillis = loc.time,
                        )
                    )
                }
            }
            @SuppressLint("MissingPermission")
            fun startFused() {
                fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
            }
            startFused()
            onDispose {
                fused.removeLocationUpdates(callback)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { btStreamJob?.cancel() }
    }

    val gisImportLauncher = rememberLauncherForActivityResult(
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
                        .onSuccess { imported -> onImportGeoLayers(imported) }
                        .onFailure { onMessage(it.localizedMessage ?: "Failed to import GIS file") }
                }
            }
        }
    )

    val overlayImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                onImportImageOverlay(uri, null)
            }
        }
    )

    val kmlKmzPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                onImportKmlKmz(uri)
            }
        }
    )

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
        val density = LocalDensity.current
        val currentTick = projectionTick
        val projection = mapView.projection
        if (currentTick >= 0 && projection != null && mapView.width > 0 && mapView.height > 0) {
            val reusablePoint = remember { Point() }
            val activeLabelLiftPx = with(density) { 20.dp.toPx() }
            val activeDistances = GeoMath.segmentDistancesMeters(state.activePoints)
            activeDistances.forEachIndexed { idx, meters ->
                val p1 = state.activePoints[idx]
                val p2 = state.activePoints[(idx + 1) % state.activePoints.size]
                val mid = GeoMath.midpoint(p1, p2)
                projection.toPixels(OsmGeoPoint(mid.latitude, mid.longitude), reusablePoint)
                EdgeDistanceBadge(
                    midpoint = Offset(reusablePoint.x.toFloat(), reusablePoint.y.toFloat() - activeLabelLiftPx),
                    text = "${UnitRegistry.formatValue(meters / UnitRegistry.METERS_PER_FOOT, 1)} ft",
                    textColor = labelColor.color,
                )
            }

            state.savedLayers.filter { it.points.size >= 3 }.forEach { layer ->
                val centroid = GeoOverlayMath.polygonCentroid(layer.points)
                if (centroid != null) {
                    val badge = layer.shortBadgeLabel()
                    if (badge.isNotBlank()) {
                        projection.toPixels(OsmGeoPoint(centroid.a, centroid.b), reusablePoint)
                        EdgeDistanceBadge(
                            midpoint = Offset(reusablePoint.x.toFloat(), reusablePoint.y.toFloat()),
                            text = badge,
                            textColor = labelColor.color,
                        )
                    }
                }
            }

            state.kmlPlacemarks.filter { it.geometryType == KmlGeometryType.POLYGON && it.points.size >= 3 }.forEach { pm ->
                val centroid = GeoOverlayMath.polygonCentroid(pm.points)
                if (centroid != null) {
                    val label = if (pm.daagNumber.isNotBlank()) "Daag ${pm.daagNumber}" else pm.name
                    if (label.isNotBlank()) {
                        projection.toPixels(OsmGeoPoint(centroid.a, centroid.b), reusablePoint)
                        EdgeDistanceBadge(
                            midpoint = Offset(reusablePoint.x.toFloat(), reusablePoint.y.toFloat()),
                            text = label,
                            textColor = labelColor.color,
                        )
                    }
                }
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
        }

        // Top Floating 2-Tier HUD + Search Bar + Walk-GNSS Panel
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
                onSaveClick = {
                    saveDefaultTitle = "GPS Plot Survey"
                    showSaveDialog = true
                },
                onLayersClick = { showLayersSheet = true },
                onAddLayerClick = onAddLayer,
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

            AnimatedVisibility(visible = showWalkGnssPanel) {
                WalkGnssPanel(
                    config = walkConfig,
                    latestFix = latestGnssFix,
                    averagingProgress = averagingBuffer.size,
                    onToggleWalk = {
                        if (!hasLocationPermission && !walkConfig.useExternalRtk) {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                )
                            )
                        } else {
                            walkConfig = walkConfig.copy(isWalking = !walkConfig.isWalking)
                        }
                    },
                    onUpdateMaxAccuracy = { acc -> walkConfig = walkConfig.copy(maxAccuracyMeters = acc) },
                    onUpdateMinStep = { step -> walkConfig = walkConfig.copy(minStepMeters = step) },
                    onAverageCornerClick = {
                        if (!hasLocationPermission && !walkConfig.useExternalRtk) {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                )
                            )
                        } else {
                            averagingBuffer.clear()
                            isAveragingCorner = true
                        }
                    },
                    onConnectBtDevice = { dev ->
                        btStreamJob?.cancel()
                        walkConfig = walkConfig.copy(useExternalRtk = true, connectedDeviceName = dev.name)
                        btStreamJob = scope.launch {
                            BluetoothNmeaClient.streamNmeaFixes(context, dev.address).collect { evt ->
                                when (evt) {
                                    is BtStreamEvent.Connected -> onMessage("RTK-GNSS connected: ${evt.deviceName}")
                                    is BtStreamEvent.Fix -> processIncomingFix(
                                        GnssFixInfo(
                                            latitude = evt.fix.latitude,
                                            longitude = evt.fix.longitude,
                                            accuracyMeters = (evt.fix.hdop ?: 1f) * 0.5f,
                                            hdop = evt.fix.hdop,
                                            satellites = evt.fix.satellites,
                                            sourceLabel = dev.name,
                                            fixQualityLabel = evt.fix.fixQualityLabel,
                                        )
                                    )
                                    is BtStreamEvent.Error -> {
                                        onMessage(evt.message)
                                        walkConfig = walkConfig.copy(useExternalRtk = false, connectedDeviceName = null)
                                    }
                                    BtStreamEvent.Disconnected -> {
                                        walkConfig = walkConfig.copy(useExternalRtk = false, connectedDeviceName = null)
                                    }
                                }
                            }
                        }
                    },
                    onDisconnectBt = {
                        btStreamJob?.cancel()
                        btStreamJob = null
                        walkConfig = walkConfig.copy(useExternalRtk = false, connectedDeviceName = null)
                        onMessage("Disconnected external Bluetooth GNSS")
                    },
                    onMessage = onMessage,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            val activeOverlay = state.activeOverlay
            AnimatedVisibility(visible = activeOverlay != null && state.isOverlayAdjustOpen) {
                if (activeOverlay != null) {
                    MapOverlayAdjustCard(
                        overlay = activeOverlay,
                        onOpacityChange = { newAlpha, persist ->
                            onUpdateOverlayTransform(activeOverlay.copy(opacity = newAlpha), persist)
                        },
                        onRotationChange = { newRot, persist ->
                            onUpdateOverlayTransform(activeOverlay.copy(rotationDeg = newRot), persist)
                        },
                        onToggleAspectLock = {
                            onUpdateOverlayTransform(activeOverlay.copy(aspectLocked = !activeOverlay.aspectLocked), true)
                        },
                        onToggleVisibility = {
                            onUpdateOverlayTransform(activeOverlay.copy(isVisible = !activeOverlay.isVisible), true)
                        },
                        onToggleLock = { onToggleOverlayLock(activeOverlay.id) },
                        onScaleBy = onScaleOverlayBy,
                        onFitToView = {
                            val center = mapView.mapCenter
                            onFitOverlayToView(
                                center.latitude,
                                center.longitude,
                                mapView.latitudeSpanDouble,
                                mapView.longitudeSpanDouble,
                            )
                        },
                        onExportKmz = onExportKmz,
                        onClosePanel = { onSetOverlayAdjustOpen(false) },
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            if (activeOverlay != null && !state.isOverlayAdjustOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { onSetOverlayAdjustOpen(true) },
                        shape = RoundedCornerShape(999.dp),
                        color = SurfaceWhite.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, if (activeOverlay.isLocked) EmeraldSuccess else IndigoPrimary),
                        shadowElevation = 3.dp,
                        modifier = Modifier.testTag("overlay_quick_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (activeOverlay.isLocked) Icons.Rounded.Lock else Icons.Rounded.Tune,
                                contentDescription = "Open overlay adjust controls",
                                tint = if (activeOverlay.isLocked) EmeraldSuccess else IndigoPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Overlay: ${activeOverlay.name} (${if (activeOverlay.isLocked) "Locked" else "Adjust"})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = SlateInk900,
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        onClick = { onToggleOverlayLock(activeOverlay.id) },
                        shape = RoundedCornerShape(999.dp),
                        color = if (activeOverlay.isLocked) EmeraldSoft else IndigoSoft,
                        border = BorderStroke(1.dp, if (activeOverlay.isLocked) EmeraldSuccess else IndigoPrimary),
                        shadowElevation = 2.dp,
                    ) {
                        Icon(
                            imageVector = if (activeOverlay.isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = "Quick lock/unlock overlay",
                            tint = if (activeOverlay.isLocked) EmeraldSuccess else IndigoPrimary,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .size(14.dp),
                        )
                    }
                }
            }
        }

        // Bottom-Left Attribution & Pro Survey Quick Actions
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 12.dp, end = 88.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MapProActionChip(
                    icon = Icons.Rounded.PhotoLibrary,
                    label = "Overlay/KMZ",
                    active = showOverlayManagerSheet || state.groundOverlays.isNotEmpty() || state.kmlPlacemarks.isNotEmpty(),
                    testTag = "map_overlay_chip",
                    onClick = { showOverlayManagerSheet = true },
                )
                MapProActionChip(
                    icon = Icons.Rounded.DirectionsWalk,
                    label = if (walkConfig.isWalking) "Walking" else "Walk/GPS",
                    active = showWalkGnssPanel || walkConfig.isWalking,
                    testTag = "map_walk_chip",
                    onClick = { showWalkGnssPanel = !showWalkGnssPanel },
                )
                MapProActionChip(
                    icon = Icons.Rounded.ContentCut,
                    label = "Split",
                    active = showSplitSheet,
                    testTag = "map_split_chip",
                    onClick = { showSplitSheet = true },
                )
                MapProActionChip(
                    icon = Icons.Rounded.CloudDownload,
                    label = "Offline",
                    active = showOfflineSheet,
                    testTag = "map_offline_chip",
                    onClick = { showOfflineSheet = true },
                )
                MapProActionChip(
                    icon = Icons.Rounded.PictureAsPdf,
                    label = "PDF/CAD",
                    active = showExportSheet,
                    testTag = "map_export_chip",
                    onClick = { showExportSheet = true },
                )
                MapProActionChip(
                    icon = Icons.Rounded.FileUpload,
                    label = "Import",
                    active = false,
                    testTag = "map_import_chip",
                    onClick = { gisImportLauncher.launch(arrayOf("*/*")) },
                )
                MapProActionChip(
                    icon = Icons.Rounded.DocumentScanner,
                    label = "OCR",
                    active = showOcrSheet,
                    testTag = "map_ocr_chip",
                    onClick = { showOcrSheet = true },
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = SurfaceWhite.copy(alpha = 0.88f),
                border = BorderStroke(0.5.dp, SlateBorder),
            ) {
                Text(
                    text = mapLayerType.attribution,
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateInk600,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // Right-Side Map Controls: Layer Switcher Menu, Compass Reset, My Location GPS, Zoom +/-
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End,
        ) {
            if (abs(mapOrientationDeg) > 1.5f) {
                FilledTonalIconButton(
                    onClick = {
                        mapView.mapOrientation = 0f
                        mapOrientationDeg = 0f
                        mapView.invalidate()
                        projectionTick++
                    },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = IndigoSoft,
                        contentColor = IndigoPrimary,
                    ),
                    modifier = Modifier.testTag("map_compass_reset"),
                ) {
                    Icon(Icons.Rounded.Explore, contentDescription = "Reset north orientation")
                }
            }

            Surface(
                onClick = {
                    inWindowPicker?.show(
                        title = "Map Tile Layer",
                        subtitle = "Free OpenStreetMap, Esri Imagery & Topo sources",
                        options = MapLayerType.entries.map { option ->
                            PickerOption(
                                id = option.name,
                                title = option.label,
                                subtitle = option.attribution,
                            )
                        },
                        selectedId = mapLayerType.name,
                        onSelect = { selectedName ->
                            MapLayerType.entries.firstOrNull { it.name == selectedName }?.let(onSelectMapType)
                        },
                    )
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
                        contentDescription = "Select map tile layer",
                        tint = IndigoPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = mapLayerType.label,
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
            onAddCurrentAsLayer = onAddLayer,
            onDismiss = { showLayersSheet = false },
            onEditLayer = onEditLayer,
            onEditLayerPins = { layerId ->
                selectedPinIndex = null
                onEditLayerPins(layerId)
            },
        )
    }

    if (showOverlayManagerSheet) {
        MapOverlayManagerSheet(
            groundOverlays = state.groundOverlays,
            activeOverlayId = state.activeOverlayId,
            kmlPlacemarks = state.kmlPlacemarks,
            galleryMaps = galleryMaps,
            hasMeasuredPlots = state.savedLayers.isNotEmpty() || state.activePoints.size >= 3,
            onPickImageOverlay = {
                overlayImagePickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickKmlKmz = {
                kmlKmzPickerLauncher.launch(
                    arrayOf(
                        "application/vnd.google-earth.kml+xml",
                        "application/vnd.google-earth.kmz",
                        "application/zip",
                        "text/xml",
                        "application/octet-stream",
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
            onExportKmz = onExportKmz,
            onDismiss = { showOverlayManagerSheet = false },
        )
    }

    if (showSplitSheet) {
        PlotSplitSheet(
            isMapMode = true,
            geoPolygon = state.activePoints,
            planarPolygon = emptyList(),
            pixelsPerFoot = 0.0,
            areaUnit = activeAreaUnit,
            onApplyGeoParts = onApplySplitParts,
            onApplyPlanarParts = {},
            onDismiss = { showSplitSheet = false },
        )
    }

    if (showOfflineSheet) {
        OfflineMapManagerSheet(
            mapView = mapView,
            activeLayerType = mapLayerType,
            onMessage = onMessage,
            onDismiss = { showOfflineSheet = false },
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
                            name = "Active Plot",
                            colorHex = "#4F46E5",
                            areaSqMeters = state.activeAreaSqMeters,
                            perimeterMeters = state.activePerimeterMeters,
                            points = state.activePoints.map { MeasurementPoint(it.latitude, it.longitude) },
                        )
                    )
                }
            }
        }
        ExportReportSheet(
            defaultTitle = "GPS Plot Survey",
            mode = MeasurementMode.MAP,
            layers = exportLayers,
            areaUnit = activeAreaUnit,
            pixelsPerFoot = 0.0,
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
private fun MapProActionChip(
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
