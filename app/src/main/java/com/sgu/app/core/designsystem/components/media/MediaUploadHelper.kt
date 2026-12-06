package com.sgu.app.core.designsystem.components.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream

/**
 * Compresses large camera/gallery images (e.g., 12MP phone photos) to max 1600px JPEG
 * so uploads to /media/upload-init + R2 stay fast and within server payload limits.
 * Non-image files are returned unchanged.
 */
fun prepareMediaBytesForUpload(
    bytes: ByteArray,
    filename: String,
    mimeType: String,
    maxDimension: Int = 1600,
    jpegQuality: Int = 82,
): Triple<ByteArray, String, String> {
    if (!mimeType.startsWith("image/", ignoreCase = true) || bytes.size < 250 * 1024) {
        return Triple(bytes, filename, mimeType)
    }
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val origW = bounds.outWidth
        val origH = bounds.outHeight
        if (origW <= 0 || origH <= 0) {
            return Triple(bytes, filename, mimeType)
        }
        var sampleSize = 1
        while (origW / (sampleSize * 2) >= maxDimension || origH / (sampleSize * 2) >= maxDimension) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            ?: return Triple(bytes, filename, mimeType)
        val scale = minOf(1f, maxDimension.toFloat() / maxOf(decoded.width, decoded.height).toFloat())
        val finalBitmap = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            ).also { if (it !== decoded) decoded.recycle() }
        } else {
            decoded
        }
        val out = ByteArrayOutputStream()
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
        finalBitmap.recycle()
        val compressed = out.toByteArray()
        val safeName = if (filename.contains('.')) {
            filename.substringBeforeLast('.') + ".jpg"
        } else {
            "$filename.jpg"
        }
        Triple(compressed, safeName, "image/jpeg")
    } catch (_: Exception) {
        Triple(bytes, filename, mimeType)
    }
}
