package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.MeasurementMode
import com.example.data.PolygonLayer
import com.example.domain.AreaUnit
import com.example.domain.GeoMath
import com.example.domain.GeoPoint
import com.example.domain.GeoReferencingMath
import com.example.domain.PlanarMath
import com.example.domain.PlanarPoint
import com.example.domain.UnitRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

object PdfReportGenerator {

    private const val PAGE_WIDTH = 595 // A4 72 DPI
    private const val PAGE_HEIGHT = 842

    suspend fun generatePlotReportPdf(
        context: Context,
        title: String,
        dagNumber: String,
        khatianNumber: String,
        mouzaName: String,
        mode: MeasurementMode,
        layers: List<PolygonLayer>,
        selectedAreaUnit: AreaUnit,
        pixelsPerFoot: Double,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }
            val safeName = title.trim().ifBlank { "EasyArea_Survey" }
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .take(40)
            val file = File(outDir, "${safeName}_${System.currentTimeMillis()}.pdf")

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            drawReportPage(
                canvas = canvas,
                title = title.trim().ifBlank { "Land Survey Report" },
                dagNumber = dagNumber.trim(),
                khatianNumber = khatianNumber.trim(),
                mouzaName = mouzaName.trim(),
                mode = mode,
                layers = layers,
                selectedAreaUnit = selectedAreaUnit,
                pixelsPerFoot = pixelsPerFoot,
            )

