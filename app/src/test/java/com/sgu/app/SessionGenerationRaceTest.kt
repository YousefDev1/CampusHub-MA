package com.sgu.app

import com.sgu.app.data.CampusDataSnapshot
import com.sgu.app.data.CampusRepository
import com.sgu.app.model.Announcement
import com.sgu.app.model.AnnouncementScope
import com.sgu.app.model.UserRole
import com.sgu.app.network.InMemoryAppPreferences
import com.sgu.app.state.CampusAppState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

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
        val state = CampusAppState(
            repository = CampusRepository(),
            syncService = null,
            appPreferences = prefs,
        )

        val genBeforeLogout = state.authSessionGeneration.get()
        state.logout()
        assertNull(prefs.getCachedSnapshotJson())

        val staleSnapshot = CampusDataSnapshot(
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
        val store = com.sgu.app.data.UserSessionStore("dev-1")
        val state = CampusAppState(
            repository = CampusRepository(),
            syncService = null,
            appPreferences = prefs,
            userSessionStore = store,
        )
        val staleGen = store.currentGeneration()
        val newGen = store.incrementGeneration()
        store.update {
            it.copy(
                isAuthenticated = true,
                currentUser = com.sgu.app.model.User.empty().copy(id = "user-B", nameEn = "User B", role = UserRole.STUDENT),
            )
        }
        state.updateDataSnapshot(updateUi = { s, snap -> s.copy(isAuthenticated = true, data = snap) }) { it }

        store.emitSignal(
            com.sgu.app.data.SessionLifecycleSignal.RequestLogout(
                allDevices = true,
                bannerEn = "Stale logout",
                bannerAr = "قديم",
                authGeneration = staleGen,
            )
        )
        Thread.sleep(80)

        org.junit.Assert.assertEquals(newGen, state.authSessionGeneration.get())
        org.junit.Assert.assertEquals("user-B", state.uiState.value.currentUser.id)
        org.junit.Assert.assertTrue("Stale logout signal must be ignored", state.uiState.value.isAuthenticated)
    }
}
