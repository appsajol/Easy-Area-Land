package com.example.data.export

import android.content.Context
import android.net.Uri
import com.example.data.CustomUnitModel
import com.example.data.LabelColorOption
import com.example.data.MapLayerType
import com.example.data.MeasurementMode
import com.example.data.PolygonLayer
import com.example.data.SavedMeasurementModel
import com.example.data.UserMapModel
import com.example.data.UserPreferencesModel
import com.example.data.repository.EasyAreaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupMeasurementDto(
    val id: String,
    val title: String,
    val mode: String,
    val preferredUnitId: String,
    val totalAreaSqMeters: Double,
    val totalPerimeterMeters: Double,
    val calibrationPxPerFoot: Double = 0.0,
    val mapId: String? = null,
    val cameraLat: Double? = null,
    val cameraLng: Double? = null,
    val cameraZoom: Float? = null,
    val layers: List<PolygonLayer> = emptyList(),
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Serializable
data class BackupUnitDto(
    val id: String,
    val name: String,
    val symbol: String,
    val sqMetersFactor: Double,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Serializable
data class BackupMapDto(
    val id: String,
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val calibrationPxPerFoot: Double,
    val zipImageEntry: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Serializable
data class BackupPrefsDto(
    val preferredUnitId: String,
    val labelColor: String,
    val mapType: String,
)

@Serializable
data class EasyAreaBackupBundle(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val preferences: BackupPrefsDto,
    val measurements: List<BackupMeasurementDto>,
    val customUnits: List<BackupUnitDto>,
    val userMaps: List<BackupMapDto>,
)

data class BackupSummary(
    val measurementsCount: Int,
    val customUnitsCount: Int,
    val mapsCount: Int,
)

object BackupManager {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    suspend fun exportToZipUri(
        context: Context,
        repository: EasyAreaRepository,
        destUri: Uri,
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val snapshot = repository.exportLocalSnapshot()
            val mapDtos = snapshot.userMaps.mapNotNull { map ->
                if (map.isBuiltIn) return@mapNotNull null
                val entryName = map.localFilePath?.let { path ->
                    if (File(path).exists()) "maps/${map.id}.jpg" else null
                }
                BackupMapDto(
                    id = map.id,
                    name = map.name,
                    widthPx = map.widthPx,
                    heightPx = map.heightPx,
                    calibrationPxPerFoot = map.calibrationPxPerFoot,
                    zipImageEntry = entryName,
                    createdAtMillis = map.createdAtMillis,
                    updatedAtMillis = map.updatedAtMillis,
                )
            }

            val bundle = EasyAreaBackupBundle(
                preferences = BackupPrefsDto(
                    preferredUnitId = snapshot.preferences.preferredUnitId,
                    labelColor = snapshot.preferences.labelColor.name,
                    mapType = snapshot.preferences.mapType.name,
                ),
                measurements = snapshot.measurements.map { m ->
                    BackupMeasurementDto(
                        id = m.id,
                        title = m.title,
                        mode = m.mode.name,
                        preferredUnitId = m.preferredUnitId,
                        totalAreaSqMeters = m.totalAreaSqMeters,
                        totalPerimeterMeters = m.totalPerimeterMeters,
                        calibrationPxPerFoot = m.calibrationPxPerFoot,
                        mapId = m.mapId,
                        cameraLat = m.cameraLat,
                        cameraLng = m.cameraLng,
                        cameraZoom = m.cameraZoom,
                        layers = m.layers,
                        createdAtMillis = m.createdAtMillis,
                        updatedAtMillis = m.updatedAtMillis,
                    )
                },
                customUnits = snapshot.customUnits.map { u ->
                    BackupUnitDto(
                        id = u.id,
                        name = u.name,
                        symbol = u.symbol,
                        sqMetersFactor = u.sqMetersFactor,
                        createdAtMillis = u.createdAtMillis,
                        updatedAtMillis = u.updatedAtMillis,
                    )
                },
                userMaps = mapDtos,
            )

            val outStream = context.contentResolver.openOutputStream(destUri)
                ?: error("Could not open backup destination.")
            ZipOutputStream(outStream).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(json.encodeToString(bundle).toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                snapshot.userMaps.forEach { map ->
                    val path = map.localFilePath ?: return@forEach
                    val file = File(path)
                    if (file.exists()) {
                        zip.putNextEntry(ZipEntry("maps/${map.id}.jpg"))
                        file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }

            BackupSummary(
                measurementsCount = bundle.measurements.size,
                customUnitsCount = bundle.customUnits.size,
                mapsCount = bundle.userMaps.size,
            )
        }
    }

    suspend fun restoreFromZipUri(
        context: Context,
        repository: EasyAreaRepository,
        sourceUri: Uri,
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(sourceUri)
                ?: error("Could not read selected backup file.")

            var manifestJson: String? = null
            val extractedMapImages = mutableMapOf<String, ByteArray>()

            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val name = entry.name
                        val baos = ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var len = zip.read(buf)
                        while (len > 0) {
                            baos.write(buf, 0, len)
                            len = zip.read(buf)
                        }
                        if (name == "manifest.json") {
                            manifestJson = baos.toString(Charsets.UTF_8.name())
                        } else if (name.startsWith("maps/")) {
                            extractedMapImages[name] = baos.toByteArray()
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            val rawManifest = manifestJson
                ?: error("Invalid Easy Area backup archive (manifest.json missing).")
            val bundle = json.decodeFromString<EasyAreaBackupBundle>(rawManifest)

            val restoredMaps = bundle.userMaps.mapNotNull { dto ->
                val bytes = dto.zipImageEntry?.let { extractedMapImages[it] } ?: return@mapNotNull null
                val localPath = repository.imageStorage.restoreBytesToFile(dto.id, bytes) ?: return@mapNotNull null
                UserMapModel(
                    id = dto.id,
                    name = dto.name,
                    widthPx = dto.widthPx,
                    heightPx = dto.heightPx,
                    calibrationPxPerFoot = dto.calibrationPxPerFoot,
                    localFilePath = localPath,
                    isBuiltIn = false,
                    createdAtMillis = dto.createdAtMillis,
                    updatedAtMillis = dto.updatedAtMillis,
                )
            }

            val restoredMeasurements = bundle.measurements.map { dto ->
                SavedMeasurementModel(
                    id = dto.id,
                    title = dto.title,
                    mode = MeasurementMode.fromRaw(dto.mode),
                    preferredUnitId = dto.preferredUnitId,
                    totalAreaSqMeters = dto.totalAreaSqMeters,
                    totalPerimeterMeters = dto.totalPerimeterMeters,
                    calibrationPxPerFoot = dto.calibrationPxPerFoot,
                    mapId = dto.mapId,
                    cameraLat = dto.cameraLat,
                    cameraLng = dto.cameraLng,
                    cameraZoom = dto.cameraZoom,
                    layers = dto.layers,
                    createdAtMillis = dto.createdAtMillis,
                    updatedAtMillis = dto.updatedAtMillis,
                    syncedToCloud = false,
                )
            }

            val restoredUnits = bundle.customUnits.map { dto ->
                CustomUnitModel(
                    id = dto.id,
                    name = dto.name,
                    symbol = dto.symbol,
                    sqMetersFactor = dto.sqMetersFactor,
                    createdAtMillis = dto.createdAtMillis,
                    updatedAtMillis = dto.updatedAtMillis,
                )
            }

            val restoredPrefs = UserPreferencesModel(
                preferredUnitId = bundle.preferences.preferredUnitId,
                labelColor = LabelColorOption.fromRaw(bundle.preferences.labelColor),
                mapType = MapLayerType.fromRaw(bundle.preferences.mapType),
            )

            repository.importLocalSnapshot(
                measurements = restoredMeasurements,
                customUnits = restoredUnits,
                userMaps = restoredMaps,
                preferences = restoredPrefs,
            )

            BackupSummary(
                measurementsCount = restoredMeasurements.size,
                customUnitsCount = restoredUnits.size,
                mapsCount = restoredMaps.size,
            )
        }
    }
}
