package com.sgu.app.ui.components.feedback

import com.sgu.app.ui.components.buttons.*
import com.sgu.app.ui.components.cards.*
import com.sgu.app.ui.components.chat.*
import com.sgu.app.ui.components.glass.*
import com.sgu.app.ui.components.inputs.*
import com.sgu.app.ui.components.media.*
import com.sgu.app.ui.components.navigation.*

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.sgu.app.R
import com.sgu.app.ui.theme.CoralAccent
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.GoldAccent
import com.sgu.app.ui.theme.bi
import kotlinx.coroutines.delay

private val RibbonBlue = Color(0xFF1E3A8A)
private val RibbonBrightBlue = Color(0xFF3B82F6)
private val RibbonCyan = Color(0xFF06B6D4)

/** Edge tone matching R.raw.salheya_loader so video transitions seamlessly without borders. */
val LoaderVideoCanvasColor = Color(0xFFE2E2E2)

enum class VideoScaleMode {
    FIT_CENTER,
    CENTER_CROP
}

/**
 * Official Salheya University (SGU) brand emblem framed inside an eye-friendly
 * medallion that keeps full legibility in both Light and Dark themes.
 */
@Composable
fun CampusBrandLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    elevation: Dp = 4.dp
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val crestDescription = bi("Salheya University emblem", "شعار جامعة الصالحية")
    val borderBrush = if (isDark) {
        Brush.linearGradient(listOf(CyanAccent.copy(alpha = 0.85f), GoldAccent.copy(alpha = 0.8f)))
    } else {
        Brush.linearGradient(listOf(Color(0xFFE5E7EB), Color(0xFFDBEAFE)))
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            modifier = modifier
                .size(size)
                .semantics { contentDescription = crestDescription },
            shape = CircleShape,
            color = Color.White,
            border = BorderStroke(if (isDark) 2.dp else 1.5.dp, borderBrush),
            shadowElevation = elevation
        ) {
            Image(
                painter = painterResource(id = R.drawable.salheya_logo),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(size * 0.12f)
            )
        }
    }
}

private fun applyVideoTransform(
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    videoWidth: Int,
    videoHeight: Int,
    scaleMode: VideoScaleMode,
    zoomMultiplier: Float
) {
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return
    val viewAspect = viewWidth.toFloat() / viewHeight.toFloat()
    val videoAspect = videoWidth.toFloat() / videoHeight.toFloat()

    var sx = 1f
    var sy = 1f
    when (scaleMode) {
        VideoScaleMode.FIT_CENTER -> {
            if (videoAspect > viewAspect) {
                sy = viewAspect / videoAspect
            } else {
                sx = videoAspect / viewAspect
            }
        }
        VideoScaleMode.CENTER_CROP -> {
            if (videoAspect > viewAspect) {
                sx = videoAspect / viewAspect
            } else {
                sy = viewAspect / videoAspect
            }
        }
    }
    sx *= zoomMultiplier
    sy *= zoomMultiplier

    val matrix = Matrix().apply {
        setScale(sx, sy, viewWidth / 2f, viewHeight / 2f)
    }
    textureView.setTransform(matrix)
}

/**
 * Hardware-accelerated video loader backed by R.raw.salheya_loader (silent faststart MP4)
 * rendered inside a TextureView so it supports Compose clipping, alpha fades, and overlays
 * with zero black flash and zero system audio focus interruption.
 */
