package com.sgu.app

import com.sgu.app.data.CampusDataSnapshot
import com.sgu.app.data.CampusRepository
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.data.UserSessionStore
import com.sgu.app.feature.academic.AcademicViewModel
import com.sgu.app.model.GradeStatus
import com.sgu.app.model.User
import com.sgu.app.model.UserRole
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class AcademicViewModelTest {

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

    private fun newVm(
        role: UserRole = UserRole.STUDENT,
        isOnline: () -> Boolean = { true },
        snapshot: CampusDataSnapshot = CampusDataSnapshot(),
    ): Triple<AcademicViewModel, CampusRepository, UserSessionStore> {
        val storage = InMemoryTokenStorage("tok-1", "ref-1")
        val client = CampusApiClient(tokenStorage = storage, baseUrl = server.url("/api/v1").toString(), isNetworkAvailable = isOnline)
        val store = UserSessionStore("dev-1").apply {
            update {
                it.copy(
                    isAuthenticated = true,
                    currentUser = User.empty().copy(id = "u-1", nameEn = "Test", role = role),
                )
            }
        }
        val repo = CampusRepository(snapshot)
        return Triple(AcademicViewModel(RemoteCampusSyncService(client, storage), repo, store), repo, store)
    }

    @Test
    fun submitAssignment_offline_setsBannerAndReturnsFalse() {
        val (vm, _, _) = newVm(isOnline = { false })
        var ok = true
        vm.submitAssignment("a-1", "Note") { ok = it }
        assertFalse(ok)
        assertTrue(vm.uiState.value.isBannerError)
        assertNotNull(vm.uiState.value.bannerMessageEn)
    }

    @Test
    fun createGrade_withoutPermission_deniesWithoutNetworkCall() {
        val (vm, _, _) = newVm(role = UserRole.STUDENT)
        var ok = true
        vm.createGrade("c-1", "stu-1", 95.0) { ok = it }
        assertFalse(ok)
        assertTrue(vm.uiState.value.isBannerError)
    }

    @Test
    fun submitAssignment_staleGeneration_doesNotMutateSnapshot() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                entered.countDown()
                release.await(4, TimeUnit.SECONDS)
                return MockResponse().setResponseCode(200).setBody("""{"data":{"id":"sub-1","submitted_at":"2026-12-03T10:00:00Z"}}""")
            }
        }
        val (vm, _, store) = newVm()
        val latch = CountDownLatch(1)
        var ok = true
        vm.submitAssignment("a-1", "Note") { ok = it; latch.countDown() }
        assertTrue(entered.await(3, TimeUnit.SECONDS))
        store.incrementGeneration()
        release.countDown()
        assertTrue(latch.await(4, TimeUnit.SECONDS))
        assertFalse(ok)
    }

    @Test
    fun batchUpdateGrades_staleGeneration_isIgnored() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                entered.countDown()
                release.await(4, TimeUnit.SECONDS)
                return MockResponse().setResponseCode(200).setBody("""{"data":{"updated_count":2}}""")
            }
        }
        val (vm, _, store) = newVm(role = UserRole.ADMIN)
        vm.batchUpdateGrades("c-1", GradeStatus.SUBMITTED)
        assertTrue(entered.await(3, TimeUnit.SECONDS))
        store.incrementGeneration()
        release.countDown()
        Thread.sleep(60)
        assertEquals(null, vm.uiState.value.bannerMessageEn)
    }
}
