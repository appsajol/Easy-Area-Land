package com.example.domain

import com.example.data.GeoRefControlPoint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/**
 * 2D Projective Homography ("rubber-sheeting" / perspective alignment)
 * mapping 4 skewed Mouza/blueprint image points <-> real-world GPS coordinates.
 */
data class GeoHomographyTransform(
    val originLat: Double,
    val originLng: Double,
    val hPixelToLocal: DoubleArray, // 3x3 row-major matrix mapping (px, py, 1) -> (eastMeters, northMeters, w)
    val hLocalToPixel: DoubleArray, // 3x3 inverse matrix
    val rmseMeters: Double,
) {
    fun pixelToGeo(pt: PlanarPoint): GeoPoint {
        val x = pt.x
        val y = pt.y
        val denom = (hPixelToLocal[6] * x + hPixelToLocal[7] * y + hPixelToLocal[8]).let {
            if (abs(it) < 1e-12) 1e-12 else it
        }
        val east = (hPixelToLocal[0] * x + hPixelToLocal[1] * y + hPixelToLocal[2]) / denom
        val north = (hPixelToLocal[3] * x + hPixelToLocal[4] * y + hPixelToLocal[5]) / denom
        return GeoReferencingMath.localMetersToGeo(east, north, originLat, originLng)
    }

    fun geoToPixel(geo: GeoPoint): PlanarPoint {
        val (east, north) = GeoReferencingMath.geoToLocalMeters(geo, originLat, originLng)
        val denom = (hLocalToPixel[6] * east + hLocalToPixel[7] * north + hLocalToPixel[8]).let {
            if (abs(it) < 1e-12) 1e-12 else it
        }
        val px = (hLocalToPixel[0] * east + hLocalToPixel[1] * north + hLocalToPixel[2]) / denom
        val py = (hLocalToPixel[3] * east + hLocalToPixel[4] * north + hLocalToPixel[5]) / denom
        return PlanarPoint(px, py)
    }
}

object GeoReferencingMath {

    fun geoToLocalMeters(point: GeoPoint, originLat: Double, originLng: Double): Pair<Double, Double> {
        val latRad = Math.toRadians(originLat)
        val dLat = Math.toRadians(point.latitude - originLat)
        val dLng = Math.toRadians(point.longitude - originLng)
        val north = dLat * GeoMath.EARTH_RADIUS_METERS
        val east = dLng * GeoMath.EARTH_RADIUS_METERS * cos(latRad)
        return east to north
    }

    fun localMetersToGeo(east: Double, north: Double, originLat: Double, originLng: Double): GeoPoint {
        val latRad = Math.toRadians(originLat)
        val cosLat = cos(latRad).coerceAtLeast(1e-6)
        val lat = originLat + Math.toDegrees(north / GeoMath.EARTH_RADIUS_METERS)
        val lng = originLng + Math.toDegrees(east / (GeoMath.EARTH_RADIUS_METERS * cosLat))
        return GeoPoint(lat, lng)
    }

    fun solveTransform(controlPoints: List<GeoRefControlPoint>): Result<GeoHomographyTransform> {
        if (controlPoints.size != 4) {
            return Result.failure(IllegalArgumentException("Exactly 4 control points are required"))
        }
        val originLat = controlPoints.map { it.latitude }.average()
        val originLng = controlPoints.map { it.longitude }.average()

        // Normalize pixel coordinates to improve numerical conditioning
        val meanPx = controlPoints.map { it.pixelX }.average()
        val meanPy = controlPoints.map { it.pixelY }.average()
        val maxSpanPx = controlPoints.maxOf {
            max(abs(it.pixelX - meanPx), abs(it.pixelY - meanPy))
        }.coerceAtLeast(1.0)

        val src = controlPoints.map {
            PlanarPoint((it.pixelX - meanPx) / maxSpanPx, (it.pixelY - meanPy) / maxSpanPx)
        }
        val dst = controlPoints.map {
            val (e, n) = geoToLocalMeters(GeoPoint(it.latitude, it.longitude), originLat, originLng)
            PlanarPoint(e, n)
        }

        val normH = computeHomography3x3(src, dst)
            ?: return Result.failure(IllegalArgumentException("Control points are collinear or degenerate. Pick 4 spread-out corners."))

        // Un-normalize H_full = normH * T_norm where T_norm maps (px, py, 1) -> ((px-meanPx)/s, (py-meanPy)/s, 1)
        val invS = 1.0 / maxSpanPx
        val tNorm = doubleArrayOf(
            invS, 0.0, -meanPx * invS,
            0.0, invS, -meanPy * invS,
            0.0, 0.0, 1.0,
        )
        val hPixelToLocal = multiply3x3(normH, tNorm)
        val hLocalToPixel = invert3x3(hPixelToLocal)
            ?: return Result.failure(IllegalArgumentException("Homography matrix is singular."))

        var sqErrSum = 0.0
        controlPoints.forEachIndexed { idx, cp ->
            val testDenom = hPixelToLocal[6] * cp.pixelX + hPixelToLocal[7] * cp.pixelY + hPixelToLocal[8]
            val estE = (hPixelToLocal[0] * cp.pixelX + hPixelToLocal[1] * cp.pixelY + hPixelToLocal[2]) / testDenom
            val estN = (hPixelToLocal[3] * cp.pixelX + hPixelToLocal[4] * cp.pixelY + hPixelToLocal[5]) / testDenom
            val err = hypot(estE - dst[idx].x, estN - dst[idx].y)
            sqErrSum += err * err
        }
        val rmse = sqrt(sqErrSum / 4.0)

        return Result.success(
            GeoHomographyTransform(
                originLat = originLat,
                originLng = originLng,
                hPixelToLocal = hPixelToLocal,
                hLocalToPixel = hLocalToPixel,
                rmseMeters = rmse,
            )
        )
    }

