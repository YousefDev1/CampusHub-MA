package com.sgu.app.core.designsystem.components.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.sgu.app.core.network.SharedHttpClient
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Lightweight, memory-safe remote image loader with in-memory LRU cache, disk cache,
 * and automatic power-of-2 bitmap downsampling (max 512px) for smooth 60/120fps scrolling.
 */
object RemoteImageLoader {

    private const val MAX_DECODE_DIMENSION_PX = 512
    private const val MAX_DISK_CACHE_BYTES = 50L * 1024L * 1024L
    private const val TRIM_TARGET_BYTES = 40L * 1024L * 1024L
    private val TRANSIENT_QUERY_KEYS = setOf(
        "signature", "sig", "expires", "exp", "token", "auth", "awsaccesskeyid"
    )
    private val diskCacheLock = Any()

    private val memoryCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024L) / 16L).toInt().coerceIn(4 * 1024, 24 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val httpClient: OkHttpClient by lazy {
        SharedHttpClient.baseClient.newBuilder()
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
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

    fun putCached(key: String, bitmap: Bitmap) {
        memoryCache.put(key, bitmap)
    }

    suspend fun loadBitmap(
        context: Context,
        url: String,
        cacheKey: String = normalizeCacheKey(url),
    ): Bitmap? {
        if (url.isBlank()) return null
        memoryCache.get(cacheKey)?.let { return it }

        return withContext(Dispatchers.IO) {
            val cacheDir = File(context.cacheDir, "remote_images").apply { mkdirs() }
            val diskFile = File(cacheDir, "${sha256(cacheKey)}.img")

            // 1. Check disk cache first (works seamlessly offline and across R2 presigned URL rotations)
            if (diskFile.exists() && diskFile.length() > 0L) {
                val decoded = runCatching { decodeSampledFile(diskFile.absolutePath) }.getOrNull()
                if (decoded != null) {
                    runCatching { diskFile.setLastModified(System.currentTimeMillis()) }
                    memoryCache.put(cacheKey, decoded)
                    return@withContext decoded
                }
            }

            // 2. Download over HTTPS
            runCatching {
                val request = Request.Builder().url(url).get().build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val bytes = response.body?.bytes() ?: return@use null
                    if (bytes.isEmpty()) return@use null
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
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DECODE_DIMENSION_PX)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(path, opts)
    }

    private fun decodeSampledBytes(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DECODE_DIMENSION_PX)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        if (width > maxDim || height > maxDim) {
            val halfW = width / 2
            val halfH = height / 2
            while ((halfW / sample) >= maxDim && (halfH / sample) >= maxDim) {
                sample *= 2
            }
        }
        return sample.coerceAtLeast(1)
    }

    private fun trimDiskCacheLocked(cacheDir: File) {
        val files = cacheDir.listFiles()?.filter { it.isFile } ?: return
        var totalSize = files.sumOf { it.length() }
        if (totalSize <= MAX_DISK_CACHE_BYTES) return
        val sortedByLru = files.sortedBy { it.lastModified() }
        for (file in sortedByLru) {
            if (totalSize <= TRIM_TARGET_BYTES) break
            val len = file.length()
            if (file.delete()) {
                totalSize -= len
            }
        }
    }

    internal fun normalizeCacheKey(url: String): String {
        val withoutFragment = url.substringBefore('#')
        val qIdx = withoutFragment.indexOf('?')
        if (qIdx < 0) return withoutFragment
        val base = withoutFragment.substring(0, qIdx)
        val query = withoutFragment.substring(qIdx + 1)
        if (query.isEmpty()) return base
        val keptParams = query.split('&').filter { param ->
            if (param.isBlank()) return@filter false
            val key = param.substringBefore('=').lowercase()
            !key.startsWith("x-amz-") &&
                !key.startsWith("x-goog-") &&
                key !in TRANSIENT_QUERY_KEYS
        }
        return if (keptParams.isEmpty()) base else "$base?${keptParams.joinToString("&")}"
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
