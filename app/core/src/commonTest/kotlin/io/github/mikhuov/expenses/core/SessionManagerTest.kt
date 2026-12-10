package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.session.SessionManager
import io.github.mikhuov.expenses.core.session.SessionState
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val SETTLE_MS = 5_000L

class SessionManagerTest {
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
