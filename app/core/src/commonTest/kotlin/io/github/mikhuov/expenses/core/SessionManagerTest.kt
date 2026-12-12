package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.ErrorCodes
import io.github.mikhuov.expenses.core.session.FakeAuthProvider
import io.github.mikhuov.expenses.core.session.SessionManager
import io.github.mikhuov.expenses.core.session.SessionState
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private const val SETTLE_MS = 5_000L

class SessionManagerTest {
    @Test
    fun bootsToSignedOutWhenNobodyIsRemembered() = runTest {
        val session = SessionManager(FakeAuthProvider(), backgroundScope)
        assertEquals(SessionState.Booting, session.state.value)
        advanceTimeBy(SETTLE_MS)
        assertEquals(SessionState.SignedOut, session.state.value)
    }

    @Test
    fun signInOpensAnUnlockedSessionForThatUser() = runTest {
        val session = SessionManager(FakeAuthProvider(), backgroundScope)
        advanceTimeBy(SETTLE_MS)

        assertIs<ApiResult.Success<Unit>>(session.signIn("Person@Example.com", "secret1"))
        assertEquals(SessionState.SignedIn("fake-person@example.com", locked = false), session.state.value)
    }

    @Test
    fun aRefusedSignInLeavesTheUserSignedOut() = runTest {
        val session = SessionManager(FakeAuthProvider(), backgroundScope)
        advanceTimeBy(SETTLE_MS)

        val result = session.signIn("person@example.com", FakeAuthProvider.REFUSED_PASSWORD)
        assertEquals(ApiResult.Refused(ErrorCodes.INVALID_CREDENTIALS), result)
        assertEquals(SessionState.SignedOut, session.state.value)
    }

    @Test
    fun signOutEndsTheSession() = runTest {
        val session = SessionManager(FakeAuthProvider(), backgroundScope)
        advanceTimeBy(SETTLE_MS)
        session.signIn("person@example.com", "secret1")
        session.signOut()
        assertEquals(SessionState.SignedOut, session.state.value)
    }

    @Test
    fun aSessionTheBackendEndsSignsTheAppOut() = runTest {
        val provider = EndableAuthProvider()
        val session = SessionManager(provider, backgroundScope)
        advanceTimeBy(SETTLE_MS)
        session.signIn("person@example.com", "secret1")

        provider.endSession()
        runCurrent()

        assertEquals(SessionState.SignedOut, session.state.value)
    }
}