            doc.finishPage(page)
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()
            file
        }
    }

    fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = uriForFile(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    suspend fun copyFileToUri(context: Context, source: File, destUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                } ?: error("Unable to open destination file")
                Unit
            }
        }

    suspend fun writeTextAndGetFile(
        context: Context,
        subDir: String,
        fileName: String,
        content: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, subDir).apply { if (!exists()) mkdirs() }
            val file = File(dir, fileName)
            file.writeText(content, Charsets.UTF_8)
            file
        }
    }

    private fun drawReportPage(
        canvas: Canvas,
        title: String,
        dagNumber: String,
        khatianNumber: String,
        mouzaName: String,
        mode: MeasurementMode,
        layers: List<PolygonLayer>,
        selectedAreaUnit: AreaUnit,
        pixelsPerFoot: Double,
    ) {
        val margin = 36f
        val contentW = PAGE_WIDTH - margin * 2f

        val headerBgPaint = Paint().apply { color = Color.parseColor("#4F46E5") }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0E7FF")
            textSize = 10f
        }
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 10f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cardPaint = Paint().apply {
            color = Color.parseColor("#F8FAFC")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        // 1. Header Banner
        canvas.drawRoundRect(margin, margin, PAGE_WIDTH - margin, margin + 68f, 10f, 10f, headerBgPaint)
        canvas.drawText(title.take(44), margin + 16f, margin + 28f, titlePaint)
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        val metaParts = buildList {
            add("Mode: ${mode.name}")
            if (mouzaName.isNotBlank()) add("Mouza: $mouzaName")
            if (dagNumber.isNotBlank()) add("Dag: $dagNumber")
            if (khatianNumber.isNotBlank()) add("Khatian: $khatianNumber")
        }.joinToString("  |  ")
        canvas.drawText(metaParts.take(86), margin + 16f, margin + 45f, subtitlePaint)
        canvas.drawText("Generated: $dateStr  •  Easy Area Pro Land Survey", margin + 16f, margin + 58f, subtitlePaint)

        var cursorY = margin + 84f

        // 2. Vector Sketch Box
        val sketchTop = cursorY
        val sketchHeight = 250f
        val sketchBottom = sketchTop + sketchHeight
        canvas.drawRoundRect(margin, sketchTop, PAGE_WIDTH - margin, sketchBottom, 10f, 10f, cardPaint)
        canvas.drawRoundRect(margin, sketchTop, PAGE_WIDTH - margin, sketchBottom, 10f, 10f, borderPaint)

        drawNorthArrow(canvas, PAGE_WIDTH - margin - 24f, sketchTop + 26f)
        drawVectorPlotSketch(
            canvas = canvas,
            left = margin + 22f,
            top = sketchTop + 22f,
            width = contentW - 56f,
            height = sketchHeight - 44f,
            mode = mode,
            layers = layers,
            pixelsPerFoot = pixelsPerFoot,
        )

        cursorY = sketchBottom + 16f

        // 3. Total Area & Breakdown Card
        val totalSqMeters = layers.sumOf { it.areaSqMeters }
        val totalPerimMeters = layers.sumOf { it.perimeterMeters }
        val convertedSelected = UnitRegistry.convertAreaFromSqMeters(totalSqMeters, selectedAreaUnit)
        val shotok = totalSqMeters / 40.468564224
        val katha = totalSqMeters / 66.8901888
        val bigha = totalSqMeters / 1337.803776
        val acre = totalSqMeters / 4046.8564224
        val sqFt = totalSqMeters / UnitRegistry.SQ_METERS_PER_SQ_FOOT
        val perimFt = totalPerimMeters / UnitRegistry.METERS_PER_FOOT

        canvas.drawText("AREA & PERIMETER SUMMARY", margin, cursorY, sectionTitlePaint)
        cursorY += 8f

        val summaryTop = cursorY
        val summaryHeight = 86f
        canvas.drawRoundRect(margin, summaryTop, PAGE_WIDTH - margin, summaryTop + summaryHeight, 8f, 8f, cardPaint)
        canvas.drawRoundRect(margin, summaryTop, PAGE_WIDTH - margin, summaryTop + summaryHeight, 8f, 8f, borderPaint)

        val col2X = margin + contentW * 0.36f
        val col3X = margin + contentW * 0.69f

        canvas.drawText("${selectedAreaUnit.name}:", margin + 12f, summaryTop + 22f, boldBodyPaint)
        canvas.drawText("${UnitRegistry.formatCompact(convertedSelected)} ${selectedAreaUnit.symbol}", margin + 12f, summaryTop + 38f, boldBodyPaint)
        canvas.drawText("Perimeter: ${UnitRegistry.formatCompact(perimFt)} ft", margin + 12f, summaryTop + 56f, bodyPaint)
        canvas.drawText("(${UnitRegistry.formatCompact(totalPerimMeters)} m)", margin + 12f, summaryTop + 71f, bodyPaint)

        canvas.drawText("Shotok / Dec: ${UnitRegistry.formatCompact(shotok)}", col2X, summaryTop + 22f, bodyPaint)
        canvas.drawText("Katha (BD/WB): ${UnitRegistry.formatCompact(katha)}", col2X, summaryTop + 42f, bodyPaint)
        canvas.drawText("Bigha (Bengal): ${UnitRegistry.formatCompact(bigha)}", col2X, summaryTop + 62f, bodyPaint)

        canvas.drawText("Sq Feet: ${UnitRegistry.formatCompact(sqFt)} ft²", col3X, summaryTop + 22f, bodyPaint)
        canvas.drawText("Sq Meters: ${UnitRegistry.formatCompact(totalSqMeters)} m²", col3X, summaryTop + 42f, bodyPaint)
        canvas.drawText("Acres: ${UnitRegistry.formatCompact(acre)} ac", col3X, summaryTop + 62f, bodyPaint)

        cursorY = summaryTop + summaryHeight + 18f

        // 4. Layers / Partitions Table
        canvas.drawText("PLOT LAYERS & EDGE DIMENSIONS", margin, cursorY, sectionTitlePaint)
        cursorY += 12f

        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 0.8f
        }

        layers.forEachIndexed { idx, layer ->
            if (cursorY > PAGE_HEIGHT - 64f) return@forEachIndexed
            val layerVal = UnitRegistry.convertAreaFromSqMeters(layer.areaSqMeters, selectedAreaUnit)
            val layerSqFt = layer.areaSqMeters / UnitRegistry.SQ_METERS_PER_SQ_FOOT
            val layerPerimFt = layer.perimeterMeters / UnitRegistry.METERS_PER_FOOT

            canvas.drawText(
                "${idx + 1}. ${layer.name} — ${UnitRegistry.formatCompact(layerVal)} ${selectedAreaUnit.symbol} (${UnitRegistry.formatCompact(layerSqFt)} ft²) | Perim: ${UnitRegistry.formatValue(layerPerimFt, 1)} ft",
                margin + 4f,
                cursorY,
                boldBodyPaint,
            )
            cursorY += 14f

            val edgeFt = computeEdgeDistancesFt(layer, mode, pixelsPerFoot)
            if (edgeFt.isNotEmpty() && cursorY < PAGE_HEIGHT - 50f) {
                val edgeLine = edgeFt.mapIndexed { eIdx, ft ->
                    "S${eIdx + 1}: ${UnitRegistry.formatValue(ft, 1)} ft"
                }.joinToString("  •  ")
                // Wrap long edge lines across 2 lines cleanly
                val maxChars = 88
                val lines = edgeLine.chunked(maxChars)
                lines.take(3).forEach { line ->
                    if (cursorY < PAGE_HEIGHT - 44f) {
                        canvas.drawText("   $line", margin + 4f, cursorY, bodyPaint)
                        cursorY += 12f
                    }
                }
            }
            canvas.drawLine(margin, cursorY, PAGE_WIDTH - margin, cursorY, rowPaint)
            cursorY += 12f
        }

        // Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
        }
        canvas.drawText(
            "Easy Area Land Survey Report • Offline Vector CAD Sketch",
            margin,
            PAGE_HEIGHT - 18f,
            footerPaint,
        )
    }

    private fun drawNorthArrow(canvas: Canvas, cx: Float, cy: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            strokeWidth = 1.6f
            style = Paint.Style.STROKE
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4F46E5")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawCircle(cx, cy, 14f, paint)
        canvas.drawLine(cx, cy + 8f, cx, cy - 8f, paint)
        canvas.drawLine(cx, cy - 8f, cx - 4f, cy - 3f, paint)
        canvas.drawLine(cx, cy - 8f, cx + 4f, cy - 3f, paint)
        canvas.drawText("N", cx, cy - 17f, textPaint)
    }

    private fun drawVectorPlotSketch(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        mode: MeasurementMode,
        layers: List<PolygonLayer>,
        pixelsPerFoot: Double,
    ) {
        val polygonsXY: List<Pair<PolygonLayer, List<Pair<Double, Double>>>> =
            if (mode == MeasurementMode.MAP) {
                val allPts = layers.flatMap { it.points }
                if (allPts.isEmpty()) return
                val originLat = allPts.map { it.a }.average()
                val originLng = allPts.map { it.b }.average()
                layers.map { layer ->
                    layer to layer.points.map { pt ->
                        val (e, n) = GeoReferencingMath.geoToLocalMeters(GeoPoint(pt.a, pt.b), originLat, originLng)
                        e to -n // Flip Y so North stays up on Canvas
                    }
                }
            } else {
                layers.map { layer ->
                    layer to layer.points.map { it.a to it.b }
                }
            }

        val allXY = polygonsXY.flatMap { it.second }
        if (allXY.isEmpty()) return

        val minX = allXY.minOf { it.first }
        val maxX = allXY.maxOf { it.first }
        val minY = allXY.minOf { it.second }
        val maxY = allXY.maxOf { it.second }
        val spanX = max(1e-6, maxX - minX)
        val spanY = max(1e-6, maxY - minY)
        val scale = min(width / spanX.toFloat(), height / spanY.toFloat())
        val drawnW = spanX.toFloat() * scale
        val drawnH = spanY.toFloat() * scale
        val offsetX = left + (width - drawnW) / 2f
        val offsetY = top + (height - drawnH) / 2f

        fun toCanvas(x: Double, y: Double): Pair<Float, Float> =
            (offsetX + ((x - minX).toFloat() * scale)) to (offsetY + ((y - minY).toFloat() * scale))

        val edgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4F46E5")
            style = Paint.Style.FILL
        }
        val cornerLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        polygonsXY.forEach { (layer, pts) ->
            if (pts.size < 2) return@forEach
            val baseColor = runCatching { Color.parseColor(layer.colorHex) }
                .getOrDefault(Color.parseColor("#4F46E5"))

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(48, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                style = Paint.Style.FILL
            }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseColor
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
            }

            val canvasPts = pts.map { toCanvas(it.first, it.second) }
            val path = Path().apply {
                moveTo(canvasPts.first().first, canvasPts.first().second)
                canvasPts.drop(1).forEach { lineTo(it.first, it.second) }
                if (canvasPts.size >= 3) close()
            }
            if (canvasPts.size >= 3) canvas.drawPath(path, fillPaint)
            canvas.drawPath(path, strokePaint)

            // Draw edge foot labels
            val edgeFt = computeEdgeDistancesFt(layer, mode, pixelsPerFoot)
            edgeFt.forEachIndexed { idx, ft ->
                val a = canvasPts[idx]
                val b = canvasPts[(idx + 1) % canvasPts.size]
                val mx = (a.first + b.first) / 2f
                val my = (a.second + b.second) / 2f
                canvas.drawText("${UnitRegistry.formatValue(ft, 1)}'", mx, my - 3f, edgeTextPaint)
            }

            // Draw corner numbers
            canvasPts.forEachIndexed { cIdx, (cx, cy) ->
                canvas.drawCircle(cx, cy, 6.5f, cornerPaint)
                canvas.drawText("${cIdx + 1}", cx, cy + 2.5f, cornerLabelPaint)
            }
        }
    }

    private fun computeEdgeDistancesFt(
        layer: PolygonLayer,
        mode: MeasurementMode,
        pixelsPerFoot: Double,
    ): List<Double> = when {
        mode == MeasurementMode.MAP -> GeoMath.segmentDistancesMeters(
            layer.points.map { GeoPoint(it.a, it.b) }
        ).map { it / UnitRegistry.METERS_PER_FOOT }
        pixelsPerFoot > 0.0 -> PlanarMath.segmentDistancesFeet(
            layer.points.map { PlanarPoint(it.a, it.b) },
            pixelsPerFoot,
        )
        else -> emptyList()
    }
}
