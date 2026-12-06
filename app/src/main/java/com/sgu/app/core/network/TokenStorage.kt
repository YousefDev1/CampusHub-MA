package com.sgu.app.core.network

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.File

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

    /**
     * Monotonically increasing generation counter incremented on token saves and clears
     * so stale async logout completions never wipe a newer session's tokens.
     */
    fun currentGeneration(): Long = 0L

    /**
     * Clears tokens only if [currentGeneration] still matches [expectedGeneration].
     * Returns true when cleared, false if a newer session has already replaced tokens.
     */
    fun clearIfGeneration(expectedGeneration: Long): Boolean {
        clear()
        return true
    }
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

    @Volatile
    private var generation: Long = 0L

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
        this.generation++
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
        generation++
    }

    @Synchronized
    override fun currentGeneration(): Long = generation

    @Synchronized
    override fun clearIfGeneration(expectedGeneration: Long): Boolean {
        if (generation != expectedGeneration) return false
        clear()
        return true
    }
}

/**
 * Hardware-backed [TokenStorage] using [EncryptedSharedPreferences] (AES-256 GCM),
 * backed by a thread-safe in-memory write-through cache.
 *
 * Security guarantee: authentication tokens are NEVER persisted to plaintext SharedPreferences.
 * If Android Keystore / EncryptedSharedPreferences fails (e.g. after backup restore corruption),
 * the corrupted encrypted prefs file is deleted once and recreated. If Keystore remains broken on
 * a device, tokens stay strictly in the in-memory session cache without touching plaintext disk.
 */
