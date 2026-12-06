package com.sgu.app

import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.model.User
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.network.InMemoryAppPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class UserSessionStoreGenerationTest {

    private fun user(id: String) = User.empty().copy(id = id, nameEn = "User $id", role = UserRole.STUDENT)

    @Test
    fun persistCachedUser_rejectsStaleGeneration_afterLogoutAndAccountSwitch() {
        val store = UserSessionStore("dev")
        val prefs = InMemoryAppPreferences()
        val staleGen = store.currentGeneration()

        store.incrementGeneration() // logout of A
        store.persistCachedUser(prefs, user("B"), expectedGeneration = store.currentGeneration())
        // A's delayed write completes with the generation it captured at start
        store.persistCachedUser(prefs, user("A"), expectedGeneration = staleGen)

        assertEquals("B", store.loadCachedUser(prefs)?.id)
    }

    @Test
    fun persistCachedUser_withNull_clearsCache() {
        val store = UserSessionStore("dev")
        val prefs = InMemoryAppPreferences()
        store.persistCachedUser(prefs, user("A"))
        assertNotNull(store.loadCachedUser(prefs))
        store.persistCachedUser(prefs, null)
        assertNull(store.loadCachedUser(prefs))
    }

    @Test
    fun incrementGeneration_isReflectedInStateSnapshot() {
        val store = UserSessionStore("dev")
        val next = store.incrementGeneration()
        assertEquals(next, store.state.value.authGeneration)
        store.update { it.copy(isOffline = true) }
        assertEquals(next, store.state.value.authGeneration)
    }
}
