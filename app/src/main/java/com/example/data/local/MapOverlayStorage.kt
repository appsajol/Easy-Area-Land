package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.KmlPlacemarkOverlay
import com.example.data.MapGroundOverlayModel
import com.example.data.MapOverlaySourceType
import com.example.data.PolygonLayer
import com.example.data.UserMapModel
import com.example.domain.GeoOverlayMath
import com.example.domain.KmlKmzCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

data class KmlKmzImportResult(
    val groundOverlays: List<MapGroundOverlayModel>,
    val placemarks: List<KmlPlacemarkOverlay>,
    val skippedMissingImages: Int = 0,
)

class MapOverlayStorage(private val context: Context) {
    companion object {
        private const val MAX_OVERLAY_DIM_PX = 2048
        private const val MAX_KMZ_BYTES = 40L * 1024L * 1024L
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp")
    }

    private val overlaysDir: File
        get() = File(context.filesDir, "map_overlays").apply { if (!exists()) mkdirs() }

    private val exportsDir: File
        get() = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }

    suspend fun importImageFromUri(
        uri: Uri,
        displayName: String?,
        centerLat: Double,
        centerLng: Double,
    ): Result<MapGroundOverlayModel> = withContext(Dispatchers.IO) {
        runCatching {
            val id = "ov_${UUID.randomUUID().toString().take(8)}"
            val resolvedName = displayName?.trim()?.take(60)?.ifBlank { null }
                ?: queryDisplayName(uri)?.substringBeforeLast('.')?.take(60)?.ifBlank { null }
                ?: "Overlay Map"

            val mime = context.contentResolver.getType(uri)?.lowercase(Locale.US).orEmpty()
            val isPng = mime.contains("png") || queryDisplayName(uri)?.lowercase(Locale.US)?.endsWith(".png") == true
            val outFile = File(overlaysDir, if (isPng) "$id.png" else "$id.jpg")

            val (w, h) = decodeAndSaveUriImage(uri, outFile, preservePngAlpha = isPng)
            val (latSpan, lngSpan) = GeoOverlayMath.initialSpansForImage(centerLat, w, h)

            MapGroundOverlayModel(
                id = id,
                name = resolvedName,
                imagePath = outFile.absolutePath,
                centerLat = centerLat,
                centerLng = centerLng,
                latSpanDeg = latSpan,
                lngSpanDeg = lngSpan,
                rotationDeg = 0f,
                opacity = 0.72f,
                isLocked = false,
                isVisible = true,
                aspectLocked = true,
                imageWidthPx = w,
                imageHeightPx = h,
                sourceType = MapOverlaySourceType.IMAGE,
            )
        }
    }

    suspend fun importFromGalleryMap(
        map: UserMapModel,
        centerLat: Double,
        centerLng: Double,
    ): Result<MapGroundOverlayModel> = withContext(Dispatchers.IO) {
        runCatching {
            val id = "ov_${UUID.randomUUID().toString().take(8)}"
            val outFile = File(overlaysDir, "$id.jpg")
            val (w, h) = if (map.isBuiltIn) {
                val assetName = map.assetName ?: MapImageStorage.BUILTIN_JOYRA_ASSET
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.assets.open(assetName).use { BitmapFactory.decodeStream(it, null, boundsOpts) }
                val rawW = boundsOpts.outWidth.coerceAtLeast(1)
                val rawH = boundsOpts.outHeight.coerceAtLeast(1)
                val sample = computeInSampleSize(rawW, rawH, MAX_OVERLAY_DIM_PX)
                val decoded = context.assets.open(assetName).use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                } ?: error("Failed to load built-in Mouza asset")
                saveNormalizedBitmap(decoded, outFile, preservePngAlpha = false)
            } else {
                val srcPath = map.localFilePath ?: error("Missing local map file")
                val srcFile = File(srcPath)
                if (!srcFile.exists()) error("Map file no longer exists on disk")
                val decoded = BitmapFactory.decodeFile(srcFile.absolutePath)
                    ?: error("Unable to decode saved map image")
                saveNormalizedBitmap(decoded, outFile, preservePngAlpha = false)
            }

            val (latSpan, lngSpan) = GeoOverlayMath.initialSpansForImage(centerLat, w, h)
            MapGroundOverlayModel(
                id = id,
                name = map.name,
                imagePath = outFile.absolutePath,
                centerLat = centerLat,
                centerLng = centerLng,
                latSpanDeg = latSpan,
                lngSpanDeg = lngSpan,
                rotationDeg = 0f,
                opacity = 0.72f,
                isLocked = false,
                isVisible = true,
                aspectLocked = true,
                imageWidthPx = w,
                imageHeightPx = h,
                sourceType = MapOverlaySourceType.GALLERY,
            )
        }
    }

    suspend fun importKmlOrKmz(uri: Uri): Result<KmlKmzImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val rawName = queryDisplayName(uri).orEmpty()
            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val buf = ByteArrayOutputStream()
                val tmp = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = stream.read(tmp)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_KMZ_BYTES) error("KML/KMZ file exceeds 40 MB limit")
                    buf.write(tmp, 0, read)
                }
                buf.toByteArray()
            } ?: error("Unable to open selected KML/KMZ file")

            val isZip = (bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) ||
                rawName.lowercase(Locale.US).endsWith(".kmz")

            if (isZip) {
                parseKmzBytes(bytes)
            } else {
                val parsed = KmlKmzCodec.parseKml(bytes)
                val skipped = parsed.groundOverlays.count { it.href.isNotBlank() }
                KmlKmzImportResult(
                    groundOverlays = emptyList(),
                    placemarks = parsed.placemarks,
                    skippedMissingImages = skipped,
                )
            }
        }
    }

    private fun parseKmzBytes(zipBytes: ByteArray): KmlKmzImportResult {
        var docKmlBytes: ByteArray? = null
        var firstKmlBytes: ByteArray? = null
        val extractedImages = mutableMapOf<String, Pair<File, Pair<Int, Int>>>()
        val batchId = UUID.randomUUID().toString().take(8)
        val batchDir = File(overlaysDir, "kmz_$batchId").apply { if (!exists()) mkdirs() }

        var totalBytes = 0L
        ZipInputStream(zipBytes.inputStream()).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) {
                    zis.closeEntry()
                    continue
                }
                val normEntryName = normalizeZipPath(entry.name)
                if (normEntryName.isBlank() || normEntryName.contains("..")) {
                    zis.closeEntry()
                    continue
                }

                val entryOut = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (true) {
                    val read = zis.read(buf)
                    if (read <= 0) break
                    totalBytes += read
                    if (totalBytes > MAX_KMZ_BYTES) error("KMZ contents exceed 40 MB limit")
                    entryOut.write(buf, 0, read)
                }
                zis.closeEntry()

                val data = entryOut.toByteArray()
                val lower = normEntryName.lowercase(Locale.US)
                val ext = lower.substringAfterLast('.', "")
                when {
                    lower.endsWith(".kml") -> {
                        if (lower == "doc.kml" || lower.endsWith("/doc.kml")) {
                            docKmlBytes = data
                        } else if (firstKmlBytes == null) {
                            firstKmlBytes = data
                        }
                    }
                    ext in IMAGE_EXTENSIONS -> {
                        val isPng = ext == "png"
                        val safeFileName = "${extractedImages.size}_${normEntryName.substringAfterLast('/')}"
                            .replace(Regex("[^A-Za-z0-9._-]"), "_")
                        val outFile = File(batchDir, safeFileName)
                        val dims = saveImageBytesSafely(data, outFile, preservePngAlpha = isPng)
                        if (dims != null) {
                            extractedImages[lower] = outFile to dims
                        }
                    }
                }
            }
        }

        val kmlBytes = docKmlBytes ?: firstKmlBytes ?: error("No .kml file found inside KMZ archive")
        val parsed = KmlKmzCodec.parseKml(kmlBytes)

        var skipped = 0
        val resolvedOverlays = parsed.groundOverlays.mapNotNull { ov ->
            val normHref = normalizeZipPath(ov.href).lowercase(Locale.US)
            val fileMatch = extractedImages[normHref]
                ?: extractedImages.entries.firstOrNull { (k, _) ->
                    k.substringAfterLast('/') == normHref.substringAfterLast('/')
                }?.value
            if (fileMatch == null) {
                skipped++
                null
            } else {
                val (file, dims) = fileMatch
                KmlKmzCodec.toGroundOverlayModel(
                    parsed = ov,
                    resolvedImagePath = file.absolutePath,
                    widthPx = dims.first,
                    heightPx = dims.second,
                    sourceType = MapOverlaySourceType.KMZ,
                )
            }
        }

        return KmlKmzImportResult(
            groundOverlays = resolvedOverlays,
            placemarks = parsed.placemarks,
            skippedMissingImages = skipped,
        )
    }

    suspend fun loadOverlayBitmap(imagePath: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(imagePath)
            if (!file.exists()) return@runCatching null
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            val sample = computeInSampleSize(
                boundsOpts.outWidth.coerceAtLeast(1),
                boundsOpts.outHeight.coerceAtLeast(1),
                MAX_OVERLAY_DIM_PX,
            )
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample },
            )
        }.getOrNull()
    }

    suspend fun exportKmzFile(
        overlay: MapGroundOverlayModel?,
        layers: List<PolygonLayer>,
        fileNameBase: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val imageFile = overlay?.imagePath?.let { File(it) }?.takeIf { it.exists() }
            val imageBytes = imageFile?.readBytes()
            val imageFileName = imageFile?.name ?: "overlay.jpg"
            val kmzBytes = KmlKmzCodec.buildKmzArchive(
                overlay = overlay,
                imageBytes = imageBytes,
                imageFileName = imageFileName,
                layers = layers,
            )
            val safeBase = fileNameBase.trim()
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "easy_area_overlay" }
            val outFile = File(exportsDir, "$safeBase.kmz")
            FileOutputStream(outFile).use { it.write(kmzBytes) }
            outFile
        }
    }

    suspend fun deleteOverlayFile(imagePath: String) = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(imagePath)
            if (file.exists() && file.canonicalPath.startsWith(overlaysDir.canonicalPath)) {
                file.delete()
                val parent = file.parentFile
                if (parent != null && parent != overlaysDir && parent.listFiles()?.isEmpty() == true) {
                    parent.delete()
                }
            }
        }
        Unit
    }

    private fun decodeAndSaveUriImage(
        uri: Uri,
        outFile: File,
        preservePngAlpha: Boolean,
    ): Pair<Int, Int> {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            ?: error("Unable to read selected image")
        val rawW = boundsOpts.outWidth.coerceAtLeast(1)
        val rawH = boundsOpts.outHeight.coerceAtLeast(1)
        val sample = computeInSampleSize(rawW, rawH, MAX_OVERLAY_DIM_PX)
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Failed to decode image")
        val oriented = applyExifOrientation(uri, decoded)
        if (oriented !== decoded && !decoded.isRecycled) decoded.recycle()
        return saveNormalizedBitmap(oriented, outFile, preservePngAlpha)
    }

    private fun saveImageBytesSafely(
        bytes: ByteArray,
        outFile: File,
        preservePngAlpha: Boolean,
    ): Pair<Int, Int>? = runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        val rawW = boundsOpts.outWidth.coerceAtLeast(1)
        val rawH = boundsOpts.outHeight.coerceAtLeast(1)
        val sample = computeInSampleSize(rawW, rawH, MAX_OVERLAY_DIM_PX)
        val decoded = BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return@runCatching null
        saveNormalizedBitmap(decoded, outFile, preservePngAlpha)
    }.getOrNull()

    private fun saveNormalizedBitmap(
        bitmap: Bitmap,
        outFile: File,
        preservePngAlpha: Boolean,
    ): Pair<Int, Int> {
        val scaled = scaleDownIfNeeded(bitmap, MAX_OVERLAY_DIM_PX)
        if (scaled !== bitmap && !bitmap.isRecycled) bitmap.recycle()
        val format = if (preservePngAlpha) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val quality = if (preservePngAlpha) 100 else 88
        FileOutputStream(outFile).use { fos ->
            scaled.compress(format, quality, fos)
        }
        val dims = scaled.width to scaled.height
        if (!scaled.isRecycled) scaled.recycle()
        return dims
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private fun normalizeZipPath(path: String): String =
        path.replace('\\', '/').trimStart('/').trim()

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        while ((width / inSampleSize) > maxDim * 2 || (height / inSampleSize) > maxDim * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun applyExifOrientation(uri: Uri, bitmap: Bitmap): Bitmap = runCatching {
        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }.getOrDefault(bitmap)
}
