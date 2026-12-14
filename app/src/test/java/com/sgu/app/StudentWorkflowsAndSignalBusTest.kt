package com.sgu.app

import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.features.academic.AcademicViewModel
import com.sgu.app.features.chat.ChatViewModel
import com.sgu.app.features.social.CommunityViewModel
import com.sgu.app.features.library.LibraryViewModel
import com.sgu.app.features.profile.PersonalDossierViewModel
import com.sgu.app.features.services.ServicesViewModel
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.LibraryBook
import com.sgu.app.core.model.SocialPost
import com.sgu.app.core.model.User
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.network.InMemoryAppPreferences
import com.sgu.app.core.network.InMemoryTokenStorage
import com.sgu.app.core.network.SguApiClient
import com.sgu.app.state.SguAppState
import com.sgu.app.state.SguUiState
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
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class StudentWorkflowsAndSignalBusTest {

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

    private fun awaitCondition(timeoutMs: Long = 5_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(15)
        }
        assertTrue("Timed out waiting for async condition", condition())
    }

    private fun newStudentSessionStore(): UserSessionStore =
        UserSessionStore("dev-student-test").apply {
            update {
                it.copy(
                    isAuthenticated = true,
                    currentUser = User.empty().copy(
                        id = "u-stu-42",
                        nameEn = "Omar Hassan",
                        nameAr = "عمر حسن",
                        email = "omar@sgu.edu.eg",
                        role = UserRole.STUDENT,
                        institutionNumericId = "1",
                        studentNumericId = "42",
                    ),
                )
            }
        }

    private fun newSyncService(): SguRemoteSyncService {
        val storage = InMemoryTokenStorage("tok-student", "ref-student")
        val client = SguApiClient(tokenStorage = storage, baseUrl = server.url("/api/v1").toString())
        return SguRemoteSyncService(client, storage)
    }

    @Test
    fun featureViewModels_postBannerSignals_propagateToSguAppStateUiState() {
        val postBodies = CopyOnWriteArrayList<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    request.method == "POST" && path.endsWith("/community/posts") -> {
                        postBodies += request.body.readUtf8()
                        MockResponse().setResponseCode(201).setBody(
                            """{"data":{"id":"post-2","author_id":"u-stu-42","content":"Campus study meetup at 4 PM","visibility":"public","likes_count":0,"comments_count":0}}"""
                        )
                    }
                    request.method == "DELETE" && path.endsWith("/community/posts/post-1") ->
                        MockResponse().setResponseCode(200).setBody("{}")
                    request.method == "POST" && path.endsWith("/library/reservations") ->
                        MockResponse().setResponseCode(201).setBody("""{"data":{"id":"res-9","book_id":"book-1","status":"active"}}""")
                    request.method == "POST" && path.endsWith("/service-requests") ->
                        MockResponse().setResponseCode(201).setBody("""{"data":{"id":99,"title":"Transcript","status":"submitted"}}""")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val sessionStore = newStudentSessionStore()
        val syncService = newSyncService()
        val repo = SguRepository(
            SguDataSnapshot(
                institutionNumericId = "1",
                socialPosts = listOf(
                    SocialPost(
                        id = "post-1",
                        authorNameEn = "Omar Hassan",
                        authorNameAr = "عمر حسن",
                        authorRole = UserRole.STUDENT,
                        authorAvatarInitials = "OH",
                        contentEn = "Study notes",
                        contentAr = "ملخصات",
                        timestamp = "10:00",
                        likesCount = 1,
                        commentsCount = 0,
                        isLiked = false,
                        authorId = "u-stu-42",
                    )
                ),
                libraryBooks = listOf(
                    LibraryBook(
                        id = "book-1",
                        titleEn = "Clean Architecture",
                        titleAr = "العمارة النظيفة",
                        authorEn = "Robert Martin",
                        authorAr = "روبرت مارتن",
                        isbn = "9780134494166",
                        categoryEn = "Software",
                        categoryAr = "برمجيات",
                        isAvailable = true,
                        shelfLocation = "A-12",
                    )
                ),
            )
        )

        val appState = SguAppState(
            repository = repo,
            syncService = syncService,
            appPreferences = InMemoryAppPreferences(),
            userSessionStore = sessionStore,
        )
        val academicVm = AcademicViewModel(syncService, repo, sessionStore)
        val servicesVm = ServicesViewModel(syncService, repo, sessionStore)
        val communityVm = CommunityViewModel(syncService, repo, sessionStore)
        val libraryVm = LibraryViewModel(syncService, repo, sessionStore)

        // 1. AcademicViewModel validation error propagates through signal bus
        academicVm.submitAttendanceExcuse(attendanceRecordId = null, reason = "Medical")
        awaitCondition {
            appState.uiState.value.lastBannerMessageEn == "Select an attendance record before submitting an excuse."
        }
        assertTrue(appState.uiState.value.isBannerError)

        // 2. CommunityViewModel.createSocialPost sends text-only JSON without group_id or media_ids
        var postCreated = false
        communityVm.createSocialPost("Campus study meetup at 4 PM") { ok -> postCreated = ok }
        awaitCondition { postCreated && repo.current().socialPosts.any { it.id == "post-2" } }
        assertEquals(1, postBodies.size)
        val createPostJson = postBodies.first()
        assertTrue("Expected content in createSocialPost JSON: $createPostJson", createPostJson.contains("\"content\":\"Campus study meetup at 4 PM\""))
        assertFalse("createSocialPost must not send group_id: $createPostJson", createPostJson.contains("group_id"))
        assertFalse("createSocialPost must not send media_ids: $createPostJson", createPostJson.contains("media_ids"))
        assertEquals("Post shared with campus community.", appState.uiState.value.lastBannerMessageEn)
        assertFalse(appState.uiState.value.isBannerError)

        communityVm.deleteSocialPost("post-1")
        awaitCondition { repo.current().socialPosts.none { it.id == "post-1" } }
        assertEquals("Post deleted.", appState.uiState.value.lastBannerMessageEn)

        // 3. LibraryViewModel reserveBook propagates banner + updates book reservation
        libraryVm.reserveBook("book-1")
        awaitCondition { repo.current().libraryBooks.first().isReserved }
        assertEquals("""Reserved "Clean Architecture".""", appState.uiState.value.lastBannerMessageEn)

        // 4. ServicesViewModel submitServiceRequest propagates banner
        var createdId: String? = null
        servicesVm.submitServiceRequest("srv-1", "Official transcript needed") { created ->
            createdId = created?.id
        }
        awaitCondition { createdId != null }
        assertFalse(appState.uiState.value.isBannerError)
        assertNotNull(appState.uiState.value.lastBannerMessageEn)
    }

    @Test
    fun academicViewModel_loadCourseDetailsIfNeeded_loadsMaterialsAndScopedRoster() {
        val pathsRequested = CopyOnWriteArrayList<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                pathsRequested += "${request.method} $path"
                return when {
                    request.method == "GET" && path.endsWith("/courses/off-101/materials") ->
                        MockResponse().setResponseCode(200).setBody(
                            """{"data":[{"id":"mat-1","course_offering_id":"off-101","title":"Week 1 Slides","file_name":"week1.pdf","size_bytes":2048,"created_at":"2026-10-01T08:00:00Z"}]}"""
                        )
                    request.method == "GET" && path.endsWith("/offerings/off-101/roster") ->
                        MockResponse().setResponseCode(200).setBody(
                            """{"data":[{"student_id":101,"university_id":"2024001","name":"Salma Adel","name_ar":"سلمى عادل","email":"salma@sgu.edu.eg","enrollment_id":"enr-1"}]}"""
                        )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val sessionStore = newStudentSessionStore()
        val repo = SguRepository(
            SguDataSnapshot(
                courses = listOf(
                    Course(
                        id = "c-101",
                        code = "CS101",
                        nameEn = "Algorithms",
                        nameAr = "الخوارزميات",
                        credits = 3,
                        instructorEn = "Dr. Karim",
                        instructorAr = "د. كريم",
                        departmentEn = "CS",
                        departmentAr = "علوم الحاسب",
                        semesterEn = "Fall",
                        semesterAr = "الخريف",
                        enrolledCount = 1,
                        capacity = 40,
                        progress = 0.5f,
                        offeringId = "off-101",
                    )
                )
            )
        )
        val academicVm = AcademicViewModel(newSyncService(), repo, sessionStore)

        academicVm.loadCourseDetailsIfNeeded("c-101")

        awaitCondition {
            repo.current().courseMaterials.isNotEmpty() && repo.current().courseStudents.isNotEmpty()
        }
        assertTrue(pathsRequested.any { it.endsWith("/courses/off-101/materials") })
        assertTrue(pathsRequested.any { it.endsWith("/offerings/off-101/roster") })
        assertEquals("c-101", repo.current().courseMaterials.first().courseId)
        assertEquals("c-101", repo.current().courseStudents.first().courseId)
        assertEquals("Salma Adel", repo.current().courseStudents.first().nameEn)
    }

    @Test
    fun academicViewModel_submitAttendanceExcuse_postsToBackendAndEmitsBanner() {
        val capturedBodies = CopyOnWriteArrayList<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                if (request.method == "POST" && path.endsWith("/attendance/excuses")) {
                    capturedBodies += request.body.readUtf8()
                    return MockResponse().setResponseCode(200).setBody("{}")
                }
                return MockResponse().setResponseCode(404)
            }
        }

        val sessionStore = newStudentSessionStore()
        val syncService = newSyncService()
        val repo = SguRepository()
        val appState = SguAppState(
            repository = repo,
            syncService = syncService,
            appPreferences = InMemoryAppPreferences(),
            userSessionStore = sessionStore,
        )
        val academicVm = AcademicViewModel(syncService, repo, sessionStore)

        var done = false
        academicVm.submitAttendanceExcuse("att-77", "Medical clinic visit") { ok -> done = ok }

        awaitCondition { done }
        assertEquals(1, capturedBodies.size)
        assertTrue(capturedBodies.first().contains("att-77"))
        assertTrue(capturedBodies.first().contains("Medical clinic visit"))
        assertEquals("Attendance excuse submitted.", appState.uiState.value.lastBannerMessageEn)
    }

    @Test
    fun personalDossierViewModel_loadPersonalDetails_neverCallsForbiddenStudentDocumentsEndpoint() {
        val hitForbiddenDocuments = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                if (path.contains("/students/") && path.endsWith("/documents")) {
                    hitForbiddenDocuments.incrementAndGet()
                    return MockResponse().setResponseCode(403).setBody("""{"message":"Forbidden"}""")
                }
                if (request.method == "GET" && path.endsWith("/me/personal-details")) {
                    return MockResponse().setResponseCode(200).setBody(
                        """{"data":{"national_id":"29901011234567","nationality":"Egyptian","address_city":"New Salheya"}}"""
                    )
                }
                return MockResponse().setResponseCode(404)
            }
        }

        val sessionStore = newStudentSessionStore()
        val dossierVm = PersonalDossierViewModel(
            syncService = newSyncService(),
            snapshotStore = SguRepository(),
            appPreferences = InMemoryAppPreferences(),
            userSessionStore = sessionStore,
        )

        dossierVm.loadPersonalDetails()

        awaitCondition { dossierVm.uiState.value.personalDetails != null }
        assertEquals(0, hitForbiddenDocuments.get())
        assertEquals("29901011234567", dossierVm.uiState.value.personalDetails?.national_id)
    }

    @Test
    fun servicesViewModel_checkServerHealth_worksCorrectly() {
        val healthCallCount = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    request.method == "GET" && path.endsWith("/health") -> {
                        if (healthCallCount.getAndIncrement() == 0) {
                            MockResponse().setResponseCode(200).setBody("{}")
                        } else {
                            MockResponse().setResponseCode(503).setBody("{}")
                        }
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val sessionStore = newStudentSessionStore()
        val syncService = newSyncService()
        val repo = SguRepository()
        val servicesVm = ServicesViewModel(syncService, repo, sessionStore)

        var firstHealthy: Boolean? = null
        servicesVm.checkServerHealth { firstHealthy = it }
        awaitCondition { firstHealthy != null }
        assertEquals(true, firstHealthy)

        var secondHealthy: Boolean? = null
        servicesVm.checkServerHealth { secondHealthy = it }
        awaitCondition { secondHealthy != null }
        assertEquals(false, secondHealthy)
    }

    @Test
    fun sguUiState_andViewModels_trackEmptyLoadingAndCleanUpState() {
        assertTrue(SguUiState(isLoading = true).isInitialOrRouteLoading)
        assertTrue(SguUiState(isRestoringSession = true).isInitialOrRouteLoading)
        assertTrue(SguUiState(isSyncing = true, isOffline = false).isInitialOrRouteLoading)
        assertFalse(SguUiState(isSyncing = true, isOffline = true).isInitialOrRouteLoading)

        val requestStarted = CountDownLatch(1)
        val allowResponse = CountDownLatch(1)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requestStarted.countDown()
                allowResponse.await(5, TimeUnit.SECONDS)
                return MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
            }
        }

        val sessionStore = newStudentSessionStore()
        val syncService = newSyncService()
        val repo = SguRepository(
            SguDataSnapshot(
                courses = listOf(
                    Course(
                        id = "c-101",
                        offeringId = "off-101",
                        code = "CS101",
                        nameEn = "Intro CS",
                        nameAr = "مقدمة حاسبات",
                        instructorEn = "Dr. Samy",
                        instructorAr = "د. سامي",
                        departmentEn = "CS",
                        departmentAr = "علوم الحاسب",
                        semesterEn = "Fall",
                        semesterAr = "الخريف",
                        credits = 3,
                        enrolledCount = 30,
                        capacity = 50,
                        progress = 0.4f,
                    )
                )
            )
        )
        val academicVm = AcademicViewModel(syncService, repo, sessionStore)
        val chatVm = ChatViewModel(syncService, repo, sessionStore)

        academicVm.loadCourseDetailsIfNeeded("c-101")
        chatVm.loadConversationMessages("conv-1", silent = false)

        assertTrue(requestStarted.await(5, TimeUnit.SECONDS))
        awaitCondition {
            "c-101" in academicVm.uiState.value.loadingCourseDetailIds &&
                "conv-1" in chatVm.uiState.value.loadingConversationIds
        }

        allowResponse.countDown()
        awaitCondition {
            academicVm.uiState.value.loadingCourseDetailIds.isEmpty() &&
                chatVm.uiState.value.loadingConversationIds.isEmpty()
        }
    }
}
