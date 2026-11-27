package com.example.sgumobile

import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sgumobile.data.CampusRepository
import com.example.sgumobile.data.RemoteCampusSyncService
import com.example.sgumobile.navigation.SguApp
import com.example.sgumobile.network.CampusApiClient
import com.example.sgumobile.network.EncryptedTokenStorage
import com.example.sgumobile.state.CampusAppState

/**
 * Isolated Compose bridge so [MainActivity] does not load Jetpack Compose, Material 3,
 * or screen graphs before the fullscreen native video loader renders its first frame.
 */
internal object MainComposeHost {
    fun createRootView(activity: ComponentActivity): ComposeView =
        ComposeView(activity).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            val appContext = activity.applicationContext
            setContent {
                val factory = remember(appContext) {
                    object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            var appStateRef: CampusAppState? = null
                            val tokenStorage = EncryptedTokenStorage(appContext)
                            val apiClient = CampusApiClient(
                                tokenStorage = tokenStorage,
                                onSessionExpired = { appStateRef?.onSessionExpired() }
                            )
                            val syncService = RemoteCampusSyncService(
                                apiClient = apiClient,
                                tokenStorage = tokenStorage
                            )
                            return CampusAppState(
                                repository = CampusRepository(),
                                syncService = syncService
                            ).also { appStateRef = it } as T
                        }
                    }
                }
                val appState: CampusAppState = viewModel(factory = factory)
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
