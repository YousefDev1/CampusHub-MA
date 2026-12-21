package com.sgu.app.core.network

import com.sgu.app.BuildConfig
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Central network, caching, and shared [OkHttpClient] configuration. */
object BackendConfig {
    val BASE_URL: String get() = BuildConfig.API_BASE_URL
    val APP_VERSION_NAME: String get() = BuildConfig.VERSION_NAME
    const val ENABLE_LAUNCH_LOGO_LOADER: Boolean = true

    const val CONNECT_TIMEOUT_SECONDS: Long = 15L
    const val READ_TIMEOUT_SECONDS: Long = 30L
    const val WRITE_TIMEOUT_SECONDS: Long = 30L
    const val CALL_TIMEOUT_SECONDS: Long = 90L
    const val MAX_TRANSIENT_GET_RETRIES: Int = 2
    const val MAX_CONCURRENT_REQUESTS: Int = 16
    const val MAX_REQUESTS_PER_HOST: Int = 6

    const val GET_MEMORY_CACHE_TTL_MS: Long = 30_000L
    const val GET_MEMORY_CACHE_MAX_ENTRIES: Int = 96
}

object SharedHttpClient {
    val baseClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dispatcher(
                Dispatcher().apply {
                    maxRequests = BackendConfig.MAX_CONCURRENT_REQUESTS
                    maxRequestsPerHost = BackendConfig.MAX_REQUESTS_PER_HOST
                }
            )
            .connectionPool(ConnectionPool(6, 5, TimeUnit.MINUTES))
            .retryOnConnectionFailure(true)
            .connectTimeout(BackendConfig.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(BackendConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(BackendConfig.WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }
}
