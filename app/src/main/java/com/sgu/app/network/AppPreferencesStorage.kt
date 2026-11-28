package com.sgu.app.network

import android.content.Context
import android.content.SharedPreferences

/**
 * Lightweight, persistent storage for user UI preferences (language, appearance)
 * and instant-launch cached session profile summary (stale-while-revalidate).
 */
interface AppPreferencesStorage {
    fun getIsArabic(): Boolean?
    fun setIsArabic(isArabic: Boolean)
    fun getIsDarkTheme(): Boolean?
    fun setIsDarkTheme(isDarkTheme: Boolean)
    fun getCachedUserJson(): String?
    fun setCachedUserJson(json: String?)
}

/**
 * In-memory [AppPreferencesStorage] for JVM unit tests.
 */
class InMemoryAppPreferences(
    initialIsArabic: Boolean? = null,
    initialIsDarkTheme: Boolean? = null,
    initialCachedUserJson: String? = null,
) : AppPreferencesStorage {
    @Volatile
    private var isArabic: Boolean? = initialIsArabic

    @Volatile
    private var isDarkTheme: Boolean? = initialIsDarkTheme

    @Volatile
    private var cachedUserJson: String? = initialCachedUserJson

    override fun getIsArabic(): Boolean? = isArabic
    override fun setIsArabic(isArabic: Boolean) { this.isArabic = isArabic }
    override fun getIsDarkTheme(): Boolean? = isDarkTheme
    override fun setIsDarkTheme(isDarkTheme: Boolean) { this.isDarkTheme = isDarkTheme }
    override fun getCachedUserJson(): String? = cachedUserJson
    override fun setCachedUserJson(json: String?) { this.cachedUserJson = json }
}

/**
 * Android [SharedPreferences]-backed [AppPreferencesStorage] with synchronous access
 * so language, theme, and cached user profile are restored before frame 1 with zero flicker.
 */
class SharedPreferencesAppPreferences(context: Context) : AppPreferencesStorage {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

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

    private companion object {
        const val PREFS_NAME = "sgu_app_preferences"
        const val KEY_IS_ARABIC = "pref_is_arabic"
        const val KEY_IS_DARK_THEME = "pref_is_dark_theme"
        const val KEY_CACHED_USER = "pref_cached_user_v1"
    }
}
