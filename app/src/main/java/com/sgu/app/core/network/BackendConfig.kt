package com.sgu.app.core.network

/**
 * Central network, caching, and release-channel configuration for SGU (Beta).
 */
object BackendConfig {
    val BASE_URL: String get() = com.sgu.app.BuildConfig.API_BASE_URL

    val APP_NAME: String get() = com.sgu.app.BuildConfig.APP_DISPLAY_NAME
    val APP_VERSION_NAME: String get() = com.sgu.app.BuildConfig.VERSION_NAME
    val APP_CHANNEL: String get() = com.sgu.app.BuildConfig.APP_CHANNEL
    val IS_BETA: Boolean get() = com.sgu.app.BuildConfig.IS_BETA
    const val ENABLE_LAUNCH_LOGO_LOADER: Boolean = true

    const val CONNECT_TIMEOUT_SECONDS: Long = 15L
    const val READ_TIMEOUT_SECONDS: Long = 30L
    const val WRITE_TIMEOUT_SECONDS: Long = 30L
    const val CALL_TIMEOUT_SECONDS: Long = 90L
    const val MAX_TRANSIENT_GET_RETRIES: Int = 2
    const val MAX_CONCURRENT_REQUESTS: Int = 16
    const val MAX_REQUESTS_PER_HOST: Int = 6

    const val HTTP_DISK_CACHE_BYTES: Long = 10L * 1024L * 1024L
    const val GET_MEMORY_CACHE_TTL_MS: Long = 30_000L
    const val GET_MEMORY_CACHE_MAX_ENTRIES: Int = 96
}
