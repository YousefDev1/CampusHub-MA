package com.sgu.app

import com.sgu.app.core.data.SessionLifecycleSignal
import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.model.Announcement
import com.sgu.app.core.model.AnnouncementScope
import com.sgu.app.core.model.User
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.network.InMemoryAppPreferences
import com.sgu.app.core.network.InMemoryTokenStorage
import com.sgu.app.core.network.SguApiClient
import com.sgu.app.features.auth.AuthViewModel
import com.sgu.app.navigation.SguRoute
import com.sgu.app.navigation.homeRouteForRole
import com.sgu.app.state.*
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
class SessionGenerationRaceTest {

    private val mainDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `stale generation snapshot write is rejected after logout`() {
        val prefs = InMemoryAppPreferences()
        val state = SguAppState(
            repository = SguRepository(),
            syncService = null,
            appPreferences = prefs,
        )

        val genBeforeLogout = state.authSessionGeneration.get()
        state.logout()
        assertNull(prefs.getCachedSnapshotJson())

        val staleSnapshot = SguDataSnapshot(
            announcements = listOf(
                Announcement(
                    id = "ann-1",
                    titleEn = "Stale",
                    titleAr = "قديم",
                    bodyEn = "Body",
                    bodyAr = "نص",
                    authorEn = "Admin",
                    authorAr = "إدارة",
                    authorRole = UserRole.ADMIN,
                    timestamp = "2026-12-03",
                    scope = AnnouncementScope.UNIVERSITY,
                )
            )
        )
        state.persistCachedSnapshot(staleSnapshot, expectedGeneration = genBeforeLogout)
        Thread.sleep(100)
        assertNull("Stale generation write must be rejected after logout", prefs.getCachedSnapshotJson())

        val currentGen = state.authSessionGeneration.get()
        state.persistCachedSnapshot(staleSnapshot, expectedGeneration = currentGen)
        val deadline = System.currentTimeMillis() + 2_000
        while (prefs.getCachedSnapshotJson() == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(15)
        }
        assertNotNull("Current generation write must succeed", prefs.getCachedSnapshotJson())
    }

    @Test
    fun `stale session lifecycle signal is ignored after generation advance`() {
        val prefs = InMemoryAppPreferences()
        val store = UserSessionStore("dev-1")
        val state = SguAppState(
            repository = SguRepository(),
            syncService = null,
            appPreferences = prefs,
            userSessionStore = store,
        )
        val staleGen = store.currentGeneration()
        val newGen = store.incrementGeneration()
        store.update {
            it.copy(
                isAuthenticated = true,
                currentUser = User.empty().copy(id = "user-B", nameEn = "User B", role = UserRole.STUDENT),
            )
        }
        state.updateDataSnapshot(updateUi = { s, snap -> s.copy(isAuthenticated = true, data = snap) }) { it }

        store.emitSignal(
            SessionLifecycleSignal.RequestLogout(
                allDevices = true,
                bannerEn = "Stale logout",
                bannerAr = "قديم",
                authGeneration = staleGen,
            )
        )
        Thread.sleep(80)

        assertEquals(newGen, state.authSessionGeneration.get())
        assertEquals("user-B", state.uiState.value.currentUser.id)
        assertTrue("Stale logout signal must be ignored", state.uiState.value.isAuthenticated)
    }

    @Test
    fun `AuthViewModel emits RefreshFullSnapshot navigateToHome true and SguAppState navigates to role home`() {
        val server = MockWebServer()
        server.start()
        try {
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.requestUrl?.encodedPath.orEmpty()
                    return when {
                        path.endsWith("/auth/login") -> MockResponse().setResponseCode(200).setBody(
                            """{"data":{"user":{"id":"u-ta","name":"Dr. Karim","email":"karim@sgu.edu.eg"},"access_token":"tok-k","refresh_token":"ref-k"}}"""
                        )
                        path.endsWith("/users/me") -> MockResponse().setResponseCode(200).setBody(
                            """{"data":{"id":"u-ta","name":"Dr. Karim","email":"karim@sgu.edu.eg","roles":[{"id":6,"slug":"instructor","name":"Instructor"}]}}"""
                        )
                        path.endsWith("/announcements") -> MockResponse().setResponseCode(200).setBody(
                            """{"data":[{"id":"ann-home","title":"Welcome TA","body":"Term started","scope":"university","status":"published"}]}"""
                        )
                        else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                    }
                }
            }