@Composable
fun SalheyaVideoLoader(
    modifier: Modifier = Modifier,
    isLooping: Boolean = true,
    scaleMode: VideoScaleMode = VideoScaleMode.FIT_CENTER,
    zoomMultiplier: Float = 1f,
    placeholderBackground: Color = LoaderVideoCanvasColor,
    onVideoFinished: (() -> Unit)? = null
) {
    val isInEditMode = LocalView.current.isInEditMode
    val latestLooping by rememberUpdatedState(isLooping)
    val latestScaleMode by rememberUpdatedState(scaleMode)
    val latestZoom by rememberUpdatedState(zoomMultiplier)
    val latestOnFinished by rememberUpdatedState(onVideoFinished)
    val loadingDesc = bi("Loading SGU", "جاري تحميل تطبيق SGU")

    if (isInEditMode) {
        Box(
            modifier = modifier
                .background(placeholderBackground)
                .semantics { contentDescription = loadingDesc },
            contentAlignment = Alignment.Center
        ) {
            CampusBrandLogoMark(size = 88.dp)
        }
        return
    }

    var isFirstFrameReady by remember { mutableStateOf(false) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var surfaceRef by remember { mutableStateOf<Surface?>(null) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var videoWidth by remember { mutableIntStateOf(1080) }
    var videoHeight by remember { mutableIntStateOf(1920) }

    val videoAlpha by animateFloatAsState(
        targetValue = if (isFirstFrameReady) 1f else 0f,
        animationSpec = tween(durationMillis = 60),
        label = "videoRevealAlpha"
    )

    fun releaseResources() {
        try {
            mediaPlayerRef?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        } catch (_: Exception) {
            // Safe ignore during teardown
        } finally {
            mediaPlayerRef = null
        }
        try {
            surfaceRef?.release()
        } catch (_: Exception) {
            // Safe ignore
        } finally {
            surfaceRef = null
        }
    }

    LaunchedEffect(isLooping) {
        try {
            mediaPlayerRef?.isLooping = isLooping
        } catch (_: Exception) {
            // Ignore if not yet prepared
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            releaseResources()
        }
    }

    Box(
        modifier = modifier
            .background(placeholderBackground)
            .semantics { contentDescription = loadingDesc },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .alpha(videoAlpha),
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false
                    textureViewRef = this
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            st: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            releaseResources()
                            val surface = Surface(st)
                            surfaceRef = surface
                            try {
                                val mp = MediaPlayer()
                                mediaPlayerRef = mp
                                val afd = ctx.resources.openRawResourceFd(R.raw.salheya_loader)
                                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                                afd.close()
                                mp.setSurface(surface)
                                mp.isLooping = latestLooping
                                mp.setVolume(0f, 0f)
                                mp.setOnVideoSizeChangedListener { _, vw, vh ->
                                    if (vw > 0 && vh > 0) {
                                        videoWidth = vw
                                        videoHeight = vh
                                        applyVideoTransform(
                                            textureView = this@apply,
                                            viewWidth = this@apply.width,
                                            viewHeight = this@apply.height,
                                            videoWidth = vw,
                                            videoHeight = vh,
                                            scaleMode = latestScaleMode,
                                            zoomMultiplier = latestZoom
                                        )
                                    }
                                }
                                mp.setOnInfoListener { _, what, _ ->
                                    if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                        isFirstFrameReady = true
                                    }
                                    false
                                }
                                mp.setOnPreparedListener { prepared ->
                                    if (prepared.videoWidth > 0 && prepared.videoHeight > 0) {
                                        videoWidth = prepared.videoWidth
                                        videoHeight = prepared.videoHeight
                                    }
                                    applyVideoTransform(
                                        textureView = this@apply,
                                        viewWidth = this@apply.width.coerceAtLeast(width),
                                        viewHeight = this@apply.height.coerceAtLeast(height),
                                        videoWidth = videoWidth,
                                        videoHeight = videoHeight,
                                        scaleMode = latestScaleMode,
                                        zoomMultiplier = latestZoom
                                    )
                                    prepared.start()
                                }
                                mp.setOnCompletionListener {
                                    if (!latestLooping) {
                                        latestOnFinished?.invoke()
                                    }
                                }
                                mp.prepareAsync()
                            } catch (_: Exception) {
                                // Keep placeholder visible if video fails to initialize
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(
                            st: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            applyVideoTransform(
                                textureView = this@apply,
                                viewWidth = width,
                                viewHeight = height,
                                videoWidth = videoWidth,
                                videoHeight = videoHeight,
                                scaleMode = latestScaleMode,
                                zoomMultiplier = latestZoom
                            )
                        }

                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            releaseResources()
                            return true
                        }

                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                            if (!isFirstFrameReady) {
                                isFirstFrameReady = true
                            }
                        }
                    }
                }
            },
            update = { tv ->
                applyVideoTransform(
                    textureView = tv,
                    viewWidth = tv.width,
                    viewHeight = tv.height,
                    videoWidth = videoWidth,
                    videoHeight = videoHeight,
                    scaleMode = latestScaleMode,
                    zoomMultiplier = latestZoom
                )
            }
        )
    }
}

