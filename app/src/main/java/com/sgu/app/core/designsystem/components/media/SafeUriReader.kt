package com.sgu.app.core.designsystem.components.media

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Result of safely reading a content [Uri] off the main thread with size bounds.
 */
sealed class SafeUriReadResult {
    data class Success(
        val bytes: ByteArray,
        val fileName: String,
        val mimeType: String
    ) : SafeUriReadResult()

    data class TooLarge(
        val sizeBytes: Long?,
        val maxBytes: Long
    ) : SafeUriReadResult()

    data object EmptyOrUnreadable : SafeUriReadResult()
}

/**
 * Reads content URIs on [Dispatchers.IO] while checking [OpenableColumns.SIZE]
 * and enforcing a strict byte ceiling during streaming to avoid ANRs and OOMs.
 */
object SafeUriReader {
    const val DEFAULT_MAX_UPLOAD_BYTES: Long = 15L * 1024L * 1024L

    suspend fun readUri(
        context: Context,
        uri: Uri,
        defaultFileName: String = "attachment",
        defaultMimeType: String = "application/octet-stream",
        maxBytes: Long = DEFAULT_MAX_UPLOAD_BYTES
    ): SafeUriReadResult = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName: String? = null
            var reportedSize: Long? = null

            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        reportedSize = cursor.getLong(sizeIdx)
                    }
                }
            }

            val knownSize = reportedSize
            if (knownSize != null && knownSize > maxBytes) {
                return@withContext SafeUriReadResult.TooLarge(knownSize, maxBytes)
            }

            val fileName = displayName?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                ?: defaultFileName
            val mimeType = resolver.getType(uri) ?: defaultMimeType

            val bytes = resolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(16 * 1024)
                val out = ByteArrayOutputStream()
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        return@withContext SafeUriReadResult.TooLarge(total, maxBytes)
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: return@withContext SafeUriReadResult.EmptyOrUnreadable

            if (bytes.isEmpty()) {
                SafeUriReadResult.EmptyOrUnreadable
            } else {
                SafeUriReadResult.Success(
                    bytes = bytes,
                    fileName = fileName,
                    mimeType = mimeType
                )
            }
        }.getOrElse {
            SafeUriReadResult.EmptyOrUnreadable
        }
    }
}
