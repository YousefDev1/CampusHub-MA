package com.sgu.app.features.academic

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*
import kotlinx.coroutines.*

internal data class InAppViewerPayload(
    val title: String,
    val url: String,
    val preferredFileName: String,
    val isLink: Boolean,
)

private sealed interface ViewerContentState {
    data object Loading : ViewerContentState
    data class PdfPages(val pages: List<Bitmap>) : ViewerContentState
    data class ImagePreview(val bitmap: Bitmap) : ViewerContentState
    data class TextPreview(val text: String) : ViewerContentState
    data class WebPreview(val url: String) : ViewerContentState
    data class Error(val messageEn: String, val messageAr: String) : ViewerContentState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InAppMaterialViewerDialog(
    payload: InAppViewerPayload,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onOpenExternally: () -> Unit,
) {
    val context = LocalContext.current
    var state by remember(payload.url) {
        mutableStateOf<ViewerContentState>(
            if (payload.isLink) ViewerContentState.WebPreview(payload.url) else ViewerContentState.Loading
        )
    }

    LaunchedEffect(payload.url, payload.isLink) {
        if (payload.isLink) {
            state = ViewerContentState.WebPreview(payload.url)
            return@LaunchedEffect
        }
        state = ViewerContentState.Loading
        val download = MaterialFileActions.downloadToCacheForInAppView(
            context = context,
            url = payload.url,
            preferredFileName = payload.preferredFileName,
        )
        if (download.isFailure) {
            state = ViewerContentState.Error(
                messageEn = "Could not load file inside the app. Try opening externally.",
                messageAr = "تعذّر فتح الملف داخل التطبيق. يمكنك فتحه خارجياً.",
            )
            return@LaunchedEffect
        }
        val cached = download.getOrThrow()
        val mime = cached.mimeType.lowercase()
        val ext = cached.fileName.substringAfterLast('.', "").lowercase()

        state = withContext(Dispatchers.IO) {
            runCatching {
                when {
                    mime == "application/pdf" || ext == "pdf" -> {
                        val pfd = ParcelFileDescriptor.open(cached.file, ParcelFileDescriptor.MODE_READ_ONLY)
                        val renderer = PdfRenderer(pfd)
                        val bitmaps = mutableListOf<Bitmap>()
                        try {
                            val maxPages = renderer.pageCount.coerceAtMost(40)
                            for (i in 0 until maxPages) {
                                val page = renderer.openPage(i)
                                val scale = 2
                                val width = (page.width * scale).coerceAtMost(1800)
                                val height = (page.height * scale).coerceAtMost(2600)
                                val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(AndroidColor.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                page.close()
                                bitmaps.add(bmp)
                            }
                        } finally {
                            renderer.close()
                            pfd.close()
                        }
                        if (bitmaps.isNotEmpty()) {
                            ViewerContentState.PdfPages(bitmaps)
                        } else {
                            ViewerContentState.WebPreview(payload.url)
                        }
                    }
                    mime.startsWith("image/") || ext in setOf("png", "jpg", "jpeg", "webp") -> {
                        val bmp = BitmapFactory.decodeFile(cached.file.absolutePath)
                        if (bmp != null) ViewerContentState.ImagePreview(bmp)
                        else ViewerContentState.WebPreview(payload.url)
                    }
                    mime.startsWith("text/") || ext in setOf("txt", "md", "csv", "json", "xml", "kt", "java", "py") -> {
                        val text = cached.file.readText(Charsets.UTF_8).take(120_000)
                        ViewerContentState.TextPreview(text)
                    }
                    else -> ViewerContentState.WebPreview(payload.url)
                }
            }.getOrElse {
                ViewerContentState.WebPreview(payload.url)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = payload.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = bi("Close", "إغلاق", isArabic = isArabic),
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onOpenExternally) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = bi("Open externally", "فتح خارجياً", isArabic = isArabic),
                            )
                        }
                    },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                when (val current = state) {
                    ViewerContentState.Loading -> {
                        Text(
                            text = bi("Opening inside app...", "جارٍ الفتح داخل التطبيق...", isArabic = isArabic),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }

                    is ViewerContentState.PdfPages -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(SguSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                        ) {
                            itemsIndexed(current.pages) { idx, bmp ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Color.White,
                                    tonalElevation = 1.dp,
                                    shadowElevation = 2.dp,
                                ) {
                                    Column {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Page ${idx + 1}",
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Text(
                                            text = bi(
                                                "Page ${idx + 1} of ${current.pages.size}",
                                                "صفحة ${idx + 1} من ${current.pages.size}",
                                                isArabic = isArabic,
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF475569),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is ViewerContentState.ImagePreview -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(SguSpacing.sm),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = current.bitmap.asImageBitmap(),
                                contentDescription = payload.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    is ViewerContentState.TextPreview -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(SguSpacing.md),
                        ) {
                            Text(
                                text = current.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }

                    is ViewerContentState.WebPreview -> {
                        InAppWebPreview(url = current.url)
                    }

                    is ViewerContentState.Error -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(SguSpacing.lg),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(SguSpacing.md),
                        ) {
                            Text(
                                text = if (isArabic) current.messageAr else current.messageEn,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SguPrimaryButton(
                                text = bi("Open externally", "فتح خارجياً", isArabic = isArabic),
                                onClick = onOpenExternally,
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun InAppWebPreview(url: String) {
    Column(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    webViewClient = WebViewClient()
                    loadUrl(url)
                }
            },
            update = { webView ->
                if (webView.url != url) {
                    webView.loadUrl(url)
                }
            },
        )
    }
}
