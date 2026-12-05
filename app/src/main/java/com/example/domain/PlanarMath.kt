package com.example.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

data class PlanarPoint(
    val x: Double,
    val y: Double,
)

data class ShapeComputationResult(
    val areaSqFeet: Double,
    val perimeterFeet: Double,
    val errorMessage: String? = null,
) {
    val areaSqMeters: Double get() = areaSqFeet * UnitRegistry.SQ_METERS_PER_SQ_FOOT
    val perimeterMeters: Double get() = perimeterFeet * UnitRegistry.METERS_PER_FOOT
}

object PlanarMath {
    fun pixelDistance(p1: PlanarPoint, p2: PlanarPoint): Double =
        hypot(p2.x - p1.x, p2.y - p1.y)

    fun segmentDistancesFeet(points: List<PlanarPoint>, pixelsPerFoot: Double): List<Double> {
        if (points.size < 2 || pixelsPerFoot <= 0.0) return emptyList()
        val count = if (points.size >= 3) points.size else points.size - 1
        return List(count) { idx ->
            val next = (idx + 1) % points.size
            pixelDistance(points[idx], points[next]) / pixelsPerFoot
        }
    }

    fun shoelacePixelArea(points: List<PlanarPoint>): Double {
        if (points.size < 3) return 0.0
        var sum = 0.0
        for (i in points.indices) {
            val j = (i + 1) % points.size
            sum += points[i].x * points[j].y - points[j].x * points[i].y
        }
        return abs(sum) / 2.0
    }

    fun planarPolygonAreaSqMeters(points: List<PlanarPoint>, pixelsPerFoot: Double): Double {
        if (points.size < 3 || pixelsPerFoot <= 0.0) return 0.0
        val sqFeet = shoelacePixelArea(points) / (pixelsPerFoot * pixelsPerFoot)
        return sqFeet * UnitRegistry.SQ_METERS_PER_SQ_FOOT
    }

    fun planarPerimeterMeters(points: List<PlanarPoint>, pixelsPerFoot: Double): Double {
        if (points.size < 2 || pixelsPerFoot <= 0.0) return 0.0
        val feet = segmentDistancesFeet(points, pixelsPerFoot).sum()
        return feet * UnitRegistry.METERS_PER_FOOT
    }

    fun heronTriangleAreaSqFeet(a: Double, b: Double, c: Double): Double? {
        if (a <= 0.0 || b <= 0.0 || c <= 0.0) return null
        if (a + b <= c || a + c <= b || b + c <= a) return null
        val s = (a + b + c) / 2.0
        val radicand = s * (s - a) * (s - b) * (s - c)
        return if (radicand <= 0.0) null else sqrt(radicand)
    }

    fun computeSquare(sideFeet: Double): ShapeComputationResult {
        if (sideFeet <= 0.0) return ShapeComputationResult(0.0, 0.0, "Enter a positive side length")
        return ShapeComputationResult(sideFeet * sideFeet, 4.0 * sideFeet)
    }

    fun computeRectangle(lengthFeet: Double, widthFeet: Double): ShapeComputationResult {
        if (lengthFeet <= 0.0 || widthFeet <= 0.0) {
            return ShapeComputationResult(0.0, 0.0, "Enter positive length and width")
        }
        return ShapeComputationResult(lengthFeet * widthFeet, 2.0 * (lengthFeet + widthFeet))
    }

    fun computeTriangleThreeSides(a: Double, b: Double, c: Double): ShapeComputationResult {
        val area = heronTriangleAreaSqFeet(a, b, c)
            ?: return ShapeComputationResult(0.0, 0.0, "Invalid triangle: sum of any two sides must exceed the third")
        return ShapeComputationResult(area, a + b + c)
    }

    fun computeTriangleBaseHeight(base: Double, height: Double): ShapeComputationResult {
        if (base <= 0.0 || height <= 0.0) {
            return ShapeComputationResult(0.0, 0.0, "Enter positive base and height")
        }
        val hyp = hypot(base / 2.0, height)
        return ShapeComputationResult(0.5 * base * height, base + 2.0 * hyp)
    }

    fun computeTrapezoid(topWidth: Double, bottomWidth: Double, height: Double): ShapeComputationResult {
        if (topWidth <= 0.0 || bottomWidth <= 0.0 || height <= 0.0) {
            return ShapeComputationResult(0.0, 0.0, "Enter positive parallel sides and height")
        }
        val area = 0.5 * (topWidth + bottomWidth) * height
        val leg = hypot(abs(bottomWidth - topWidth) / 2.0, height)
        return ShapeComputationResult(area, topWidth + bottomWidth + 2.0 * leg)
    }

    fun computeCircle(radiusFeet: Double): ShapeComputationResult {
        if (radiusFeet <= 0.0) return ShapeComputationResult(0.0, 0.0, "Enter a positive radius")
        return ShapeComputationResult(PI * radiusFeet * radiusFeet, 2.0 * PI * radiusFeet)
    }

    /**
     * Triangulates an N-corner irregular plot (N >= 3) fanned from vertex 0:
     * - sides: N boundary edges (S1..SN)
     * - diagonals: N - 3 diagonals from vertex 0 to vertices 2..(N-2) (D1..D_{N-3})
     */
    fun computeIrregularPolygon(
        sidesFeet: List<Double>,
        diagonalsFeet: List<Double>,
    ): ShapeComputationResult {
        val n = sidesFeet.size
        if (n < 3) return ShapeComputationResult(0.0, 0.0, "At least 3 corners are required")
        if (diagonalsFeet.size != n - 3) {
            return ShapeComputationResult(0.0, 0.0, "Provide ${n - 3} diagonals to triangulate $n corners")
        }
        if (sidesFeet.any { it <= 0.0 } || diagonalsFeet.any { it <= 0.0 }) {
            return ShapeComputationResult(0.0, 0.0, "All sides and diagonals must be greater than 0")
        }

        if (n == 3) {
            return computeTriangleThreeSides(sidesFeet[0], sidesFeet[1], sidesFeet[2])
        }

        var totalArea = 0.0
        val triangleCount = n - 2
        for (i in 0 until triangleCount) {
            val a = if (i == 0) sidesFeet[0] else diagonalsFeet[i - 1]
            val b = sidesFeet[i + 1]
            val c = if (i == triangleCount - 1) sidesFeet[n - 1] else diagonalsFeet[i]
            val triArea = heronTriangleAreaSqFeet(a, b, c)
                ?: return ShapeComputationResult(
                    0.0,
                    0.0,
                    "Triangle ${i + 1} (${UnitRegistry.formatValue(a)}, ${UnitRegistry.formatValue(b)}, ${UnitRegistry.formatValue(c)}) fails triangle inequality"
                )
            totalArea += triArea
        }
        return ShapeComputationResult(totalArea, sidesFeet.sum())
    }
}
