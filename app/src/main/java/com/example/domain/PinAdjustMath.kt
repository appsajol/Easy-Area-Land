package com.example.domain

import kotlin.math.cos

/**
 * Pure math and immutable list helpers for precise measurement pin editing
 * (nudging, midpoint insertion, and single-pin removal).
 */
object PinAdjustMath {
    fun planarMidpoint(p1: PlanarPoint, p2: PlanarPoint): PlanarPoint =
        PlanarPoint((p1.x + p2.x) / 2.0, (p1.y + p2.y) / 2.0)

    fun nudgePlanarPoint(
        point: PlanarPoint,
        dx: Double,
        dy: Double,
        maxWidth: Double,
        maxHeight: Double,
    ): PlanarPoint = PlanarPoint(
        x = (point.x + dx).coerceIn(0.0, maxWidth.coerceAtLeast(0.0)),
        y = (point.y + dy).coerceIn(0.0, maxHeight.coerceAtLeast(0.0)),
    )

    /**
     * Nudges a geographic coordinate by [eastMeters] (positive = East, negative = West)
     * and [northMeters] (positive = North, negative = South).
     */
    fun nudgeGeoPointByMeters(
        point: GeoPoint,
        eastMeters: Double,
        northMeters: Double,
    ): GeoPoint {
        val latRad = Math.toRadians(point.latitude)
        val cosLat = cos(latRad).coerceAtLeast(0.05)
        val dLatDeg = Math.toDegrees(northMeters / GeoMath.EARTH_RADIUS_METERS)
        val dLngDeg = Math.toDegrees(eastMeters / (GeoMath.EARTH_RADIUS_METERS * cosLat))
        val newLat = (point.latitude + dLatDeg).coerceIn(-85.0, 85.0)
        var newLng = point.longitude + dLngDeg
        if (newLng > 180.0) newLng -= 360.0
        if (newLng < -180.0) newLng += 360.0
        return GeoPoint(newLat, newLng)
    }

    /**
     * Approximate ground meters corresponding to ~2 dp on an OSM Web-Mercator map
     * at the given zoom level and latitude, clamped to sensible precision bounds.
     */
    fun mapNudgeStepMeters(latitude: Double, zoomLevel: Double): Double {
        val metersPerTilePixel =
            156543.03392 * cos(Math.toRadians(latitude)).coerceAtLeast(0.05) /
                Math.pow(2.0, zoomLevel.coerceIn(2.0, 25.0))
        return (metersPerTilePixel * 3.0).coerceIn(0.05, 250.0)
    }

    fun <T> insertPointAt(points: List<T>, insertIndex: Int, point: T): List<T> {
        val clamped = insertIndex.coerceIn(0, points.size)
        return points.toMutableList().apply { add(clamped, point) }
    }

    fun <T> removePointAt(points: List<T>, index: Int): List<T> {
        if (index !in points.indices) return points
        return points.toMutableList().apply { removeAt(index) }
    }
}
