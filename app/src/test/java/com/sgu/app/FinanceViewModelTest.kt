package com.sgu.app

import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.data.UserSessionStore
import com.sgu.app.feature.finance.FinanceViewModel
import com.sgu.app.network.CampusApiClient
import com.sgu.app.network.InMemoryTokenStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceViewModelTest {

    private val mainDispatcher = UnconfinedTestDispatcher()
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
        Dispatchers.resetMain()
    }

    private fun newVm(isOnline: () -> Boolean = { true }): Pair<FinanceViewModel, UserSessionStore> {
        val storage = InMemoryTokenStorage("tok-1", "ref-1")
        val client = CampusApiClient(tokenStorage = storage, baseUrl = server.url("/api/v1").toString(), isNetworkAvailable = isOnline)
        val store = UserSessionStore("dev-1")
        return FinanceViewModel(RemoteCampusSyncService(client, storage), store) to store
    }

    @Test
    fun createPaymentIntent_succeedsAndStoresIntent() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse().setResponseCode(200).setBody(
                    """{"data":{"id":"pi_123","client_secret":"sec_123","status":"requires_payment_method"}}"""
                )
        }
        val (vm, _) = newVm()
        val latch = CountDownLatch(1)
        var resultId: String? = null
        vm.createPaymentIntent("assess-1", 1500.0, "EGP") {
            resultId = it?.id
            latch.countDown()
        }
        assertTrue(latch.await(4, TimeUnit.SECONDS))
        assertEquals("pi_123", resultId)
        assertEquals("pi_123", vm.uiState.value.lastPaymentIntent?.id)
        assertFalse(vm.uiState.value.isBannerError)
    }

    @Test
    fun requestRefund_offline_setsErrorBannerAndReturnsFalse() {
        val (vm, _) = newVm(isOnline = { false })
        var ok = true
        vm.requestRefund("tx-1", 200.0, "Duplicate") { ok = it }
        assertFalse(ok)
        assertTrue(vm.uiState.value.isBannerError)
        assertNotNull(vm.uiState.value.bannerMessageEn)
    }

    @Test
    fun createPaymentIntent_staleGeneration_isDropped() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                entered.countDown()
                release.await(4, TimeUnit.SECONDS)
                return MockResponse().setResponseCode(200).setBody("""{"data":{"id":"pi_stale"}}""")
            }
        }
        val (vm, store) = newVm()
        val latch = CountDownLatch(1)
        var result: String? = "initial"
        vm.createPaymentIntent("assess-1", 100.0) {
            result = it?.id
            latch.countDown()
        }
        assertTrue(entered.await(3, TimeUnit.SECONDS))
        store.incrementGeneration()
        release.countDown()
        assertTrue(latch.await(4, TimeUnit.SECONDS))
        assertNull(result)
        assertNull(vm.uiState.value.lastPaymentIntent)
    }
}
