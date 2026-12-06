package com.example.data

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

enum class MeasurementMode {
    MAP,
    IMAGE,
    SHAPE;

    companion object {
        fun fromRaw(raw: String?): MeasurementMode =
            entries.firstOrNull { it.name == raw } ?: IMAGE
    }
}

enum class LabelColorOption(val label: String, val color: Color) {
    WHITE("White", Color(0xFFFFFFFF)),
    BLACK("Black", Color(0xFF0F172A)),
    RED("Red", Color(0xFFE11D48)),
    BLUE("Blue", Color(0xFF2563EB)),
    YELLOW("Yellow", Color(0xFFFACC15));

    companion object {
        fun fromRaw(raw: String?): LabelColorOption =
            entries.firstOrNull { it.name == raw } ?: WHITE
    }
}

enum class MapLayerType(val label: String, val attribution: String) {
    STANDARD("OSM Street", "© OpenStreetMap contributors"),
    SATELLITE("Esri Satellite", "© Esri World Imagery"),
    ESRI_TRANSPORT("Esri Transport", "© Esri Imagery & Transportation"),
    CARTO_VOYAGER("Carto Voyager", "© CartoDB • © OpenStreetMap"),
    OPEN_TOPO("OpenTopoMap", "© OpenTopoMap (CC-BY-SA)");

    companion object {
        fun fromRaw(raw: String?): MapLayerType =
            entries.firstOrNull { it.name == raw } ?: SATELLITE
    }
}

@Serializable
data class MeasurementPoint(
    val a: Double, // latitude in MAP mode, pixelX in IMAGE mode
    val b: Double, // longitude in MAP mode, pixelY in IMAGE mode
)

@Serializable
data class PolygonLayer(
    val id: String,
    val name: String,
    val colorHex: String,
    val areaSqMeters: Double,
    val perimeterMeters: Double,
    val points: List<MeasurementPoint>,
    val daagNumber: String = "",
) {
    /** Returns a concise label prioritizing Daag number when available. */
    fun displayLabel(): String = when {
        daagNumber.isNotBlank() && name.isNotBlank() &&
            !name.equals("Daag $daagNumber", ignoreCase = true) &&
            !name.equals(daagNumber, ignoreCase = true) -> "Daag $daagNumber • $name"
        daagNumber.isNotBlank() -> "Daag $daagNumber"
        else -> name
    }

    /** Short badge text shown directly over polygons on the map or image canvas. */
    fun shortBadgeLabel(): String = when {
        daagNumber.isNotBlank() -> "Daag $daagNumber"
        else -> name
    }
}

data class SavedMeasurementModel(
    val id: String,
    val title: String,
    val mode: MeasurementMode,
    val preferredUnitId: String,
    val totalAreaSqMeters: Double,
    val totalPerimeterMeters: Double,
    val calibrationPxPerFoot: Double = 0.0,
    val mapId: String? = null,
    val cameraLat: Double? = null,
    val cameraLng: Double? = null,
    val cameraZoom: Float? = null,
    val layers: List<PolygonLayer> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false,
)

data class CustomUnitModel(
    val id: String,
    val name: String,
    val symbol: String,
    val sqMetersFactor: Double,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

data class UserMapModel(
    val id: String,
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val calibrationPxPerFoot: Double = 0.0,
    val localFilePath: String? = null,
    val assetName: String? = null,
    val isBuiltIn: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

data class UserPreferencesModel(
    val preferredUnitId: String = "shotok",
    val labelColor: LabelColorOption = LabelColorOption.WHITE,
    val mapType: MapLayerType = MapLayerType.SATELLITE,
)

@Serializable
data class GeoRefControlPoint(
    val pixelX: Double,
    val pixelY: Double,
    val latitude: Double,
    val longitude: Double,
)

data class GnssFixInfo(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float = 0f,
    val hdop: Float? = null,
    val satellites: Int = 0,
    val sourceLabel: String = "Phone GPS",
    val fixQualityLabel: String = "GPS",
    val timestampMillis: Long = System.currentTimeMillis(),
)

data class WalkMeasureConfig(
    val isWalking: Boolean = false,
    val maxAccuracyMeters: Float = 10f,
    val minStepMeters: Double = 3.0,
    val autoDropEnabled: Boolean = true,
    val useExternalRtk: Boolean = false,
    val connectedDeviceName: String? = null,
)