    private fun computeHomography3x3(src: List<PlanarPoint>, dst: List<PlanarPoint>): DoubleArray? {
        val a = Array(8) { DoubleArray(8) }
        val b = DoubleArray(8)
        for (i in 0 until 4) {
            val x = src[i].x
            val y = src[i].y
            val u = dst[i].x
            val v = dst[i].y

            val r1 = 2 * i
            a[r1][0] = x
            a[r1][1] = y
            a[r1][2] = 1.0
            a[r1][6] = -u * x
            a[r1][7] = -u * y
            b[r1] = u

            val r2 = 2 * i + 1
            a[r2][3] = x
            a[r2][4] = y
            a[r2][5] = 1.0
            a[r2][6] = -v * x
            a[r2][7] = -v * y
            b[r2] = v
        }
        val sol = solveLinearSystem(a, b) ?: return null
        return doubleArrayOf(
            sol[0], sol[1], sol[2],
            sol[3], sol[4], sol[5],
            sol[6], sol[7], 1.0,
        )
    }

    private fun solveLinearSystem(a: Array<DoubleArray>, b: DoubleArray): DoubleArray? {
        val n = b.size
        for (col in 0 until n) {
            var pivot = col
            var maxVal = abs(a[col][col])
            for (row in col + 1 until n) {
                val candidate = abs(a[row][col])
                if (candidate > maxVal) {
                    maxVal = candidate
                    pivot = row
                }
            }
            if (maxVal < 1e-12) return null
            if (pivot != col) {
                val tmpRow = a[col]
                a[col] = a[pivot]
                a[pivot] = tmpRow
                val tmpB = b[col]
                b[col] = b[pivot]
                b[pivot] = tmpB
            }
            val div = a[col][col]
            for (j in col until n) a[col][j] /= div
            b[col] /= div

            for (row in 0 until n) {
                if (row == col) continue
                val factor = a[row][col]
                if (abs(factor) < 1e-15) continue
                for (j in col until n) {
                    a[row][j] -= factor * a[col][j]
                }
                b[row] -= factor * b[col]
            }
        }
        return b
    }

    private fun multiply3x3(m1: DoubleArray, m2: DoubleArray): DoubleArray {
        val out = DoubleArray(9)
        for (r in 0 until 3) {
            for (c in 0 until 3) {
                out[r * 3 + c] =
                    m1[r * 3 + 0] * m2[0 * 3 + c] +
                    m1[r * 3 + 1] * m2[1 * 3 + c] +
                    m1[r * 3 + 2] * m2[2 * 3 + c]
            }
        }
        return out
    }

    private fun invert3x3(m: DoubleArray): DoubleArray? {
        val a00 = m[0]; val a01 = m[1]; val a02 = m[2]
        val a10 = m[3]; val a11 = m[4]; val a12 = m[5]
        val a20 = m[6]; val a21 = m[7]; val a22 = m[8]

        val c00 = a11 * a22 - a12 * a21
        val c01 = -(a10 * a22 - a12 * a20)
        val c02 = a10 * a21 - a11 * a20

        val c10 = -(a01 * a22 - a02 * a21)
        val c11 = a00 * a22 - a02 * a20
        val c12 = -(a00 * a21 - a01 * a20)

        val c20 = a01 * a12 - a02 * a11
        val c21 = -(a00 * a12 - a02 * a10)
        val c22 = a00 * a11 - a01 * a10

        val det = a00 * c00 + a01 * c01 + a02 * c02
        if (abs(det) < 1e-15) return null
        val invDet = 1.0 / det
        return doubleArrayOf(
            c00 * invDet, c10 * invDet, c20 * invDet,
            c01 * invDet, c11 * invDet, c21 * invDet,
            c02 * invDet, c12 * invDet, c22 * invDet,
        )
    }
}
