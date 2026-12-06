package com.example.data

import kotlinx.serialization.Serializable

@Serializable
enum class MapOverlaySourceType {
    IMAGE,
    GALLERY,
    KML,
    KMZ,
}

@Serializable
enum class KmlGeometryType {
    POINT,
    POLYLINE,
    POLYGON,
}

@Serializable
data class MapGroundOverlayModel(
    val id: String,
    val name: String,
    val imagePath: String,
    val centerLat: Double,
    val centerLng: Double,
    val latSpanDeg: Double,
    val lngSpanDeg: Double,
    val rotationDeg: Float = 0f,
    val opacity: Float = 0.72f,
    val isLocked: Boolean = false,
    val isVisible: Boolean = true,
    val aspectLocked: Boolean = true,
    val imageWidthPx: Int = 1000,
    val imageHeightPx: Int = 1000,
    val sourceType: MapOverlaySourceType = MapOverlaySourceType.IMAGE,
)

@Serializable
data class KmlPlacemarkOverlay(
    val id: String,
    val name: String,
    val daagNumber: String = "",
    val description: String = "",
    val geometryType: KmlGeometryType,
    val points: List<MeasurementPoint>,
    val colorHex: String = "#0EA5E9",
)

@Serializable
data class MapOverlayWorkspaceState(
    val groundOverlays: List<MapGroundOverlayModel> = emptyList(),
    val activeOverlayId: String? = null,
    val kmlPlacemarks: List<KmlPlacemarkOverlay> = emptyList(),
)