class EncryptedTokenStorage internal constructor(
    context: Context?,
    private val encryptedPrefsFactory: (Context?, String) -> SharedPreferences,
    private val clearCorruptedPrefs: (Context?, String) -> Unit,
) : TokenStorage {

    constructor(context: Context) : this(
        context = context,
        encryptedPrefsFactory = { ctx, prefsName -> createDefaultEncryptedPrefs(requireNotNull(ctx), prefsName) },
        clearCorruptedPrefs = { ctx, prefsName -> deleteCorruptedPrefsFile(requireNotNull(ctx), prefsName) },
    )

    private val appContext: Context? = context?.applicationContext ?: context

    @Volatile
    private var prefsBacking: SharedPreferences? = null

    @Volatile
    private var attemptedRecovery: Boolean = false

    @Volatile
    private var keystorePermanentlyBroken: Boolean = false

    @Volatile
    private var cacheLoaded: Boolean = false

    @Volatile
    private var cachedAccessToken: String? = null

    @Volatile
    private var cachedRefreshToken: String? = null

    @Volatile
    private var cachedLastSyncTimestamp: String? = null

    @Volatile
    private var generation: Long = 0L

    internal val isMemoryOnlyMode: Boolean
        get() = keystorePermanentlyBroken

    private fun acquireEncryptedPrefsLocked(): SharedPreferences? {
        prefsBacking?.let { return it }
        if (keystorePermanentlyBroken) return null

        return try {
            encryptedPrefsFactory(appContext, ENCRYPTED_PREFS_NAME).also { prefsBacking = it }
        } catch (_: Throwable) {
            recoverOrFallbackToMemoryLocked(clearInMemoryTokens = true)
        }
    }

    private fun recoverOrFallbackToMemoryLocked(clearInMemoryTokens: Boolean): SharedPreferences? {
        prefsBacking = null
        if (clearInMemoryTokens) {
            cachedAccessToken = null
            cachedRefreshToken = null
            cachedLastSyncTimestamp = null
        }
        if (attemptedRecovery) {
            keystorePermanentlyBroken = true
            return null
        }
        attemptedRecovery = true
        runCatching { clearCorruptedPrefs(appContext, ENCRYPTED_PREFS_NAME) }
        return try {
            encryptedPrefsFactory(appContext, ENCRYPTED_PREFS_NAME).also { prefsBacking = it }
        } catch (_: Throwable) {
            keystorePermanentlyBroken = true
            null
        }
    }

    private fun ensureCacheLoadedLocked() {
        if (cacheLoaded) return
        val prefs = acquireEncryptedPrefsLocked()
        if (prefs != null) {
            try {
                cachedAccessToken = prefs.getString(KEY_ACCESS_TOKEN, null)
                cachedRefreshToken = prefs.getString(KEY_REFRESH_TOKEN, null)
                cachedLastSyncTimestamp = prefs.getString(KEY_LAST_SYNC_TIMESTAMP, null)
            } catch (_: Throwable) {
                val recovered = recoverOrFallbackToMemoryLocked(clearInMemoryTokens = true)
                if (recovered != null) {
                    runCatching {
                        cachedAccessToken = recovered.getString(KEY_ACCESS_TOKEN, null)
                        cachedRefreshToken = recovered.getString(KEY_REFRESH_TOKEN, null)
                        cachedLastSyncTimestamp = recovered.getString(KEY_LAST_SYNC_TIMESTAMP, null)
                    }.onFailure {
                        cachedAccessToken = null
                        cachedRefreshToken = null
                        cachedLastSyncTimestamp = null
                        prefsBacking = null
                        keystorePermanentlyBroken = true
                    }
                }
            }
        }
        cacheLoaded = true
    }

    private fun writeToEncryptedPrefsLocked(block: (SharedPreferences.Editor) -> Unit) {
        val prefs = acquireEncryptedPrefsLocked() ?: return
        try {
            prefs.edit().apply(block).apply()
        } catch (_: Throwable) {
            val recovered = recoverOrFallbackToMemoryLocked(clearInMemoryTokens = false) ?: return
            runCatching {
                recovered.edit().apply(block).apply()
            }.onFailure {
                prefsBacking = null
                keystorePermanentlyBroken = true
            }
        }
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
        generation++
        writeToEncryptedPrefsLocked { editor ->
            editor.putString(KEY_ACCESS_TOKEN, accessToken)
                .putString(KEY_REFRESH_TOKEN, refreshToken)
        }
    }

    @Synchronized
    override fun saveLastSyncTimestamp(timestamp: String) {
        cachedLastSyncTimestamp = timestamp
        cacheLoaded = true
        writeToEncryptedPrefsLocked { editor ->
            editor.putString(KEY_LAST_SYNC_TIMESTAMP, timestamp)
        }
    }

    @Synchronized
    override fun clear() {
        cachedAccessToken = null
        cachedRefreshToken = null
        cachedLastSyncTimestamp = null
        cacheLoaded = true
        generation++
        writeToEncryptedPrefsLocked { editor ->
            editor.remove(KEY_ACCESS_TOKEN)
                .remove(KEY_REFRESH_TOKEN)
                .remove(KEY_LAST_SYNC_TIMESTAMP)
        }
    }

    @Synchronized
    override fun currentGeneration(): Long = generation

    @Synchronized
    override fun clearIfGeneration(expectedGeneration: Long): Boolean {
        if (generation != expectedGeneration) return false
        clear()
        return true
    }

    internal companion object {
        const val ENCRYPTED_PREFS_NAME = "sgu_secure_auth_prefs"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_LAST_SYNC_TIMESTAMP = "last_sync_timestamp"

        private fun createDefaultEncryptedPrefs(context: Context, prefsName: String): SharedPreferences {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            return EncryptedSharedPreferences.create(
                context,
                prefsName,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }

        private fun deleteCorruptedPrefsFile(context: Context, prefsName: String) {
            runCatching { context.deleteSharedPreferences(prefsName) }
            runCatching {
                val dataDir = context.applicationInfo?.dataDir
                if (!dataDir.isNullOrBlank()) {
                    val xmlFile = File(File(dataDir, "shared_prefs"), "$prefsName.xml")
                    if (xmlFile.exists()) {
                        xmlFile.delete()
                    }
                }
            }
        }
    }
}
