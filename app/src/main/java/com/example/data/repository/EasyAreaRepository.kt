package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.data.CustomUnitModel
import com.example.data.LabelColorOption
import com.example.data.MapLayerType
import com.example.data.MapOverlayWorkspaceState
import com.example.data.MeasurementMode
import com.example.data.PolygonLayer
import com.example.data.SavedMeasurementModel
import com.example.data.UserMapModel
import com.example.data.UserPreferencesModel
import com.example.data.auth.GoogleAuthManager
import com.example.data.local.AppDatabase
import com.example.data.local.CustomUnitEntity
import com.example.data.local.MapImageStorage
import com.example.data.local.MapOverlayStorage
import com.example.data.local.SavedMeasurementEntity
import com.example.data.local.UserMapEntity
import com.example.data.local.UserPreferencesStore
import com.example.data.remote.FirestoreSyncRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID

sealed interface CloudSyncStatus {
    data object OfflineLocal : CloudSyncStatus
    data object Syncing : CloudSyncStatus
    data class Synced(val lastSyncedMillis: Long) : CloudSyncStatus
    data class SyncError(val message: String) : CloudSyncStatus
}

data class LocalBackupSnapshot(
    val measurements: List<SavedMeasurementModel>,
    val customUnits: List<CustomUnitModel>,
    val userMaps: List<UserMapModel>,
    val preferences: UserPreferencesModel,
)

class EasyAreaRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db = AppDatabase.getInstance(appContext)
    private val measurementDao = db.savedMeasurementDao()
    private val customUnitDao = db.customUnitDao()
    private val userMapDao = db.userMapDao()
    private val prefsStore = UserPreferencesStore(appContext)
    val imageStorage = MapImageStorage(appContext)
    val overlayStorage = MapOverlayStorage(appContext)
    private val remoteSync = FirestoreSyncRepository(appContext)

    private val json = Json { ignoreUnknownKeys = true }
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeSyncJob: Job? = null

    private val _syncStatus = MutableStateFlow<CloudSyncStatus>(CloudSyncStatus.OfflineLocal)
    val syncStatus: StateFlow<CloudSyncStatus> = _syncStatus.asStateFlow()

    val preferencesFlow: Flow<UserPreferencesModel> = prefsStore.preferencesFlow

    val mapOverlayStateFlow: Flow<MapOverlayWorkspaceState> = prefsStore.mapOverlayStateFlow

    val measurementsFlow: Flow<List<SavedMeasurementModel>> =
        measurementDao.observeAll().map { entities ->
            entities.map { entity -> entity.toDomain() }
        }

    val customUnitsFlow: Flow<List<CustomUnitModel>> =
        customUnitDao.observeAll().map { entities ->
            entities.map { it.toDomain() }
        }

    private val builtInDimensionsFlow: Flow<Pair<Int, Int>> = flow {
        emit(imageStorage.getBuiltInAssetDimensions())
    }

    val galleryMapsFlow: Flow<List<UserMapModel>> = combine(
        builtInDimensionsFlow,
        prefsStore.joyraCalibrationFlow,
        userMapDao.observeAll(),
    ) { (w, h), joyraPxPerFt, userEntities ->
        val builtIn = UserMapModel(
            id = MapImageStorage.BUILTIN_JOYRA_ID,
            name = "Joyra-67 (Default Mouza)",
            widthPx = w,
            heightPx = h,
            calibrationPxPerFoot = joyraPxPerFt,
            assetName = MapImageStorage.BUILTIN_JOYRA_ASSET,
            isBuiltIn = true,
        )
        listOf(builtIn) + userEntities.map { it.toDomain() }
    }

    fun startCloudAutoSync(userId: String) {
        if (userId.isBlank()) return
        stopCloudAutoSync()
        _syncStatus.value = CloudSyncStatus.Syncing
        activeSyncJob = syncScope.launch {
            try {
                // Initial upload of local offline records when user signs in
                pushAllLocalToCloud()

                // Real-time cloud listeners merging into Room / DataStore
                launch {
                    remoteSync.observeMeasurements(userId)
                        .catch { e ->
                            if (e is CancellationException) throw e
                            _syncStatus.value = CloudSyncStatus.SyncError(
                                e.localizedMessage ?: "Measurement sync failed"
                            )
                        }
                        .collect { remoteList ->
                            val localById = measurementDao.getAllOnce().associateBy { it.id }
                            remoteList.forEach { remote ->
                                val local = localById[remote.id]
                                if (local == null || remote.updatedAtMillis >= local.updatedAtMillis) {
                                    measurementDao.upsert(remote.toEntity(synced = true))
                                }
                            }
                            _syncStatus.value = CloudSyncStatus.Synced(System.currentTimeMillis())
                        }
                }

                launch {
                    remoteSync.observeCustomUnits(userId)
                        .catch { e ->
                            if (e is CancellationException) throw e
                            Log.w("EasyAreaSync", "Custom units listener warning", e)
                        }
                        .collect { remoteUnits ->
                            if (remoteUnits.isNotEmpty()) {
                                customUnitDao.upsertAll(remoteUnits.map { it.toEntity() })
                            }
                        }
                }

                launch {
                    remoteSync.observeUserMaps(userId)
                        .catch { e ->
                            if (e is CancellationException) throw e
                            Log.w("EasyAreaSync", "User maps listener warning", e)
                        }
                        .collect { remoteMaps ->
                            remoteMaps.take(3).forEach { doc ->
                                val b64 = doc.imageBase64
                                val restoredPath = if (!b64.isNullOrBlank()) {
                                    imageStorage.restoreFromBase64IfMissing(doc.id, b64)
                                } else null
                                if (!restoredPath.isNullOrBlank()) {
                                    val domain = doc.toDomain(restoredPath)
                                    userMapDao.upsert(domain.toEntity())
                                }
                            }
                        }
                }

                launch {
                    remoteSync.observePreferences(userId)
                        .catch { e ->
                            if (e is CancellationException) throw e
                            Log.w("EasyAreaSync", "Preferences listener warning", e)
                        }
                        .collect { remotePrefs ->
                            if (remotePrefs != null) {
                                prefsStore.applyAll(remotePrefs)
                            }
                        }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _syncStatus.value = CloudSyncStatus.SyncError(e.localizedMessage ?: "Sync error")
            }
        }
    }

    fun stopCloudAutoSync() {
        activeSyncJob?.cancel()
        activeSyncJob = null
        _syncStatus.value = CloudSyncStatus.OfflineLocal
    }

    suspend fun pushAllLocalToCloud() {
        val uid = GoogleAuthManager.currentUserOrNull()?.uid ?: return
        _syncStatus.value = CloudSyncStatus.Syncing
        measurementDao.getAllOnce().forEach { entity ->
            val res = remoteSync.upsertMeasurement(entity.toDomain())
            if (res.isSuccess) measurementDao.markSynced(entity.id)
        }
        customUnitDao.getAllOnce().forEach { entity ->
            remoteSync.upsertCustomUnit(entity.toDomain())
        }
        userMapDao.getAllOnce().take(3).forEach { entity ->
            val b64 = imageStorage.encodeLocalFileToBase64(entity.localFilePath)
            remoteSync.upsertUserMap(entity.toDomain(), b64)
        }
        remoteSync.savePreferences(prefsStore.preferencesFlow.first())
        _syncStatus.value = CloudSyncStatus.Synced(System.currentTimeMillis())
    }

    suspend fun saveMeasurement(model: SavedMeasurementModel): SavedMeasurementModel {
        val id = model.id.ifBlank { "meas_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        val now = System.currentTimeMillis()
        val finalModel = model.copy(id = id, updatedAtMillis = now)
        measurementDao.upsert(finalModel.toEntity(synced = false))

        if (GoogleAuthManager.currentUserOrNull() != null) {
            val res = remoteSync.upsertMeasurement(finalModel)
            if (res.isSuccess) {
                measurementDao.markSynced(id)
                _syncStatus.value = CloudSyncStatus.Synced(System.currentTimeMillis())
                return finalModel.copy(syncedToCloud = true)
            }
        }
        return finalModel
    }

    suspend fun deleteMeasurement(id: String) {
        measurementDao.deleteById(id)
        if (GoogleAuthManager.currentUserOrNull() != null) {
            remoteSync.deleteMeasurement(id)
        }
    }

    suspend fun addCustomUnit(name: String, symbol: String, sqMetersFactor: Double): Result<CustomUnitModel> {
        val cleanName = name.trim().take(50)
        val cleanSymbol = symbol.trim().take(20)
        if (cleanName.isBlank() || cleanSymbol.isBlank() || sqMetersFactor <= 0.0) {
            return Result.failure(IllegalArgumentException("Enter valid unit name, symbol, and factor > 0"))
        }
        val now = System.currentTimeMillis()
        val unit = CustomUnitModel(
            id = "unit_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            name = cleanName,
            symbol = cleanSymbol,
            sqMetersFactor = sqMetersFactor,
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        customUnitDao.upsert(unit.toEntity())
        if (GoogleAuthManager.currentUserOrNull() != null) {
            remoteSync.upsertCustomUnit(unit)
        }
        return Result.success(unit)
    }

    suspend fun deleteCustomUnit(id: String) {
        customUnitDao.deleteById(id)
        if (GoogleAuthManager.currentUserOrNull() != null) {
            remoteSync.deleteCustomUnit(id)
        }
    }

    suspend fun addUserMap(name: String, uri: Uri): Result<UserMapModel> {
        val currentMaps = userMapDao.getAllOnce()
        if (currentMaps.size >= 3) {
            return Result.failure(IllegalStateException("Maximum 3 custom maps allowed. Delete one first."))
        }
        val id = "map_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val processed = imageStorage.saveCompressedFromUri(id, uri).getOrElse {
            return Result.failure(it)
        }
        val now = System.currentTimeMillis()
        val mapModel = UserMapModel(
            id = id,
            name = name.trim().take(100).ifBlank { "Blueprint ${currentMaps.size + 1}" },
            widthPx = processed.widthPx,
            heightPx = processed.heightPx,
            calibrationPxPerFoot = 0.0,
            localFilePath = processed.localPath,
            isBuiltIn = false,
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        userMapDao.upsert(mapModel.toEntity())
        if (GoogleAuthManager.currentUserOrNull() != null) {
            remoteSync.upsertUserMap(mapModel, processed.base64ForCloud)
        }
        return Result.success(mapModel)
    }

    suspend fun updateMapCalibration(mapId: String, pixelsPerFoot: Double) {
        if (pixelsPerFoot <= 0.0) return
        if (mapId == MapImageStorage.BUILTIN_JOYRA_ID) {
            prefsStore.setJoyraCalibration(pixelsPerFoot)
        } else {
            val now = System.currentTimeMillis()
            userMapDao.updateCalibration(mapId, pixelsPerFoot, now)
            if (GoogleAuthManager.currentUserOrNull() != null) {
                val updated = userMapDao.getAllOnce().firstOrNull { it.id == mapId }?.toDomain()
                if (updated != null) {
                    val b64 = updated.localFilePath?.let { imageStorage.encodeLocalFileToBase64(it) }
                    remoteSync.upsertUserMap(updated, b64)
                }
            }
        }
    }

    suspend fun deleteUserMap(map: UserMapModel) {
        if (map.isBuiltIn) return
        userMapDao.deleteById(map.id)
        map.localFilePath?.let { imageStorage.deleteLocalFile(it) }
        if (GoogleAuthManager.currentUserOrNull() != null) {
            remoteSync.deleteUserMap(map.id)
        }
    }

    suspend fun updatePreferredUnit(unitId: String) {
        prefsStore.setPreferredUnit(unitId)
        pushPreferencesIfSignedIn()
    }

    suspend fun updateLabelColor(option: LabelColorOption) {
        prefsStore.setLabelColor(option)
        pushPreferencesIfSignedIn()
    }

    suspend fun updateMapType(mapType: MapLayerType) {
        prefsStore.setMapType(mapType)
        pushPreferencesIfSignedIn()
    }

    suspend fun saveMapOverlayState(state: MapOverlayWorkspaceState) {
        prefsStore.saveMapOverlayState(state)
    }

    private suspend fun pushPreferencesIfSignedIn() {
        if (GoogleAuthManager.currentUserOrNull() == null) return
        val latest = prefsStore.preferencesFlow.first()
        remoteSync.savePreferences(latest)
    }

    suspend fun syncCurrentPreferences(prefs: UserPreferencesModel) {
        if (GoogleAuthManager.currentUserOrNull() != null) {
            remoteSync.savePreferences(prefs)
        }
    }

    suspend fun exportLocalSnapshot(): LocalBackupSnapshot = LocalBackupSnapshot(
        measurements = measurementDao.getAllOnce().map { it.toDomain() },
        customUnits = customUnitDao.getAllOnce().map { it.toDomain() },
        userMaps = userMapDao.getAllOnce().map { it.toDomain() },
        preferences = prefsStore.preferencesFlow.first(),
    )

    suspend fun importLocalSnapshot(
        measurements: List<SavedMeasurementModel>,
        customUnits: List<CustomUnitModel>,
        userMaps: List<UserMapModel>,
        preferences: UserPreferencesModel,
    ) {
        if (measurements.isNotEmpty()) {
            measurementDao.upsertAll(measurements.map { it.toEntity(synced = false) })
        }
        if (customUnits.isNotEmpty()) {
            customUnitDao.upsertAll(customUnits.map { it.toEntity() })
        }
        userMaps.forEach { map ->
            userMapDao.upsert(map.toEntity())
        }
        prefsStore.applyAll(preferences)
        if (GoogleAuthManager.currentUserOrNull() != null) {
            pushAllLocalToCloud()
        }
    }

    private fun SavedMeasurementEntity.toDomain(): SavedMeasurementModel {
        val decodedLayers = runCatching {
            json.decodeFromString<List<PolygonLayer>>(layersJson)
        }.getOrDefault(emptyList())
        return SavedMeasurementModel(
            id = id,
            title = title,
            mode = MeasurementMode.fromRaw(mode),
            preferredUnitId = preferredUnitId,
            totalAreaSqMeters = totalAreaSqMeters,
            totalPerimeterMeters = totalPerimeterMeters,
            calibrationPxPerFoot = calibrationPxPerFoot,
            mapId = mapId,
            cameraLat = cameraLat,
            cameraLng = cameraLng,
            cameraZoom = cameraZoom,
            layers = decodedLayers,
            createdAtMillis = createdAtMillis,
            updatedAtMillis = updatedAtMillis,
            syncedToCloud = syncedToCloud,
        )
    }

    private fun SavedMeasurementModel.toEntity(synced: Boolean): SavedMeasurementEntity =
        SavedMeasurementEntity(
            id = id,
            title = title,
            mode = mode.name,
            preferredUnitId = preferredUnitId,
            totalAreaSqMeters = totalAreaSqMeters,
            totalPerimeterMeters = totalPerimeterMeters,
            calibrationPxPerFoot = calibrationPxPerFoot,
            mapId = mapId,
            cameraLat = cameraLat,
            cameraLng = cameraLng,
            cameraZoom = cameraZoom,
            layersJson = json.encodeToString(layers),
            createdAtMillis = createdAtMillis,
            updatedAtMillis = updatedAtMillis,
            syncedToCloud = synced,
        )

    private fun CustomUnitEntity.toDomain() = CustomUnitModel(
        id = id,
        name = name,
        symbol = symbol,
        sqMetersFactor = sqMetersFactor,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
    )

    private fun CustomUnitModel.toEntity() = CustomUnitEntity(
        id = id,
        name = name,
        symbol = symbol,
        sqMetersFactor = sqMetersFactor,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
    )

    private fun UserMapEntity.toDomain() = UserMapModel(
        id = id,
        name = name,
        widthPx = widthPx,
        heightPx = heightPx,
        calibrationPxPerFoot = calibrationPxPerFoot,
        localFilePath = localFilePath,
        isBuiltIn = false,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
    )

    private fun UserMapModel.toEntity() = UserMapEntity(
        id = id,
        name = name,
        widthPx = widthPx,
        heightPx = heightPx,
        calibrationPxPerFoot = calibrationPxPerFoot,
        localFilePath = localFilePath.orEmpty(),
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
    )
}
