package com.sgu.app

import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.network.NetworkMonitor
import com.sgu.app.navigation.SguApp
import com.sgu.app.state.*
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Isolated Compose bridge wiring Hilt-managed [SguAppState], connectivity monitoring,
 * instant cached-session launch, and splash-ready notification.
 */
internal object MainComposeHost {
    /** Hilt entry point to fetch singleton [NetworkMonitor] outside a ViewModel. */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface HostEntryPoint {
        fun networkMonitor(): NetworkMonitor
    }

    /** Creates the root [ComposeView], starts connectivity observation, and mounts [SguApp]. */
    fun createRootView(
        activity: ComponentActivity,
        onSessionReady: () -> Unit = {}
    ): ComposeView =
        ComposeView(activity).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            val appContext = activity.applicationContext
            val networkMonitor = EntryPointAccessors.fromApplication(
                appContext,
                HostEntryPoint::class.java
            ).networkMonitor()
            setContent {
                // Observe live network connectivity while the Compose host is active
                DisposableEffect(networkMonitor) {
                    networkMonitor.start()
                    onDispose { networkMonitor.stop() }
                }
                val appState: SguAppState = viewModel()
                LaunchedEffect(networkMonitor, appState) {
                    networkMonitor.isOnline.collect { online ->
                        appState.updateNetworkStatus(online)
                    }
                }
                // Notify MainActivity once cached session restoration completes
                LaunchedEffect(appState) {
                    appState.uiState.collect { state ->
                        if (!state.isRestoringSession) {
                            onSessionReady()
                        }
                    }
                }
                SguApp(appState = appState, skipSplash = true, isVisible = true)
            }
        }

    /** Fires [onReady] right after the view completes its first pre-draw pass. */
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
