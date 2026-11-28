package com.sgu.app

import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.data.CampusRepository
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.navigation.SguApp
import com.sgu.app.network.CampusApiClient
import com.sgu.app.network.EncryptedTokenStorage
import com.sgu.app.network.NetworkMonitor
import com.sgu.app.network.SharedPreferencesAppPreferences
import com.sgu.app.state.CampusAppState

/**
 * Isolated Compose bridge wiring persistent preferences, connectivity monitoring,
 * instant cached-session launch, and splash-ready notification.
 */
internal object MainComposeHost {
    fun createRootView(
        activity: ComponentActivity,
        onSessionReady: () -> Unit = {}
    ): ComposeView =
        ComposeView(activity).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            val appContext = activity.applicationContext
            setContent {
                val networkMonitor = remember(appContext) { NetworkMonitor(appContext) }
                DisposableEffect(networkMonitor) {
                    networkMonitor.start()
                    onDispose { networkMonitor.stop() }
                }
                val factory = remember(appContext, networkMonitor) {
                    object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            var appStateRef: CampusAppState? = null
                            val tokenStorage = EncryptedTokenStorage(appContext)
                            val apiClient = CampusApiClient(
                                tokenStorage = tokenStorage,
                                onSessionExpired = { appStateRef?.onSessionExpired() },
                                cacheDir = appContext.cacheDir,
                                isNetworkAvailable = { networkMonitor.isOnline.value }
                            )
                            val syncService = RemoteCampusSyncService(
                                apiClient = apiClient,
                                tokenStorage = tokenStorage
                            )
                            return CampusAppState(
                                repository = CampusRepository(),
                                syncService = syncService,
                                appPreferences = SharedPreferencesAppPreferences(appContext)
                            ).also { appStateRef = it } as T
                        }
                    }
                }
                val appState: CampusAppState = viewModel(factory = factory)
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
