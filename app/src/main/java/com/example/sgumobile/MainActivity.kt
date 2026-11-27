package com.example.sgumobile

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
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.example.sgumobile.data.SampleData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private var splashDone = false
    private var splashTransitionStarted = false
    private var activeAnimatedDrawable: Drawable? = null
    private var fallbackJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Dismiss OS starting icon window immediately so our fullscreen loader appears first.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                splashScreenView.remove()
            }
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        splashDone = savedInstanceState?.getBoolean(KEY_SPLASH_DONE) == true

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

        fun finishSplash() {
            if (splashTransitionStarted || splashDone || isFinishing || isDestroyed) return
            splashTransitionStarted = true
            fallbackJob?.cancel()
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val composeView = MainComposeHost.createRootView(this).apply {
                    alpha = 0f
                }
                root.addView(
                    composeView,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
                // Keep final logo frame visible while Compose renders its first login frame,
                // then fade Compose in cleanly over it so there is zero black flash.
                MainComposeHost.waitForFirstDraw(composeView) {
                    splashDone = true
                    composeView.animate()
                        .alpha(1f)
                        .setDuration(140L)
                        .withEndAction {
                            stopAnimatedLoader()
                            root.removeView(loaderImageView)
                        }
                        .start()
                }
            }
        }

        val appContext = applicationContext
        lifecycleScope.launch {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val decoded = withContext(Dispatchers.IO) {
                    runCatching {
                        val source = ImageDecoder.createSource(resources, R.drawable.salheya_loader_anim)
                        ImageDecoder.decodeDrawable(source)
                    }.getOrNull()
                }

                if (decoded != null && !splashTransitionStarted && !isFinishing && !isDestroyed) {
                    activeAnimatedDrawable = decoded
                    loaderImageView.setImageDrawable(decoded)
                    if (decoded is AnimatedImageDrawable) {
                        decoded.repeatCount = 0
                        decoded.registerAnimationCallback(object : Animatable2.AnimationCallback() {
                            override fun onAnimationEnd(drawable: Drawable?) {
                                finishSplash()
                            }
                        })
                        decoded.start()
                    } else {
                        delay(1600L)
                        finishSplash()
                    }
                } else if (decoded == null) {
                    finishSplash()
                }
            } else {
                loaderImageView.scaleType = ImageView.ScaleType.CENTER_INSIDE
                loaderImageView.setImageResource(R.drawable.salheya_logo)
                delay(1200L)
                finishSplash()
            }
        }

        // Pre-warm SampleData & Typeface cache strictly on a background thread near the
        // tail of the animation so early frames render with zero GC/IO contention.
        lifecycleScope.launch(Dispatchers.IO) {
            delay(2000L)
            if (isFinishing || isDestroyed) return@launch
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            SampleData.users.size
            PREWARM_FONT_IDS.forEach { fontId ->
                runCatching { ResourcesCompat.getFont(appContext, fontId) }
            }
        }

        // Safety timeout in case animation callback does not fire on a vendor ROM
        fallbackJob = lifecycleScope.launch {
            delay(3600L)
            finishSplash()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_SPLASH_DONE, splashDone)
    }

    override fun onDestroy() {
        fallbackJob?.cancel()
        stopAnimatedLoader()
        super.onDestroy()
    }

    private fun stopAnimatedLoader() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            (activeAnimatedDrawable as? AnimatedImageDrawable)?.let { anim ->
                anim.clearAnimationCallbacks()
                anim.stop()
            }
        }
        activeAnimatedDrawable = null
    }

    companion object {
        private const val KEY_SPLASH_DONE = "splash_done"
        private const val LOADER_CANVAS_COLOR = 0xFFE2E2E2.toInt()
        private val PREWARM_FONT_IDS = intArrayOf(
            R.font.thmanyahsans_regular,
            R.font.thmanyahsans_medium,
            R.font.thmanyahsans_bold,
            R.font.thmanyahsans_black,
            R.font.thmanyahsans_light
        )
    }
}
