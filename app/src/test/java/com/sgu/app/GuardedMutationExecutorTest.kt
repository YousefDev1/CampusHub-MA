package com.sgu.app

import com.sgu.app.feature.common.GuardedMutationExecutor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class GuardedMutationExecutorTest {

    @Test
    fun offline_rejectsAndCallsOnOfflineWithoutLaunching() {
        val executor = GuardedMutationExecutor()
        val scope = TestScope(UnconfinedTestDispatcher())
        var offlineCalled = false
        var blockCalled = false

        val started = executor.launch(
            scope = scope,
            actionKey = "k1",
            isOffline = { true },
            currentGeneration = { 1L },
            onOffline = { offlineCalled = true },
        ) {
            blockCalled = true
        }

        assertFalse(started)
        assertTrue(offlineCalled)
        assertFalse(blockCalled)
    }

    @Test
    fun duplicateInFlight_isRejectedUntilFirstCompletes() {
        val executor = GuardedMutationExecutor()
        val scope = TestScope(UnconfinedTestDispatcher())
        val gate = CompletableDeferred<Unit>()
        val runs = AtomicInteger(0)
        var duplicateCalled = false

        val first = executor.launch(
            scope = scope,
            actionKey = "pay_1",
            isOffline = { false },
            currentGeneration = { 5L },
            onOffline = {},
        ) {
            runs.incrementAndGet()
            gate.await()
        }
        val second = executor.launch(
            scope = scope,
            actionKey = "pay_1",
            isOffline = { false },
            currentGeneration = { 5L },
            onOffline = {},
            onDuplicate = { duplicateCalled = true },
        ) {
            runs.incrementAndGet()
        }

        assertTrue(first)
        assertFalse(second)
        assertTrue(duplicateCalled)
        assertEquals(1, runs.get())

        gate.complete(Unit)
        assertFalse(executor.isInFlight("pay_1"))
    }
}
