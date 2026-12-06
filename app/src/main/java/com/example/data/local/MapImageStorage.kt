package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import android.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class ProcessedMapImage(
    val localPath: String,
    val widthPx: Int,
    val heightPx: Int,
    val base64ForCloud: String?,
)

class MapImageStorage(private val context: Context) {
    companion object {
        const val BUILTIN_JOYRA_ID = "joyra_67"
        const val BUILTIN_JOYRA_ASSET = "joyra_67_mouza.jpg"
        private const val MAX_DIM_PX = 1800
        private const val MAX_CLOUD_BASE64_CHARS = 700_000
    }

    private val mapsDir: File
        get() = File(context.filesDir, "user_maps").apply { if (!exists()) mkdirs() }

    suspend fun getBuiltInAssetDimensions(): Pair<Int, Int> = withContext(Dispatchers.IO) {
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(BUILTIN_JOYRA_ASSET).use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
            (opts.outWidth.takeIf { it > 0 } ?: 2409) to (opts.outHeight.takeIf { it > 0 } ?: 3072)
        }.getOrDefault(2409 to 3072)
    }

    suspend fun loadBuiltInBitmap(): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(BUILTIN_JOYRA_ASSET).use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val rawW = boundsOpts.outWidth.coerceAtLeast(1)
            val rawH = boundsOpts.outHeight.coerceAtLeast(1)
            val sampleSize = computeInSampleSize(rawW, rawH, 3200)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.assets.open(BUILTIN_JOYRA_ASSET).use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }.getOrNull()
    }

    suspend fun loadLocalBitmap(path: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        }.getOrNull()
    }

    /**
     * Compresses a user-selected blueprint/map URI while preserving crisp text readability.
     * Targets <= 1800px long edge and adaptive JPEG quality so files remain lightweight on disk
     * and fit comfortably inside Firestore sync bounds when possible.
     */
    suspend fun saveCompressedFromUri(mapId: String, uri: Uri): Result<ProcessedMapImage> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
                    ?: error("Unable to read selected image")

                val rawW = boundsOpts.outWidth.coerceAtLeast(1)
                val rawH = boundsOpts.outHeight.coerceAtLeast(1)
                val sampleSize = computeInSampleSize(rawW, rawH, MAX_DIM_PX)

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = resolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                } ?: error("Failed to decode image")

                val oriented = applyExifOrientation(uri, decoded)
                val scaled = scaleDownIfNeeded(oriented, MAX_DIM_PX)
                if (scaled !== oriented && !oriented.isRecycled) oriented.recycle()
                if (oriented !== decoded && !decoded.isRecycled) decoded.recycle()

                val outFile = File(mapsDir, "$mapId.jpg")
                var quality = 88
                var bytes: ByteArray
                do {
                    val baos = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    bytes = baos.toByteArray()
                    quality -= 8
                } while (bytes.size > 480_000 && quality >= 56)

                FileOutputStream(outFile).use { it.write(bytes) }
                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    .takeIf { it.length <= MAX_CLOUD_BASE64_CHARS }

                val width = scaled.width
                val height = scaled.height
                scaled.recycle()

                ProcessedMapImage(
                    localPath = outFile.absolutePath,
                    widthPx = width,
                    heightPx = height,
                    base64ForCloud = base64,
                )
            }
        }

    suspend fun restoreFromBase64IfMissing(mapId: String, base64: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val outFile = File(mapsDir, "$mapId.jpg")
                if (!outFile.exists()) {
                    val bytes = Base64.decode(base64, Base64.DEFAULT)
                    FileOutputStream(outFile).use { it.write(bytes) }
                }
                outFile.absolutePath
            }.getOrNull()
        }

    suspend fun restoreBytesToFile(mapId: String, bytes: ByteArray): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val outFile = File(mapsDir, "$mapId.jpg")
                FileOutputStream(outFile).use { it.write(bytes) }
                outFile.absolutePath
            }.getOrNull()
        }

    suspend fun encodeLocalFileToBase64(path: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (!file.exists()) return@runCatching null
            val bytes = file.readBytes()
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            encoded.takeIf { it.length <= MAX_CLOUD_BASE64_CHARS }
        }.getOrNull()
    }

    suspend fun deleteLocalFile(path: String) = withContext(Dispatchers.IO) {
        runCatching { File(path).delete() }
        Unit
    }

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

    private fun applyExifOrientation(uri: Uri, bitmap: Bitmap): Bitmap {
        return runCatching {
            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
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
}
