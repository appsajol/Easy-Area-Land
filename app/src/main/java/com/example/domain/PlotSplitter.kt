package com.example.domain

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class SplitPlanarPart(
    val label: String,
    val points: List<PlanarPoint>,
    val areaSqMeters: Double,
    val perimeterMeters: Double,
)

data class SplitPlanarResult(
    val parts: List<SplitPlanarPart>,
    val dividerLines: List<Pair<PlanarPoint, PlanarPoint>>,
)

data class SplitGeoPart(
    val label: String,
    val points: List<GeoPoint>,
    val areaSqMeters: Double,
    val perimeterMeters: Double,
)

data class SplitGeoResult(
    val parts: List<SplitGeoPart>,
    val dividerLines: List<Pair<GeoPoint, GeoPoint>>,
)

/**
 * Exact polygon partitioning using Sutherland-Hodgman half-plane clipping
 * and binary search along any user-chosen cut bearing (0..180 degrees).
 */
object PlotSplitter {

    fun splitPlanarEqual(
        polygon: List<PlanarPoint>,
        partsCount: Int,
        angleDegrees: Double,
        pixelsPerFoot: Double,
    ): SplitPlanarResult? {
        if (polygon.size < 3 || partsCount < 2 || pixelsPerFoot <= 0.0) return null
        val totalPxArea = PlanarMath.shoelacePixelArea(polygon)
        if (totalPxArea <= 1e-6) return null

        val theta = Math.toRadians(angleDegrees)
        val nx = cos(theta)
        val ny = sin(theta)

        val thresholds = (1 until partsCount).mapNotNull { i ->
            val targetPxArea = totalPxArea * (i.toDouble() / partsCount.toDouble())
            findCutThreshold(polygon, nx, ny, targetPxArea)
        }
        if (thresholds.size != partsCount - 1) return null

        val parts = mutableListOf<SplitPlanarPart>()
        val dividers = mutableListOf<Pair<PlanarPoint, PlanarPoint>>()

        var prevD = Double.NEGATIVE_INFINITY
        for (i in 0 until partsCount) {
            val nextD = if (i < thresholds.size) thresholds[i] else Double.POSITIVE_INFINITY
            var sub = polygon
            if (prevD.isFinite()) {
                sub = clipHalfPlane(sub, nx, ny, prevD, keepLessOrEqual = false)
                intersectLineWithPolygon(polygon, nx, ny, prevD)?.let { dividers.add(it) }
            }
            if (nextD.isFinite()) {
                sub = clipHalfPlane(sub, nx, ny, nextD, keepLessOrEqual = true)
            }
            if (sub.size >= 3) {
                parts.add(
                    SplitPlanarPart(
                        label = "Part ${i + 1}",
                        points = sub,
                        areaSqMeters = PlanarMath.planarPolygonAreaSqMeters(sub, pixelsPerFoot),
                        perimeterMeters = PlanarMath.planarPerimeterMeters(sub, pixelsPerFoot),
                    )
                )
            }
            prevD = nextD
        }
        return if (parts.size >= 2) SplitPlanarResult(parts, dividers) else null
    }

    fun splitPlanarByTargetArea(
        polygon: List<PlanarPoint>,
        targetAreaSqMeters: Double,
        angleDegrees: Double,
        pixelsPerFoot: Double,
    ): SplitPlanarResult? {
        if (polygon.size < 3 || pixelsPerFoot <= 0.0 || targetAreaSqMeters <= 0.0) return null
        val totalSqMeters = PlanarMath.planarPolygonAreaSqMeters(polygon, pixelsPerFoot)
        if (targetAreaSqMeters >= totalSqMeters * 0.999) return null

        val fraction = (targetAreaSqMeters / totalSqMeters).coerceIn(0.001, 0.999)
        val totalPxArea = PlanarMath.shoelacePixelArea(polygon)
        val theta = Math.toRadians(angleDegrees)
        val nx = cos(theta)
        val ny = sin(theta)

        val d = findCutThreshold(polygon, nx, ny, totalPxArea * fraction) ?: return null
        val p1 = clipHalfPlane(polygon, nx, ny, d, keepLessOrEqual = true)
        val p2 = clipHalfPlane(polygon, nx, ny, d, keepLessOrEqual = false)
        val divider = intersectLineWithPolygon(polygon, nx, ny, d)

        val parts = listOfNotNull(
            p1.takeIf { it.size >= 3 }?.let {
                SplitPlanarPart(
                    label = "Cut Part A",
                    points = it,
                    areaSqMeters = PlanarMath.planarPolygonAreaSqMeters(it, pixelsPerFoot),
                    perimeterMeters = PlanarMath.planarPerimeterMeters(it, pixelsPerFoot),
                )
            },
            p2.takeIf { it.size >= 3 }?.let {
                SplitPlanarPart(
                    label = "Remaining Part B",
                    points = it,
                    areaSqMeters = PlanarMath.planarPolygonAreaSqMeters(it, pixelsPerFoot),
                    perimeterMeters = PlanarMath.planarPerimeterMeters(it, pixelsPerFoot),
                )
            },
        )
        return if (parts.size == 2) {
            SplitPlanarResult(parts, listOfNotNull(divider))
        } else null
    }

