package com.sgu.app.feature.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Shared guarded-mutation executor for feature ViewModels.
 * Enforces offline pre-flight checks, per-key in-flight deduplication,
 * and session-generation capture before asynchronous dispatch.
 */
class GuardedMutationExecutor {
    private val inFlightKeys = ConcurrentHashMap.newKeySet<String>()

    fun isInFlight(actionKey: String): Boolean = inFlightKeys.contains(actionKey)

    fun launch(
        scope: CoroutineScope,
        actionKey: String,
        isOffline: () -> Boolean,
        currentGeneration: () -> Long,
        onOffline: () -> Unit,
        onDuplicate: () -> Unit = {},
        block: suspend (opGeneration: Long) -> Unit,
    ): Boolean {
        if (isOffline()) {
            onOffline()
            return false
        }
        if (!inFlightKeys.add(actionKey)) {
            onDuplicate()
            return false
        }
        val opGeneration = currentGeneration()
        scope.launch {
            try {
                block(opGeneration)
            } finally {
                inFlightKeys.remove(actionKey)
            }
        }
        return true
    }
}
