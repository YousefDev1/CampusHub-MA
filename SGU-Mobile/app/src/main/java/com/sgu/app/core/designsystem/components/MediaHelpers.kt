package com.sgu.app.core.designsystem.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import com.sgu.app.core.network.SharedHttpClient
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

sealed class SafeUriReadResult {
    data class Success(val bytes: ByteArray, val fileName: String, val mimeType: String) : SafeUriReadResult()
    data class TooLarge(val sizeBytes: Long?, val maxBytes: Long) : SafeUriReadResult()
    data object EmptyOrUnreadable : SafeUriReadResult()
}

object SafeUriReader {
    const val DEFAULT_MAX_UPLOAD_BYTES: Long = 15L * 1024L * 1024L

    suspend fun readUri(
        context: Context,
        uri: Uri,
        defaultFileName: String = "attachment",
        defaultMimeType: String = "application/octet-stream",
        maxBytes: Long = DEFAULT_MAX_UPLOAD_BYTES,
    ): SafeUriReadResult = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName: String? = null
            var reportedSize: Long? = null
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (ni >= 0 && !c.isNull(ni)) displayName = c.getString(ni)
                    val si = c.getColumnIndex(OpenableColumns.SIZE)
                    if (si >= 0 && !c.isNull(si)) reportedSize = c.getLong(si)
                }
            }
            val sizeBytes = reportedSize
            if (sizeBytes != null && sizeBytes > maxBytes) {
                return@withContext SafeUriReadResult.TooLarge(sizeBytes, maxBytes)
            }
            val fileName = displayName?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                ?: defaultFileName
            val mimeType = resolver.getType(uri) ?: defaultMimeType
            val bytes = resolver.openInputStream(uri)?.use { input ->
                val buf = ByteArray(16 * 1024)
                val out = ByteArrayOutputStream()
                var total = 0L
                while (true) {
                    val r = input.read(buf)
                    if (r <= 0) break
                    total += r
                    if (total > maxBytes) return@withContext SafeUriReadResult.TooLarge(total, maxBytes)
                    out.write(buf, 0, r)
                }
                out.toByteArray()
            } ?: return@withContext SafeUriReadResult.EmptyOrUnreadable

            if (bytes.isEmpty()) SafeUriReadResult.EmptyOrUnreadable
            else SafeUriReadResult.Success(bytes = bytes, fileName = fileName, mimeType = mimeType)
        }.getOrElse { SafeUriReadResult.EmptyOrUnreadable }
    }
}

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
        if (origW <= 0 || origH <= 0) return Triple(bytes, filename, mimeType)
        var sampleSize = 1
        while (origW / (sampleSize * 2) >= maxDimension || origH / (sampleSize * 2) >= maxDimension) sampleSize *= 2
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sampleSize })
            ?: return Triple(bytes, filename, mimeType)
        val scale = minOf(1f, maxDimension.toFloat() / maxOf(decoded.width, decoded.height).toFloat())
        val finalBitmap = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true)
                .also { if (it !== decoded) decoded.recycle() }
        } else decoded
        val out = ByteArrayOutputStream()
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
        finalBitmap.recycle()
        val safeName = if (filename.contains('.')) filename.substringBeforeLast('.') + ".jpg" else "$filename.jpg"
        Triple(out.toByteArray(), safeName, "image/jpeg")
    } catch (_: Exception) {
        Triple(bytes, filename, mimeType)
    }
}

object RemoteImageLoader {
    private const val MAX_DECODE_DIMENSION_PX = 512
    private const val MAX_DISK_CACHE_BYTES = 50L * 1024L * 1024L
    private const val TRIM_TARGET_BYTES = 40L * 1024L * 1024L
    private val TRANSIENT_QUERY_KEYS = setOf("signature", "sig", "expires", "exp", "token", "auth", "awsaccesskeyid")
    private val diskCacheLock = Any()

    private val memoryCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024L) / 16L).toInt().coerceIn(4 * 1024, 24 * 1024),
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val httpClient: OkHttpClient by lazy {
        SharedHttpClient.baseClient.newBuilder().readTimeout(20, TimeUnit.SECONDS).followRedirects(true).build()
    }

    fun getCached(key: String): Bitmap? = memoryCache.get(key)

    suspend fun loadLocalBitmap(path: String): Bitmap? {
        if (path.isBlank()) return null
        val key = "local:$path"
        memoryCache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching { decodeSampledFile(path) }.getOrNull()?.also { memoryCache.put(key, it) }
        }
    }

    suspend fun loadBitmap(context: Context, url: String, cacheKey: String = normalizeCacheKey(url)): Bitmap? {
        if (url.isBlank()) return null
        memoryCache.get(cacheKey)?.let { return it }
        return withContext(Dispatchers.IO) {
            val cacheDir = File(context.cacheDir, "remote_images").apply { mkdirs() }
            val diskFile = File(cacheDir, "${sha256(cacheKey)}.img")
            if (diskFile.exists() && diskFile.length() > 0L) {
                runCatching { decodeSampledFile(diskFile.absolutePath) }.getOrNull()?.let { decoded ->
                    runCatching { diskFile.setLastModified(System.currentTimeMillis()) }
                    memoryCache.put(cacheKey, decoded)
                    return@withContext decoded
                }
            }
            runCatching {
                httpClient.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val bytes = resp.body?.bytes() ?: return@use null
                    val bitmap = decodeSampledBytes(bytes) ?: return@use null
                    runCatching {
                        synchronized(diskCacheLock) {
                            diskFile.writeBytes(bytes)
                            diskFile.setLastModified(System.currentTimeMillis())
                            trimDiskCacheLocked(cacheDir)
                        }
                    }
                    memoryCache.put(cacheKey, bitmap)
                    bitmap
                }
            }.getOrNull()
        }
    }

    private fun decodeSampledFile(path: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        })
    }

    private fun decodeSampledBytes(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        })
    }

    private fun computeInSampleSize(width: Int, height: Int): Int {
        var sample = 1
        if (width > MAX_DECODE_DIMENSION_PX || height > MAX_DECODE_DIMENSION_PX) {
            val halfW = width / 2
            val halfH = height / 2
            while ((halfW / sample) >= MAX_DECODE_DIMENSION_PX && (halfH / sample) >= MAX_DECODE_DIMENSION_PX) sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun trimDiskCacheLocked(cacheDir: File) {
        val files = cacheDir.listFiles()?.filter { it.isFile } ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_DISK_CACHE_BYTES) return
        for (f in files.sortedBy { it.lastModified() }) {
            if (total <= TRIM_TARGET_BYTES) break
            val len = f.length()
            if (f.delete()) total -= len
        }
    }

    internal fun normalizeCacheKey(url: String): String {
        val noFrag = url.substringBefore('#')
        val qIdx = noFrag.indexOf('?')
        if (qIdx < 0) return noFrag
        val base = noFrag.substring(0, qIdx)
        val kept = noFrag.substring(qIdx + 1).split('&').filter { p ->
            if (p.isBlank()) false else {
                val k = p.substringBefore('=').lowercase()
                !k.startsWith("x-amz-") && !k.startsWith("x-goog-") && k !in TRANSIENT_QUERY_KEYS
            }
        }
        return if (kept.isEmpty()) base else "$base?${kept.joinToString("&")}"
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
}
