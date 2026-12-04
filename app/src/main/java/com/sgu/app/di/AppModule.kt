package com.sgu.app.di

import android.content.Context
import com.sgu.app.data.CampusRepository
import com.sgu.app.data.CampusSnapshotStore
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.data.UserSessionStore
import com.sgu.app.network.AppPreferencesStorage
import com.sgu.app.network.CampusApiClient
import com.sgu.app.network.EncryptedTokenStorage
import com.sgu.app.network.NetworkMonitor
import com.sgu.app.network.SharedPreferencesAppPreferences
import com.sgu.app.network.TokenStorage
import com.sgu.app.notifications.SguPushTokenManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Singleton

/**
 * Decouples [CampusApiClient]'s 401 session-expired callback from [com.sgu.app.state.CampusAppState]
 * without circular DI references.
 */
@Singleton
class SessionExpiryNotifier @javax.inject.Inject constructor() {
    private val _events = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    fun notifyExpired() {
        _events.tryEmit(Unit)
    }
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideTokenStorage(@ApplicationContext context: Context): TokenStorage =
        EncryptedTokenStorage(context)

    @Provides
    @Singleton
    fun provideAppPreferencesStorage(@ApplicationContext context: Context): AppPreferencesStorage =
        SharedPreferencesAppPreferences(context)

    @Provides
    @Singleton
    fun provideNetworkMonitor(@ApplicationContext context: Context): NetworkMonitor =
        NetworkMonitor(context)

    @Provides
    @Singleton
    fun provideCampusApiClient(
        @ApplicationContext context: Context,
        tokenStorage: TokenStorage,
        networkMonitor: NetworkMonitor,
        sessionExpiryNotifier: SessionExpiryNotifier,
    ): CampusApiClient = CampusApiClient(
        tokenStorage = tokenStorage,
        onSessionExpired = { sessionExpiryNotifier.notifyExpired() },
        cacheDir = context.cacheDir,
        isNetworkAvailable = { networkMonitor.isOnline.value },
    )

    @Provides
    @Singleton
    fun provideRemoteCampusSyncService(
        apiClient: CampusApiClient,
        tokenStorage: TokenStorage,
    ): RemoteCampusSyncService = RemoteCampusSyncService(
        apiClient = apiClient,
        tokenStorage = tokenStorage,
    )

    @Provides
    @Singleton
    fun provideCampusRepository(): CampusRepository = CampusRepository()

    @Provides
    @Singleton
    fun provideCampusSnapshotStore(repository: CampusRepository): CampusSnapshotStore = repository

    @Provides
    @Singleton
    fun provideUserSessionStore(@ApplicationContext context: Context): UserSessionStore =
        UserSessionStore(initialDeviceId = SguPushTokenManager.getOrCreateDeviceUuid(context))
}