/**
 * In-app looping video loader displaying E:\joo\loader.mp4 inside a framed brand card
 * tuned to show 100% of the logo stars and olive branches cleanly in Light & Dark modes.
 */
@Composable
fun SalheyaLoopingLoader(
    modifier: Modifier = Modifier,
    size: Dp = 136.dp
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val borderBrush = if (isDark) {
        Brush.linearGradient(listOf(CyanAccent.copy(alpha = 0.7f), GoldAccent.copy(alpha = 0.75f)))
    } else {
        Brush.linearGradient(listOf(Color(0xFFDBEAFE), Color(0xFFE5E7EB)))
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            modifier = modifier
                .width(size)
                .height(size * 1.12f),
            shape = RoundedCornerShape(24.dp),
            color = LoaderVideoCanvasColor,
            border = BorderStroke(1.5.dp, borderBrush),
            shadowElevation = if (isDark) 8.dp else 4.dp
        ) {
            SalheyaVideoLoader(
                modifier = Modifier.fillMaxSize(),
                isLooping = true,
                scaleMode = VideoScaleMode.CENTER_CROP,
                zoomMultiplier = 1f,
                placeholderBackground = LoaderVideoCanvasColor
            )
        }
    }
}

/**
 * Compact tri-arc orbital spinner for buttons and inline actions, echoing
 * the ribbon colors of loader.mp4 while preserving button contrast.
 */
@Composable
fun SalheyaArcSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    primaryColor: Color = LocalContentColor.current
) {
    val infinite = rememberInfiniteTransition(label = "arcSpinner")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinnerAngle"
    )

    Canvas(modifier = modifier.size(size)) {
        val strokePx = 2.2.dp.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = primaryColor,
            startAngle = angle,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
        drawArc(
            color = GoldAccent,
            startAngle = angle + 190f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
    }
}

/**
 * Flowing multi-color ribbon progress bar matching the loader video palette.
 */
@Composable
fun SalheyaWaveProgressBar(
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "waveBar")
    val shift by infinite.animateFloat(
        initialValue = -0.45f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveShift"
    )

    val trackColor = RibbonBlue.copy(alpha = 0.14f)
    Canvas(
        modifier = modifier.clip(RoundedCornerShape(50))
    ) {
        drawRect(color = trackColor)
        val w = this.size.width
        val highlightWidth = w * 0.52f
        val startX = w * shift - highlightWidth / 2f
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    RibbonBlue,
                    RibbonCyan,
                    GoldAccent,
                    CoralAccent,
                    RibbonBrightBlue
                ),
                startX = startX,
                endX = startX + highlightWidth
            ),
            topLeft = Offset(startX, 0f),
            size = Size(highlightWidth, this.size.height)
        )
    }
}

/**
 * Lightweight instant-start launch host displayed directly from MainActivity before
 * heavy typography fonts and university datasets finish initializing in the background.
 */
@Composable
fun FastStartupVideoSplash(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var hasCompleted by remember { mutableStateOf(false) }
    val latestOnFinished by rememberUpdatedState(onFinished)

    fun finishOnce() {
        if (!hasCompleted) {
            hasCompleted = true
            latestOnFinished()
        }
    }

    LaunchedEffect(Unit) {
        delay(3400L)
        finishOnce()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LoaderVideoCanvasColor)
    ) {
        SalheyaVideoLoader(
            modifier = Modifier.fillMaxSize(),
            isLooping = false,
            scaleMode = VideoScaleMode.FIT_CENTER,
            placeholderBackground = LoaderVideoCanvasColor,
            onVideoFinished = { finishOnce() }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SalheyaWaveProgressBar(
                modifier = Modifier
                    .width(148.dp)
                    .height(5.dp)
            )
            Text(
                text = "SGU · El Saleheya El Gadida University",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = Color(0xFF0B1F44),
                textAlign = TextAlign.Center
            )
            Surface(
                onClick = { finishOnce() },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF0B1F44)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Continue",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
