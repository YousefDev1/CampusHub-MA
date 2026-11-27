package com.example.sgumobile

import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.example.sgumobile.navigation.SguApp

/**
 * Isolated Compose bridge so [MainActivity] does not load Jetpack Compose, Material 3,
 * or screen graphs before the fullscreen native video loader renders its first frame.
 */
internal object MainComposeHost {
    fun createRootView(activity: ComponentActivity): ComposeView =
        ComposeView(activity).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                SguApp(skipSplash = true, isVisible = true)
            }
        }

    fun waitForFirstDraw(view: View, onReady: () -> Unit) {
        view.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (view.viewTreeObserver.isAlive) {
                    view.viewTreeObserver.removeOnPreDrawListener(this)
                }
                view.post(onReady)
                return true
            }
        })
    }
}
