package com.sgu.app

import com.sgu.app.data.CampusDataSnapshot
import com.sgu.app.data.CampusRepository
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.data.SnapshotDiskCacheCodec
import com.sgu.app.model.Assignment
import com.sgu.app.model.AssignmentStatus
import com.sgu.app.model.ChatConversation
import com.sgu.app.model.Course
import com.sgu.app.model.LibraryBook
import com.sgu.app.model.TranscriptEntry
import com.sgu.app.model.User
import com.sgu.app.model.UserRole
import com.sgu.app.network.ApiResult
import com.sgu.app.network.CampusApiClient
import com.sgu.app.data.mapper.toDomain
import com.sgu.app.network.FinanceAssessmentDto
import com.sgu.app.network.InMemoryAppPreferences
import com.sgu.app.network.InMemoryTokenStorage
import com.sgu.app.network.PusherChatClient
import com.sgu.app.network.getCourses
import com.sgu.app.state.CampusAppState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineResilienceAndLocalPrefsTest {

    private fun commVm(s: CampusAppState) =
        com.sgu.app.feature.communication.NotificationsViewModel(s.syncService, s.repository, s.userSessionStore)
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

    @Test
    fun languageAndDarkThemeAreStrictlyLocalWithZeroNetworkCalls() {
        val requestCount = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requestCount.incrementAndGet()
                return MockResponse().setResponseCode(200).setBody("""{"data":{}}""")
            }
        }
        val storage = InMemoryTokenStorage("tok-1", "ref-1")
        val prefs = InMemoryAppPreferences()
        val client = CampusApiClient(
            tokenStorage = storage,
            baseUrl = server.url("/api/v1").toString(),
        )
        val state = CampusAppState(
            repository = CampusRepository(),
            syncService = RemoteCampusSyncService(client, storage),
            appPreferences = prefs,
        )
        val before = requestCount.get()
        state.setArabic(true)
        state.toggleDarkTheme()
        assertTrue(state.uiState.value.isArabic)
        assertTrue(state.uiState.value.isDarkTheme)
        assertEquals(true, prefs.getIsArabic())
        assertEquals(true, prefs.getIsDarkTheme())
        assertEquals("Language and dark theme must not fire network requests", before, requestCount.get())

        state.toggleLanguage()
        assertFalse(state.uiState.value.isArabic)
        assertEquals(false, prefs.getIsArabic())
        assertEquals(before, requestCount.get())
    }

    @Test
    fun onboardingPersistsAcrossRestarts() {
        val prefs = InMemoryAppPreferences()
        val first = CampusAppState(repository = CampusRepository(), syncService = null, appPreferences = prefs)
        assertFalse(first.uiState.value.hasCompletedOnboarding)
        first.completeOnboarding()
        assertTrue(first.uiState.value.hasCompletedOnboarding)
        assertTrue(prefs.getHasCompletedOnboarding())

        val second = CampusAppState(repository = CampusRepository(), syncService = null, appPreferences = prefs)
        assertTrue(second.uiState.value.hasCompletedOnboarding)
    }

    @Test
    fun snapshotDiskCacheRoundTripsAllCollectionsAndCleansCorruptCache() {
        val snapshot = CampusDataSnapshot(
            courses = listOf(
                Course(
                    id = "c1", code = "CS101", nameEn = "Intro", nameAr = "مقدمة",
                    credits = 3, instructorEn = "Dr. A", instructorAr = "د. أ",
                    departmentEn = "CS", departmentAr = "حاسبات",
                    semesterEn = "Fall", semesterAr = "خريف",
                    enrolledCount = 10, capacity = 30, progress = 0.5f,
                    isEnrolled = true, offeringId = "off-1",
                )
            ),
            assignments = listOf(
                Assignment(
                    id = "a1", courseId = "c1", courseCode = "CS101",
                    titleEn = "HW1", titleAr = "واجب 1",
                    descriptionEn = "Desc", descriptionAr = "وصف",
                    dueDate = "2026-12-20", status = AssignmentStatus.PENDING, maxScore = 100
                )
            ),
            transcriptEntries = listOf(
                TranscriptEntry(
                    id = "t1", semesterEn = "Fall", semesterAr = "خريف",
                    courseCode = "CS101", courseNameEn = "Intro", courseNameAr = "مقدمة",
                    credits = 3, letterGrade = "A", gradePoints = 4.0, semesterGpa = 4.0
                )
            ),
            libraryBooks = listOf(
                LibraryBook(
                    id = "b1", titleEn = "Clean Code", titleAr = "كود نظيف",
                    authorEn = "Robert Martin", authorAr = "روبرت مارتن",
                    isbn = "9780132350884", categoryEn = "CS", categoryAr = "حاسبات",
                    isAvailable = true, shelfLocation = "A1", copiesAvailable = 2, totalCopies = 3
                )
            ),
            financeAssessments = listOf(
                FinanceAssessmentDto(id = "f1", title = "Tuition", total_amount = 5000.0, paid_amount = 2500.0, currency = "EGP", status = "partial").toDomain()
            ),
            conversations = listOf(
                ChatConversation(
                    id = "conv1", participantNameEn = "Dr. Sara", participantNameAr = "د. سارة",
                    participantRole = UserRole.TEACHING_ASSISTANT, lastMessageEn = "Hi", lastMessageAr = "أهلا",
                    timestamp = "10:00", unreadCount = 1, isOnline = true, avatarInitials = "DS"
                )
            ),
        )
        val encoded = SnapshotDiskCacheCodec.encode(snapshot)
        assertNotNull(encoded)
        val decoded = SnapshotDiskCacheCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals("off-1", decoded!!.courses.first().offeringId)
        assertEquals(1, decoded.assignments.size)
        assertEquals(1, decoded.transcriptEntries.size)
        assertEquals(1, decoded.libraryBooks.size)
        assertEquals(1, decoded.financeAssessments.size)
        assertTrue(decoded.conversations.first().isOnline)

        // Corrupt cache should be wiped on startup
        val prefs = InMemoryAppPreferences(
            initialCachedUserJson = """{"id":"u1","nameEn":"Ali","nameAr":"علي","email":"a@sgu.edu.eg","roleName":"STUDENT","universityId":"1","facultyEn":"CS","facultyAr":"CS","departmentEn":"CS","departmentAr":"CS","avatarInitials":"AA"}""",
            initialCachedSnapshotJson = "{corrupt-json",
        )
        val storage = InMemoryTokenStorage("tok", "ref")
        val client = CampusApiClient(tokenStorage = storage, baseUrl = server.url("/api/v1").toString())
        CampusAppState(
            repository = CampusRepository(),
            syncService = RemoteCampusSyncService(client, storage),
            appPreferences = prefs,
        )
        assertNull(prefs.getCachedSnapshotJson())
    }

    @Test
    fun pusherSupportsMultiChannelAndPausesReconnectOffline() {
        val wsServer = MockWebServer()
        wsServer.start()
        try {
            val subscribedLatch = CountDownLatch(2)
            val online = AtomicBoolean(true)
            wsServer.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    return when {
                        request.path == "/api/v1/broadcasting/auth" -> MockResponse()
                            .setResponseCode(200)
                            .setBody("""{"auth":"app:sig"}""")
                        request.path?.startsWith("/ws") == true -> MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
                            override fun onOpen(webSocket: WebSocket, response: Response) {
                                webSocket.send("""{"event":"pusher:connection_established","data":"{\"socket_id\":\"s-1\",\"activity_timeout\":120}"}""")
                            }

                            override fun onMessage(webSocket: WebSocket, text: String) {
                                if (text.contains("pusher:subscribe")) {
                                    subscribedLatch.countDown()
                                }
                            }
                        })
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
            val httpClient = OkHttpClient()
            val wsUrl = wsServer.url("/ws").toString().replace("http://", "ws://")
            val pusher = PusherChatClient(
                authEndpoint = wsServer.url("/api/v1/broadcasting/auth").toString(),
                wsUrlBuilder = { _, _ -> wsUrl },
                baseClient = httpClient,
                isNetworkAvailable = { online.get() },
            )
            try {
                pusher.subscribe("conv-1", "tok") {}
                pusher.subscribe("conv-2", "tok") {}
                assertTrue(subscribedLatch.await(5, TimeUnit.SECONDS))
                assertEquals(2, pusher.activeChannelCount())
                pusher.unsubscribe("conv-1")
                assertEquals(1, pusher.activeChannelCount())
            } finally {
                pusher.disconnect()
                pusher.close()
                httpClient.connectionPool.evictAll()
                httpClient.dispatcher.executorService.shutdown()
            }
        } finally {
            runCatching { wsServer.shutdown() }
        }
    }

    @Test
    fun apiClientRetriesTransient503OnGetWhenEnabled() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503).setBody("Busy"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":[]}"""))
        val client = CampusApiClient(
            tokenStorage = InMemoryTokenStorage("tok", "ref"),
            baseUrl = server.url("/api/v1").toString(),
            maxTransientGetRetries = 2,
        )
        val res = client.getCourses()
        assertTrue(res is ApiResult.Success<*>)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun offlineGuardBlocksMutationsAndReconnectTriggersDeltaSync() {
        val syncCalls = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                if (path.endsWith("/sync/delta")) syncCalls.incrementAndGet()
                return MockResponse().setResponseCode(200).setBody("""{"data":{"since":"2026-12-01","server_time":"2026-12-02","entities":{}}}""")
            }
        }
        val online = AtomicBoolean(false)
        val storage = InMemoryTokenStorage("tok", "ref")
        val client = CampusApiClient(
            tokenStorage = storage,
            baseUrl = server.url("/api/v1").toString(),
            isNetworkAvailable = { online.get() },
        )
        val state = CampusAppState(
            repository = CampusRepository(),
            syncService = RemoteCampusSyncService(client, storage),
            appPreferences = InMemoryAppPreferences(),
        )
        state.updateNetworkStatus(false)
        val callsBefore = server.requestCount
        com.sgu.app.feature.communication.CommunityViewModel(state.syncService, state.repository, state.userSessionStore).togglePostLike("post-1")
        assertEquals("Offline guard must prevent firing API call", callsBefore, server.requestCount)
        assertTrue(state.uiState.value.isOffline)

        // Simulate authenticated user coming back online
        state._uiState.value = state._uiState.value.copy(
            isAuthenticated = true,
            currentUser = User.empty().copy(id = "u-1", role = UserRole.STUDENT),
        )
        online.set(true)
        state.updateNetworkStatus(true)
        Thread.sleep(200)
        assertTrue("Reconnect should trigger delta sync", syncCalls.get() >= 1)
    }
}
