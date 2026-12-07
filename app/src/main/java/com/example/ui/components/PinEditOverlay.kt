package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.RectF
import android.view.MotionEvent
import android.view.ViewConfiguration
import com.example.domain.GeoMath
import com.example.domain.GeoPoint
import org.osmdroid.util.GeoPoint as OsmGeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import kotlin.math.asin
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Interactive OSMDroid overlay for active measurement pins and edge midpoint handles.
 * Supports:
 * - Immediate 1-finger corner dragging (without long-press delay)
 * - Tap-to-select showing an Emerald vertex dot, a two-tone teardrop drag handle below
 *   (keeping the vertex unobstructed from the user's thumb), and a quick red 'X' delete button
 * - Midpoint '+' handles to tap or drag-insert new vertices
 * - 2.6x Circular Magnifier Loupe with precision red crosshair while dragging
 */
class PinEditOverlay(
    context: Context,
    private val onMovePoint: (Int, GeoPoint) -> Unit,
    private val onInsertPoint: (Int, GeoPoint) -> Unit,
    private val onDeletePoint: (Int) -> Unit,
    private val onSelectPin: (Int?) -> Unit,
    private val onDragStateChanged: (Boolean) -> Unit,
    private val onRequestPolygonRedraw: (List<GeoPoint>) -> Unit,
) : Overlay() {

    private val density = context.resources.displayMetrics.density
    private val touchSlopPx = ViewConfiguration.get(context).scaledTouchSlop.toFloat().coerceAtLeast(4f * density)
    private val cornerHitRadiusPx = 26f * density
    private val handleHitRadiusPx = 28f * density
    private val deleteHitRadiusPx = 24f * density
    private val midpointHitRadiusPx = 22f * density
    private val minEdgeLengthForMidpointPx = 46f * density

    // Teardrop drag handle geometry (tip at selected vertex (cx, cy))
    private val teardropCenterOffsetY = 26f * density
    private val teardropRadius = 15f * density

    // Quick delete 'X' offset relative to selected vertex
    private val deleteOffsetX = 33f * density
    private val deleteOffsetY = 24f * density
    private val deleteVisualRadius = 12f * density

    // Magnifier loupe geometry
    private val loupeRadius = 64f * density
    private val loupeZoom = 2.6f

    private val pinOuterRadiusPx = 11.5f * density
    private val pinInnerRadiusPx = 8.5f * density
    private val midRadiusPx = 10f * density

    private var workingPoints: MutableList<GeoPoint> = mutableListOf()
    var selectedPinIndex: Int? = null

    private var dragCornerIndex: Int = -1
    private var pendingMidpointEdgeIndex: Int = -1
    private var pendingDeleteIndex: Int = -1
    private var hasDragged: Boolean = false
    private var downX: Float = 0f
    private var downY: Float = 0f
    private var grabOffsetX: Float = 0f
    private var grabOffsetY: Float = 0f

    private var isCapturingLoupe: Boolean = false
    private var loupeSnapshotBitmap: Bitmap? = null

    private val tmpPoint = Point()
    private val cachedCornerScreen = mutableListOf<Pair<Float, Float>>()
    private val teardropPath = Path()
    private val loupeClipPath = Path()
    private val teardropOval = RectF()

    private val indigoPrimary = android.graphics.Color.parseColor("#4F46E5")
    private val emeraldSelected = android.graphics.Color.parseColor("#16A34A")
    private val redVertex = android.graphics.Color.parseColor("#EF4444")
    private val slateGrayLeft = android.graphics.Color.parseColor("#94A3B8")
    private val charcoalRight = android.graphics.Color.parseColor("#262A30")
    private val slateOutline = android.graphics.Color.parseColor("#1E293B")
    private val boundaryLineBlue = android.graphics.Color.parseColor("#2563EB")

    private val whiteBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.WHITE
    }
    private val pinFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = redVertex
    }
    private val pinNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 8.5f * density
        isFakeBoldText = true
    }
    private val midFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.argb(235, 255, 255, 255)
    }
    private val midStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
        color = indigoPrimary
    }
    private val handleLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = slateGrayLeft
    }
    private val handleRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = charcoalRight
    }
    private val handleOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = slateOutline
    }
    private val deleteFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = redVertex
    }
    private val deleteBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        color = android.graphics.Color.WHITE
    }
    private val deleteCrossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
        strokeCap = Paint.Cap.ROUND
        color = android.graphics.Color.WHITE
    }
    private val loupeShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.argb(45, 15, 23, 42)
    }
    private val loupeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.parseColor("#F1F5F9")
    }
    private val loupeBitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val loupeBoundaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = boundaryLineBlue
    }
    private val loupeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.2f * density
        color = android.graphics.Color.WHITE
    }
    private val loupeHairlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
        color = android.graphics.Color.parseColor("#94A3B8")
    }
    private val crosshairDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.2f * density
        strokeCap = Paint.Cap.ROUND
        color = slateOutline
    }
    private val crosshairRedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
        strokeCap = Paint.Cap.ROUND
        color = redVertex
    }
    private val crosshairDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = redVertex
    }

    fun isActivelyDragging(): Boolean = dragCornerIndex >= 0 && hasDragged

    fun updatePoints(points: List<GeoPoint>, selectedIdx: Int?) {
        if (dragCornerIndex >= 0 || pendingMidpointEdgeIndex >= 0 || pendingDeleteIndex >= 0) return
        workingPoints = points.toMutableList()
        selectedPinIndex = selectedIdx
    }

    private fun deleteCenterForPin(pinX: Float, pinY: Float, viewWidth: Float): Pair<Float, Float> {
        val rawRight = pinX + deleteOffsetX
        val dx = if (rawRight + deleteVisualRadius + 8f * density > viewWidth) {
            pinX - deleteOffsetX
        } else {
            rawRight
        }
        return dx to (pinY + deleteOffsetY)
    }

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow || isCapturingLoupe || workingPoints.isEmpty()) return
        val projection = mapView.projection ?: return

        cachedCornerScreen.clear()
        for (pt in workingPoints) {
            projection.toPixels(OsmGeoPoint(pt.latitude, pt.longitude), tmpPoint)
            cachedCornerScreen.add(tmpPoint.x.toFloat() to tmpPoint.y.toFloat())
        }

        // 1. Midpoint '+' insertion handles
        if (cachedCornerScreen.size >= 2) {
            val edgeCount = if (cachedCornerScreen.size >= 3) cachedCornerScreen.size else cachedCornerScreen.size - 1
            for (i in 0 until edgeCount) {
                val (x1, y1) = cachedCornerScreen[i]
                val (x2, y2) = cachedCornerScreen[(i + 1) % cachedCornerScreen.size]
                if (hypot(x2 - x1, y2 - y1) >= minEdgeLengthForMidpointPx) {
                    val mx = (x1 + x2) / 2f
                    val my = (y1 + y2) / 2f
                    canvas.drawCircle(mx, my, midRadiusPx, midFillPaint)
                    canvas.drawCircle(mx, my, midRadiusPx, midStrokePaint)
                    val arm = 4.2f * density
                    canvas.drawLine(mx - arm, my, mx + arm, my, midStrokePaint)
                    canvas.drawLine(mx, my - arm, mx, my + arm, midStrokePaint)
                }
            }
        }

        // 2. Unselected corner pins first, then selected pin + teardrop handle + quick delete 'X' on top
        val textVerticalOffset = (pinNumberPaint.descent() + pinNumberPaint.ascent()) / 2f
        val selIdx = selectedPinIndex
        for (i in cachedCornerScreen.indices) {
            if (i == selIdx) continue
            val (cx, cy) = cachedCornerScreen[i]
            canvas.drawCircle(cx, cy, pinOuterRadiusPx, whiteBorderPaint)
            pinFillPaint.color = indigoPrimary
            canvas.drawCircle(cx, cy, pinInnerRadiusPx, pinFillPaint)
            canvas.drawText((i + 1).toString(), cx, cy - textVerticalOffset, pinNumberPaint)
        }

        if (selIdx != null && selIdx in cachedCornerScreen.indices) {
            val (cx, cy) = cachedCornerScreen[selIdx]
            // Teardrop drag handle pointing up to (cx, cy)
            drawTeardropHandle(canvas, cx, cy)

            // Crisp Emerald green vertex dot right at the corner
            val activeOuterR = 8f * density
            val activeInnerR = 5.5f * density
            canvas.drawCircle(cx, cy, activeOuterR, whiteBorderPaint)
            pinFillPaint.color = emeraldSelected
            canvas.drawCircle(cx, cy, activeInnerR, pinFillPaint)

            // Quick Red 'X' Delete Button beside teardrop handle (hide while actively dragging)
            if (!(dragCornerIndex == selIdx && hasDragged)) {
                val (delX, delY) = deleteCenterForPin(cx, cy, mapView.width.toFloat())
                canvas.drawCircle(delX, delY + 1.5f * density, deleteVisualRadius + 1.5f * density, loupeShadowPaint)
                canvas.drawCircle(delX, delY, deleteVisualRadius, deleteFillPaint)
                canvas.drawCircle(delX, delY, deleteVisualRadius, deleteBorderPaint)
                val arm = 4.5f * density
                canvas.drawLine(delX - arm, delY - arm, delX + arm, delY + arm, deleteCrossPaint)
                canvas.drawLine(delX + arm, delY - arm, delX - arm, delY + arm, deleteCrossPaint)
            }
        }

        // 3. Circular Zoomed Magnifier Loupe with Crosshair while actively dragging
        if (hasDragged && dragCornerIndex in cachedCornerScreen.indices) {
            val (vx, vy) = cachedCornerScreen[dragCornerIndex]
            drawMagnifierLoupe(
                canvas = canvas,
                mapView = mapView,
                vertexX = vx,
                vertexY = vy,
                corners = cachedCornerScreen,
            )
        }
    }

    private fun drawTeardropHandle(canvas: Canvas, tipX: Float, tipY: Float) {
        val cy = tipY + teardropCenterOffsetY
        val r = teardropRadius
        val sinA = (r / teardropCenterOffsetY).coerceIn(-0.99f, 0.99f)
        val cosA = sqrt((1f - sinA * sinA).coerceAtLeast(0f))
        val alphaDeg = Math.toDegrees(asin(sinA.toDouble())).toFloat()
        val rightTanX = tipX + r * cosA
        val tanY = cy - r * sinA

        teardropPath.reset()
        teardropPath.moveTo(tipX, tipY)
        teardropPath.lineTo(rightTanX, tanY)
        teardropOval.set(tipX - r, cy - r, tipX + r, cy + r)
        teardropPath.arcTo(teardropOval, -alphaDeg, 180f + 2f * alphaDeg, false)
        teardropPath.close()

        canvas.save()
        canvas.clipPath(teardropPath)
        canvas.drawRect(tipX - r - 4f, tipY - 2f, tipX, cy + r + 4f, handleLeftPaint)
        canvas.drawRect(tipX, tipY - 2f, tipX + r + 4f, cy + r + 4f, handleRightPaint)
        canvas.restore()

        canvas.drawPath(teardropPath, handleOutlinePaint)
        canvas.drawCircle(tipX, cy, 5.5f * density, whiteBorderPaint)
    }

    private fun drawMagnifierLoupe(
        canvas: Canvas,
        mapView: MapView,
        vertexX: Float,
        vertexY: Float,
        corners: List<Pair<Float, Float>>,
    ) {
        val viewW = mapView.width.toFloat().coerceAtLeast(1f)
        val viewH = mapView.height.toFloat().coerceAtLeast(1f)
        val margin = 12f * density

        val loupeCx = vertexX.coerceIn(loupeRadius + margin, (viewW - loupeRadius - margin).coerceAtLeast(loupeRadius + margin))
        val preferredTopY = vertexY - loupeRadius - 42f * density
        val minTopAllowed = 138f * density // Stay clear below top measurement HUD
        val loupeCy = if (preferredTopY - loupeRadius >= minTopAllowed || preferredTopY - loupeRadius >= margin) {
            preferredTopY.coerceAtLeast(loupeRadius + margin)
        } else {
            (vertexY + loupeRadius + 56f * density).coerceAtMost(viewH - loupeRadius - margin)
        }

        // Drop shadow
        canvas.drawCircle(loupeCx, loupeCy + 3f * density, loupeRadius + 2f * density, loupeShadowPaint)

        loupeClipPath.reset()
        loupeClipPath.addCircle(loupeCx, loupeCy, loupeRadius, Path.Direction.CW)

        canvas.save()
        canvas.clipPath(loupeClipPath)
        canvas.drawColor(loupeBgPaint.color)

        // Draw 2.6x zoomed map background snapshot centered at (vertexX, vertexY)
        canvas.save()
        canvas.translate(loupeCx, loupeCy)
        canvas.scale(loupeZoom, loupeZoom)
        canvas.translate(-vertexX, -vertexY)

        val snap = loupeSnapshotBitmap
        if (snap != null && !snap.isRecycled) {
            canvas.drawBitmap(snap, 0f, 0f, loupeBitmapPaint)
        }

        // Draw live updated polygon boundary edges inside the zoomed loupe
        if (corners.size >= 2) {
            val edgeCount = if (corners.size >= 3) corners.size else corners.size - 1
            for (i in 0 until edgeCount) {
                val (x1, y1) = corners[i]
                val (x2, y2) = corners[(i + 1) % corners.size]
                canvas.drawLine(x1, y1, x2, y2, loupeBoundaryPaint)
            }
        }
        canvas.restore()

        // Draw red precision crosshair with center gap and pinpoint dot
        val gap = 6f * density
        val reach = loupeRadius - 8f * density
        canvas.drawLine(loupeCx - reach, loupeCy, loupeCx - gap, loupeCy, crosshairDarkPaint)
        canvas.drawLine(loupeCx + gap, loupeCy, loupeCx + reach, loupeCy, crosshairDarkPaint)
        canvas.drawLine(loupeCx, loupeCy - reach, loupeCx, loupeCy - gap, crosshairDarkPaint)
        canvas.drawLine(loupeCx, loupeCy + gap, loupeCx, loupeCy + reach, crosshairDarkPaint)

        canvas.drawLine(loupeCx - reach, loupeCy, loupeCx - gap, loupeCy, crosshairRedPaint)
        canvas.drawLine(loupeCx + gap, loupeCy, loupeCx + reach, loupeCy, crosshairRedPaint)
        canvas.drawLine(loupeCx, loupeCy - reach, loupeCx, loupeCy - gap, crosshairRedPaint)
        canvas.drawLine(loupeCx, loupeCy + gap, loupeCx, loupeCy + reach, crosshairRedPaint)
        canvas.drawCircle(loupeCx, loupeCy, 1.8f * density, crosshairDotPaint)

        canvas.restore()

        // Crisp white border & subtle hairline around loupe
        canvas.drawCircle(loupeCx, loupeCy, loupeRadius, loupeBorderPaint)
        canvas.drawCircle(loupeCx, loupeCy, loupeRadius + 1.5f * density, loupeHairlinePaint)
    }

    private fun captureMapSnapshotIfNeeded(mapView: MapView) {
        if (loupeSnapshotBitmap != null && !loupeSnapshotBitmap!!.isRecycled) return
        val w = mapView.width
        val h = mapView.height
        if (w <= 0 || h <= 0) return
        try {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
            val offCanvas = Canvas(bmp)
            isCapturingLoupe = true
            try {
                mapView.draw(offCanvas)
            } finally {
                isCapturingLoupe = false
            }
            loupeSnapshotBitmap = bmp
        } catch (_: Throwable) {
            isCapturingLoupe = false
            loupeSnapshotBitmap = null
        }
    }

    private fun releaseLoupeSnapshot() {
        loupeSnapshotBitmap?.let {
            if (!it.isRecycled) it.recycle()
        }
        loupeSnapshotBitmap = null
    }

    override fun onTouchEvent(event: MotionEvent, mapView: MapView): Boolean {
        if (workingPoints.isEmpty()) return false
        val projection = mapView.projection ?: return false

        if (event.pointerCount > 1) {
            if (dragCornerIndex >= 0 && hasDragged) {
                onDragStateChanged(false)
            }
            releaseLoupeSnapshot()
            dragCornerIndex = -1
            pendingMidpointEdgeIndex = -1
            pendingDeleteIndex = -1
            hasDragged = false
            return false
        }

        val x = event.x
        val y = event.y

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cachedCornerScreen.clear()
                for (pt in workingPoints) {
                    projection.toPixels(OsmGeoPoint(pt.latitude, pt.longitude), tmpPoint)
                    cachedCornerScreen.add(tmpPoint.x.toFloat() to tmpPoint.y.toFloat())
                }

                // 1. Check quick Red 'X' Delete Button & Teardrop Handle for currently selected pin
                val selIdx = selectedPinIndex
                if (selIdx != null && selIdx in cachedCornerScreen.indices) {
                    val (sx, sy) = cachedCornerScreen[selIdx]
                    val (delX, delY) = deleteCenterForPin(sx, sy, mapView.width.toFloat())
                    if (hypot(x - delX, y - delY) <= deleteHitRadiusPx) {
                        pendingDeleteIndex = selIdx
                        dragCornerIndex = -1
                        pendingMidpointEdgeIndex = -1
                        downX = x
                        downY = y
                        hasDragged = false
                        return true
                    }
                    // Teardrop handle body below selected pin
                    if (hypot(x - sx, y - (sy + teardropCenterOffsetY)) <= handleHitRadiusPx) {
                        dragCornerIndex = selIdx
                        pendingMidpointEdgeIndex = -1
                        pendingDeleteIndex = -1
                        downX = x
                        downY = y
                        grabOffsetX = sx - x
                        grabOffsetY = sy - y
                        hasDragged = false
                        return true
                    }
                }

                // 2. Check corner vertex dots (generous hit radius)
                var bestCorner = -1
                var bestDist = cornerHitRadiusPx
                for (i in cachedCornerScreen.indices) {
                    val (cx, cy) = cachedCornerScreen[i]
                    val dist = hypot(x - cx, y - cy)
                    if (dist <= bestDist) {
                        bestDist = dist
                        bestCorner = i
                    }
                }
                if (bestCorner >= 0) {
                    val (cx, cy) = cachedCornerScreen[bestCorner]
                    dragCornerIndex = bestCorner
                    pendingMidpointEdgeIndex = -1
                    pendingDeleteIndex = -1
                    downX = x
                    downY = y
                    grabOffsetX = cx - x
                    grabOffsetY = cy - y
                    hasDragged = false
                    return true
                }

                // 3. Check midpoint '+' handles
                if (cachedCornerScreen.size >= 2) {
                    val edgeCount = if (cachedCornerScreen.size >= 3) cachedCornerScreen.size else cachedCornerScreen.size - 1
                    var bestEdge = -1
                    var bestMidDist = midpointHitRadiusPx
                    for (i in 0 until edgeCount) {
                        val (x1, y1) = cachedCornerScreen[i]
                        val (x2, y2) = cachedCornerScreen[(i + 1) % cachedCornerScreen.size]
                        if (hypot(x2 - x1, y2 - y1) >= minEdgeLengthForMidpointPx) {
                            val mx = (x1 + x2) / 2f
                            val my = (y1 + y2) / 2f
                            val dist = hypot(x - mx, y - my)
                            if (dist <= bestMidDist) {
                                bestMidDist = dist
                                bestEdge = i
                            }
                        }
                    }
                    if (bestEdge >= 0) {
                        pendingMidpointEdgeIndex = bestEdge
                        dragCornerIndex = -1
                        pendingDeleteIndex = -1
                        downX = x
                        downY = y
                        grabOffsetX = 0f
                        grabOffsetY = 0f
                        hasDragged = false
                        return true
                    }
                }

                return false
            }

            MotionEvent.ACTION_MOVE -> {
                if (pendingDeleteIndex >= 0) return true
                if (dragCornerIndex < 0 && pendingMidpointEdgeIndex < 0) return false

                if (!hasDragged && hypot(x - downX, y - downY) >= touchSlopPx) {
                    hasDragged = true
                    captureMapSnapshotIfNeeded(mapView)
                    if (pendingMidpointEdgeIndex >= 0 && workingPoints.size >= 2) {
                        val edgeIdx = pendingMidpointEdgeIndex
                        val nextIdx = (edgeIdx + 1) % workingPoints.size
                        val midGeo = GeoMath.midpoint(workingPoints[edgeIdx], workingPoints[nextIdx])
                        val insertIdx = edgeIdx + 1
                        workingPoints.add(insertIdx, midGeo)
                        onInsertPoint(insertIdx, midGeo)
                        dragCornerIndex = insertIdx
                        pendingMidpointEdgeIndex = -1
                    }
                    selectedPinIndex = dragCornerIndex
                    onSelectPin(dragCornerIndex)
                    onDragStateChanged(true)
                }

                if (hasDragged && dragCornerIndex in workingPoints.indices) {
                    val targetX = (x + grabOffsetX).roundToInt()
                    val targetY = (y + grabOffsetY).roundToInt()
                    val iGeo = projection.fromPixels(targetX, targetY)
                    val updated = GeoPoint(iGeo.latitude, iGeo.longitude)
                    workingPoints[dragCornerIndex] = updated
                    onRequestPolygonRedraw(workingPoints)
                    onMovePoint(dragCornerIndex, updated)
                    mapView.invalidate()
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (pendingDeleteIndex >= 0) {
                    val delIdx = pendingDeleteIndex
                    pendingDeleteIndex = -1
                    hasDragged = false
                    if (event.actionMasked == MotionEvent.ACTION_UP && delIdx in workingPoints.indices) {
                        val sx = cachedCornerScreen.getOrNull(delIdx)?.first ?: downX
                        val sy = cachedCornerScreen.getOrNull(delIdx)?.second ?: downY
                        val (delX, delY) = deleteCenterForPin(sx, sy, mapView.width.toFloat())
                        if (hypot(x - delX, y - delY) <= deleteHitRadiusPx * 1.25f) {
                            workingPoints.removeAt(delIdx)
                            selectedPinIndex = null
                            onSelectPin(null)
                            onDeletePoint(delIdx)
                            onRequestPolygonRedraw(workingPoints)
                            mapView.invalidate()
                        }
                    }
                    return true
                }
                if (dragCornerIndex >= 0) {
                    val tappedIndex = dragCornerIndex
                    val wasDrag = hasDragged
                    dragCornerIndex = -1
                    hasDragged = false
                    releaseLoupeSnapshot()
                    if (!wasDrag) {
                        val nextSelection = if (selectedPinIndex == tappedIndex) null else tappedIndex
                        selectedPinIndex = nextSelection
                        onSelectPin(nextSelection)
                        mapView.invalidate()
                    } else {
                        onDragStateChanged(false)
                        mapView.invalidate()
                    }
                    return true
                }
                if (pendingMidpointEdgeIndex >= 0) {
                    val edgeIdx = pendingMidpointEdgeIndex
                    pendingMidpointEdgeIndex = -1
                    hasDragged = false
                    releaseLoupeSnapshot()
                    if (event.actionMasked == MotionEvent.ACTION_UP && workingPoints.size >= 2 && edgeIdx in workingPoints.indices) {
                        val nextIdx = (edgeIdx + 1) % workingPoints.size
                        val midGeo = GeoMath.midpoint(workingPoints[edgeIdx], workingPoints[nextIdx])
                        val insertIdx = edgeIdx + 1
                        workingPoints.add(insertIdx, midGeo)
                        selectedPinIndex = insertIdx
                        onInsertPoint(insertIdx, midGeo)
                        onSelectPin(insertIdx)
                        onRequestPolygonRedraw(workingPoints)
                        mapView.invalidate()
                    }
                    return true
                }
                return false
            }
        }
        return false
    }
}