    fun splitGeoEqual(
        polygon: List<GeoPoint>,
        partsCount: Int,
        angleDegrees: Double,
    ): SplitGeoResult? {
        if (polygon.size < 3 || partsCount < 2) return null
        val originLat = polygon.map { it.latitude }.average()
        val originLng = polygon.map { it.longitude }.average()
        val planarMeters = polygon.map {
            val (e, n) = GeoReferencingMath.geoToLocalMeters(it, originLat, originLng)
            PlanarPoint(e, n)
        }
        val planarRes = splitPlanarEqual(
            polygon = planarMeters,
            partsCount = partsCount,
            angleDegrees = angleDegrees,
            pixelsPerFoot = UnitRegistry.METERS_PER_FOOT, // 1 planar unit = 1 meter -> pxPerFt = 0.3048
        ) ?: return null

        val geoParts = planarRes.parts.map { part ->
            val geoPts = part.points.map { GeoReferencingMath.localMetersToGeo(it.x, it.y, originLat, originLng) }
            SplitGeoPart(
                label = part.label,
                points = geoPts,
                areaSqMeters = GeoMath.sphericalPolygonAreaSqMeters(geoPts),
                perimeterMeters = GeoMath.polygonPerimeterMeters(geoPts),
            )
        }
        val geoDividers = planarRes.dividerLines.map { (a, b) ->
            GeoReferencingMath.localMetersToGeo(a.x, a.y, originLat, originLng) to
                GeoReferencingMath.localMetersToGeo(b.x, b.y, originLat, originLng)
        }
        return SplitGeoResult(geoParts, geoDividers)
    }

    fun splitGeoByTargetArea(
        polygon: List<GeoPoint>,
        targetAreaSqMeters: Double,
        angleDegrees: Double,
    ): SplitGeoResult? {
        if (polygon.size < 3 || targetAreaSqMeters <= 0.0) return null
        val totalSqM = GeoMath.sphericalPolygonAreaSqMeters(polygon)
        if (targetAreaSqMeters >= totalSqM * 0.999) return null
        val originLat = polygon.map { it.latitude }.average()
        val originLng = polygon.map { it.longitude }.average()
        val planarMeters = polygon.map {
            val (e, n) = GeoReferencingMath.geoToLocalMeters(it, originLat, originLng)
            PlanarPoint(e, n)
        }
        val planarTotal = PlanarMath.shoelacePixelArea(planarMeters)
        val scaledTarget = planarTotal * (targetAreaSqMeters / totalSqM)

        val theta = Math.toRadians(angleDegrees)
        val nx = cos(theta)
        val ny = sin(theta)
        val d = findCutThreshold(planarMeters, nx, ny, scaledTarget) ?: return null
        val p1 = clipHalfPlane(planarMeters, nx, ny, d, keepLessOrEqual = true)
            .map { GeoReferencingMath.localMetersToGeo(it.x, it.y, originLat, originLng) }
        val p2 = clipHalfPlane(planarMeters, nx, ny, d, keepLessOrEqual = false)
            .map { GeoReferencingMath.localMetersToGeo(it.x, it.y, originLat, originLng) }
        val divider = intersectLineWithPolygon(planarMeters, nx, ny, d)?.let { (a, b) ->
            GeoReferencingMath.localMetersToGeo(a.x, a.y, originLat, originLng) to
                GeoReferencingMath.localMetersToGeo(b.x, b.y, originLat, originLng)
        }
        if (p1.size < 3 || p2.size < 3) return null
        return SplitGeoResult(
            parts = listOf(
                SplitGeoPart(
                    label = "Cut Part A",
                    points = p1,
                    areaSqMeters = GeoMath.sphericalPolygonAreaSqMeters(p1),
                    perimeterMeters = GeoMath.polygonPerimeterMeters(p1),
                ),
                SplitGeoPart(
                    label = "Remaining Part B",
                    points = p2,
                    areaSqMeters = GeoMath.sphericalPolygonAreaSqMeters(p2),
                    perimeterMeters = GeoMath.polygonPerimeterMeters(p2),
                ),
            ),
            dividerLines = listOfNotNull(divider),
        )
    }

