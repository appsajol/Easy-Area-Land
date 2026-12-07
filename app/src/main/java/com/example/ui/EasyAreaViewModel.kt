package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CustomUnitModel
import com.example.data.GeoRefControlPoint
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
import com.example.data.export.BackupManager
import com.example.data.export.PdfReportGenerator
import com.example.data.local.MapImageStorage
import com.example.data.repository.CloudSyncStatus
import com.example.data.repository.EasyAreaRepository
import com.example.domain.AreaUnit
import com.example.domain.GeoHomographyTransform
import com.example.domain.GeoMath
import com.example.domain.GeoOverlayMath
import com.example.domain.GeoPoint
import com.example.domain.GeoReferencingMath
import com.example.domain.KmlKmzCodec
import com.example.domain.PinAdjustMath
import com.example.domain.PlanarMath
import com.example.domain.PlanarPoint
import com.example.domain.SplitGeoPart
import com.example.domain.SplitPlanarPart
import com.example.domain.UnitRegistry
import com.example.ui.theme.LayerPalette
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.cos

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
    val isOverlayAdjustOpen: Boolean = false,
    val kmlPlacemarks: List<KmlPlacemarkOverlay> = emptyList(),
    val editingLayerTemplate: PolygonLayer? = null,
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
        get() = groundOverlays.firstOrNull { it.id == activeOverlayId } ?: groundOverlays.lastOrNull()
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
    val isGeoRefMode: Boolean = false,
    val geoRefControlPoints: List<GeoRefControlPoint> = emptyList(),
    val geoHomography: GeoHomographyTransform? = null,
    val selectedAreaUnitId: String = "shotok",
    val selectedSecondaryUnitId: String = "ft",
    val editingLayerTemplate: PolygonLayer? = null,
) {
    val activeAreaSqMeters: Double
        get() = if (geoHomography != null && activePoints.size >= 3) {
            GeoMath.sphericalPolygonAreaSqMeters(activePoints.map { geoHomography.pixelToGeo(it) })
        } else {
            PlanarMath.planarPolygonAreaSqMeters(activePoints, pixelsPerFoot)
        }
    val activePerimeterMeters: Double
        get() = if (geoHomography != null && activePoints.size >= 2) {
            GeoMath.polygonPerimeterMeters(activePoints.map { geoHomography.pixelToGeo(it) })
        } else {
            PlanarMath.planarPerimeterMeters(activePoints, pixelsPerFoot)
        }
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

        // Restore saved map ground overlays & KML placemarks
        viewModelScope.launch {
            val savedOverlays = repository.mapOverlayStateFlow.first()
            val validOverlays = savedOverlays.groundOverlays.filter { File(it.imagePath).exists() }
            if (validOverlays.isNotEmpty() || savedOverlays.kmlPlacemarks.isNotEmpty()) {
                _mapState.update { curr ->
                    curr.copy(
                        groundOverlays = validOverlays,
                        activeOverlayId = savedOverlays.activeOverlayId
                            ?.takeIf { id -> validOverlays.any { it.id == id } }
                            ?: validOverlays.lastOrNull()?.id,
                        kmlPlacemarks = savedOverlays.kmlPlacemarks,
                    )
                }
            }
        }
    }

    private fun persistMapOverlayState(state: MapSessionState) {
        val snapshot = MapOverlayWorkspaceState(
            groundOverlays = state.groundOverlays,
            activeOverlayId = state.activeOverlayId,
            kmlPlacemarks = state.kmlPlacemarks,
        )
        viewModelScope.launch {
            repository.saveMapOverlayState(snapshot)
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

    fun insertMapPoint(insertIndex: Int, point: GeoPoint) {
        _mapState.update { state ->
            state.copy(
                activePoints = PinAdjustMath.insertPointAt(state.activePoints, insertIndex, point),
                highlightedLayerId = null,
            )
        }
    }

    fun removeMapPoint(index: Int) {
        _mapState.update { state ->
            if (index !in state.activePoints.indices) return@update state
            state.copy(activePoints = PinAdjustMath.removePointAt(state.activePoints, index))
        }
    }

    fun loadMapLayerForEdit(layerId: String) {
        var loadedName: String? = null
        _mapState.update { state ->
            val target = state.savedLayers.firstOrNull { it.id == layerId } ?: return@update state
            loadedName = target.displayLabel()
            val remainingLayers = state.savedLayers.filterNot { it.id == layerId }.toMutableList()
            if (state.activePoints.size >= 3) {
                val tpl = state.editingLayerTemplate
                val nextIdx = remainingLayers.size + 1
                val color = LayerPalette[(nextIdx - 1) % LayerPalette.size]
                val hex = tpl?.colorHex ?: String.format(
                    "#%06X",
                    0xFFFFFF and (
                        ((color.red * 255).toInt() shl 16) or
                            ((color.green * 255).toInt() shl 8) or
                            (color.blue * 255).toInt()
                        ),
                )
                remainingLayers.add(
                    PolygonLayer(
                        id = tpl?.id ?: "layer_${UUID.randomUUID().toString().take(8)}",
                        name = tpl?.name ?: "Plot $nextIdx",
                        daagNumber = tpl?.daagNumber.orEmpty(),
                        colorHex = hex,
                        areaSqMeters = state.activeAreaSqMeters,
                        perimeterMeters = state.activePerimeterMeters,
                        points = state.activePoints.map { MeasurementPoint(it.latitude, it.longitude) },
                    )
                )
            }
            state.copy(
                savedLayers = remainingLayers,
                activePoints = target.points.map { GeoPoint(it.a, it.b) },
                highlightedLayerId = null,
                editingLayerTemplate = target,
            )
        }
        loadedName?.let { name ->
            emitMessage("Editing \"$name\" pins — drag corners or tap + to adjust")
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
            it.copy(
                activePoints = emptyList(),
                savedLayers = emptyList(),
                highlightedLayerId = null,
                editingLayerTemplate = null,
            )
        }
    }

    fun addMapLayer() {
        _mapState.update { state ->
            if (state.activePoints.size < 3) {
                emitMessage("Place at least 3 pins to add a layer")
                return@update state
            }
            val nextIdx = state.savedLayers.size + 1
            val tpl = state.editingLayerTemplate
            val color = LayerPalette[(nextIdx - 1) % LayerPalette.size]
            val hex = tpl?.colorHex ?: String.format("#%06X", 0xFFFFFF and color.value.toInt().let {
                ((color.red * 255).toInt() shl 16) or ((color.green * 255).toInt() shl 8) or (color.blue * 255).toInt()
            })
            val newLayer = PolygonLayer(
                id = tpl?.id ?: "layer_${UUID.randomUUID().toString().take(8)}",
                name = tpl?.name ?: "Plot $nextIdx",
                daagNumber = tpl?.daagNumber.orEmpty(),
                colorHex = hex,
                areaSqMeters = state.activeAreaSqMeters,
                perimeterMeters = state.activePerimeterMeters,
                points = state.activePoints.map { MeasurementPoint(it.latitude, it.longitude) },
            )
            state.copy(
                savedLayers = state.savedLayers + newLayer,
                activePoints = emptyList(),
                highlightedLayerId = newLayer.id,
                editingLayerTemplate = null,
            )
        }
    }

    fun renameMapLayer(layer: PolygonLayer, daagNumber: String, plotName: String) {
        val cleanDaag = daagNumber.trim().take(32)
        val cleanName = plotName.trim().take(60).ifBlank {
            if (cleanDaag.isNotBlank()) "Daag $cleanDaag" else layer.name
        }
        _mapState.update { state ->
            state.copy(
                savedLayers = state.savedLayers.map { existing ->
                    if (existing.id == layer.id) {
                        existing.copy(daagNumber = cleanDaag, name = cleanName)
                    } else existing
                }
            )
        }
        emitMessage("Updated ${if (cleanDaag.isNotBlank()) "Daag $cleanDaag" else cleanName}")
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
        val entries = MapLayerType.entries
        val currentIdx = entries.indexOf(preferences.value.mapType).coerceAtLeast(0)
        val next = entries[(currentIdx + 1) % entries.size]
        viewModelScope.launch { repository.updateMapType(next) }
    }

    fun selectMapType(mapType: MapLayerType) {
        viewModelScope.launch { repository.updateMapType(mapType) }
    }

    fun applyMapSplitLayers(parts: List<SplitGeoPart>) {
        if (parts.isEmpty()) return
        val newLayers = parts.mapIndexed { idx, part ->
            val color = LayerPalette[idx % LayerPalette.size]
            val hex = String.format(
                "#%02X%02X%02X",
                (color.red * 255).toInt(),
                (color.green * 255).toInt(),
                (color.blue * 255).toInt(),
            )
            PolygonLayer(
                id = "split_${UUID.randomUUID().toString().take(8)}",
                name = part.label,
                colorHex = hex,
                areaSqMeters = part.areaSqMeters,
                perimeterMeters = part.perimeterMeters,
                points = part.points.map { MeasurementPoint(it.latitude, it.longitude) },
            )
        }
        _mapState.update {
            it.copy(
                savedLayers = it.savedLayers + newLayers,
                activePoints = emptyList(),
                highlightedLayerId = newLayers.firstOrNull()?.id,
            )
        }
        emitMessage("Plot split into ${newLayers.size} layers")
    }

    fun importGeoLayersToMap(layers: List<PolygonLayer>) {
        if (layers.isEmpty()) return
        val first = layers.first().points.firstOrNull()
        _mapState.update { state ->
            state.copy(
                savedLayers = state.savedLayers + layers,
                highlightedLayerId = layers.first().id,
                cameraLat = first?.a ?: state.cameraLat,
                cameraLng = first?.b ?: state.cameraLng,
                cameraZoom = if (first != null) 17.5f else state.cameraZoom,
                cameraMoveTrigger = if (first != null) state.cameraMoveTrigger + 1 else state.cameraMoveTrigger,
            )
        }
        _activeTab.value = AppTab.MAP
        emitMessage("Imported ${layers.size} plot(s) onto Map")
    }

    // --- Map Overlay & KML/KMZ Actions ---

    fun importMapOverlayImage(uri: Uri, displayName: String? = null) {
        viewModelScope.launch {
            val camLat = _mapState.value.cameraLat
            val camLng = _mapState.value.cameraLng
            repository.overlayStorage.importImageFromUri(uri, displayName, camLat, camLng)
                .onSuccess { overlay ->
                    var latestState: MapSessionState? = null
                    _mapState.update { curr ->
                        curr.copy(
                            groundOverlays = curr.groundOverlays + overlay,
                            activeOverlayId = overlay.id,
                            isOverlayAdjustOpen = true,
                        ).also { latestState = it }
                    }
                    latestState?.let(::persistMapOverlayState)
                    emitMessage("Overlay added: ${overlay.name}. Drag/pinch or use sliders, then Lock.")
                }
                .onFailure { err ->
                    emitMessage(err.localizedMessage ?: "Failed to import overlay image")
                }
        }
    }

    fun importGalleryMapAsOverlay(map: UserMapModel) {
        viewModelScope.launch {
            val camLat = _mapState.value.cameraLat
            val camLng = _mapState.value.cameraLng
            repository.overlayStorage.importFromGalleryMap(map, camLat, camLng)
                .onSuccess { overlay ->
                    var latestState: MapSessionState? = null
                    _mapState.update { curr ->
                        curr.copy(
                            groundOverlays = curr.groundOverlays + overlay,
                            activeOverlayId = overlay.id,
                            isOverlayAdjustOpen = true,
                        ).also { latestState = it }
                    }
                    latestState?.let(::persistMapOverlayState)
                    emitMessage("Placed ${overlay.name} on Map")
                }
                .onFailure { err ->
                    emitMessage(err.localizedMessage ?: "Failed to overlay gallery map")
                }
        }
    }

    fun importKmlOrKmzFile(uri: Uri) {
        viewModelScope.launch {
            repository.overlayStorage.importKmlOrKmz(uri)
                .onSuccess { res ->
                    if (res.groundOverlays.isEmpty() && res.placemarks.isEmpty()) {
                        emitMessage("No overlays or vector features found in KML/KMZ")
                        return@onSuccess
                    }
                    val firstOverlay = res.groundOverlays.firstOrNull()
                    val firstPlacemarkPt = res.placemarks.firstOrNull()?.points?.firstOrNull()
                    val targetLat = firstOverlay?.centerLat ?: firstPlacemarkPt?.a
                    val targetLng = firstOverlay?.centerLng ?: firstPlacemarkPt?.b

                    var latestState: MapSessionState? = null
                    _mapState.update { curr ->
                        curr.copy(
                            groundOverlays = curr.groundOverlays + res.groundOverlays,
                            activeOverlayId = res.groundOverlays.lastOrNull()?.id ?: curr.activeOverlayId,
                            isOverlayAdjustOpen = res.groundOverlays.isNotEmpty() || curr.isOverlayAdjustOpen,
                            kmlPlacemarks = curr.kmlPlacemarks + res.placemarks,
                            cameraLat = targetLat ?: curr.cameraLat,
                            cameraLng = targetLng ?: curr.cameraLng,
                            cameraZoom = if (targetLat != null) 17.0f else curr.cameraZoom,
                            cameraMoveTrigger = if (targetLat != null) curr.cameraMoveTrigger + 1 else curr.cameraMoveTrigger,
                        ).also { latestState = it }
                    }
                    latestState?.let(::persistMapOverlayState)
                    val summary = buildList {
                        if (res.groundOverlays.isNotEmpty()) add("${res.groundOverlays.size} image overlay(s)")
                        if (res.placemarks.isNotEmpty()) add("${res.placemarks.size} KML feature(s)")
                        if (res.skippedMissingImages > 0) add("${res.skippedMissingImages} missing image(s) skipped")
                    }.joinToString(" • ")
                    emitMessage("Imported $summary")
                }
                .onFailure { err ->
                    emitMessage(err.localizedMessage ?: "Failed to import KML/KMZ")
                }
        }
    }

    fun selectActiveOverlay(overlayId: String) {
        var target: MapGroundOverlayModel? = null
        var latestState: MapSessionState? = null
        _mapState.update { curr ->
            val found = curr.groundOverlays.firstOrNull { it.id == overlayId } ?: return@update curr
            target = found
            curr.copy(
                activeOverlayId = overlayId,
                isOverlayAdjustOpen = true,
                groundOverlays = curr.groundOverlays.map {
                    if (it.id == overlayId) it.copy(isVisible = true) else it
                },
                cameraLat = found.centerLat,
                cameraLng = found.centerLng,
                cameraMoveTrigger = curr.cameraMoveTrigger + 1,
            ).also { latestState = it }
        }
        if (target != null) {
            latestState?.let(::persistMapOverlayState)
        }
    }

    fun updateOverlayTransform(updated: MapGroundOverlayModel, persist: Boolean) {
        var latestState: MapSessionState? = null
        _mapState.update { curr ->
            curr.copy(
                groundOverlays = curr.groundOverlays.map {
                    if (it.id == updated.id) updated else it
                }
            ).also { latestState = it }
        }
        if (persist) {
            latestState?.let(::persistMapOverlayState)
        }
    }

    fun toggleOverlayLock(overlayId: String) {
        var nowLocked: Boolean? = null
        var latestState: MapSessionState? = null
        _mapState.update { curr ->
            curr.copy(
                groundOverlays = curr.groundOverlays.map {
                    if (it.id == overlayId) {
                        val toggled = !it.isLocked
                        nowLocked = toggled
                        it.copy(isLocked = toggled)
                    } else it
                }
            ).also { latestState = it }
        }
        nowLocked?.let { locked ->
            latestState?.let(::persistMapOverlayState)
            emitMessage(
                if (locked) "Overlay locked — tap map to measure plots"
                else "Overlay unlocked for adjustment"
            )
        }
    }

    fun setOverlayAdjustOpen(open: Boolean) {
        _mapState.update { it.copy(isOverlayAdjustOpen = open) }
    }

    fun fitActiveOverlayToViewport(
        centerLat: Double,
        centerLng: Double,
        visibleLatSpanDeg: Double,
        visibleLngSpanDeg: Double,
    ) {
        var latestState: MapSessionState? = null
        _mapState.update { curr ->
            val active = curr.activeOverlay ?: return@update curr
            val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.05)
            val aspect = active.imageHeightPx.coerceAtLeast(1).toDouble() /
                active.imageWidthPx.coerceAtLeast(1).toDouble()
            val maxW = (visibleLngSpanDeg * 0.72 * cosLat).coerceIn(0.0001, 60.0)
            val maxH = (visibleLatSpanDeg * 0.72).coerceIn(0.0001, 60.0)
            val (fitLatSpan, fitLngSpan) = if (maxW * aspect <= maxH) {
                (maxW * aspect).coerceIn(0.00005, 80.0) to (maxW / cosLat).coerceIn(0.00005, 120.0)
            } else {
                maxH.coerceIn(0.00005, 80.0) to ((maxH / aspect) / cosLat).coerceIn(0.00005, 120.0)
            }
            val updated = active.copy(
                centerLat = centerLat.coerceIn(-85.0, 85.0),
                centerLng = centerLng,
                latSpanDeg = fitLatSpan,
                lngSpanDeg = fitLngSpan,
                isVisible = true,
            )
            curr.copy(
                groundOverlays = curr.groundOverlays.map { if (it.id == updated.id) updated else it }
            ).also { latestState = it }
        }
        latestState?.let {
            persistMapOverlayState(it)
            emitMessage("Centered overlay in current map view")
        }
    }

    fun scaleActiveOverlayBy(factor: Double) {
        var latestState: MapSessionState? = null
        _mapState.update { curr ->
            val active = curr.activeOverlay ?: return@update curr
            val updated = active.copy(
                latSpanDeg = (active.latSpanDeg * factor).coerceIn(0.00005, 80.0),
                lngSpanDeg = (active.lngSpanDeg * factor).coerceIn(0.00005, 120.0),
            )
            curr.copy(
                groundOverlays = curr.groundOverlays.map { if (it.id == updated.id) updated else it }
            ).also { latestState = it }
        }
        latestState?.let(::persistMapOverlayState)
    }

    fun removeOverlay(overlayId: String) {
        var removed: MapGroundOverlayModel? = null
        var latestState: MapSessionState? = null
        _mapState.update { curr ->
            removed = curr.groundOverlays.firstOrNull { it.id == overlayId }
            val remaining = curr.groundOverlays.filterNot { it.id == overlayId }
            val nextActiveId = if (curr.activeOverlayId == overlayId) {
                remaining.lastOrNull()?.id
            } else {
                curr.activeOverlayId
            }
            curr.copy(
                groundOverlays = remaining,
                activeOverlayId = nextActiveId,
                isOverlayAdjustOpen = if (remaining.isEmpty()) false else curr.isOverlayAdjustOpen,
            ).also { latestState = it }
        }
        removed?.let { ov ->
            latestState?.let(::persistMapOverlayState)
            viewModelScope.launch { repository.overlayStorage.deleteOverlayFile(ov.imagePath) }
            emitMessage("Removed overlay ${ov.name}")
        }
    }

    fun convertKmlPolygonsToDaagLayers() {
        val polyPlacemarks = _mapState.value.kmlPlacemarks.filter {
            it.geometryType == KmlGeometryType.POLYGON && it.points.size >= 3
        }
        if (polyPlacemarks.isEmpty()) {
            emitMessage("No KML polygons available to convert")
            return
        }
        val existingCount = _mapState.value.savedLayers.size
        val converted = polyPlacemarks.mapIndexed { idx, pm ->
            val geoPts = pm.points.map { GeoPoint(it.a, it.b) }
            val daag = pm.daagNumber.ifBlank { KmlKmzCodec.extractDaagNumber(pm.name) }
            val fallbackColor = LayerPalette[(existingCount + idx) % LayerPalette.size]
            val hex = pm.colorHex.takeIf { it.startsWith("#") && it.length == 7 } ?: String.format(
                "#%02X%02X%02X",
                (fallbackColor.red * 255).toInt(),
                (fallbackColor.green * 255).toInt(),
                (fallbackColor.blue * 255).toInt(),
            )
            PolygonLayer(
                id = "kml_${UUID.randomUUID().toString().take(8)}",
                name = pm.name.ifBlank { if (daag.isNotBlank()) "Daag $daag" else "Plot ${existingCount + idx + 1}" },
                daagNumber = daag,
                colorHex = hex,
                areaSqMeters = GeoMath.sphericalPolygonAreaSqMeters(geoPts),
                perimeterMeters = GeoMath.polygonPerimeterMeters(geoPts),
                points = pm.points,
            )
        }
        var latestState: MapSessionState? = null
        _mapState.update { curr ->
            curr.copy(
                savedLayers = curr.savedLayers + converted,
                highlightedLayerId = converted.firstOrNull()?.id ?: curr.highlightedLayerId,
                kmlPlacemarks = curr.kmlPlacemarks.filterNot { it.geometryType == KmlGeometryType.POLYGON },
            ).also { latestState = it }
        }
        latestState?.let(::persistMapOverlayState)
        emitMessage("Imported ${converted.size} KML plot(s) as Daag layers")
    }

    fun clearKmlPlacemarks() {
        var latestState: MapSessionState? = null
        _mapState.update { curr ->
            curr.copy(kmlPlacemarks = emptyList()).also { latestState = it }
        }
        latestState?.let(::persistMapOverlayState)
        emitMessage("Cleared KML vector features")
    }

    fun exportActiveOverlayAsKmz() {
        val state = _mapState.value
        val overlay = state.activeOverlay
        val exportLayers = buildList {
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
        if (overlay == null && exportLayers.isEmpty()) {
            emitMessage("Add an overlay or measure a plot first to export KMZ")
            return
        }
        viewModelScope.launch {
            val baseName = overlay?.name ?: "EasyArea_Plots"
            repository.overlayStorage.exportKmzFile(
                overlay = overlay,
                layers = exportLayers,
                fileNameBase = baseName,
            ).onSuccess { kmzFile ->
                PdfReportGenerator.shareFile(
                    context = getApplication(),
                    file = kmzFile,
                    mimeType = "application/vnd.google-earth.kmz",
                    chooserTitle = "Share KMZ Overlay",
                )
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "KMZ export failed")
            }
        }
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
                isGeoRefMode = false,
                geoRefControlPoints = emptyList(),
                geoHomography = null,
                pixelsPerFoot = map.calibrationPxPerFoot,
                editingLayerTemplate = null,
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

    fun toggleImageGeoRefMode() {
        _imageState.update { state ->
            val entering = !state.isGeoRefMode
            state.copy(
                isGeoRefMode = entering,
                isCalibrating = false,
                calibrationPoints = emptyList(),
                pendingCalibrationPixelDist = null,
            )
        }
    }

    fun onImageCanvasTap(point: PlanarPoint) {
        _imageState.update { state ->
            if (state.isGeoRefMode) {
                val baseLat = _mapState.value.cameraLat
                val baseLng = _mapState.value.cameraLng
                val cp = GeoRefControlPoint(
                    pixelX = point.x,
                    pixelY = point.y,
                    latitude = baseLat,
                    longitude = baseLng,
                )
                val updated = if (state.geoRefControlPoints.size < 4) {
                    state.geoRefControlPoints + cp
                } else {
                    state.geoRefControlPoints.drop(1) + cp
                }
                state.copy(geoRefControlPoints = updated)
            } else if (state.isCalibrating) {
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

    fun updateGeoRefControlPointCoords(index: Int, latitude: Double, longitude: Double) {
        _imageState.update { state ->
            if (index !in state.geoRefControlPoints.indices) return@update state
            val list = state.geoRefControlPoints.toMutableList()
            list[index] = list[index].copy(latitude = latitude, longitude = longitude)
            state.copy(geoRefControlPoints = list)
        }
    }

    fun moveGeoRefControlPointPixel(index: Int, updated: PlanarPoint) {
        _imageState.update { state ->
            if (index !in state.geoRefControlPoints.indices) return@update state
            val list = state.geoRefControlPoints.toMutableList()
            list[index] = list[index].copy(pixelX = updated.x, pixelY = updated.y)
            state.copy(geoRefControlPoints = list)
        }
    }

    fun clearGeoRefControlPoints() {
        _imageState.update {
            it.copy(geoRefControlPoints = emptyList(), geoHomography = null)
        }
    }

    fun applyGeoReferencing(): Boolean {
        val state = _imageState.value
        val result = GeoReferencingMath.solveTransform(state.geoRefControlPoints)
        return result.fold(
            onSuccess = { transform ->
                _imageState.update { curr ->
                    val recalculated = curr.savedLayers.map { layer ->
                        val geoPts = layer.points.map { transform.pixelToGeo(PlanarPoint(it.a, it.b)) }
                        layer.copy(
                            areaSqMeters = GeoMath.sphericalPolygonAreaSqMeters(geoPts),
                            perimeterMeters = GeoMath.polygonPerimeterMeters(geoPts),
                        )
                    }
                    curr.copy(
                        geoHomography = transform,
                        isGeoRefMode = false,
                        savedLayers = recalculated,
                    )
                }
                emitMessage("4-Point Geo-Referencing active (RMSE ${UnitRegistry.formatValue(transform.rmseMeters, 2)} m)")
                true
            },
            onFailure = { err ->
                emitMessage(err.localizedMessage ?: "Geo-Referencing failed")
                false
            }
        )
    }

    fun openGeoReferencedPlotsOnMap() {
        val state = _imageState.value
        val transform = state.geoHomography
        if (transform == null) {
            emitMessage("Apply 4-Point Geo-Referencing first")
            return
        }
        val sourceLayers = buildList {
            addAll(state.savedLayers)
            if (state.activePoints.size >= 3) {
                add(
                    PolygonLayer(
                        id = "georef_${UUID.randomUUID().toString().take(8)}",
                        name = "Mouza Plot",
                        colorHex = "#4F46E5",
                        areaSqMeters = state.activeAreaSqMeters,
                        perimeterMeters = state.activePerimeterMeters,
                        points = state.activePoints.map { MeasurementPoint(it.x, it.y) },
                    )
                )
            }
        }
        if (sourceLayers.isEmpty()) {
            val center = transform.pixelToGeo(
                PlanarPoint(
                    state.geoRefControlPoints.map { it.pixelX }.average(),
                    state.geoRefControlPoints.map { it.pixelY }.average(),
                )
            )
            moveMapCamera(center.latitude, center.longitude, 18f)
            _activeTab.value = AppTab.MAP
            emitMessage("Centered Map on Geo-Referenced Mouza")
            return
        }
        val geoLayers = sourceLayers.map { layer ->
            val geoPts = layer.points.map { transform.pixelToGeo(PlanarPoint(it.a, it.b)) }
            layer.copy(
                id = "map_${layer.id}",
                areaSqMeters = GeoMath.sphericalPolygonAreaSqMeters(geoPts),
                perimeterMeters = GeoMath.polygonPerimeterMeters(geoPts),
                points = geoPts.map { MeasurementPoint(it.latitude, it.longitude) },
            )
        }
        importGeoLayersToMap(geoLayers)
    }

    fun applyImageSplitLayers(parts: List<SplitPlanarPart>) {
        if (parts.isEmpty()) return
        val transform = _imageState.value.geoHomography
        val newLayers = parts.mapIndexed { idx, part ->
            val color = LayerPalette[idx % LayerPalette.size]
            val hex = String.format(
                "#%02X%02X%02X",
                (color.red * 255).toInt(),
                (color.green * 255).toInt(),
                (color.blue * 255).toInt(),
            )
            val areaM2 = if (transform != null) {
                GeoMath.sphericalPolygonAreaSqMeters(part.points.map { transform.pixelToGeo(it) })
            } else part.areaSqMeters
            val perimM = if (transform != null) {
                GeoMath.polygonPerimeterMeters(part.points.map { transform.pixelToGeo(it) })
            } else part.perimeterMeters

            PolygonLayer(
                id = "split_${UUID.randomUUID().toString().take(8)}",
                name = part.label,
                colorHex = hex,
                areaSqMeters = areaM2,
                perimeterMeters = perimM,
                points = part.points.map { MeasurementPoint(it.x, it.y) },
            )
        }
        _imageState.update {
            it.copy(
                savedLayers = it.savedLayers + newLayers,
                activePoints = emptyList(),
                highlightedLayerId = newLayers.firstOrNull()?.id,
            )
        }
        emitMessage("Plot split into ${newLayers.size} layers")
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

    fun insertImagePoint(insertIndex: Int, point: PlanarPoint) {
        _imageState.update { state ->
            state.copy(
                activePoints = PinAdjustMath.insertPointAt(state.activePoints, insertIndex, point),
                highlightedLayerId = null,
            )
        }
    }

    fun removeImagePoint(index: Int) {
        _imageState.update { state ->
            if (index !in state.activePoints.indices) return@update state
            state.copy(activePoints = PinAdjustMath.removePointAt(state.activePoints, index))
        }
    }

    fun moveCalibrationPoint(index: Int, updated: PlanarPoint) {
        _imageState.update { state ->
            if (index !in state.calibrationPoints.indices) return@update state
            val list = state.calibrationPoints.toMutableList()
            list[index] = updated
            val pxDist = if (list.size == 2) PlanarMath.pixelDistance(list[0], list[1]) else state.pendingCalibrationPixelDist
            state.copy(calibrationPoints = list, pendingCalibrationPixelDist = pxDist)
        }
    }

    fun loadImageLayerForEdit(layerId: String) {
        var loadedName: String? = null
        _imageState.update { state ->
            val target = state.savedLayers.firstOrNull { it.id == layerId } ?: return@update state
            loadedName = target.displayLabel()
            val remainingLayers = state.savedLayers.filterNot { it.id == layerId }.toMutableList()
            if (state.activePoints.size >= 3) {
                val tpl = state.editingLayerTemplate
                val nextIdx = remainingLayers.size + 1
                val color = LayerPalette[(nextIdx - 1) % LayerPalette.size]
                val hex = tpl?.colorHex ?: String.format(
                    "#%02X%02X%02X",
                    (color.red * 255).toInt(),
                    (color.green * 255).toInt(),
                    (color.blue * 255).toInt(),
                )
                remainingLayers.add(
                    PolygonLayer(
                        id = tpl?.id ?: "layer_${UUID.randomUUID().toString().take(8)}",
                        name = tpl?.name ?: "Dag Layer $nextIdx",
                        daagNumber = tpl?.daagNumber.orEmpty(),
                        colorHex = hex,
                        areaSqMeters = state.activeAreaSqMeters,
                        perimeterMeters = state.activePerimeterMeters,
                        points = state.activePoints.map { MeasurementPoint(it.x, it.y) },
                    )
                )
            }
            state.copy(
                savedLayers = remainingLayers,
                activePoints = target.points.map { PlanarPoint(it.a, it.b) },
                highlightedLayerId = null,
                editingLayerTemplate = target,
            )
        }
        loadedName?.let { name ->
            emitMessage("Editing \"$name\" pins — drag corners or tap + to adjust")
        }
    }

    fun undoImagePoint() {
        _imageState.update { state ->
            if (state.isGeoRefMode && state.geoRefControlPoints.isNotEmpty()) {
                state.copy(geoRefControlPoints = state.geoRefControlPoints.dropLast(1))
            } else if (state.isCalibrating && state.calibrationPoints.isNotEmpty()) {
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
                geoRefControlPoints = emptyList(),
                geoHomography = null,
                editingLayerTemplate = null,
            )
        }
    }

    fun addImageLayer() {
        _imageState.update { state ->
            if (state.activePoints.size < 3) {
                emitMessage("Tap at least 3 corners to add a layer")
                return@update state
            }
            val nextIdx = state.savedLayers.size + 1
            val tpl = state.editingLayerTemplate
            val color = LayerPalette[(nextIdx - 1) % LayerPalette.size]
            val hex = tpl?.colorHex ?: String.format(
                "#%02X%02X%02X",
                (color.red * 255).toInt(),
                (color.green * 255).toInt(),
                (color.blue * 255).toInt(),
            )
            val newLayer = PolygonLayer(
                id = tpl?.id ?: "layer_${UUID.randomUUID().toString().take(8)}",
                name = tpl?.name ?: "Dag Layer $nextIdx",
                daagNumber = tpl?.daagNumber.orEmpty(),
                colorHex = hex,
                areaSqMeters = state.activeAreaSqMeters,
                perimeterMeters = state.activePerimeterMeters,
                points = state.activePoints.map { MeasurementPoint(it.x, it.y) },
            )
            state.copy(
                savedLayers = state.savedLayers + newLayer,
                activePoints = emptyList(),
                highlightedLayerId = newLayer.id,
                editingLayerTemplate = null,
            )
        }
    }

    fun renameImageLayer(layer: PolygonLayer, daagNumber: String, plotName: String) {
        val cleanDaag = daagNumber.trim().take(32)
        val cleanName = plotName.trim().take(60).ifBlank {
            if (cleanDaag.isNotBlank()) "Daag $cleanDaag" else layer.name
        }
        _imageState.update { state ->
            state.copy(
                savedLayers = state.savedLayers.map { existing ->
                    if (existing.id == layer.id) {
                        existing.copy(daagNumber = cleanDaag, name = cleanName)
                    } else existing
                }
            )
        }
        emitMessage("Updated ${if (cleanDaag.isNotBlank()) "Daag $cleanDaag" else cleanName}")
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

    fun exportBackupZip(destUri: Uri) {
        viewModelScope.launch {
            BackupManager.exportToZipUri(getApplication(), repository, destUri)
                .onSuccess { summary ->
                    emitMessage("Backup exported (${summary.measurementsCount} logs, ${summary.customUnitsCount} units, ${summary.mapsCount} maps)")
                }
                .onFailure { err ->
                    emitMessage(err.localizedMessage ?: "Backup export failed")
                }
        }
    }

    fun importBackupZip(sourceUri: Uri) {
        viewModelScope.launch {
            BackupManager.restoreFromZipUri(getApplication(), repository, sourceUri)
                .onSuccess { summary ->
                    emitMessage("Restored ${summary.measurementsCount} logs, ${summary.customUnitsCount} units, ${summary.mapsCount} maps")
                }
                .onFailure { err ->
                    emitMessage(err.localizedMessage ?: "Backup restore failed")
                }
        }
    }
}
