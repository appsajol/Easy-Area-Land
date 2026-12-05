package com.example.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
)

object GeoMath {
    const val EARTH_RADIUS_METERS = 6371008.8

    fun haversineDistanceMeters(p1: GeoPoint, p2: GeoPoint): Double {
        val lat1 = Math.toRadians(p1.latitude)
        val lat2 = Math.toRadians(p2.latitude)
        val dLat = lat2 - lat1
        val dLng = Math.toRadians(p2.longitude - p1.longitude)

        val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
            cos(lat1) * cos(lat2) * sin(dLng / 2.0) * sin(dLng / 2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    fun segmentDistancesMeters(points: List<GeoPoint>): List<Double> {
        if (points.size < 2) return emptyList()
        val count = if (points.size >= 3) points.size else points.size - 1
        return List(count) { idx ->
            val next = (idx + 1) % points.size
            haversineDistanceMeters(points[idx], points[next])
        }
    }

    fun polygonPerimeterMeters(points: List<GeoPoint>): Double =
        segmentDistancesMeters(points).sum()

    /**
     * Computes spherical polygon area in square meters using spherical excess
     * on Earth radius 6,371,008.8 m (equivalent to SphericalUtil.computeArea).
     */
    fun sphericalPolygonAreaSqMeters(points: List<GeoPoint>): Double {
        if (points.size < 3) return 0.0
        var total = 0.0
        val n = points.size
        var prevTan = tan((PI / 2.0 - Math.toRadians(points.last().latitude)) / 2.0)
        var prevLng = Math.toRadians(points.last().longitude)
        for (i in 0 until n) {
            val lat = Math.toRadians(points[i].latitude)
            val lng = Math.toRadians(points[i].longitude)
            val tanVal = tan((PI / 2.0 - lat) / 2.0)
            total += polarTriangleArea(tanVal, lng, prevTan, prevLng)
            prevTan = tanVal
            prevLng = lng
        }
        return abs(total * EARTH_RADIUS_METERS * EARTH_RADIUS_METERS)
    }

    private fun polarTriangleArea(tan1: Double, lng1: Double, tan2: Double, lng2: Double): Double {
        val deltaLng = lng1 - lng2
        val t = tan1 * tan2
        return 2.0 * atan2(t * sin(deltaLng), 1.0 + t * cos(deltaLng))
    }

    fun midpoint(p1: GeoPoint, p2: GeoPoint): GeoPoint =
        GeoPoint((p1.latitude + p2.latitude) / 2.0, (p1.longitude + p2.longitude) / 2.0)
}
