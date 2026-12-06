package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CustomUnitModel
import com.example.data.KmlGeometryType
import com.example.data.KmlPlacemarkOverlay
import com.example.data.LabelColorOption
import com.example.data.MapGroundOverlayModel
import com.example.data.MapLayerType
import com.example.data.MapOverlayWorkspaceState
import com.example.data.MeasurementMode
import com.example.data.MeasurementPoint
import com.example.data.PolygonLayer
import com.example.data.SavedMeasurementModel
import com.example.data.UserMapModel
import com.example.data.UserPreferencesModel
import com.example.data.auth.GoogleAuthManager
import com.example.data.local.MapImageStorage
import com.example.data.repository.CloudSyncStatus
import com.example.data.repository.EasyAreaRepository
import com.example.domain.AreaUnit
import com.example.domain.GeoMath
import com.example.domain.GeoOverlayMath
import com.example.domain.GeoPoint
import com.example.domain.PlanarMath
import com.example.domain.PlanarPoint
import com.example.domain.UnitRegistry
import com.example.ui.theme.LayerPalette
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.first
import java.io.File
import kotlin.math.cos
import kotlin.math.pow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class AppTab {
    MAP,
    IMAGE,
    SHAPES,
    CALC,
    LOGS,
    SETTINGS,
}

data class MapSessionState(
    val activePoints: List<GeoPoint> = emptyList(),
    val savedLayers: List<PolygonLayer> = emptyList(),
    val highlightedLayerId: String? = null,
    val isMarkEnabled: Boolean = true,
    val selectedAreaUnitId: String = "shotok",
    val selectedSecondaryUnitId: String = "ft",
    val cameraLat: Double = 23.8103,
    val cameraLng: Double = 90.4125,
    val cameraZoom: Float = 17f,
    val cameraMoveTrigger: Int = 0,
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val groundOverlays: List<MapGroundOverlayModel> = emptyList(),
    val activeOverlayId: String? = null,
    val kmlPlacemarks: List<KmlPlacemarkOverlay> = emptyList(),
    val isOverlayAdjustOpen: Boolean = false,
) {
    val activeAreaSqMeters: Double
        get() = GeoMath.sphericalPolygonAreaSqMeters(activePoints)
    val activePerimeterMeters: Double
        get() = GeoMath.polygonPerimeterMeters(activePoints)
    val totalAreaSqMeters: Double
        get() = savedLayers.sumOf { it.areaSqMeters } + activeAreaSqMeters
    val totalPerimeterMeters: Double
        get() = savedLayers.sumOf { it.perimeterMeters } + activePerimeterMeters
    val layerCount: Int
        get() = savedLayers.size + if (activePoints.size >= 3) 1 else 0
    val activeOverlay: MapGroundOverlayModel?
        get() = groundOverlays.firstOrNull { it.id == activeOverlayId } ?: groundOverlays.firstOrNull()
}

data class ImageSessionState(
    val selectedMapId: String = MapImageStorage.BUILTIN_JOYRA_ID,
    val showGallery: Boolean = false,
    val activePoints: List<PlanarPoint> = emptyList(),
    val savedLayers: List<PolygonLayer> = emptyList(),
    val highlightedLayerId: String? = null,
    val isMarkEnabled: Boolean = true,
    val isCalibrating: Boolean = false,
    val calibrationPoints: List<PlanarPoint> = emptyList(),
    val pendingCalibrationPixelDist: Double? = null,
    val pixelsPerFoot: Double = 0.0,
    val selectedAreaUnitId: String = "shotok",
    val selectedSecondaryUnitId: String = "ft",
) {
    val activeAreaSqMeters: Double
        get() = PlanarMath.planarPolygonAreaSqMeters(activePoints, pixelsPerFoot)
    val activePerimeterMeters: Double
        get() = PlanarMath.planarPerimeterMeters(activePoints, pixelsPerFoot)
    val totalAreaSqMeters: Double
        get() = savedLayers.sumOf { it.areaSqMeters } + activeAreaSqMeters
    val totalPerimeterMeters: Double
        get() = savedLayers.sumOf { it.perimeterMeters } + activePerimeterMeters
    val layerCount: Int
        get() = savedLayers.size + if (activePoints.size >= 3) 1 else 0
}

