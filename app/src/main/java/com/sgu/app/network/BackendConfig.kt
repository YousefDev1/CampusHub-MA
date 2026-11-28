package com.sgu.app.network

/**
 * Central network, caching, and release-channel configuration for SGU (Beta).
 */
object BackendConfig {
    const val BASE_URL: String = "https://ro2ya-tech.com/api/v1"

    const val APP_NAME: String = "SGU"
    const val APP_VERSION_NAME: String = "1.0.0-beta.17"
    const val APP_CHANNEL: String = "beta"
    const val IS_BETA: Boolean = true
    const val ENABLE_LAUNCH_LOGO_LOADER: Boolean = true

    const val CONNECT_TIMEOUT_SECONDS: Long = 15L
    const val READ_TIMEOUT_SECONDS: Long = 30L
    const val WRITE_TIMEOUT_SECONDS: Long = 30L
    const val CALL_TIMEOUT_SECONDS: Long = 45L
    const val MAX_CONCURRENT_REQUESTS: Int = 16
    const val MAX_REQUESTS_PER_HOST: Int = 4

    const val HTTP_DISK_CACHE_BYTES: Long = 10L * 1024L * 1024L
    const val GET_MEMORY_CACHE_TTL_MS: Long = 30_000L
    const val GET_MEMORY_CACHE_MAX_ENTRIES: Int = 96
}
