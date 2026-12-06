package com.sgu.app.core.network

import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Single shared base [OkHttpClient] for the entire application.
 *
 * [SguApiClient], [com.sgu.app.core.designsystem.components.media.RemoteImageLoader], and
 * [PusherChatClient] all derive from [baseClient.newBuilder] so they share ONE
 * HTTP/2 [ConnectionPool] and ONE [Dispatcher] thread pool instead of allocating
 * three separate pools.
 */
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
