package com.sgu.app.features.academic

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

internal data class CachedMaterialFile(
    val file: File,
    val fileName: String,
    val mimeType: String,
)

internal object MaterialFileActions {

    private fun sanitizeFileName(raw: String, fallbackExt: String = "bin"): String {
        val cleaned = raw.trim().replace(Regex("""[^A-Za-z0-9._\-\u0600-\u06FF ]"""), "_").take(80)
        return if (cleaned.isBlank()) "material.$fallbackExt" else cleaned
    }

    private fun guessMimeType(fileName: String, contentTypeHeader: String? = null): String {
        val cleanHeader = contentTypeHeader?.substringBefore(';')?.trim()?.takeIf {
            it.isNotBlank() && it != "application/octet-stream"
        }
        if (cleanHeader != null) return cleanHeader
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext.isNotBlank()) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
        }
        return when (ext) {
            "pdf" -> "application/pdf"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "ppt", "pptx" -> "application/vnd.ms-powerpoint"
            "xls", "xlsx" -> "application/vnd.ms-excel"
            "txt", "md", "csv", "json" -> "text/plain"
            else -> "*/*"
        }
    }

    fun openExternalLink(context: Context, url: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Downloads the material from its URL into app cache for in-app viewing (PDF, Image, Text)
     * or external opening via [FileProvider].
     */
    suspend fun downloadToCacheForInAppView(
        context: Context,
        url: String,
        preferredFileName: String,
    ): Result<CachedMaterialFile> = withContext(Dispatchers.IO) {
        runCatching {
            val cacheDir = File(context.cacheDir, "materials").apply { mkdirs() }
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            val status = conn.responseCode
            if (status !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("HTTP $status")
            }
            val contentType = conn.contentType
            val extFromMime = contentType?.substringBefore(';')?.trim()
                ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            val baseName = sanitizeFileName(preferredFileName, extFromMime ?: "pdf")
            val finalName = if ('.' in baseName || extFromMime.isNullOrBlank()) {
                baseName
            } else {
                "$baseName.$extFromMime"
            }
            val targetFile = File(cacheDir, finalName)
            conn.inputStream.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            conn.disconnect()
            val mime = guessMimeType(finalName, contentType)
            CachedMaterialFile(file = targetFile, fileName = finalName, mimeType = mime)
        }
    }

    /**
     * Downloads the material from its signed URL into app cache and opens it
     * natively inside the device's external viewer (PDF/Image/Document) via [FileProvider],
     * falling back to the browser if no local viewer handles the MIME type.
     */
    suspend fun downloadAndOpenInViewer(
        context: Context,
        url: String,
        preferredFileName: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        downloadToCacheForInAppView(context, url, preferredFileName).map { cached ->
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cached.file,
            )
            withContext(Dispatchers.Main) {
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(contentUri, cached.mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val opened = runCatching {
                    context.startActivity(Intent.createChooser(viewIntent, cached.fileName).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                    true
                }.getOrDefault(false)
                if (!opened) {
                    openExternalLink(context, url)
                }
            }
        }
    }

    /**
     * Enqueues a system download into the phone's Downloads folder via [DownloadManager].
     */
    fun enqueueDeviceDownload(
        context: Context,
        url: String,
        title: String,
        preferredFileName: String,
    ): Result<Long> = runCatching {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val safeName = sanitizeFileName(preferredFileName.ifBlank { title }, "pdf")
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(title.ifBlank { safeName })
            .setDescription(safeName)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)
        dm.enqueue(request)
    }
}