    private fun findCutThreshold(
        polygon: List<PlanarPoint>,
        nx: Double,
        ny: Double,
        targetArea: Double,
    ): Double? {
        val projections = polygon.map { it.x * nx + it.y * ny }
        var lo = projections.minOrNull() ?: return null
        var hi = projections.maxOrNull() ?: return null
        if (hi - lo < 1e-9) return null

        repeat(60) {
            val mid = (lo + hi) * 0.5
            val clipped = clipHalfPlane(polygon, nx, ny, mid, keepLessOrEqual = true)
            val area = PlanarMath.shoelacePixelArea(clipped)
            if (area < targetArea) lo = mid else hi = mid
        }
        return (lo + hi) * 0.5
    }

    private fun clipHalfPlane(
        polygon: List<PlanarPoint>,
        nx: Double,
        ny: Double,
        d: Double,
        keepLessOrEqual: Boolean,
    ): List<PlanarPoint> {
        if (polygon.isEmpty()) return emptyList()
        val output = mutableListOf<PlanarPoint>()
        var prev = polygon.last()
        var prevDist = (prev.x * nx + prev.y * ny) - d
        var prevInside = if (keepLessOrEqual) prevDist <= 1e-9 else prevDist >= -1e-9

        for (curr in polygon) {
            val currDist = (curr.x * nx + curr.y * ny) - d
            val currInside = if (keepLessOrEqual) currDist <= 1e-9 else currDist >= -1e-9

            if (currInside != prevInside) {
                val denom = prevDist - currDist
                val t = if (abs(denom) < 1e-12) 0.5 else (prevDist / denom).coerceIn(0.0, 1.0)
                output.add(
                    PlanarPoint(
                        x = prev.x + t * (curr.x - prev.x),
                        y = prev.y + t * (curr.y - prev.y),
                    )
                )
            }
            if (currInside) {
                output.add(curr)
            }
            prev = curr
            prevDist = currDist
            prevInside = currInside
        }
        return deduplicateConsecutive(output)
    }

    private fun intersectLineWithPolygon(
        polygon: List<PlanarPoint>,
        nx: Double,
        ny: Double,
        d: Double,
    ): Pair<PlanarPoint, PlanarPoint>? {
        val tx = -ny
        val ty = nx
        val hits = mutableListOf<PlanarPoint>()
        for (i in polygon.indices) {
            val a = polygon[i]
            val b = polygon[(i + 1) % polygon.size]
            val da = (a.x * nx + a.y * ny) - d
            val db = (b.x * nx + b.y * ny) - d
            if ((da <= 0 && db >= 0) || (da >= 0 && db <= 0)) {
                val denom = da - db
                if (abs(denom) > 1e-12) {
                    val t = (da / denom).coerceIn(0.0, 1.0)
                    hits.add(PlanarPoint(a.x + t * (b.x - a.x), a.y + t * (b.y - a.y)))
                }
            }
        }
        if (hits.size < 2) return null
        val sorted = hits.sortedBy { it.x * tx + it.y * ty }
        return sorted.first() to sorted.last()
    }

    private fun deduplicateConsecutive(pts: List<PlanarPoint>): List<PlanarPoint> {
        if (pts.size <= 1) return pts
        val out = mutableListOf<PlanarPoint>()
        for (pt in pts) {
            if (out.isEmpty() || PlanarMath.pixelDistance(out.last(), pt) > 1e-6) {
                out.add(pt)
            }
        }
        if (out.size > 1 && PlanarMath.pixelDistance(out.first(), out.last()) <= 1e-6) {
            out.removeAt(out.lastIndex)
        }
        return out
    }
}
