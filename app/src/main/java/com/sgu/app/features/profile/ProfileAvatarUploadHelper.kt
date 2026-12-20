package com.sgu.app.features.profile

import android.content.Context
import android.net.Uri
import com.sgu.app.core.designsystem.components.media.SafeUriReadResult
import com.sgu.app.core.designsystem.components.media.SafeUriReader
import com.sgu.app.core.designsystem.components.media.prepareMediaBytesForUpload
import com.sgu.app.core.designsystem.theme.bi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal suspend fun saveAndUploadProfileAvatar(
    context: Context,
    uri: Uri,
    userId: String,
    profileViewModel: ProfileViewModel,
    isArabic: Boolean,
): String? {
    return when (
        val readResult = SafeUriReader.readUri(
            context = context,
            uri = uri,
            defaultFileName = "avatar.jpg",
            defaultMimeType = "image/jpeg",
        )
    ) {
        is SafeUriReadResult.TooLarge -> bi(
            "Image exceeds the 15 MB upload limit.",
            "يتجاوز حجم الصورة الحد الأقصى للرفع (١٥ ميجابايت).",
            isArabic = isArabic,
        )
        SafeUriReadResult.EmptyOrUnreadable -> bi(
            "Unable to read the selected image.",
            "تعذر قراءة الصورة المختارة.",
            isArabic = isArabic,
        )
        is SafeUriReadResult.Success -> {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val (uploadBytes, _, uploadMime) = prepareMediaBytesForUpload(
                        bytes = readResult.bytes,
                        filename = readResult.fileName,
                        mimeType = readResult.mimeType,
                        maxDimension = 1024,
                        jpegQuality = 85,
                    )
                    val ext = when {
                        uploadMime.contains("png", ignoreCase = true) -> "png"
                        uploadMime.contains("webp", ignoreCase = true) -> "webp"
                        else -> "jpg"
                    }
                    val avatarsDir = File(context.filesDir, "avatars").apply { mkdirs() }
                    val safeId = userId.replace(SAFE_USER_ID_REGEX, "_")
                    val destFile = File(avatarsDir, "avatar_${safeId}_${System.currentTimeMillis()}.$ext")
                    destFile.writeBytes(uploadBytes)
                    Triple(destFile.absolutePath, uploadBytes, destFile.name to uploadMime)
                }.getOrNull()
            }
            if (saved == null) {
                bi(
                    "Unable to process the selected image.",
                    "تعذر معالجة الصورة المختارة.",
                    isArabic = isArabic,
                )
            } else {
                val (localPath, uploadBytes, nameAndMime) = saved
                profileViewModel.updateProfileAvatar(
                    localPath = localPath,
                    bytes = uploadBytes,
                    filename = nameAndMime.first,
                    mimeType = nameAndMime.second,
                )
                null
            }
        }
    }
}
