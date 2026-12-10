package io.github.mikhuov.expenses.core

import io.github.jan.supabase.auth.exception.NoSessionFoundException
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import io.github.mikhuov.expenses.core.session.StoredSessionManager
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

private val session = UserSession(
    accessToken = "access-1",
    refreshToken = "refresh-1",
    expiresIn = 3600,
    tokenType = "bearer",
    user = UserInfo(aud = "authenticated", id = "user-1", email = "person@example.com"),
)

class StoredSessionManagerTest {
    @Test
    fun aSavedSessionLoadsBackAfterARestart() = runTest {
        val store = MemorySessionStore()
        StoredSessionManager(store).saveSession(session)

        assertEquals(session, StoredSessionManager(store).loadSession())
    }

    @Test
    fun anEmptyStoreHasNoSession() = runTest {
        assertFailsWith<NoSessionFoundException> { StoredSessionManager(MemorySessionStore()).loadSession() }
    }

    @Test
    fun anUnreadableValueIsClearedAndTreatedAsNoSession() = runTest {
        val store = MemorySessionStore(stored = "not a session")

        assertFailsWith<NoSessionFoundException> { StoredSessionManager(store).loadSession() }
        assertNull(store.stored)
    }

    @Test
    fun deletingTheSessionClearsTheStore() = runTest {
        val store = MemorySessionStore()
        val manager = StoredSessionManager(store)
        manager.saveSession(session)

        manager.deleteSession()

        assertNull(store.stored)
    }
}
