package com.sgu.app.core.data

import android.util.Log
import com.sgu.app.core.network.sguApiJson

/**
 * Full-fidelity disk-cache codec for [SguDataSnapshot] so cold-start launches
 * render cached academic, communication, library, and service data
 * immediately (0ms) without silently losing fields or collections.
 */
object SguSnapshotCacheCodec {
    private const val TAG = "SGU_CACHE"

    fun encode(snapshot: SguDataSnapshot): String? = runCatching {
        sguApiJson.encodeToString(SguDataSnapshot.serializer(), snapshot)
    }.onFailure { err ->
        runCatching { Log.w(TAG, "Failed to encode snapshot disk cache", err) }
    }.getOrNull()

    fun decode(raw: String?): SguDataSnapshot? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            sguApiJson.decodeFromString(SguDataSnapshot.serializer(), raw)
        }.onFailure { err ->
            runCatching { Log.w(TAG, "Failed to decode snapshot disk cache", err) }
        }.getOrNull()
    }
}
