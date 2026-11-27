package com.example.sgumobile.network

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
 * with a safe fallback to private [SharedPreferences] if Android Keystore fails.
 */
class EncryptedTokenStorage(context: Context) : TokenStorage {

    private val appContext = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        createEncryptedPrefsOrFallback(appContext)
    }

    @Synchronized
    override fun getAccessToken(): String? = prefs.getString(KEY_ACCESS_TOKEN, null)

    @Synchronized
    override fun getRefreshToken(): String? = prefs.getString(KEY_REFRESH_TOKEN, null)

    @Synchronized
    override fun getLastSyncTimestamp(): String? = prefs.getString(KEY_LAST_SYNC_TIMESTAMP, null)

    @Synchronized
    override fun saveTokens(accessToken: String, refreshToken: String) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .apply()
    }

    @Synchronized
    override fun saveLastSyncTimestamp(timestamp: String) {
        prefs.edit()
            .putString(KEY_LAST_SYNC_TIMESTAMP, timestamp)
            .apply()
    }

    @Synchronized
    override fun clear() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_LAST_SYNC_TIMESTAMP)
            .apply()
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
