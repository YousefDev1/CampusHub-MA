package com.sgu.app

import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.sgu.app.core.network.BackendConfig
import android.content.Intent
import com.sgu.app.core.notifications.*
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*

/**
 * Single-Activity entry point for Campus Hub.
 * Handles notification channel/permission setup, deep links, launch animation, and Compose handoff.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    // Tracks splash/preload milestones before revealing the Compose UI
    private var splashDone = false
    private var minAnimationCompleted = false
    private var sessionReady = false
    private var composeFirstFrameReady = false
    private var activeAnimatedDrawable: Drawable? = null
    private var fallbackJob: Job? = null
    private var preloadedComposeView: ComposeView? = null
    private val notificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Setup notifications channel, incoming deep link, and Android 13+ notification permission
        SguFirebaseMessagingService.ensureNotificationChannel(this)
        if (((intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) {
            SguNotificationDeepLinkRouter.handleIntent(intent)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        // Remove system splash immediately so our custom animated loader takes over
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                splashScreenView.remove()
            }
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        // Skip loader on config changes or when disabled
        splashDone = !BackendConfig.ENABLE_LAUNCH_LOGO_LOADER ||
            savedInstanceState?.getBoolean(KEY_SPLASH_DONE) == true

        if (splashDone) {
            setContentView(MainComposeHost.createRootView(this))
            return
        }

        val root = FrameLayout(this).apply {
            setBackgroundColor(LOADER_CANVAS_COLOR)
        }

        val loaderImageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(LOADER_CANVAS_COLOR)
        }

        // Crossfade from the launch animation into Compose once animation, session, and first frame are ready
        fun tryRevealCompose() {
            if (splashDone || isFinishing || isDestroyed) return
            if (!minAnimationCompleted || !sessionReady || !composeFirstFrameReady) return
            val composeView = preloadedComposeView ?: return
            splashDone = true
            fallbackJob?.cancel()
            composeView.bringToFront()
            composeView.animate()
                .alpha(1f)
                .setDuration(120L)
                .withEndAction {
                    stopAnimatedLoader()
                    root.removeView(loaderImageView)
                }
                .start()
        }

        // Inflate Compose invisibly behind the loader so the transition has zero frame drop
        fun ensureComposePreloaded() {
            if (preloadedComposeView != null || isFinishing || isDestroyed) return
            val composeView = MainComposeHost.createRootView(
                activity = this,
                onSessionReady = {
                    runOnUiThread {
                        sessionReady = true
                        tryRevealCompose()
                    }
                }
            ).apply {
                alpha = 0f
            }
            preloadedComposeView = composeView
            root.addView(
                composeView,
                0,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            MainComposeHost.waitForFirstDraw(composeView) {
                composeFirstFrameReady = true
                tryRevealCompose()
            }
        }

        // Decode header + Frame 0 synchronously BEFORE setContentView so the animated loader
        // appears on the VERY FIRST painted frame (zero blank white delay).
        val decodedDrawable: Drawable? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val source = ImageDecoder.createSource(resources, R.drawable.salheya_loader_anim)
                ImageDecoder.decodeDrawable(source)
            }.getOrNull()
        } else {
            null
        }

        if (decodedDrawable != null) {
            activeAnimatedDrawable = decodedDrawable
            loaderImageView.setImageDrawable(decodedDrawable)
        }

        root.addView(
            loaderImageView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(root)

        WindowCompat.getInsetsController(window, root).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        val appContext = applicationContext

        // Start animation IMMEDIATELY on Frame 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && decodedDrawable is AnimatedImageDrawable) {
            decodedDrawable.repeatCount = 0
            decodedDrawable.registerAnimationCallback(object : Animatable2.AnimationCallback() {
                override fun onAnimationEnd(drawable: Drawable?) {
                    minAnimationCompleted = true
                    ensureComposePreloaded()
                    if (sessionReady && composeFirstFrameReady) {
                        tryRevealCompose()
                    } else if (!splashDone && !isFinishing && !isDestroyed) {
                        decodedDrawable.start()
                    }
                }
            })
            decodedDrawable.start()
        } else {
            minAnimationCompleted = true
            sessionReady = true
            ensureComposePreloaded()
            tryRevealCompose()
            return
        }

        // Pre-warm fonts on background thread while animation plays smoothly on GPU/RenderThread
        lifecycleScope.launch(Dispatchers.IO) {
            delay(400L)
            if (isFinishing || isDestroyed) return@launch
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            PREWARM_FONT_IDS.forEach { fontId ->
                runCatching { ResourcesCompat.getFont(appContext, fontId) }
            }
        }

        // Pre-inflate Compose near the second half of the 2.96s animation so early frames stay
        // 100% smooth AND Compose is already drawn the exact millisecond the animation ends.
        lifecycleScope.launch {
            delay(1600L)
            if (!isFinishing && !isDestroyed && !splashDone) {
                ensureComposePreloaded()
            }
        }

        // Safety cap (4.5s > 2.96s animation duration) so it never cuts off early and never hangs
        fallbackJob = lifecycleScope.launch {
            delay(4500L)
            minAnimationCompleted = true
            sessionReady = true
            ensureComposePreloaded()
            tryRevealCompose()
        }
    }

    // Handle notification tap when app is already open (singleTop)
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        SguNotificationDeepLinkRouter.handleIntent(intent)
    }

    // Preserve splash state across rotation/recreation
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_SPLASH_DONE, splashDone)
    }

    override fun onDestroy() {
        fallbackJob?.cancel()
        stopAnimatedLoader()
        super.onDestroy()
    }

    // Release animation callbacks and stop playback cleanly
    private fun stopAnimatedLoader() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            (activeAnimatedDrawable as? AnimatedImageDrawable)?.let { anim ->
                anim.clearAnimationCallbacks()
                anim.stop()
            }
        }
        activeAnimatedDrawable = null
    }

    private companion object {
        const val KEY_SPLASH_DONE = "sgu_splash_done"
        const val LOADER_CANVAS_COLOR = 0xFFE2E2E2.toInt()
        val PREWARM_FONT_IDS = intArrayOf(
            R.font.thmanyahsans_black,
            R.font.thmanyahsans_bold,
            R.font.thmanyahsans_light,
            R.font.thmanyahsans_medium,
            R.font.thmanyahsans_regular
        )
    }
}
