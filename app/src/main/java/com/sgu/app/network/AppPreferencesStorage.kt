package com.sgu.app.network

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
    initialCachedUserJson: String? = null,
    initialCachedSnapshotJson: String? = null,
) : AppPreferencesStorage {
    @Volatile
    private var isArabic: Boolean? = initialIsArabic

    @Volatile
    private var isDarkTheme: Boolean? = initialIsDarkTheme

    @Volatile
    private var cachedUserJson: String? = initialCachedUserJson

    @Volatile
    private var cachedSnapshotJson: String? = initialCachedSnapshotJson

    override fun getIsArabic(): Boolean? = isArabic
    override fun setIsArabic(isArabic: Boolean) { this.isArabic = isArabic }
    override fun getIsDarkTheme(): Boolean? = isDarkTheme
    override fun setIsDarkTheme(isDarkTheme: Boolean) { this.isDarkTheme = isDarkTheme }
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
    private val snapshotCacheFile: File = File(appContext.filesDir, SNAPSHOT_CACHE_FILENAME)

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

    override fun getCachedUserJson(): String? = prefs.getString(KEY_CACHED_USER, null)

    override fun setCachedUserJson(json: String?) {
        val editor = prefs.edit()
        if (json.isNullOrBlank()) editor.remove(KEY_CACHED_USER) else editor.putString(KEY_CACHED_USER, json)
        editor.apply()
    }

    override fun getCachedSnapshotJson(): String? = runCatching {
        if (snapshotCacheFile.exists()) snapshotCacheFile.readText() else null
    }.getOrNull()

    override fun setCachedSnapshotJson(json: String?) {
        runCatching {
            if (json.isNullOrBlank()) {
                if (snapshotCacheFile.exists()) snapshotCacheFile.delete()
            } else {
                snapshotCacheFile.writeText(json)
            }
        }
    }

    private companion object {
        const val PREFS_NAME = "sgu_app_preferences"
        const val KEY_IS_ARABIC = "pref_is_arabic"
        const val KEY_IS_DARK_THEME = "pref_is_dark_theme"
        const val KEY_CACHED_USER = "pref_cached_user_v1"
        const val SNAPSHOT_CACHE_FILENAME = "sgu_snapshot_cache_v1.json"
    }
}
