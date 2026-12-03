package com.sgu.app

import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.navigation.SguApp
import com.sgu.app.network.NetworkMonitor
import com.sgu.app.state.CampusAppState
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Isolated Compose bridge wiring Hilt-managed [CampusAppState], connectivity monitoring,
 * instant cached-session launch, and splash-ready notification.
 */
internal object MainComposeHost {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface HostEntryPoint {
        fun networkMonitor(): NetworkMonitor
    }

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
                DisposableEffect(networkMonitor) {
                    networkMonitor.start()
                    onDispose { networkMonitor.stop() }
                }
                val appState: CampusAppState = viewModel()
                LaunchedEffect(networkMonitor, appState) {
                    networkMonitor.isOnline.collect { online ->
                        appState.updateNetworkStatus(online)
                    }
                }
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
