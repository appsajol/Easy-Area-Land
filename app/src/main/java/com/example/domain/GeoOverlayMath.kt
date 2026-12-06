package com.example.domain

import com.example.data.MapGroundOverlayModel
import com.example.data.MeasurementPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class OverlayCorners(
    val topLeft: GeoPoint,
    val topRight: GeoPoint,
    val bottomRight: GeoPoint,
    val bottomLeft: GeoPoint,
) {
    fun asList(): List<GeoPoint> = listOf(topLeft, topRight, bottomRight, bottomLeft)
}

data class KmlLatLonBox(
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double,
    val kmlRotationDeg: Double,
)

object GeoOverlayMath {
    private const val METERS_PER_LAT_DEGREE = GeoMath.EARTH_RADIUS_METERS * PI / 180.0
    private const val MIN_SPAN_DEG = 0.00005

    fun normalizeAngleDeg(angle: Float): Float {
        var norm = angle % 360f
        if (norm > 180f) norm -= 360f
        if (norm <= -180f) norm += 360f
        return norm
    }

    fun normalizeAngleDeg(angle: Double): Double {
        var norm = angle % 360.0
        if (norm > 180.0) norm -= 360.0
        if (norm <= -180.0) norm += 360.0
        return norm
    }

    /**
     * Computes initial lat/lng degree spans for an image centered at [centerLat]
     * so it preserves its pixel aspect ratio without Mercator horizontal stretching.
     */
    fun initialSpansForImage(
        centerLat: Double,
        imageWidthPx: Int,
        imageHeightPx: Int,
        targetWidthMeters: Double = 350.0,
    ): Pair<Double, Double> {
        val wPx = imageWidthPx.coerceAtLeast(1).toDouble()
        val hPx = imageHeightPx.coerceAtLeast(1).toDouble()
        val aspect = hPx / wPx
        val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.05)
        val targetHeightMeters = targetWidthMeters * aspect
        val latSpan = (targetHeightMeters / METERS_PER_LAT_DEGREE).coerceAtLeast(MIN_SPAN_DEG)
        val lngSpan = (targetWidthMeters / (METERS_PER_LAT_DEGREE * cosLat)).coerceAtLeast(MIN_SPAN_DEG)
        return latSpan to lngSpan
    }

    /**
     * Computes the 4 geographic corner points of a [MapGroundOverlayModel] accounting
     * for cos(latitude) scaling and clockwise [MapGroundOverlayModel.rotationDeg].
     */
    fun computeCorners(overlay: MapGroundOverlayModel): OverlayCorners {
        val cosLat = cos(Math.toRadians(overlay.centerLat)).coerceAtLeast(0.05)
        val halfH = overlay.latSpanDeg.coerceAtLeast(MIN_SPAN_DEG) / 2.0
        val halfW = (overlay.lngSpanDeg.coerceAtLeast(MIN_SPAN_DEG) / 2.0) * cosLat

        val theta = Math.toRadians(overlay.rotationDeg.toDouble())
        val cosT = cos(theta)
        val sinT = sin(theta)

        fun rotateLocal(x: Double, y: Double): GeoPoint {
            val rx = x * cosT + y * sinT
            val ry = -x * sinT + y * cosT
            val lat = (overlay.centerLat + ry).coerceIn(-85.0, 85.0)
            val lng = overlay.centerLng + (rx / cosLat)
            return GeoPoint(lat, lng)
        }

        return OverlayCorners(
            topLeft = rotateLocal(-halfW, halfH),
            topRight = rotateLocal(halfW, halfH),
            bottomRight = rotateLocal(halfW, -halfH),
            bottomLeft = rotateLocal(-halfW, -halfH),
        )
    }

    /** Converts a KML LatLonBox (CCW rotation) into [MapGroundOverlayModel] geometry. */
    fun fromLatLonBox(
        north: Double,
        south: Double,
        east: Double,
        west: Double,
        kmlRotationDeg: Double,
    ): Triple<GeoPoint, Pair<Double, Double>, Float> {
        val centerLat = ((north + south) / 2.0).coerceIn(-85.0, 85.0)
        val centerLng = (east + west) / 2.0
        val latSpan = abs(north - south).coerceAtLeast(MIN_SPAN_DEG)
        val lngSpan = abs(east - west).coerceAtLeast(MIN_SPAN_DEG)
        // KML <rotation> is counterclockwise; MapGroundOverlayModel uses clockwise degrees.
        val clockwiseRot = normalizeAngleDeg(-kmlRotationDeg.toFloat())
        return Triple(GeoPoint(centerLat, centerLng), latSpan to lngSpan, clockwiseRot)
    }

    /** Converts a [MapGroundOverlayModel] back into an OGC KML LatLonBox. */
    fun toLatLonBox(overlay: MapGroundOverlayModel): KmlLatLonBox {
        val halfLat = overlay.latSpanDeg / 2.0
        val halfLng = overlay.lngSpanDeg / 2.0
        return KmlLatLonBox(
            north = (overlay.centerLat + halfLat).coerceIn(-85.0, 85.0),
            south = (overlay.centerLat - halfLat).coerceIn(-85.0, 85.0),
            east = overlay.centerLng + halfLng,
            west = overlay.centerLng - halfLng,
            kmlRotationDeg = normalizeAngleDeg(-overlay.rotationDeg.toDouble()),
        )
    }

    /**
     * Resizes [overlay] so a dragged corner lands near [draggedCornerGeo],
     * respecting [MapGroundOverlayModel.aspectLocked].
     */
    fun resizeFromCornerDrag(
        overlay: MapGroundOverlayModel,
        draggedCornerGeo: GeoPoint,
    ): MapGroundOverlayModel {
        val cosLat = cos(Math.toRadians(overlay.centerLat)).coerceAtLeast(0.05)
        val rx = (draggedCornerGeo.longitude - overlay.centerLng) * cosLat
        val ry = draggedCornerGeo.latitude - overlay.centerLat

        // Rotate world-local offset counterclockwise by rotationDeg to recover unrotated frame
        val theta = Math.toRadians(overlay.rotationDeg.toDouble())
        val cosT = cos(theta)
        val sinT = sin(theta)
        val localX = rx * cosT - ry * sinT
        val localY = rx * sinT + ry * cosT

        var newHalfW = abs(localX).coerceAtLeast(MIN_SPAN_DEG / 2.0)
        var newHalfH = abs(localY).coerceAtLeast(MIN_SPAN_DEG / 2.0)

        if (overlay.aspectLocked && overlay.imageWidthPx > 0 && overlay.imageHeightPx > 0) {
            val aspect = overlay.imageHeightPx.toDouble() / overlay.imageWidthPx.toDouble()
            val prevHalfH = overlay.latSpanDeg / 2.0
            val prevHalfW = (overlay.lngSpanDeg / 2.0) * cosLat
            val wRatio = newHalfW / prevHalfW.coerceAtLeast(1e-9)
            val hRatio = newHalfH / prevHalfH.coerceAtLeast(1e-9)
            if (abs(wRatio - 1.0) >= abs(hRatio - 1.0)) {
                newHalfH = newHalfW * aspect
            } else {
                newHalfW = newHalfH / aspect
            }
        }

        val newLatSpan = (newHalfH * 2.0).coerceIn(MIN_SPAN_DEG, 120.0)
        val newLngSpan = ((newHalfW * 2.0) / cosLat).coerceIn(MIN_SPAN_DEG, 180.0)
        return overlay.copy(latSpanDeg = newLatSpan, lngSpanDeg = newLngSpan)
    }

    /** Computes the average centroid of polygon vertices for badge placement. */
    fun polygonCentroid(points: List<MeasurementPoint>): MeasurementPoint? {
        if (points.isEmpty()) return null
        val avgA = points.sumOf { it.a } / points.size.toDouble()
        val avgB = points.sumOf { it.b } / points.size.toDouble()
        return MeasurementPoint(avgA, avgB)
    }
}
