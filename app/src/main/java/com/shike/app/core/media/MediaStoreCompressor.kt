package com.shike.app.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

data class CompressedMediaResult(
    val relativeWebpPath: String,
    val originalUri: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val takenAt: Long?,
)

class MediaStoreCompressor(private val context: Context) {

    companion object {
        private const val MAX_LONG_EDGE = 1600
        private const val WEBP_QUALITY = 80
        private val monthDirFormatter = DateTimeFormatter.ofPattern("yyyy/MM", Locale.US)
    }

    suspend fun compressToLocalWebp(sourceUri: Uri): CompressedMediaResult? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver

            // 1. Read EXIF orientation & taken time
            var orientation = ExifInterface.ORIENTATION_NORMAL
            var takenAt: Long? = null
            resolver.openInputStream(sourceUri)?.use { exifStream ->
                val exif = ExifInterface(exifStream)
                orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
                val dateStr = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                if (!dateStr.isNullOrBlank()) {
                    takenAt = runCatching {
                        SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).parse(dateStr)?.time
                    }.getOrNull()
                }
            }

            // 2. Decode bounds first to avoid OOM on 48MP photos
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_LONG_EDGE)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@runCatching null

            val oriented = applyExifOrientation(decoded, orientation)
            val scaled = scaleToMaxEdge(oriented, MAX_LONG_EDGE)

            // 3. Persist WebP into app-private media/yyyy/MM/
            val nowMonth = Instant.now().atZone(ZoneId.systemDefault()).format(monthDirFormatter)
            val relativePath = "media/$nowMonth/${UUID.randomUUID()}.webp"
            val outputFile = File(context.filesDir, relativePath)
            outputFile.parentFile?.mkdirs()

            FileOutputStream(outputFile).use { fos ->
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                scaled.compress(format, WEBP_QUALITY, fos)
            }

            val finalWidth = scaled.width
            val finalHeight = scaled.height
            if (scaled !== oriented) scaled.recycle()
            if (oriented !== decoded) oriented.recycle()
            decoded.recycle()

            CompressedMediaResult(
                relativeWebpPath = relativePath,
                originalUri = sourceUri.toString(),
                width = finalWidth,
                height = finalHeight,
                sizeBytes = outputFile.length(),
                takenAt = takenAt,
            )
        }.getOrNull()
    }

    fun resolveLocalFile(relativePath: String): File = File(context.filesDir, relativePath)

    private fun calculateInSampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var sample = 1
        var longest = maxOf(width, height)
        while (longest / 2 >= maxEdge) {
            longest /= 2
            sample *= 2
        }
        return sample
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleToMaxEdge(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
