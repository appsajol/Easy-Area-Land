package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.view.MotionEvent
import com.example.data.MapGroundOverlayModel
import com.example.domain.GeoOverlayMath
import com.example.domain.GeoPoint
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Interactive OSMDroid ground-image overlay supporting arbitrary rotation,
 * aspect-locked or free corner resizing, drag repositioning, and opacity control.
 */
class GeoImageOverlay(
    context: Context,
    initialModel: MapGroundOverlayModel,
    private val onTransformPreview: (MapGroundOverlayModel) -> Unit,
    private val onTransformCommit: (MapGroundOverlayModel) -> Unit,
) : Overlay() {

    private enum class DragMode {
        NONE,
        MOVE,
        RESIZE,
        ROTATE,
    }

    var overlayModel: MapGroundOverlayModel = initialModel
    var bitmap: Bitmap? = null
    var isInteractiveEdit: Boolean = false

    private val density = context.resources.displayMetrics.density
    private val hitRadiusPx = 28f * density
    private val rotateStemPx = 38f * density
    private val handleRadiusPx = 9f * density

    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
        color = android.graphics.Color.parseColor("#4F46E5")
        pathEffect = DashPathEffect(floatArrayOf(12f * density, 8f * density), 0f)
    }
    private val handleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.WHITE
    }
    private val handleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        color = android.graphics.Color.parseColor("#4F46E5")
    }
    private val rotateFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.parseColor("#4F46E5")
    }

    private val polyMatrix = Matrix()
    private val borderPath = Path()
    private val tmpPoint = Point()
    private val cornerScreenPts = Array(4) { FloatArray(2) }
    private val centerScreenPt = FloatArray(2)
    private val rotHandleScreenPt = FloatArray(2)
    private var hasProjectedBounds = false

    private var dragMode = DragMode.NONE
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    fun isActivelyDragging(): Boolean = dragMode != DragMode.NONE

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow || !overlayModel.isVisible) {
            hasProjectedBounds = false
            return
        }
        val bmp = bitmap
        if (bmp == null || bmp.isRecycled) {
            hasProjectedBounds = false
            return
        }
        val projection = mapView.projection ?: return

        val corners = GeoOverlayMath.computeCorners(overlayModel).asList()
        for (i in 0 until 4) {
            val g = corners[i]
            projection.toPixels(OsmGeoPoint(g.latitude, g.longitude), tmpPoint)
            cornerScreenPts[i][0] = tmpPoint.x.toFloat()
            cornerScreenPts[i][1] = tmpPoint.y.toFloat()
        }
        projection.toPixels(OsmGeoPoint(overlayModel.centerLat, overlayModel.centerLng), tmpPoint)
        centerScreenPt[0] = tmpPoint.x.toFloat()
        centerScreenPt[1] = tmpPoint.y.toFloat()

        // Compute outward rotation handle above top edge midpoint
        val topMidX = (cornerScreenPts[0][0] + cornerScreenPts[1][0]) / 2f
        val topMidY = (cornerScreenPts[0][1] + cornerScreenPts[1][1]) / 2f
        val dirX = topMidX - centerScreenPt[0]
        val dirY = topMidY - centerScreenPt[1]
        val dirLen = hypot(dirX, dirY).coerceAtLeast(1f)
        rotHandleScreenPt[0] = topMidX + (dirX / dirLen) * rotateStemPx
        rotHandleScreenPt[1] = topMidY + (dirY / dirLen) * rotateStemPx
        hasProjectedBounds = true

        val w = bmp.width.toFloat().coerceAtLeast(1f)
        val h = bmp.height.toFloat().coerceAtLeast(1f)
        val src = floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h)
        val dst = floatArrayOf(
            cornerScreenPts[0][0], cornerScreenPts[0][1],
            cornerScreenPts[1][0], cornerScreenPts[1][1],
            cornerScreenPts[2][0], cornerScreenPts[2][1],
            cornerScreenPts[3][0], cornerScreenPts[3][1],
        )

        if (polyMatrix.setPolyToPoly(src, 0, dst, 0, 4)) {
            imagePaint.alpha = (overlayModel.opacity.coerceIn(0.05f, 1f) * 255f).roundToInt().coerceIn(0, 255)
            canvas.drawBitmap(bmp, polyMatrix, imagePaint)
        }

        if (isInteractiveEdit && !overlayModel.isLocked) {
            borderPath.reset()
            borderPath.moveTo(cornerScreenPts[0][0], cornerScreenPts[0][1])
            borderPath.lineTo(cornerScreenPts[1][0], cornerScreenPts[1][1])
            borderPath.lineTo(cornerScreenPts[2][0], cornerScreenPts[2][1])
            borderPath.lineTo(cornerScreenPts[3][0], cornerScreenPts[3][1])
            borderPath.close()
            canvas.drawPath(borderPath, borderPaint)

            // Stem + rotation handle
            canvas.drawLine(topMidX, topMidY, rotHandleScreenPt[0], rotHandleScreenPt[1], handleStrokePaint)
            canvas.drawCircle(rotHandleScreenPt[0], rotHandleScreenPt[1], handleRadiusPx * 1.05f, rotateFillPaint)
            canvas.drawCircle(rotHandleScreenPt[0], rotHandleScreenPt[1], handleRadiusPx * 0.45f, handleFillPaint)

            // 4 corner resize handles
            for (i in 0 until 4) {
                canvas.drawCircle(cornerScreenPts[i][0], cornerScreenPts[i][1], handleRadiusPx, handleFillPaint)
                canvas.drawCircle(cornerScreenPts[i][0], cornerScreenPts[i][1], handleRadiusPx, handleStrokePaint)
            }

            // Center move handle crosshair
            val cx = centerScreenPt[0]
            val cy = centerScreenPt[1]
            canvas.drawCircle(cx, cy, handleRadiusPx * 1.1f, handleFillPaint)
            canvas.drawCircle(cx, cy, handleRadiusPx * 1.1f, handleStrokePaint)
            val cross = 5f * density
            canvas.drawLine(cx - cross, cy, cx + cross, cy, handleStrokePaint)
            canvas.drawLine(cx, cy - cross, cx, cy + cross, handleStrokePaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent, mapView: MapView): Boolean {
        if (!overlayModel.isVisible || overlayModel.isLocked || !isInteractiveEdit || !hasProjectedBounds) {
            return false
        }
        if (event.pointerCount > 1) {
            if (dragMode != DragMode.NONE) {
                dragMode = DragMode.NONE
                onTransformCommit(overlayModel)
            }
            return false
        }

        val x = event.x
        val y = event.y

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (hypot(x - rotHandleScreenPt[0], y - rotHandleScreenPt[1]) <= hitRadiusPx) {
                    dragMode = DragMode.ROTATE
                    lastTouchX = x
                    lastTouchY = y
                    return true
                }
                for (i in 0 until 4) {
                    if (hypot(x - cornerScreenPts[i][0], y - cornerScreenPts[i][1]) <= hitRadiusPx) {
                        dragMode = DragMode.RESIZE
                        lastTouchX = x
                        lastTouchY = y
                        return true
                    }
                }
                if (hypot(x - centerScreenPt[0], y - centerScreenPt[1]) <= hitRadiusPx ||
                    isPointInsideQuad(x, y, cornerScreenPts)
                ) {
                    dragMode = DragMode.MOVE
                    lastTouchX = x
                    lastTouchY = y
                    return true
                }
                return false
            }

            MotionEvent.ACTION_MOVE -> {
                if (dragMode == DragMode.NONE) return false
                val proj = mapView.projection ?: return true
                when (dragMode) {
                    DragMode.MOVE -> {
                        val prevGeo = proj.fromPixels(lastTouchX.toInt(), lastTouchY.toInt())
                        val curGeo = proj.fromPixels(x.toInt(), y.toInt())
                        val dLat = curGeo.latitude - prevGeo.latitude
                        val dLng = curGeo.longitude - prevGeo.longitude
                        overlayModel = overlayModel.copy(
                            centerLat = (overlayModel.centerLat + dLat).coerceIn(-85.0, 85.0),
                            centerLng = overlayModel.centerLng + dLng,
                        )
                        lastTouchX = x
                        lastTouchY = y
                    }

                    DragMode.RESIZE -> {
                        val curGeo = proj.fromPixels(x.toInt(), y.toInt())
                        overlayModel = GeoOverlayMath.resizeFromCornerDrag(
                            overlay = overlayModel,
                            draggedCornerGeo = GeoPoint(curGeo.latitude, curGeo.longitude),
                        )
                    }

                    DragMode.ROTATE -> {
                        proj.toPixels(OsmGeoPoint(overlayModel.centerLat, overlayModel.centerLng), tmpPoint)
                        val angleRad = atan2((y - tmpPoint.y).toDouble(), (x - tmpPoint.x).toDouble())
                        val clockwiseDeg = Math.toDegrees(angleRad) + 90.0
                        overlayModel = overlayModel.copy(
                            rotationDeg = GeoOverlayMath.normalizeAngleDeg(clockwiseDeg.toFloat()),
                        )
                    }

                    DragMode.NONE -> Unit
                }
                onTransformPreview(overlayModel)
                mapView.invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragMode != DragMode.NONE) {
                    dragMode = DragMode.NONE
                    onTransformCommit(overlayModel)
                    return true
                }
                return false
            }
        }
        return false
    }

    private fun isPointInsideQuad(px: Float, py: Float, quad: Array<FloatArray>): Boolean {
        var inside = false
        var j = quad.size - 1
        for (i in quad.indices) {
            val xi = quad[i][0]
            val yi = quad[i][1]
            val xj = quad[j][0]
            val yj = quad[j][1]
            val intersect = ((yi > py) != (yj > py)) &&
                (px < (xj - xi) * (py - yi) / ((yj - yi).takeIf { it != 0f } ?: 0.0001f) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }
}