class EasyAreaViewModel(
    application: Application,
) : AndroidViewModel(application) {

    val repository = EasyAreaRepository(application)

    private val _activeTab = MutableStateFlow(AppTab.IMAGE)
    val activeTab: StateFlow<AppTab> = _activeTab.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val authUser: StateFlow<FirebaseUser?> = GoogleAuthManager.authStateFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, GoogleAuthManager.currentUserOrNull())

    val syncStatus: StateFlow<CloudSyncStatus> = repository.syncStatus

    val preferences: StateFlow<UserPreferencesModel> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferencesModel())

    val customUnitModels: StateFlow<List<CustomUnitModel>> = repository.customUnitsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val customAreaUnits: StateFlow<List<AreaUnit>> = customUnitModels
        .map { list ->
            list.map {
                AreaUnit(
                    id = it.id,
                    name = it.name,
                    symbol = it.symbol,
                    sqMetersFactor = it.sqMetersFactor,
                    isCustom = true,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allAreaUnits: StateFlow<List<AreaUnit>> = customAreaUnits
        .map { UnitRegistry.allAreaUnits(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UnitRegistry.DEFAULT_AREA_UNITS)

    val savedMeasurements: StateFlow<List<SavedMeasurementModel>> = repository.measurementsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val galleryMaps: StateFlow<List<UserMapModel>> = repository.galleryMapsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _mapState = MutableStateFlow(MapSessionState())
    val mapState: StateFlow<MapSessionState> = _mapState.asStateFlow()

    private val _imageState = MutableStateFlow(ImageSessionState())
    val imageState: StateFlow<ImageSessionState> = _imageState.asStateFlow()

    val activeImageMap: StateFlow<UserMapModel?> = combine(
        galleryMaps,
        _imageState,
    ) { maps, state ->
        maps.firstOrNull { it.id == state.selectedMapId } ?: maps.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var hasInitializedDefaultUnits = false
    private var lastSyncedUid: String? = null

    init {
        viewModelScope.launch {
            preferences.collect { prefs ->
                if (!hasInitializedDefaultUnits) {
                    hasInitializedDefaultUnits = true
                    _mapState.update { it.copy(selectedAreaUnitId = prefs.preferredUnitId) }
                    _imageState.update { it.copy(selectedAreaUnitId = prefs.preferredUnitId) }
                }
            }
        }

        // Sync saved calibration for the active gallery map when no manual calibration is active
        viewModelScope.launch {
            activeImageMap.collect { map ->
                if (map != null && map.calibrationPxPerFoot > 0.0) {
                    _imageState.update { curr ->
                        if (curr.selectedMapId == map.id && curr.pixelsPerFoot == 0.0) {
                            curr.copy(pixelsPerFoot = map.calibrationPxPerFoot)
                        } else curr
                    }
                }
            }
        }

        // Restore persisted map overlays & KML placemarks on startup
        viewModelScope.launch {
            val savedOverlays = repository.mapOverlayStateFlow.first()
            val validOverlays = savedOverlays.groundOverlays.filter { File(it.imagePath).exists() }
            if (validOverlays.isNotEmpty() || savedOverlays.kmlPlacemarks.isNotEmpty()) {
                _mapState.update { curr ->
                    curr.copy(
                        groundOverlays = validOverlays,
                        activeOverlayId = savedOverlays.activeOverlayId
                            ?.takeIf { id -> validOverlays.any { it.id == id } }
                            ?: validOverlays.firstOrNull()?.id,
                        kmlPlacemarks = savedOverlays.kmlPlacemarks,
                    )
                }
            }
        }

        // Auto-sync immediately when signed in with Google
        viewModelScope.launch {
            authUser.collect { user ->
                val uid = user?.uid
                if (uid != null && uid != lastSyncedUid) {
                    lastSyncedUid = uid
                    repository.startCloudAutoSync(uid)
                } else if (uid == null && lastSyncedUid != null) {
                    lastSyncedUid = null
                    repository.stopCloudAutoSync()
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    // --- Map Workspace Actions ---

    fun toggleMapMarkMode() {
        _mapState.update { it.copy(isMarkEnabled = !it.isMarkEnabled) }
    }

    fun toggleMapSearch() {
        _mapState.update { it.copy(isSearchOpen = !it.isSearchOpen) }
    }

    fun updateMapSearchQuery(query: String) {
        _mapState.update { it.copy(searchQuery = query) }
    }

    fun setMapSearching(searching: Boolean) {
        _mapState.update { it.copy(isSearching = searching) }
    }

    fun moveMapCamera(lat: Double, lng: Double, zoom: Float = 17.5f) {
        _mapState.update {
            it.copy(
                cameraLat = lat,
                cameraLng = lng,
                cameraZoom = zoom,
                cameraMoveTrigger = it.cameraMoveTrigger + 1,
                isSearchOpen = false,
                isSearching = false,
            )
        }
    }

    fun updateMapCameraIdle(lat: Double, lng: Double, zoom: Float) {
        _mapState.update {
            it.copy(cameraLat = lat, cameraLng = lng, cameraZoom = zoom)
        }
    }

    fun addMapPoint(point: GeoPoint) {
        _mapState.update {
            if (!it.isMarkEnabled) it
            else it.copy(activePoints = it.activePoints + point, highlightedLayerId = null)
        }
    }

    fun moveMapPoint(index: Int, updated: GeoPoint) {
        _mapState.update { state ->
            if (index !in state.activePoints.indices) return@update state
            val list = state.activePoints.toMutableList()
            list[index] = updated
            state.copy(activePoints = list)
        }
    }

    fun undoMapPoint() {
        _mapState.update { state ->
            if (state.activePoints.isEmpty()) return@update state
            state.copy(activePoints = state.activePoints.dropLast(1))
        }
    }

    fun clearMapSession() {
        _mapState.update {
            it.copy(activePoints = emptyList(), savedLayers = emptyList(), highlightedLayerId = null)
        }
    }

    fun addMapLayer(daagNumber: String = "", customName: String = "") {
        _mapState.update { state ->
            if (state.activePoints.size < 3) {
                emitMessage("Place at least 3 pins to add a layer")
                return@update state
            }
            val nextIdx = state.savedLayers.size + 1
            val cleanDaag = daagNumber.trim().take(32)
            val cleanName = customName.trim().take(60).ifBlank {
                if (cleanDaag.isNotBlank()) "Daag $cleanDaag" else "Plot $nextIdx"
            }
            val color = LayerPalette[(nextIdx - 1) % LayerPalette.size]
            val hex = String.format("#%06X", 0xFFFFFF and color.value.toInt().let {
                ((color.red * 255).toInt() shl 16) or ((color.green * 255).toInt() shl 8) or (color.blue * 255).toInt()
            })
            val newLayer = PolygonLayer(
                id = "layer_${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
                colorHex = hex,
                areaSqMeters = state.activeAreaSqMeters,
                perimeterMeters = state.activePerimeterMeters,
                points = state.activePoints.map { MeasurementPoint(it.latitude, it.longitude) },
                daagNumber = cleanDaag,
            )
            state.copy(
                savedLayers = state.savedLayers + newLayer,
                activePoints = emptyList(),
                highlightedLayerId = newLayer.id,
            )
        }
    }

    fun renameMapLayer(layerId: String, daagNumber: String, customName: String) {
        val cleanDaag = daagNumber.trim().take(32)
        val cleanName = customName.trim().take(60)
        _mapState.update { state ->
            state.copy(
                savedLayers = state.savedLayers.map { layer ->
                    if (layer.id == layerId) {
                        layer.copy(
                            daagNumber = cleanDaag,
                            name = cleanName.ifBlank {
                                if (cleanDaag.isNotBlank()) "Daag $cleanDaag" else layer.name
                            },
                        )
                    } else layer
                }
            )
        }
    }

    fun selectMapLayer(layerId: String?) {
        _mapState.update { state ->
            state.copy(highlightedLayerId = if (state.highlightedLayerId == layerId) null else layerId)
        }
    }

    fun deleteMapLayer(layerId: String) {
        _mapState.update { state ->
            state.copy(
                savedLayers = state.savedLayers.filterNot { it.id == layerId },
                highlightedLayerId = if (state.highlightedLayerId == layerId) null else state.highlightedLayerId,
            )
        }
    }

    fun setMapAreaUnit(unitId: String) {
        _mapState.update { it.copy(selectedAreaUnitId = unitId) }
    }

    fun setMapSecondaryUnit(unitId: String) {
        _mapState.update { it.copy(selectedSecondaryUnitId = unitId) }
    }

    fun toggleMapType() {
        val current = preferences.value.mapType
        val next = if (current == MapLayerType.SATELLITE) MapLayerType.STANDARD else MapLayerType.SATELLITE
        viewModelScope.launch { repository.updateMapType(next) }
    }

    fun saveMapMeasurement(title: String) {
        val state = _mapState.value
        val layersToSave = buildList {
            addAll(state.savedLayers)
            if (state.activePoints.size >= 3) {
                add(
                    PolygonLayer(
                        id = "layer_${UUID.randomUUID().toString().take(8)}",
                        name = "Plot ${state.savedLayers.size + 1}",
                        colorHex = "#4F46E5",
                        areaSqMeters = state.activeAreaSqMeters,
                        perimeterMeters = state.activePerimeterMeters,
                        points = state.activePoints.map { MeasurementPoint(it.latitude, it.longitude) },
                    )
                )
            }
        }
        if (layersToSave.isEmpty()) {
            emitMessage("Measure at least one polygon (3+ pins) before saving")
            return
        }
        viewModelScope.launch {
            repository.saveMeasurement(
                SavedMeasurementModel(
                    id = "",
                    title = title.trim().ifBlank { "Map Survey" },
                    mode = MeasurementMode.MAP,
                    preferredUnitId = state.selectedAreaUnitId,
                    totalAreaSqMeters = layersToSave.sumOf { it.areaSqMeters },
                    totalPerimeterMeters = layersToSave.sumOf { it.perimeterMeters },
                    cameraLat = state.cameraLat,
                    cameraLng = state.cameraLng,
                    cameraZoom = state.cameraZoom,
                    layers = layersToSave,
                )
            )
            emitMessage("Measurement saved to Logs")
        }
    }

    // --- Image / Mouza Workspace Actions ---

    fun openGallery() {
        _imageState.update { it.copy(showGallery = true, isCalibrating = false, calibrationPoints = emptyList()) }
    }

    fun openImageMap(map: UserMapModel) {
        _imageState.update {
            it.copy(
                selectedMapId = map.id,
                showGallery = false,
                activePoints = emptyList(),
                savedLayers = emptyList(),
                highlightedLayerId = null,
                isCalibrating = false,
                calibrationPoints = emptyList(),
                pendingCalibrationPixelDist = null,
                pixelsPerFoot = map.calibrationPxPerFoot,
            )
        }
    }

    fun uploadUserMap(name: String, uri: Uri) {
        viewModelScope.launch {
            repository.addUserMap(name, uri)
                .onSuccess { newMap ->
                    openImageMap(newMap)
                    emitMessage("Uploaded ${newMap.name}")
                }
                .onFailure { err ->
                    emitMessage(err.localizedMessage ?: "Failed to upload map")
                }
        }
    }

    fun deleteUserMap(map: UserMapModel) {
        viewModelScope.launch {
            repository.deleteUserMap(map)
            if (_imageState.value.selectedMapId == map.id) {
                _imageState.update {
                    it.copy(selectedMapId = MapImageStorage.BUILTIN_JOYRA_ID, showGallery = true)
                }
            }
            emitMessage("Removed ${map.name}")
        }
    }

    fun toggleImageMarkMode() {
        _imageState.update {
            it.copy(
                isMarkEnabled = !it.isMarkEnabled,
                isCalibrating = false,
                calibrationPoints = emptyList(),
                pendingCalibrationPixelDist = null,
            )
        }
    }

    fun toggleImageCalibrateMode() {
        _imageState.update { state ->
            val entering = !state.isCalibrating
            state.copy(
                isCalibrating = entering,
                calibrationPoints = emptyList(),
                pendingCalibrationPixelDist = null,
            )
        }
    }

    fun onImageCanvasTap(point: PlanarPoint) {
        _imageState.update { state ->
            if (state.isCalibrating) {
                val updated = (state.calibrationPoints + point).take(2)
                if (updated.size == 2) {
                    val distPx = PlanarMath.pixelDistance(updated[0], updated[1])
                    state.copy(
                        calibrationPoints = updated,
                        pendingCalibrationPixelDist = distPx,
                    )
                } else {
                    state.copy(calibrationPoints = updated)
                }
            } else if (state.isMarkEnabled) {
                state.copy(activePoints = state.activePoints + point, highlightedLayerId = null)
            } else {
                state
            }
        }
    }

    fun confirmCalibration(realDistanceFeet: Double) {
        val state = _imageState.value
        val pxDist = state.pendingCalibrationPixelDist ?: return
        if (realDistanceFeet <= 0.0 || pxDist <= 0.0) {
            emitMessage("Tap 2 distinct points and enter length > 0 ft")
            return
        }
        val pxPerFt = pxDist / realDistanceFeet
        _imageState.update { curr ->
            val recalculatedLayers = curr.savedLayers.map { layer ->
                val pts = layer.points.map { PlanarPoint(it.a, it.b) }
                layer.copy(
                    areaSqMeters = PlanarMath.planarPolygonAreaSqMeters(pts, pxPerFt),
                    perimeterMeters = PlanarMath.planarPerimeterMeters(pts, pxPerFt),
                )
            }
            curr.copy(
                pixelsPerFoot = pxPerFt,
                isCalibrating = false,
                calibrationPoints = emptyList(),
                pendingCalibrationPixelDist = null,
                savedLayers = recalculatedLayers,
            )
        }
        viewModelScope.launch {
            repository.updateMapCalibration(state.selectedMapId, pxPerFt)
        }
        emitMessage("Scale set: ${UnitRegistry.formatValue(pxPerFt)} px/ft")
    }

    fun dismissCalibrationDialog() {
        _imageState.update {
            it.copy(
                isCalibrating = false,
                calibrationPoints = emptyList(),
                pendingCalibrationPixelDist = null,
            )
        }
    }

    fun moveImagePoint(index: Int, updated: PlanarPoint) {
        _imageState.update { state ->
            if (index !in state.activePoints.indices) return@update state
            val list = state.activePoints.toMutableList()
            list[index] = updated
            state.copy(activePoints = list)
        }
    }

    fun undoImagePoint() {
        _imageState.update { state ->
            if (state.isCalibrating && state.calibrationPoints.isNotEmpty()) {
                state.copy(calibrationPoints = state.calibrationPoints.dropLast(1), pendingCalibrationPixelDist = null)
            } else if (state.activePoints.isNotEmpty()) {
                state.copy(activePoints = state.activePoints.dropLast(1))
            } else state
        }
    }

    fun clearImageSession() {
        _imageState.update {
            it.copy(
                activePoints = emptyList(),
                savedLayers = emptyList(),
                highlightedLayerId = null,
                calibrationPoints = emptyList(),
                pendingCalibrationPixelDist = null,
            )
        }
    }

    fun addImageLayer(daagNumber: String = "", customName: String = "") {
        _imageState.update { state ->
            if (state.activePoints.size < 3) {
                emitMessage("Tap at least 3 corners to add a layer")
                return@update state
            }
            val nextIdx = state.savedLayers.size + 1
            val cleanDaag = daagNumber.trim().take(32)
            val cleanName = customName.trim().take(60).ifBlank {
                if (cleanDaag.isNotBlank()) "Daag $cleanDaag" else "Dag Layer $nextIdx"
            }
            val color = LayerPalette[(nextIdx - 1) % LayerPalette.size]
            val hex = String.format(
                "#%02X%02X%02X",
                (color.red * 255).toInt(),
                (color.green * 255).toInt(),
                (color.blue * 255).toInt(),
            )
            val newLayer = PolygonLayer(
                id = "layer_${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
                colorHex = hex,
                areaSqMeters = state.activeAreaSqMeters,
                perimeterMeters = state.activePerimeterMeters,
                points = state.activePoints.map { MeasurementPoint(it.x, it.y) },
                daagNumber = cleanDaag,
            )
            state.copy(
                savedLayers = state.savedLayers + newLayer,
                activePoints = emptyList(),
                highlightedLayerId = newLayer.id,
            )
        }
    }

    fun renameImageLayer(layerId: String, daagNumber: String, customName: String) {
        val cleanDaag = daagNumber.trim().take(32)
        val cleanName = customName.trim().take(60)
        _imageState.update { state ->
            state.copy(
                savedLayers = state.savedLayers.map { layer ->
                    if (layer.id == layerId) {
                        layer.copy(
                            daagNumber = cleanDaag,
                            name = cleanName.ifBlank {
                                if (cleanDaag.isNotBlank()) "Daag $cleanDaag" else layer.name
                            },
                        )
                    } else layer
                }
            )
        }
    }

    fun selectImageLayer(layerId: String?) {
        _imageState.update { state ->
            state.copy(highlightedLayerId = if (state.highlightedLayerId == layerId) null else layerId)
        }
    }

    fun deleteImageLayer(layerId: String) {
        _imageState.update { state ->
            state.copy(
                savedLayers = state.savedLayers.filterNot { it.id == layerId },
                highlightedLayerId = if (state.highlightedLayerId == layerId) null else state.highlightedLayerId,
            )
        }
    }

    fun setImageAreaUnit(unitId: String) {
        _imageState.update { it.copy(selectedAreaUnitId = unitId) }
    }

    fun setImageSecondaryUnit(unitId: String) {
        _imageState.update { it.copy(selectedSecondaryUnitId = unitId) }
    }

    fun saveImageMeasurement(title: String) {
        val state = _imageState.value
        val layersToSave = buildList {
            addAll(state.savedLayers)
            if (state.activePoints.size >= 3) {
                add(
                    PolygonLayer(
                        id = "layer_${UUID.randomUUID().toString().take(8)}",
                        name = "Dag Layer ${state.savedLayers.size + 1}",
                        colorHex = "#4F46E5",
                        areaSqMeters = state.activeAreaSqMeters,
                        perimeterMeters = state.activePerimeterMeters,
                        points = state.activePoints.map { MeasurementPoint(it.x, it.y) },
                    )
                )
            }
        }
        if (layersToSave.isEmpty()) {
            emitMessage("Draw at least one plot polygon before saving")
            return
        }
        viewModelScope.launch {
            repository.saveMeasurement(
                SavedMeasurementModel(
                    id = "",
                    title = title.trim().ifBlank { "Mouza Plot Survey" },
                    mode = MeasurementMode.IMAGE,
                    preferredUnitId = state.selectedAreaUnitId,
                    totalAreaSqMeters = layersToSave.sumOf { it.areaSqMeters },
                    totalPerimeterMeters = layersToSave.sumOf { it.perimeterMeters },
                    calibrationPxPerFoot = state.pixelsPerFoot,
                    mapId = state.selectedMapId,
                    layers = layersToSave,
                )
            )
            emitMessage("Mouza measurement saved to Logs")
        }
    }

    // --- Shapes Save ---

    fun saveShapeMeasurement(
        title: String,
        areaSqMeters: Double,
        perimeterMeters: Double,
    ) {
        if (areaSqMeters <= 0.0) {
            emitMessage("Calculate a valid plot area first")
            return
        }
        viewModelScope.launch {
            repository.saveMeasurement(
                SavedMeasurementModel(
                    id = "",
                    title = title.trim().ifBlank { "Geometric Plot" },
                    mode = MeasurementMode.SHAPE,
                    preferredUnitId = preferences.value.preferredUnitId,
                    totalAreaSqMeters = areaSqMeters,
                    totalPerimeterMeters = perimeterMeters,
                    layers = listOf(
                        PolygonLayer(
                            id = "shape_1",
                            name = title.trim().ifBlank { "Shape Plot" },
                            colorHex = "#4F46E5",
                            areaSqMeters = areaSqMeters,
                            perimeterMeters = perimeterMeters,
                            points = emptyList(),
                        )
                    ),
                )
            )
            emitMessage("Plot calculation saved to Logs")
        }
    }

    // --- Logs & Restore ("View Details") ---

    fun deleteMeasurement(id: String) {
        viewModelScope.launch {
            repository.deleteMeasurement(id)
            emitMessage("Deleted log entry")
        }
    }

    fun restoreMeasurementToWorkspace(measurement: SavedMeasurementModel) {
        when (measurement.mode) {
            MeasurementMode.MAP -> {
                val restoredLayers = measurement.layers
                val firstPt = restoredLayers.firstOrNull()?.points?.firstOrNull()
                _mapState.update {
                    it.copy(
                        savedLayers = restoredLayers,
                        activePoints = emptyList(),
                        highlightedLayerId = restoredLayers.firstOrNull()?.id,
                        selectedAreaUnitId = measurement.preferredUnitId,
                        cameraLat = measurement.cameraLat ?: firstPt?.a ?: it.cameraLat,
                        cameraLng = measurement.cameraLng ?: firstPt?.b ?: it.cameraLng,
                        cameraZoom = measurement.cameraZoom ?: 17.5f,
                        cameraMoveTrigger = it.cameraMoveTrigger + 1,
                    )
                }
                _activeTab.value = AppTab.MAP
                emitMessage("Restored \"${measurement.title}\" on Map")
            }

            MeasurementMode.IMAGE -> {
                val targetMapId = measurement.mapId
                    ?.takeIf { id -> galleryMaps.value.any { it.id == id } }
                    ?: MapImageStorage.BUILTIN_JOYRA_ID
                _imageState.update {
                    it.copy(
                        selectedMapId = targetMapId,
                        showGallery = false,
                        savedLayers = measurement.layers,
                        activePoints = emptyList(),
                        highlightedLayerId = measurement.layers.firstOrNull()?.id,
                        pixelsPerFoot = measurement.calibrationPxPerFoot,
                        selectedAreaUnitId = measurement.preferredUnitId,
                        isCalibrating = false,
                        calibrationPoints = emptyList(),
                    )
                }
                _activeTab.value = AppTab.IMAGE
                emitMessage("Restored \"${measurement.title}\" in Image mode")
            }

            MeasurementMode.SHAPE -> {
                _activeTab.value = AppTab.SHAPES
            }
        }
    }

    // --- Settings & Custom Units ---

    fun updatePreferredUnit(unitId: String) {
        viewModelScope.launch {
            repository.updatePreferredUnit(unitId)
            _mapState.update { it.copy(selectedAreaUnitId = unitId) }
            _imageState.update { it.copy(selectedAreaUnitId = unitId) }
        }
    }

    fun updateLabelColor(color: LabelColorOption) {
        viewModelScope.launch {
            repository.updateLabelColor(color)
        }
    }

    fun addCustomUnit(name: String, symbol: String, factorSqMeters: Double) {
        viewModelScope.launch {
            repository.addCustomUnit(name, symbol, factorSqMeters)
                .onSuccess { emitMessage("Added custom unit ${it.name}") }
                .onFailure { emitMessage(it.localizedMessage ?: "Invalid unit") }
        }
    }

    fun deleteCustomUnit(id: String) {
        viewModelScope.launch {
            repository.deleteCustomUnit(id)
            emitMessage("Deleted custom unit")
        }
    }

    fun triggerManualCloudSync() {
        viewModelScope.launch {
            if (authUser.value == null) {
                emitMessage("Sign in with Google to sync to Cloud")
                return@launch
            }
            repository.pushAllLocalToCloud()
            emitMessage("Cloud backup synced")
        }
    }

    fun stopSyncBeforeSignOut() {
        repository.stopCloudAutoSync()
    }

    // --- Map Overlay (JPG / KML / KMZ) Actions ---

    private fun estimateViewportWidthMeters(lat: Double, zoom: Float): Double {
        val metersPerPx = 156543.03 * cos(Math.toRadians(lat)).coerceAtLeast(0.1) / 2.0.pow(zoom.toDouble())
        return (metersPerPx * 300.0).coerceIn(80.0, 6000.0)
    }

    private fun persistMapOverlayState() {
        val state = _mapState.value
        viewModelScope.launch {
            repository.saveMapOverlayState(
                MapOverlayWorkspaceState(
                    groundOverlays = state.groundOverlays,
                    activeOverlayId = state.activeOverlayId,
                    kmlPlacemarks = state.kmlPlacemarks,
                )
            )
        }
    }

    fun importMapOverlayImage(uri: Uri, customName: String? = null) {
        val snap = _mapState.value
        val targetWidthMeters = estimateViewportWidthMeters(snap.cameraLat, snap.cameraZoom)
        viewModelScope.launch {
            repository.overlayStorage.importImageFromUri(
                uri = uri,
                displayName = customName,
                centerLat = snap.cameraLat,
                centerLng = snap.cameraLng,
            ).onSuccess { baseOverlay ->
                val (latSpan, lngSpan) = GeoOverlayMath.initialSpansForImage(
                    centerLat = snap.cameraLat,
                    imageWidthPx = baseOverlay.imageWidthPx,
                    imageHeightPx = baseOverlay.imageHeightPx,
                    targetWidthMeters = targetWidthMeters,
                )
                val sized = baseOverlay.copy(latSpanDeg = latSpan, lngSpanDeg = lngSpan)
                _mapState.update { curr ->
                    curr.copy(
                        groundOverlays = curr.groundOverlays + sized,
                        activeOverlayId = sized.id,
                        isOverlayAdjustOpen = true,
                    )
                }
                persistMapOverlayState()
                emitMessage("Overlay \"${sized.name}\" placed on map — drag to align, then lock")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to import overlay image")
            }
        }
    }

    fun importGalleryMapAsOverlay(map: UserMapModel) {
        val snap = _mapState.value
        val targetWidthMeters = estimateViewportWidthMeters(snap.cameraLat, snap.cameraZoom)
        viewModelScope.launch {
            repository.overlayStorage.importFromGalleryMap(
                map = map,
                centerLat = snap.cameraLat,
                centerLng = snap.cameraLng,
            ).onSuccess { baseOverlay ->
                val (latSpan, lngSpan) = GeoOverlayMath.initialSpansForImage(
                    centerLat = snap.cameraLat,
                    imageWidthPx = baseOverlay.imageWidthPx,
                    imageHeightPx = baseOverlay.imageHeightPx,
                    targetWidthMeters = targetWidthMeters,
                )
                val sized = baseOverlay.copy(latSpanDeg = latSpan, lngSpanDeg = lngSpan)
                _mapState.update { curr ->
                    curr.copy(
                        groundOverlays = curr.groundOverlays + sized,
                        activeOverlayId = sized.id,
                        isOverlayAdjustOpen = true,
                    )
                }
                persistMapOverlayState()
                emitMessage("Mouza \"${sized.name}\" overlaid on map")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to overlay Mouza map")
            }
        }
    }

    fun importKmlOrKmzFile(uri: Uri) {
        viewModelScope.launch {
            repository.overlayStorage.importKmlOrKmz(uri)
                .onSuccess { imported ->
                    if (imported.groundOverlays.isEmpty() && imported.placemarks.isEmpty()) {
                        val hint = if (imported.skippedMissingImages > 0) {
                            "KML references local/remote images not bundled; export as KMZ to embed JPGs"
                        } else {
                            "No GroundOverlays or Placemarks found in file"
                        }
                        emitMessage(hint)
                        return@onSuccess
                    }

                    val firstOverlay = imported.groundOverlays.firstOrNull()
                    val firstPmPt = imported.placemarks.firstOrNull()?.points?.firstOrNull()
                    val targetLat = firstOverlay?.centerLat ?: firstPmPt?.a
                    val targetLng = firstOverlay?.centerLng ?: firstPmPt?.b

                    _mapState.update { curr ->
                        val mergedOverlays = curr.groundOverlays + imported.groundOverlays
                        val newActiveId = firstOverlay?.id ?: curr.activeOverlayId
                        curr.copy(
                            groundOverlays = mergedOverlays,
                            activeOverlayId = newActiveId,
                            kmlPlacemarks = curr.kmlPlacemarks + imported.placemarks,
                            isOverlayAdjustOpen = firstOverlay != null || curr.isOverlayAdjustOpen,
                            cameraLat = targetLat ?: curr.cameraLat,
                            cameraLng = targetLng ?: curr.cameraLng,
                            cameraZoom = if (targetLat != null) 17f else curr.cameraZoom,
                            cameraMoveTrigger = if (targetLat != null) curr.cameraMoveTrigger + 1 else curr.cameraMoveTrigger,
                        )
                    }
                    persistMapOverlayState()
                    val msg = buildString {
                        append("Imported ")
                        if (imported.groundOverlays.isNotEmpty()) append("${imported.groundOverlays.size} overlay(s)")
                        if (imported.groundOverlays.isNotEmpty() && imported.placemarks.isNotEmpty()) append(" & ")
                        if (imported.placemarks.isNotEmpty()) append("${imported.placemarks.size} placemark(s)")
                        if (imported.skippedMissingImages > 0) append(" (${imported.skippedMissingImages} unbundled image skipped)")
                    }
                    emitMessage(msg)
                }
                .onFailure { err ->
                    emitMessage(err.localizedMessage ?: "Failed to read KML/KMZ file")
                }
        }
    }

    fun selectActiveOverlay(overlayId: String) {
        _mapState.update { curr ->
            val ov = curr.groundOverlays.firstOrNull { it.id == overlayId } ?: return@update curr
            curr.copy(
                activeOverlayId = overlayId,
                isOverlayAdjustOpen = true,
                cameraLat = ov.centerLat,
                cameraLng = ov.centerLng,
                cameraMoveTrigger = curr.cameraMoveTrigger + 1,
            )
        }
        persistMapOverlayState()
    }

    fun updateOverlayTransform(updated: MapGroundOverlayModel, persist: Boolean) {
        _mapState.update { curr ->
            curr.copy(
                groundOverlays = curr.groundOverlays.map { if (it.id == updated.id) updated else it },
            )
        }
        if (persist) persistMapOverlayState()
    }

    fun toggleOverlayLock(overlayId: String) {
        var nowLocked = false
        _mapState.update { curr ->
            val updatedList = curr.groundOverlays.map { ov ->
                if (ov.id == overlayId) {
                    nowLocked = !ov.isLocked
                    ov.copy(isLocked = nowLocked)
                } else ov
            }
            curr.copy(groundOverlays = updatedList)
        }
        persistMapOverlayState()
        emitMessage(
            if (nowLocked) "Overlay locked — tap map to mark Daag pins"
            else "Overlay unlocked — drag image or corners to adjust"
        )
    }

    fun setOverlayAdjustOpen(open: Boolean) {
        _mapState.update { it.copy(isOverlayAdjustOpen = open) }
    }

    fun fitActiveOverlayToViewport() {
        val snap = _mapState.value
        val ov = snap.activeOverlay ?: return
        val widthMeters = estimateViewportWidthMeters(snap.cameraLat, snap.cameraZoom)
        val (latSpan, lngSpan) = GeoOverlayMath.initialSpansForImage(
            centerLat = snap.cameraLat,
            imageWidthPx = ov.imageWidthPx,
            imageHeightPx = ov.imageHeightPx,
            targetWidthMeters = widthMeters,
        )
        val updated = ov.copy(
            centerLat = snap.cameraLat,
            centerLng = snap.cameraLng,
            latSpanDeg = latSpan,
            lngSpanDeg = lngSpan,
            isLocked = false,
            isVisible = true,
        )
        updateOverlayTransform(updated, persist = true)
    }

    fun scaleActiveOverlayBy(factor: Double) {
        val ov = _mapState.value.activeOverlay ?: return
        val updated = ov.copy(
            latSpanDeg = (ov.latSpanDeg * factor).coerceIn(0.00005, 120.0),
            lngSpanDeg = (ov.lngSpanDeg * factor).coerceIn(0.00005, 180.0),
        )
        updateOverlayTransform(updated, persist = true)
    }

    fun removeOverlay(overlayId: String) {
        val target = _mapState.value.groundOverlays.firstOrNull { it.id == overlayId } ?: return
        _mapState.update { curr ->
            val remaining = curr.groundOverlays.filterNot { it.id == overlayId }
            curr.copy(
                groundOverlays = remaining,
                activeOverlayId = if (curr.activeOverlayId == overlayId) remaining.firstOrNull()?.id else curr.activeOverlayId,
                isOverlayAdjustOpen = remaining.isNotEmpty() && curr.isOverlayAdjustOpen,
            )
        }
        persistMapOverlayState()
        viewModelScope.launch {
            repository.overlayStorage.deleteOverlayFile(target.imagePath)
        }
        emitMessage("Removed overlay \"${target.name}\"")
    }

    fun convertKmlPolygonsToDaagLayers() {
        val snap = _mapState.value
        val polyPlacemarks = snap.kmlPlacemarks.filter {
            it.geometryType == KmlGeometryType.POLYGON && it.points.size >= 3
        }
        if (polyPlacemarks.isEmpty()) {
            emitMessage("No KML polygon features available to convert")
            return
        }
        val baseIdx = snap.savedLayers.size
        val converted = polyPlacemarks.mapIndexed { idx, pm ->
            val geoPts = pm.points.map { GeoPoint(it.a, it.b) }
            val area = GeoMath.sphericalPolygonAreaSqMeters(geoPts)
            val perim = GeoMath.polygonPerimeterMeters(geoPts)
            val color = LayerPalette[(baseIdx + idx) % LayerPalette.size]
            val hex = pm.colorHex.takeIf { it.startsWith("#") && it.length == 7 } ?: String.format(
                "#%06X",
                0xFFFFFF and ((((color.red * 255).toInt() shl 16) or ((color.green * 255).toInt() shl 8) or (color.blue * 255).toInt()))
            )
            PolygonLayer(
                id = "layer_${UUID.randomUUID().toString().take(8)}",
                name = pm.name,
                colorHex = hex,
                areaSqMeters = area,
                perimeterMeters = perim,
                points = pm.points,
                daagNumber = pm.daagNumber,
            )
        }
        _mapState.update { curr ->
            curr.copy(
                savedLayers = curr.savedLayers + converted,
                highlightedLayerId = converted.firstOrNull()?.id ?: curr.highlightedLayerId,
            )
        }
        emitMessage("Converted ${converted.size} KML plot(s) to Daag layers")
    }

    fun clearKmlPlacemarks() {
        _mapState.update { it.copy(kmlPlacemarks = emptyList()) }
        persistMapOverlayState()
        emitMessage("Cleared KML placemark overlays")
    }

    fun exportActiveOverlayAsKmz(onFileReady: (File) -> Unit) {
        val state = _mapState.value
        val layersToExport = buildList {
            addAll(state.savedLayers)
            if (state.activePoints.size >= 3) {
                add(
                    PolygonLayer(
                        id = "active_export",
                        name = "Plot ${state.savedLayers.size + 1}",
                        colorHex = "#4F46E5",
                        areaSqMeters = state.activeAreaSqMeters,
                        perimeterMeters = state.activePerimeterMeters,
                        points = state.activePoints.map { MeasurementPoint(it.latitude, it.longitude) },
                    )
                )
            }
        }
        val overlay = state.activeOverlay
        if (overlay == null && layersToExport.isEmpty()) {
            emitMessage("Load an image overlay or measure at least one plot first")
            return
        }
        viewModelScope.launch {
            repository.overlayStorage.exportKmzFile(
                overlay = overlay,
                layers = layersToExport,
                fileNameBase = overlay?.name ?: "easy_area_plots",
            ).onSuccess { file ->
                onFileReady(file)
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to export KMZ")
            }
        }
    }
}
