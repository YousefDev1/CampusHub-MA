package com.sgu.app.network

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Abstraction for persisting authentication tokens and delta sync watermarks.
 */
interface TokenStorage {
    fun getAccessToken(): String?
    fun getRefreshToken(): String?
    fun getLastSyncTimestamp(): String?
    fun saveTokens(accessToken: String, refreshToken: String)
    fun saveLastSyncTimestamp(timestamp: String)
    fun clear()
}

/**
 * Thread-safe in-memory [TokenStorage] for JVM unit tests.
 */
class InMemoryTokenStorage(
    initialAccessToken: String? = null,
    initialRefreshToken: String? = null,
    initialLastSyncTimestamp: String? = null,
) : TokenStorage {
    @Volatile
    private var accessToken: String? = initialAccessToken

    @Volatile
    private var refreshToken: String? = initialRefreshToken

    @Volatile
    private var lastSyncTimestamp: String? = initialLastSyncTimestamp

    @Synchronized
    override fun getAccessToken(): String? = accessToken

    @Synchronized
    override fun getRefreshToken(): String? = refreshToken

    @Synchronized
    override fun getLastSyncTimestamp(): String? = lastSyncTimestamp

    @Synchronized
    override fun saveTokens(accessToken: String, refreshToken: String) {
        this.accessToken = accessToken
        this.refreshToken = refreshToken
    }

    @Synchronized
    override fun saveLastSyncTimestamp(timestamp: String) {
        this.lastSyncTimestamp = timestamp
    }

    @Synchronized
    override fun clear() {
        accessToken = null
        refreshToken = null
        lastSyncTimestamp = null
    }
}

/**
 * Hardware-backed [TokenStorage] using [EncryptedSharedPreferences] (AES-256 GCM),
 * backed by a thread-safe in-memory write-through cache and safe fallback to private
 * [SharedPreferences] if Android Keystore throws on read/write (e.g. after backup restore).
 */
class EncryptedTokenStorage(context: Context) : TokenStorage {

    private val appContext = context.applicationContext

    @Volatile
    private var prefsBacking: SharedPreferences? = null

    @Volatile
    private var cacheLoaded: Boolean = false

    @Volatile
    private var cachedAccessToken: String? = null

    @Volatile
    private var cachedRefreshToken: String? = null

    @Volatile
    private var cachedLastSyncTimestamp: String? = null

    private fun activePrefs(): SharedPreferences {
        prefsBacking?.let { return it }
        return createEncryptedPrefsOrFallback(appContext).also { prefsBacking = it }
    }

    private fun switchToFallbackPrefs(): SharedPreferences {
        return appContext.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE).also {
            prefsBacking = it
        }
    }

    private fun ensureCacheLoadedLocked() {
        if (cacheLoaded) return
        try {
            val prefs = activePrefs()
            cachedAccessToken = prefs.getString(KEY_ACCESS_TOKEN, null)
            cachedRefreshToken = prefs.getString(KEY_REFRESH_TOKEN, null)
            cachedLastSyncTimestamp = prefs.getString(KEY_LAST_SYNC_TIMESTAMP, null)
        } catch (_: Throwable) {
            val fallback = switchToFallbackPrefs()
            cachedAccessToken = fallback.getString(KEY_ACCESS_TOKEN, null)
            cachedRefreshToken = fallback.getString(KEY_REFRESH_TOKEN, null)
            cachedLastSyncTimestamp = fallback.getString(KEY_LAST_SYNC_TIMESTAMP, null)
        }
        cacheLoaded = true
    }

    @Synchronized
    override fun getAccessToken(): String? {
        ensureCacheLoadedLocked()
        return cachedAccessToken
    }

    @Synchronized
    override fun getRefreshToken(): String? {
        ensureCacheLoadedLocked()
        return cachedRefreshToken
    }

    @Synchronized
    override fun getLastSyncTimestamp(): String? {
        ensureCacheLoadedLocked()
        return cachedLastSyncTimestamp
    }

    @Synchronized
    override fun saveTokens(accessToken: String, refreshToken: String) {
        cachedAccessToken = accessToken
        cachedRefreshToken = refreshToken
        cacheLoaded = true
        try {
            activePrefs().edit()
                .putString(KEY_ACCESS_TOKEN, accessToken)
                .putString(KEY_REFRESH_TOKEN, refreshToken)
                .apply()
        } catch (_: Throwable) {
            switchToFallbackPrefs().edit()
                .putString(KEY_ACCESS_TOKEN, accessToken)
                .putString(KEY_REFRESH_TOKEN, refreshToken)
                .apply()
        }
    }

    @Synchronized
    override fun saveLastSyncTimestamp(timestamp: String) {
        cachedLastSyncTimestamp = timestamp
        cacheLoaded = true
        try {
            activePrefs().edit()
                .putString(KEY_LAST_SYNC_TIMESTAMP, timestamp)
                .apply()
        } catch (_: Throwable) {
            switchToFallbackPrefs().edit()
                .putString(KEY_LAST_SYNC_TIMESTAMP, timestamp)
                .apply()
        }
    }

    @Synchronized
    override fun clear() {
        cachedAccessToken = null
        cachedRefreshToken = null
        cachedLastSyncTimestamp = null
        cacheLoaded = true
        try {
            activePrefs().edit()
                .remove(KEY_ACCESS_TOKEN)
                .remove(KEY_REFRESH_TOKEN)
                .remove(KEY_LAST_SYNC_TIMESTAMP)
                .apply()
        } catch (_: Throwable) {
            runCatching {
                switchToFallbackPrefs().edit()
                    .remove(KEY_ACCESS_TOKEN)
                    .remove(KEY_REFRESH_TOKEN)
                    .remove(KEY_LAST_SYNC_TIMESTAMP)
                    .apply()
            }
        }
    }

    private fun createEncryptedPrefsOrFallback(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                ENCRYPTED_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        } catch (_: Throwable) {
            context.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    private companion object {
        const val ENCRYPTED_PREFS_NAME = "sgu_secure_auth_prefs"
        const val FALLBACK_PREFS_NAME = "sgu_fallback_auth_prefs"
        const val KEY_ACCESS_TOKEN = "access_token"
        const val KEY_REFRESH_TOKEN = "refresh_token"
        const val KEY_LAST_SYNC_TIMESTAMP = "last_sync_timestamp"
    }
}
