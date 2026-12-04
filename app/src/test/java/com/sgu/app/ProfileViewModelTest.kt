package com.sgu.app

import com.sgu.app.data.CampusDataSnapshot
import com.sgu.app.data.CampusRepository
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.data.SessionLifecycleSignal
import com.sgu.app.data.UserSessionStore
import com.sgu.app.feature.profile.PersonalDossierViewModel
import com.sgu.app.feature.profile.ProfileViewModel
import com.sgu.app.feature.profile.SecurityViewModel
import com.sgu.app.model.ActiveSession
import com.sgu.app.model.NotificationPreferences
import com.sgu.app.model.PrivacySettings
import com.sgu.app.model.User
import com.sgu.app.model.UserRole
import com.sgu.app.network.ApiResult
import com.sgu.app.network.CampusApiClient
import com.sgu.app.network.InMemoryAppPreferences
import com.sgu.app.network.InMemoryTokenStorage
import com.sgu.app.network.UpsertStudentPersonalDetailsRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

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

    private fun awaitCondition(timeoutMs: Long = 4_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(15)
        }
        assertTrue("Timed out waiting for condition", condition())
    }

    private fun sampleUser(avatarLocalPath: String? = null) = User(
        id = "u-1",
        nameEn = "Omar Ahmed",
        nameAr = "عمر أحمد",
        email = "omar@sgu.edu.eg",
        role = UserRole.STUDENT,
        universityId = "260001",
        facultyEn = "CS",
        facultyAr = "حاسبات",
        departmentEn = "SE",
        departmentAr = "هندسة برمجيات",
        avatarInitials = "OA",
        avatarLocalPath = avatarLocalPath,
        gpa = 3.85,
        completedCredits = 90,
        totalRequiredCredits = 132,
        isActive = true,
    )

    private fun newFixture(
        isNetworkAvailable: () -> Boolean = { true },
        initialSnapshot: CampusDataSnapshot = CampusDataSnapshot(),
        user: User = sampleUser(),
    ): Triple<ProfileViewModel, InMemoryAppPreferences, UserSessionStore> {
        val storage = InMemoryTokenStorage("tok-1", "ref-1")
        val client = CampusApiClient(
            tokenStorage = storage,
            baseUrl = server.url("/api/v1").toString(),
            isNetworkAvailable = isNetworkAvailable,
        )
        val sync = RemoteCampusSyncService(client, storage)
        val prefs = InMemoryAppPreferences()
        val sessionStore = UserSessionStore("dev-fixed-1")
        val repo = CampusRepository(initialSnapshot)
        val vm = ProfileViewModel(
            syncService = sync,
            snapshotStore = repo,
            appPreferences = prefs,
            userSessionStore = sessionStore,
        ).apply {
            bindInitialState(user)
        }
        return Triple(vm, prefs, sessionStore)
    }

    private fun newSecurityFixture(
        isNetworkAvailable: () -> Boolean = { true },
        initialSnapshot: CampusDataSnapshot = CampusDataSnapshot(),
        user: User = sampleUser(),
    ): Triple<SecurityViewModel, InMemoryAppPreferences, UserSessionStore> {
        val storage = InMemoryTokenStorage("tok-1", "ref-1")
        val client = CampusApiClient(tokenStorage = storage, baseUrl = server.url("/api/v1").toString(), isNetworkAvailable = isNetworkAvailable)
        val sync = RemoteCampusSyncService(client, storage)
        val prefs = InMemoryAppPreferences()
        val sessionStore = UserSessionStore("dev-fixed-1")
        val repo = CampusRepository(initialSnapshot)
        val vm = SecurityViewModel(sync, repo, prefs, sessionStore).apply { bindInitialState(user) }
        return Triple(vm, prefs, sessionStore)
    }

    private fun newDossierFixture(
        isNetworkAvailable: () -> Boolean = { true },
        user: User = sampleUser(),
    ): PersonalDossierViewModel {
        val storage = InMemoryTokenStorage("tok-1", "ref-1")
        val client = CampusApiClient(tokenStorage = storage, baseUrl = server.url("/api/v1").toString(), isNetworkAvailable = isNetworkAvailable)
        val sync = RemoteCampusSyncService(client, storage)
        val prefs = InMemoryAppPreferences()
        val sessionStore = UserSessionStore("dev-fixed-1")
        val repo = CampusRepository()
        return PersonalDossierViewModel(sync, repo, prefs, sessionStore).apply { bindInitialState(user) }
    }

    @Test
    fun `updateProfile succeeds, updates snapshot, sessionStore, and cachedUserJson`() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse().setResponseCode(200).setBody(
                    """{"data":{"id":"u-1","name":"Omar Updated","email":"omar@sgu.edu.eg","roles":[{"id":9,"slug":"student","name":"Student"}]}}"""
                )
        }

        val (vm, prefs, sessionStore) = newFixture(
            initialSnapshot = CampusDataSnapshot(users = listOf(sampleUser()))
        )
        val latch = CountDownLatch(1)
        var ok = false
        vm.updateProfile("Omar Updated", "عمر", "01000000000", "Bio", "نبذة") {
            ok = it
            latch.countDown()
        }

        assertTrue(latch.await(4, TimeUnit.SECONDS))
        assertTrue(ok)
        assertEquals("Omar Updated", vm.uiState.value.user.nameEn)
        assertEquals("Omar Updated", sessionStore.state.value.currentUser.nameEn)
        assertEquals(3.85, vm.uiState.value.user.gpa ?: 0.0, 0.01)
        assertNotNull(prefs.getCachedUserJson())
        assertFalse(vm.uiState.value.isSavingProfile)
        assertFalse(vm.uiState.value.isBannerError)
    }

    @Test
    fun `updateProfile failure sets error banner and offline preflight blocks call`() {
        val requestCount = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requestCount.incrementAndGet()
                return MockResponse().setResponseCode(422).setBody("""{"message":"Invalid phone"}""")
            }
        }

        val (vm, _, _) = newFixture()
        val latch = CountDownLatch(1)
        var ok = true
        vm.updateProfile("Omar", "عمر", "bad", "", "") {
            ok = it
            latch.countDown()
        }
        assertTrue(latch.await(4, TimeUnit.SECONDS))
        assertFalse(ok)
        assertTrue(vm.uiState.value.isBannerError)
        assertFalse(vm.uiState.value.isSavingProfile)

        val (offlineVm, _, _) = newFixture(isNetworkAvailable = { false })
        var offlineOk = true
        offlineVm.updateProfile("Omar", "", "", "", "") { offlineOk = it }
        assertFalse(offlineOk)
        assertTrue(offlineVm.uiState.value.isBannerError)
        assertEquals(1, requestCount.get())
    }

    @Test
    fun `updateProfileAvatar completes R2 upload, resolves URL, updates PATCH auth me, and deletes old file`() {
        val oldFile = tempFolder.newFile("old_avatar.jpg").apply { writeBytes(byteArrayOf(9, 9)) }
        val newFile = tempFolder.newFile("new_avatar.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val patchBody = AtomicReference<String>("")

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/media/upload-init") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"m-123","media_public_id":"m-123","upload_url":"${server.url("/r2/upload")}"}}"""
                    )
                    path.endsWith("/r2/upload") -> MockResponse().setResponseCode(200)
                    path.endsWith("/media/confirm") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"m-123","media_public_id":"m-123","url":"https://cdn.example/m-123.jpg"}}"""
                    )
                    path.contains("/media/m-123/download") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"download_url":"https://cdn.example/signed/m-123.jpg"}}"""
                    )
                    path.endsWith("/auth/me") && request.method == "PATCH" -> {
                        patchBody.set(request.body.readUtf8())
                        MockResponse().setResponseCode(200).setBody(
                            """{"data":{"id":"u-1","name":"Omar Ahmed","email":"omar@sgu.edu.eg","avatar_media_id":"m-123","roles":[{"id":9,"slug":"student","name":"Student"}]}}"""
                        )
                    }
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":{}}""")
                }
            }
        }

        val (vm, prefs, _) = newFixture(user = sampleUser(avatarLocalPath = oldFile.absolutePath))
        val latch = CountDownLatch(1)
        var ok = false
        vm.updateProfileAvatar(newFile.absolutePath, byteArrayOf(1, 2, 3), "new.jpg", "image/jpeg") {
            ok = it
            latch.countDown()
        }

        assertTrue(latch.await(5, TimeUnit.SECONDS))
        assertTrue(ok)
        assertTrue(patchBody.get().contains("m-123"))
        assertEquals("https://cdn.example/signed/m-123.jpg", vm.uiState.value.user.avatarUrl)
        assertEquals(newFile.absolutePath, vm.uiState.value.user.avatarLocalPath)
        assertFalse("Old avatar file must be deleted", oldFile.exists())
        assertTrue("New avatar file must remain", newFile.exists())
        assertNotNull(prefs.getCachedUserJson())
    }

    @Test
    fun `updateProfileAvatar cleans up new file when PATCH auth me fails`() {
        val oldFile = tempFolder.newFile("old_keep.jpg").apply { writeBytes(byteArrayOf(9, 9)) }
        val newFile = tempFolder.newFile("new_fail.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/media/upload-init") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"m-999","media_public_id":"m-999","upload_url":"${server.url("/r2/upload")}"}}"""
                    )
                    path.endsWith("/r2/upload") -> MockResponse().setResponseCode(200)
                    path.endsWith("/media/confirm") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"m-999","media_public_id":"m-999"}}"""
                    )
                    path.contains("/media/m-999/download") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"download_url":"https://cdn.example/m-999.jpg"}}"""
                    )
                    path.endsWith("/auth/me") && request.method == "PATCH" ->
                        MockResponse().setResponseCode(500).setBody("""{"message":"Server error"}""")
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":{}}""")
                }
            }
        }

        val (vm, _, _) = newFixture(user = sampleUser(avatarLocalPath = oldFile.absolutePath))
        val latch = CountDownLatch(1)
        var ok = true
        vm.updateProfileAvatar(newFile.absolutePath, byteArrayOf(1, 2, 3)) {
            ok = it
            latch.countDown()
        }

        assertTrue(latch.await(5, TimeUnit.SECONDS))
        assertFalse(ok)
        assertTrue(vm.uiState.value.isBannerError)
        assertFalse("Failed upload local file must be deleted", newFile.exists())
        assertTrue("Old avatar file must be preserved on failure", oldFile.exists())
    }

    @Test
    fun `changePassword handles relogin success, 2FA challenge, and wrong password`() {
        val loginMode = AtomicReference("ok")
        val loginCalls = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/auth/change-password") ->
                        if (loginMode.get() == "bad_pw") MockResponse().setResponseCode(422).setBody("""{"message":"Wrong password"}""")
                        else MockResponse().setResponseCode(200).setBody("""{"message":"Password updated"}""")
                    path.endsWith("/auth/login") -> {
                        loginCalls.incrementAndGet()
                        if (loginMode.get() == "2fa") {
                            MockResponse().setResponseCode(200).setBody("""{"data":{"two_factor_required":true,"challenge_token":"chk-77"}}""")
                        } else {
                            MockResponse().setResponseCode(200).setBody(
                                """{"data":{"user":{"id":"u-1","name":"Omar","email":"omar@sgu.edu.eg"},"access_token":"tok-new","refresh_token":"ref-new"}}"""
                            )
                        }
                    }
                    path.endsWith("/auth/me") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"u-1","name":"Omar","email":"omar@sgu.edu.eg","roles":[{"id":9,"slug":"student","name":"Student"}]}}"""
                    )
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val (vm, _, sessionStore) = newSecurityFixture()
        val signals = CopyOnWriteArrayList<SessionLifecycleSignal>()
        val collectJob = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined).launch {
            sessionStore.signals.collect { signals.add(it) }
        }

        // 1. Success + relogin
        val okLatch = CountDownLatch(1)
        var okResult = false
        vm.changePassword("OldPass1!", "NewPass1!") {
            okResult = it
            okLatch.countDown()
        }
        assertTrue(okLatch.await(5, TimeUnit.SECONDS))
        assertTrue(okResult)
        awaitCondition { signals.any { it is SessionLifecycleSignal.RefreshFullSnapshot } }

        // 2. 2FA required on relogin
        loginMode.set("2fa")
        val challengeRef = AtomicReference<String>("")
        val twoFaLatch = CountDownLatch(1)
        vm.changePassword("NewPass1!", "NewPass2!", onTwoFactorRequired = { challengeRef.set(it) }) {
            twoFaLatch.countDown()
        }
        assertTrue(twoFaLatch.await(5, TimeUnit.SECONDS))
        assertEquals("chk-77", challengeRef.get())
        awaitCondition { signals.any { it is SessionLifecycleSignal.RequireTwoFactorChallenge && it.challengeToken == "chk-77" } }

        // 3. Wrong current password must NOT trigger /auth/login
        val callsBefore = loginCalls.get()
        loginMode.set("bad_pw")
        val badLatch = CountDownLatch(1)
        var badOk = true
        vm.changePassword("Wrong!", "NewPass3!") {
            badOk = it
            badLatch.countDown()
        }
        assertTrue(badLatch.await(4, TimeUnit.SECONDS))
        assertFalse(badOk)
        assertTrue(vm.uiState.value.isBannerError)
        assertEquals(callsBefore, loginCalls.get())
        collectJob.cancel()
    }

    @Test
    fun `updateNotificationPreferences tracks committed partial state on failure`() {
        val bodies = CopyOnWriteArrayList<String>()
        val callCount = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                bodies.add(request.body.readUtf8())
                return if (callCount.incrementAndGet() == 1) {
                    MockResponse().setResponseCode(200).setBody("""{"data":{}}""")
                } else {
                    MockResponse().setResponseCode(500).setBody("""{"message":"Server error"}""")
                }
            }
        }

        val (vm, _, _) = newFixture()
        val updated = NotificationPreferences(
            academicUpdates = false, // 1st PUT -> succeeds
            gradePublished = false,  // 2nd PUT -> fails (500)
            quietHoursEnabled = true,
        )
        vm.updateNotificationPreferences(updated)

        awaitCondition { vm.uiState.value.isBannerError }
        assertEquals(2, bodies.size)
        assertTrue(bodies[0].contains("22:00:00"))
        assertFalse("1st succeeded PUT must remain committed", vm.uiState.value.notificationPreferences.academicUpdates)
        assertTrue("2nd failed PUT must retain previous value", vm.uiState.value.notificationPreferences.gradePublished)
    }

    @Test
    fun `updatePrivacySettings maps 6 snake_case keys and handles failure`() {
        val capturedBody = AtomicReference<String>("")
        val failMode = AtomicBoolean(false)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                capturedBody.set(request.body.readUtf8())
                return if (failMode.get()) MockResponse().setResponseCode(500).setBody("""{"message":"Error"}""")
                else MockResponse().setResponseCode(200).setBody("""{"data":{}}""")
            }
        }

        val (vm, _, _) = newFixture()
        vm.updatePrivacySettings(PrivacySettings(showEmail = false, showOnlineStatus = false))

        awaitCondition { !vm.uiState.value.privacySettings.showEmail }
        val body = capturedBody.get()
        assertTrue(body.contains("show_profile_to_students"))
        assertTrue(body.contains("show_email"))
        assertTrue(body.contains("show_phone"))
        assertTrue(body.contains("allow_direct_messages"))
        assertTrue(body.contains("show_online_status"))
        assertTrue(body.contains("share_academic_badges"))

        failMode.set(true)
        vm.updatePrivacySettings(PrivacySettings(showEmail = true))
        awaitCondition { vm.uiState.value.isBannerError }
        assertFalse("Failed privacy update must not overwrite state", vm.uiState.value.privacySettings.showEmail)
    }

    @Test
    fun `2FA setup, session revocation, personal details, and stale generation guard work`() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/auth/2fa/setup") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"secret":"SEC123","otpauth_url":"otpauth://totp/SGU"}}"""
                    )
                    path.endsWith("/auth/2fa/verify") -> MockResponse().setResponseCode(200).setBody("""{"data":{"two_factor_enabled":true}}""")
                    path.endsWith("/auth/2fa/disable") -> MockResponse().setResponseCode(200).setBody("""{"data":{"two_factor_enabled":false}}""")
                    path.endsWith("/devices/s-2") -> MockResponse().setResponseCode(404)
                    path.endsWith("/auth/sessions/s-2") -> MockResponse().setResponseCode(200).setBody("""{"data":{}}""")
                    path.endsWith("/me/personal-details") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"national_id":"29901010101010"}}"""
                    )
                    path.endsWith("/auth/me") && request.method == "PATCH" -> MockResponse()
                        .setResponseCode(200)
                        .setBodyDelay(250, TimeUnit.MILLISECONDS)
                        .setBody("""{"data":{"id":"u-1","name":"Stale Name","email":"omar@sgu.edu.eg","roles":[{"id":9,"slug":"student","name":"Student"}]}}""")
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":{}}""")
                }
            }
        }

        val sessions = listOf(
            ActiveSession("s-1", "Pixel", "Pixel", "Android", "Cairo", "القاهرة", "Now", "الآن", "1.1.1.1", true),
            ActiveSession("s-2", "Chrome", "Chrome", "Web", "Alex", "الإسكندرية", "Yesterday", "أمس", "2.2.2.2", false),
        )
        val (vm, _, sessionStore) = newFixture(initialSnapshot = CampusDataSnapshot(activeSessions = sessions))

        // 2FA setup -> confirm -> disable
        var setupSecret: String? = null
        val (secVm, _, _) = newSecurityFixture(initialSnapshot = CampusDataSnapshot(activeSessions = listOf(ActiveSession(id = "s-1", deviceNameEn = "Phone", deviceNameAr = "هاتف", osVersion = "Android", locationEn = "Cairo", locationAr = "القاهرة", lastActiveEn = "Now", lastActiveAr = "الآن", ipAddress = "1.1.1.1", isCurrent = true), ActiveSession(id = "s-2", deviceNameEn = "Web", deviceNameAr = "ويب", osVersion = "Chrome", locationEn = "Cairo", locationAr = "القاهرة", lastActiveEn = "Now", lastActiveAr = "الآن", ipAddress = "1.1.1.2", isCurrent = false))))
        val dosVm = newDossierFixture()
        secVm.initiateTwoFactorSetup { setupSecret = it?.secret }
        awaitCondition { setupSecret == "SEC123" }

        var confirmed = false
        secVm.confirmTwoFactorSetup("123456") { confirmed = it }
        awaitCondition { confirmed && secVm.uiState.value.user.twoFactorEnabled }

        var disabled = false
        secVm.disableTwoFactor("Pass123!") { disabled = it }
        awaitCondition { disabled && !secVm.uiState.value.user.twoFactorEnabled }

        // Revoke session with 404 fallback
        secVm.revokeSession("s-2")
        awaitCondition { secVm.uiState.value.activeSessions.size == 1 }

        // Personal details load & save
        var loadedId: String? = null
        dosVm.loadPersonalDetails { res -> loadedId = (res as? ApiResult.Success)?.data?.national_id }
        awaitCondition { loadedId == "29901010101010" }

        var savedOk = false
        dosVm.savePersonalDetails(UpsertStudentPersonalDetailsRequest(national_id = "29901010101010")) {
            savedOk = it is ApiResult.Success
        }
        awaitCondition { savedOk }

        // Stale generation guard on slow PATCH /auth/me
        val latch = CountDownLatch(1)
        var staleOk = true
        vm.updateProfile("Stale Name", "", "", "", "") {
            staleOk = it
            latch.countDown()
        }
        sessionStore.incrementGeneration()
        assertTrue(latch.await(4, TimeUnit.SECONDS))
        assertFalse(staleOk)
        assertFalse("Stale response must not overwrite current user", vm.uiState.value.user.nameEn == "Stale Name")
    }

    @Test
    fun revokeAllOtherSessions_whenNoCurrentSessionMarked_refusesSafely() {
        val calls = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                calls.incrementAndGet()
                return MockResponse().setResponseCode(200).setBody("{}")
            }
        }
        val fallbackSessions = listOf(
            ActiveSession(id = "s-1", deviceNameEn = "Phone", deviceNameAr = "هاتف", osVersion = "Android", locationEn = "Cairo", locationAr = "القاهرة", lastActiveEn = "Now", lastActiveAr = "الآن", ipAddress = "10.0.0.1", isCurrent = false),
            ActiveSession(id = "s-2", deviceNameEn = "Laptop", deviceNameAr = "حاسوب", osVersion = "Web", locationEn = "Cairo", locationAr = "القاهرة", lastActiveEn = "1h", lastActiveAr = "ساعة", ipAddress = "10.0.0.2", isCurrent = false),
        )
        val (vm, _, _) = newSecurityFixture(
            initialSnapshot = CampusDataSnapshot(activeSessions = fallbackSessions)
        )

        vm.revokeAllOtherSessions()
        Thread.sleep(60)

        assertEquals(0, calls.get())
        assertEquals(2, vm.uiState.value.activeSessions.size)
        assertTrue(vm.uiState.value.isBannerError)
        assertNotNull(vm.uiState.value.bannerMessageEn)
    }

    @Test
    fun offlineSecurityAndSessionActions_surfaceErrorBanner() {
        val (vm, _, _) = newSecurityFixture(isNetworkAvailable = { false })

        vm.initiateTwoFactorSetup()
        assertTrue(vm.uiState.value.isBannerError)
        assertNotNull(vm.uiState.value.bannerMessageEn)

        vm.clearBanner()
        vm.requestDataExport()
        assertTrue(vm.uiState.value.isBannerError)
        assertNotNull(vm.uiState.value.bannerMessageEn)

        vm.clearBanner()
        vm.revokeSession("s-1")
        assertTrue(vm.uiState.value.isBannerError)
        assertNotNull(vm.uiState.value.bannerMessageEn)
    }

    @Test
    fun loadPersonalDetails_onError_setsErrorAndClearsOnRetry() {
        val attempt = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return if (attempt.incrementAndGet() == 1) {
                    MockResponse().setResponseCode(500).setBody("""{"message":"Server error"}""")
                } else {
                    MockResponse().setResponseCode(200).setBody("""{"data":{"national_id":"29901011234567"}}""")
                }
            }
        }
        val vm = newDossierFixture()

        vm.loadPersonalDetails()
        awaitCondition { !vm.uiState.value.isLoadingPersonalDetails && vm.uiState.value.personalDetailsErrorEn != null }
        assertNotNull(vm.uiState.value.personalDetailsErrorEn)

        vm.loadPersonalDetails()
        awaitCondition { vm.uiState.value.personalDetails?.national_id == "29901011234567" }
        assertNull(vm.uiState.value.personalDetailsErrorEn)
    }

    @Test
    fun updateNotificationPreferences_partialFailure_preservesCommittedFields() {
        val count = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return if (count.incrementAndGet() == 1) {
                    MockResponse().setResponseCode(200).setBody("""{"data":{"ok":true}}""")
                } else {
                    MockResponse().setResponseCode(500).setBody("""{"message":"Rejected"}""")
                }
            }
        }
        val (vm, _, _) = newFixture()
        val initial = NotificationPreferences(academicUpdates = true, gradePublished = true)
        vm.bindInitialState(sampleUser(), notificationPreferences = initial)

        vm.updateNotificationPreferences(initial.copy(academicUpdates = false, gradePublished = false))
        awaitCondition { vm.uiState.value.isBannerError }

        assertFalse(vm.uiState.value.notificationPreferences.academicUpdates)
        assertTrue(vm.uiState.value.notificationPreferences.gradePublished)
    }

    @Test
    fun mapNotificationPreferences_mapsMessagesSocialAndEmailChannel() {
        val rows = listOf(
            com.sgu.app.network.NotificationPreferenceRowDto(channel = "push", category = "messages", is_enabled = false),
            com.sgu.app.network.NotificationPreferenceRowDto(channel = "push", category = "social", is_enabled = false),
            com.sgu.app.network.NotificationPreferenceRowDto(channel = "email", category = "digest", is_enabled = true),
        )
        val mapped = com.sgu.app.data.BackendMapper.mapNotificationPreferences(rows)
        assertFalse(mapped.chatMessages)
        assertFalse(mapped.socialActivity)
        assertTrue(mapped.emailDigest)
    }

    @Test
    fun mergeActiveSessions_identifiesCurrentDeviceFiltersInactiveAndEnrichesIp() {
        val devices = listOf(
            com.sgu.app.network.DeviceDto(
                public_id = "dev-other",
                device_uuid = "uuid-other",
                platform = "android",
                device_name = "Galaxy S24",
                is_active = true,
                last_seen_at = "2026-12-03T10:00:00Z",
            ),
            com.sgu.app.network.DeviceDto(
                public_id = "dev-inactive",
                device_uuid = "uuid-dead",
                platform = "ios",
                device_name = "Old iPhone",
                is_active = false,
            ),
            com.sgu.app.network.DeviceDto(
                public_id = "dev-current",
                device_uuid = "uuid-me",
                platform = "android",
                device_name = "RMX3195",
                is_active = true,
                last_seen_at = "2026-12-04T10:00:00Z",
            ),
        )
        val authSessions = listOf(
            com.sgu.app.network.AuthSessionDto(
                session_id = "auth-me",
                device_id = "uuid-me",
                ip_address = "197.50.10.2",
                last_active_at = "2026-12-04T11:00:00Z",
            ),
            com.sgu.app.network.AuthSessionDto(
                session_id = "auth-web",
                device_id = "web-chrome",
                ip_address = "41.45.2.9",
                device_name = "Chrome on Windows",
                os_version = "Windows",
                last_active_at = "2026-12-04T09:00:00Z",
            ),
        )

        val merged = com.sgu.app.data.BackendMapper.mergeActiveSessions(
            devices = devices,
            authSessions = authSessions,
            currentDeviceUuid = "uuid-me",
        )

        assertEquals(3, merged.size)
        assertEquals("dev-current", merged[0].id)
        assertTrue(merged[0].isCurrent)
        assertEquals("Android", merged[0].osVersion)
        assertEquals("197.50.10.2", merged[0].ipAddress)
        assertFalse(merged.any { it.id == "dev-inactive" })
        assertTrue(merged.any { it.id == "auth-web" && it.deviceNameEn == "Chrome on Windows" && it.osVersion == "Windows" })
    }

    @Test
    fun fetchSessionsOnly_mergesDevicesAndAuthSessionsWithFallback() = kotlinx.coroutines.runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val p = request.path.orEmpty()
                return when {
                    p.endsWith("/devices") -> MockResponse().setResponseCode(500).setBody("""{"message":"Unavailable"}""")
                    p.endsWith("/auth/sessions") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"session_id":"sess-1","device_id":"uuid-me","ip_address":"10.0.0.5","last_active_at":"2026-12-04T10:00:00Z"}]}"""
                    )
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":{}}""")
                }
            }
        }
        val storage = InMemoryTokenStorage("tok-1", "ref-1")
        val client = CampusApiClient(
            tokenStorage = storage,
            baseUrl = server.url("/api/v1").toString(),
        )
        val syncService = RemoteCampusSyncService(client, storage)

        val result = syncService.fetchSessionsOnly("uuid-me")
        assertTrue(result is ApiResult.Success)
        val sessions = (result as ApiResult.Success).data
        assertEquals(1, sessions.size)
        assertEquals("sess-1", sessions[0].id)
        assertTrue(sessions[0].isCurrent)
    }

    @Test
    fun revokeSession_on400Or404_fallsBackToAuthSessionsAndGuardsCurrentDevice() {
        val hitPaths = mutableListOf<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val p = request.path.orEmpty()
                hitPaths.add("${request.method} $p")
                return when {
                    p.contains("/devices/") -> MockResponse().setResponseCode(400).setBody("""{"message":"Not a device id"}""")
                    p.contains("/auth/sessions/auth-other") -> MockResponse().setResponseCode(200).setBody("""{"data":{}}""")
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":{}}""")
                }
            }
        }
        val initialSessions = listOf(
            ActiveSession("dev-current", "RMX3195", "RMX3195", "Android", "", "", "1.1.1.1", "Now", "الآن", true),
            ActiveSession("auth-other", "Chrome", "Chrome", "Web", "", "", "2.2.2.2", "Yesterday", "أمس", false),
        )
        val (secVm, _, _) = newSecurityFixture(initialSnapshot = CampusDataSnapshot(activeSessions = initialSessions))

        // Attempting to revoke current device must no-op without calling API
        secVm.revokeSession("dev-current")
        assertTrue(hitPaths.isEmpty())
        assertEquals(2, secVm.uiState.value.activeSessions.size)

        // Revoking auth-other triggers 400 on /devices/auth-other and falls back to /auth/sessions/auth-other
        secVm.revokeSession("auth-other")
        awaitCondition { secVm.uiState.value.activeSessions.size == 1 && !secVm.uiState.value.isMutatingSecurityOrAccount }
        assertTrue(hitPaths.any { it.contains("DELETE") && it.contains("/devices/auth-other") })
        assertTrue(hitPaths.any { it.contains("DELETE") && it.contains("/auth/sessions/auth-other") })
    }
}
