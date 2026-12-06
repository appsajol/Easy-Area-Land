package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.CustomUnitModel
import com.example.data.LabelColorOption
import com.example.data.MapLayerType
import com.example.data.MeasurementMode
import com.example.data.MeasurementPoint
import com.example.data.PolygonLayer
import com.example.data.SavedMeasurementModel
import com.example.data.UserMapModel
import com.example.data.UserPreferencesModel
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FirestoreMeasurementDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val mode: String = "IMAGE",
    val preferredUnitId: String = "shotok",
    val totalAreaSqMeters: Double = 0.0,
    val totalPerimeterMeters: Double = 0.0,
    val calibrationPxPerFoot: Double? = null,
    val mapId: String? = null,
    val cameraLat: Double? = null,
    val cameraLng: Double? = null,
    val cameraZoom: Double? = null,
    val layers: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): SavedMeasurementModel {
        val parsedLayers = layers.mapIndexed { index, layerMap ->
            val rawPoints = (layerMap["points"] as? List<*>) ?: emptyList<Any?>()
            val pts = rawPoints.mapNotNull { item ->
                val ptMap = item as? Map<*, *> ?: return@mapNotNull null
                val a = (ptMap["a"] as? Number)?.toDouble() ?: return@mapNotNull null
                val b = (ptMap["b"] as? Number)?.toDouble() ?: return@mapNotNull null
                MeasurementPoint(a = a, b = b)
            }
            PolygonLayer(
                id = (layerMap["id"] as? String).orEmpty().ifBlank { "layer_${index + 1}" },
                name = (layerMap["name"] as? String).orEmpty().ifBlank { "Layer ${index + 1}" },
                colorHex = (layerMap["colorHex"] as? String).orEmpty().ifBlank { "#4F46E5" },
                areaSqMeters = (layerMap["areaSqMeters"] as? Number)?.toDouble() ?: 0.0,
                perimeterMeters = (layerMap["perimeterMeters"] as? Number)?.toDouble() ?: 0.0,
                points = pts,
                daagNumber = (layerMap["daagNumber"] as? String).orEmpty(),
            )
        }
        return SavedMeasurementModel(
            id = id,
            title = title,
            mode = MeasurementMode.fromRaw(mode),
            preferredUnitId = preferredUnitId.ifBlank { "shotok" },
            totalAreaSqMeters = totalAreaSqMeters,
            totalPerimeterMeters = totalPerimeterMeters,
            calibrationPxPerFoot = calibrationPxPerFoot ?: 0.0,
            mapId = mapId,
            cameraLat = cameraLat,
            cameraLng = cameraLng,
            cameraZoom = cameraZoom?.toFloat(),
            layers = parsedLayers,
            createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
            syncedToCloud = true,
        )
    }

    companion object {
        fun toCreateMap(userId: String, model: SavedMeasurementModel): Map<String, Any> {
            val layerMaps = model.layers.take(50).map { layer ->
                mapOf(
                    "id" to layer.id,
                    "name" to layer.name,
                    "daagNumber" to layer.daagNumber,
                    "colorHex" to layer.colorHex,
                    "areaSqMeters" to layer.areaSqMeters.coerceAtLeast(0.0),
                    "perimeterMeters" to layer.perimeterMeters.coerceAtLeast(0.0),
                    "points" to layer.points.map { mapOf("a" to it.a, "b" to it.b) },
                )
            }
            return mapOf(
                "userId" to userId,
                "title" to model.title.trim().take(120).ifBlank { "Measurement" },
                "mode" to model.mode.name,
                "preferredUnitId" to model.preferredUnitId.take(40).ifBlank { "shotok" },
                "totalAreaSqMeters" to model.totalAreaSqMeters.coerceAtLeast(0.0),
                "totalPerimeterMeters" to model.totalPerimeterMeters.coerceAtLeast(0.0),
                "calibrationPxPerFoot" to model.calibrationPxPerFoot.coerceAtLeast(0.0),
                "mapId" to model.mapId?.take(120),
                "cameraLat" to model.cameraLat?.coerceIn(-90.0, 90.0),
                "cameraLng" to model.cameraLng?.coerceIn(-180.0, 180.0),
                "cameraZoom" to model.cameraZoom?.toDouble()?.coerceIn(0.0, 25.0),
                "layers" to layerMaps,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>
        }

        fun toUpdateMap(model: SavedMeasurementModel): Map<String, Any> {
            val layerMaps = model.layers.take(50).map { layer ->
                mapOf(
                    "id" to layer.id,
                    "name" to layer.name,
                    "daagNumber" to layer.daagNumber,
                    "colorHex" to layer.colorHex,
                    "areaSqMeters" to layer.areaSqMeters.coerceAtLeast(0.0),
                    "perimeterMeters" to layer.perimeterMeters.coerceAtLeast(0.0),
                    "points" to layer.points.map { mapOf("a" to it.a, "b" to it.b) },
                )
            }
            return mapOf(
                "title" to model.title.trim().take(120).ifBlank { "Measurement" },
                "mode" to model.mode.name,
                "preferredUnitId" to model.preferredUnitId.take(40).ifBlank { "shotok" },
                "totalAreaSqMeters" to model.totalAreaSqMeters.coerceAtLeast(0.0),
                "totalPerimeterMeters" to model.totalPerimeterMeters.coerceAtLeast(0.0),
                "calibrationPxPerFoot" to model.calibrationPxPerFoot.coerceAtLeast(0.0),
                "mapId" to model.mapId?.take(120),
                "cameraLat" to model.cameraLat?.coerceIn(-90.0, 90.0),
                "cameraLng" to model.cameraLng?.coerceIn(-180.0, 180.0),
                "cameraZoom" to model.cameraZoom?.toDouble()?.coerceIn(0.0, 25.0),
                "layers" to layerMaps,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreCustomUnitDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val symbol: String = "",
    val sqMetersFactor: Double = 1.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): CustomUnitModel = CustomUnitModel(
        id = id,
        name = name,
        symbol = symbol,
        sqMetersFactor = sqMetersFactor.takeIf { it > 0.0 } ?: 1.0,
        createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    )

    companion object {
        fun toCreateMap(userId: String, unit: CustomUnitModel): Map<String, Any> = mapOf(
            "userId" to userId,
            "name" to unit.name.trim().take(50),
            "symbol" to unit.symbol.trim().take(20),
            "sqMetersFactor" to unit.sqMetersFactor.coerceIn(0.000001, 1_000_000_000.0),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreUserMapDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val widthPx: Long = 1000L,
    val heightPx: Long = 1000L,
    val calibrationPxPerFoot: Double? = null,
    val imageBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(localPath: String): UserMapModel = UserMapModel(
        id = id,
        name = name,
        widthPx = widthPx.toInt().coerceAtLeast(1),
        heightPx = heightPx.toInt().coerceAtLeast(1),
        calibrationPxPerFoot = calibrationPxPerFoot ?: 0.0,
        localFilePath = localPath,
        isBuiltIn = false,
        createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    )

    companion object {
        fun toCreateMap(userId: String, map: UserMapModel, base64: String?): Map<String, Any> = mapOf(
            "userId" to userId,
            "name" to map.name.trim().take(100).ifBlank { "Custom Map" },
            "widthPx" to map.widthPx.coerceIn(1, 10000),
            "heightPx" to map.heightPx.coerceIn(1, 10000),
            "calibrationPxPerFoot" to map.calibrationPxPerFoot.coerceAtLeast(0.0),
            "imageBase64" to base64?.takeIf { it.length <= 750000 },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>

        fun toUpdateMap(map: UserMapModel, base64: String?): Map<String, Any> = mapOf(
            "name" to map.name.trim().take(100).ifBlank { "Custom Map" },
            "widthPx" to map.widthPx.coerceIn(1, 10000),
            "heightPx" to map.heightPx.coerceIn(1, 10000),
            "calibrationPxPerFoot" to map.calibrationPxPerFoot.coerceAtLeast(0.0),
            "imageBase64" to base64?.takeIf { it.length <= 750000 },
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FirestorePreferencesDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val preferredUnitId: String = "shotok",
    val labelColorName: String = "WHITE",
    val mapType: String = "SATELLITE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): UserPreferencesModel = UserPreferencesModel(
        preferredUnitId = preferredUnitId.ifBlank { "shotok" },
        labelColor = LabelColorOption.fromRaw(labelColorName),
        mapType = MapLayerType.fromRaw(mapType),
    )

    companion object {
        fun toCreateMap(userId: String, prefs: UserPreferencesModel): Map<String, Any> = mapOf(
            "userId" to userId,
            "preferredUnitId" to prefs.preferredUnitId.take(40).ifBlank { "shotok" },
            "labelColorName" to prefs.labelColor.name,
            "mapType" to prefs.mapType.name,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )

        fun toUpdateMap(prefs: UserPreferencesModel): Map<String, Any> = mapOf(
            "preferredUnitId" to prefs.preferredUnitId.take(40).ifBlank { "shotok" },
            "labelColorName" to prefs.labelColor.name,
            "mapType" to prefs.mapType.name,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }
}
