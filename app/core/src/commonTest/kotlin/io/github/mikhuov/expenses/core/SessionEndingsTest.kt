package io.github.mikhuov.expenses.core

import io.github.jan.supabase.auth.status.SessionStatus
import io.github.mikhuov.expenses.core.session.sessionEndings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class SessionEndingsTest {
    @Test
    fun onlyASessionTheBackendClearedCountsAsEnded() = runTest {
        val statuses = MutableStateFlow<SessionStatus>(SessionStatus.Initializing)
        val endings = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { sessionEndings(statuses).toList(endings) }

        // Offline, supabase-kt gives up loading the stored session without clearing it.
        statuses.value = SessionStatus.NotAuthenticated(isSignOut = false)
        assertEquals(0, endings.size)

        statuses.value = SessionStatus.NotAuthenticated(isSignOut = true)
        assertEquals(1, endings.size)
    }
}