            val prefs = InMemoryAppPreferences()
            val store = UserSessionStore("dev-nav")
            val storage = InMemoryTokenStorage()
            val client = SguApiClient(storage, server.url("/api/v1").toString())
            val syncService = SguRemoteSyncService(client, storage)
            val repo = SguRepository()
            val appState = SguAppState(
                repository = repo,
                syncService = syncService,
                appPreferences = prefs,
                userSessionStore = store,
            )
            val authVm = AuthViewModel(
                syncService = syncService,
                snapshotStore = repo,
                appPreferences = prefs,
                userSessionStore = store,
            )

            assertEquals(SguRoute.Welcome, appState.uiState.value.currentRoute)
            assertTrue(authVm.loginWithCredentials("karim@sgu.edu.eg", "Secret123!"))

            val deadline = System.currentTimeMillis() + 5_000
            while (!appState.uiState.value.isAuthenticated && System.currentTimeMillis() < deadline) {
                Thread.sleep(15)
            }

            val ui = appState.uiState.value
            assertTrue(ui.isAuthenticated)
            assertEquals("u-ta", ui.currentUser.id)
            assertEquals(UserRole.TEACHING_ASSISTANT, ui.currentUser.role)
            assertEquals(homeRouteForRole(UserRole.TEACHING_ASSISTANT), ui.currentRoute)
            assertEquals(listOf(SguRoute.InstructorHome), ui.backStack)
            assertEquals(1, ui.data.announcements.size)
            assertEquals("ann-home", ui.data.announcements.first().id)
            assertNull(ui.authError)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `AuthViewModel cancels stale login when session generation advances in flight`() {
        val server = MockWebServer()
        server.start()
        val loginEntered = CountDownLatch(1)
        val releaseLogin = CountDownLatch(1)
        try {
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.requestUrl?.encodedPath.orEmpty()
                    return when {
                        path.endsWith("/auth/login") -> {
                            loginEntered.countDown()
                            releaseLogin.await(4, TimeUnit.SECONDS)
                            MockResponse().setResponseCode(200).setBody(
                                """{"data":{"user":{"id":"u-stale","name":"Stale User","email":"stale@sgu.edu.eg"},"access_token":"tok-stale","refresh_token":"ref-stale"}}"""
                            )
                        }
                        else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                    }
                }
            }

            val prefs = InMemoryAppPreferences()
            val store = UserSessionStore("dev-stale")
            val storage = InMemoryTokenStorage()
            val client = SguApiClient(storage, server.url("/api/v1").toString())
            val syncService = SguRemoteSyncService(client, storage)
            val repo = SguRepository()
            val appState = SguAppState(
                repository = repo,
                syncService = syncService,
                appPreferences = prefs,
                userSessionStore = store,
            )
            val authVm = AuthViewModel(
                syncService = syncService,
                snapshotStore = repo,
                appPreferences = prefs,
                userSessionStore = store,
            )

            var callbackInvoked = false
            assertTrue(authVm.loginWithCredentials("stale@sgu.edu.eg", "Secret123!") { callbackInvoked = true })
            assertTrue(loginEntered.await(3, TimeUnit.SECONDS))

            // Logout / generation advance occurs while the login request is in flight
            appState.logout()
            releaseLogin.countDown()
            Thread.sleep(150)

            assertFalse("Stale login callback must not fire after generation advance", callbackInvoked)
            assertFalse("Stale login must not authenticate UserSessionStore", store.state.value.isAuthenticated)
            assertFalse("Stale login must not authenticate SguAppState", appState.uiState.value.isAuthenticated)
            assertEquals(SguRoute.Welcome, appState.uiState.value.currentRoute)
            assertNull(prefs.getCachedUserJson())
        } finally {
            releaseLogin.countDown()
            server.shutdown()
        }
    }
}
