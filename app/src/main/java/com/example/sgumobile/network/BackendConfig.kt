package com.example.sgumobile.network

/**
 * Central network configuration for the Campus Hub REST API.
 */
object BackendConfig {
    /**
     * Verified live production API base URL.
     * Laravel is mounted under /api, so /api/v1 returns 404; /api/api/v1 is the live prefix.
     */
    const val BASE_URL: String = "https://ro2ya-tech.com/api/api/v1"

    const val CONNECT_TIMEOUT_SECONDS: Long = 15L
    const val READ_TIMEOUT_SECONDS: Long = 30L
    const val WRITE_TIMEOUT_SECONDS: Long = 30L
    const val CALL_TIMEOUT_SECONDS: Long = 45L
}
