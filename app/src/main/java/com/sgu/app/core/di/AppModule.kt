package com.sgu.app.core.di

import android.content.Context
import androidx.room.Room
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.*
import com.sgu.app.core.data.TimetableCache
import com.sgu.app.core.data.local.RoomTimetableCache
import com.sgu.app.core.data.local.SguDatabase
import com.sgu.app.core.data.local.TimetableSlotDao
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.network.AppPreferencesStorage
import com.sgu.app.core.network.*
import com.sgu.app.core.network.EncryptedTokenStorage
import com.sgu.app.core.network.NetworkMonitor
import com.sgu.app.core.network.SharedPreferencesAppPreferences
import com.sgu.app.core.network.TokenStorage
import com.sgu.app.core.notifications.SguPushTokenManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

/**
 * Decouples [SguApiClient]'s 401 session-expired callback from [com.sgu.app.state.SguAppState]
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
    fun provideSguApiClient(
        @ApplicationContext context: Context,
        tokenStorage: TokenStorage,
        networkMonitor: NetworkMonitor,
        sessionExpiryNotifier: SessionExpiryNotifier,
    ): SguApiClient = SguApiClient(
        tokenStorage = tokenStorage,
        onSessionExpired = { sessionExpiryNotifier.notifyExpired() },
        cacheDir = context.cacheDir,
        isNetworkAvailable = { networkMonitor.isOnline.value },
    )

    @Provides
    @Singleton
    fun provideSguRemoteSyncService(
        apiClient: SguApiClient,
        tokenStorage: TokenStorage,
    ): SguRemoteSyncService = SguRemoteSyncService(
        apiClient = apiClient,
        tokenStorage = tokenStorage,
    )

    @Provides
    @Singleton
    fun provideSguRepository(): SguRepository = SguRepository()

    @Provides
    @Singleton
    fun provideSguSnapshotStore(repository: SguRepository): SguSnapshotStore = repository

    @Provides
    @Singleton
    fun provideSguDatabase(@ApplicationContext context: Context): SguDatabase =
        Room.databaseBuilder(context, SguDatabase::class.java, "sgu-offline.db").build()

    @Provides
    fun provideTimetableSlotDao(database: SguDatabase): TimetableSlotDao = database.timetableSlotDao()

    @Provides
    @Singleton
    fun provideTimetableCache(dao: TimetableSlotDao): TimetableCache = RoomTimetableCache(dao)

    @Provides
    @Singleton
    fun provideUserSessionStore(@ApplicationContext context: Context): UserSessionStore =
        UserSessionStore(initialDeviceId = SguPushTokenManager.getOrCreateDeviceUuid(context))

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
