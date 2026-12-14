package com.sgu.app.core.network

import android.content.Context
import android.content.SharedPreferences
import java.io.File

/**
 * Lightweight, persistent storage for user UI preferences (language, appearance),
 * instant-launch cached session profile summary, and full home snapshot cache.
 */
interface AppPreferencesStorage {
    fun getIsArabic(): Boolean?
    fun setIsArabic(isArabic: Boolean)
    fun getIsDarkTheme(): Boolean?
    fun setIsDarkTheme(isDarkTheme: Boolean)
    fun getHasCompletedOnboarding(): Boolean = false
    fun setHasCompletedOnboarding(completed: Boolean) {}
    fun getCachedUserJson(): String?
    fun setCachedUserJson(json: String?)
    fun getCachedSnapshotJson(): String? = null
    fun setCachedSnapshotJson(json: String?) {}
}

/**
 * In-memory [AppPreferencesStorage] for JVM unit tests.
 */
class InMemoryAppPreferences(
    initialIsArabic: Boolean? = null,
    initialIsDarkTheme: Boolean? = null,
    initialHasCompletedOnboarding: Boolean = false,
    initialCachedUserJson: String? = null,
    initialCachedSnapshotJson: String? = null,
) : AppPreferencesStorage {
    @Volatile
    private var isArabic: Boolean? = initialIsArabic

    @Volatile
    private var isDarkTheme: Boolean? = initialIsDarkTheme

    @Volatile
    private var hasCompletedOnboarding: Boolean = initialHasCompletedOnboarding

    @Volatile
    private var cachedUserJson: String? = initialCachedUserJson

    @Volatile
    private var cachedSnapshotJson: String? = initialCachedSnapshotJson

    override fun getIsArabic(): Boolean? = isArabic
    override fun setIsArabic(isArabic: Boolean) { this.isArabic = isArabic }
    override fun getIsDarkTheme(): Boolean? = isDarkTheme
    override fun setIsDarkTheme(isDarkTheme: Boolean) { this.isDarkTheme = isDarkTheme }
    override fun getHasCompletedOnboarding(): Boolean = hasCompletedOnboarding
    override fun setHasCompletedOnboarding(completed: Boolean) { this.hasCompletedOnboarding = completed }
    override fun getCachedUserJson(): String? = cachedUserJson
    override fun setCachedUserJson(json: String?) { this.cachedUserJson = json }
    override fun getCachedSnapshotJson(): String? = cachedSnapshotJson
    override fun setCachedSnapshotJson(json: String?) { this.cachedSnapshotJson = json }
}

/**
 * Android [SharedPreferences]-backed [AppPreferencesStorage] with file-backed
 * disk snapshot caching so language, theme, profile, and home screens render
 * immediately on cold start without waiting for the network.
 */
class SharedPreferencesAppPreferences(context: Context) : AppPreferencesStorage {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val snapshotCipher: AndroidKeystoreSnapshotCipher = AndroidKeystoreSnapshotCipher()
    private val snapshotStore: EncryptedSnapshotStore = EncryptedSnapshotStore(
        directory = appContext.filesDir,
        cipher = snapshotCipher,
    )
    private val userProfileStore: EncryptedSnapshotStore = EncryptedSnapshotStore(
        directory = appContext.filesDir,
        cipher = snapshotCipher,
        encryptedFilename = "sgu_user_profile_v1.enc",
        legacyPlaintextFilename = "sgu_user_profile_v1.json",
    )

    override fun getIsArabic(): Boolean? =
        if (prefs.contains(KEY_IS_ARABIC)) prefs.getBoolean(KEY_IS_ARABIC, false) else null

    override fun setIsArabic(isArabic: Boolean) {
        prefs.edit().putBoolean(KEY_IS_ARABIC, isArabic).apply()
    }

    override fun getIsDarkTheme(): Boolean? =
        if (prefs.contains(KEY_IS_DARK_THEME)) prefs.getBoolean(KEY_IS_DARK_THEME, false) else null

    override fun setIsDarkTheme(isDarkTheme: Boolean) {
        prefs.edit().putBoolean(KEY_IS_DARK_THEME, isDarkTheme).apply()
    }

    override fun getHasCompletedOnboarding(): Boolean =
        prefs.getBoolean(KEY_HAS_COMPLETED_ONBOARDING, false)

    override fun setHasCompletedOnboarding(completed: Boolean) {
        prefs.edit().putBoolean(KEY_HAS_COMPLETED_ONBOARDING, completed).apply()
    }

    override fun getCachedUserJson(): String? {
        val encrypted = userProfileStore.readSnapshotJson()
        if (!encrypted.isNullOrBlank()) return encrypted
        // One-time migration from legacy plaintext SharedPreferences entry
        val legacy = prefs.getString(KEY_CACHED_USER, null)?.takeIf { it.isNotBlank() } ?: return null
        userProfileStore.writeSnapshotJson(legacy)
        prefs.edit().remove(KEY_CACHED_USER).apply()
        return legacy
    }

    override fun setCachedUserJson(json: String?) {
        userProfileStore.writeSnapshotJson(json)
        if (prefs.contains(KEY_CACHED_USER)) {
            prefs.edit().remove(KEY_CACHED_USER).apply()
        }
    }

    override fun getCachedSnapshotJson(): String? = snapshotStore.readSnapshotJson()

    override fun setCachedSnapshotJson(json: String?) {
        snapshotStore.writeSnapshotJson(json)
    }

    private companion object {
        const val PREFS_NAME = "sgu_app_preferences"
        const val KEY_IS_ARABIC = "pref_is_arabic"
        const val KEY_IS_DARK_THEME = "pref_is_dark_theme"
        const val KEY_HAS_COMPLETED_ONBOARDING = "pref_has_completed_onboarding"
        const val KEY_CACHED_USER = "pref_cached_user_v1"
    }
}
