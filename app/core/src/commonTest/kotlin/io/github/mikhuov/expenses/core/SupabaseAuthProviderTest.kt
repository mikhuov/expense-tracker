package io.github.mikhuov.expenses.core

import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import io.github.mikhuov.expenses.core.config.BackendConfig
import io.github.mikhuov.expenses.core.config.SupabaseBackend
import io.github.mikhuov.expenses.core.session.AuthUser
import io.github.mikhuov.expenses.core.session.StoredSessionManager
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.io.IOException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val config = BackendConfig("https://project.supabase.co", "sb_publishable_test")
private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
private const val REFUSED_REFRESH =
    """{"error":"invalid_grant","error_description":"Invalid Refresh Token: Refresh Token Not Found","error_code":"refresh_token_not_found"}"""
private const val SHORT_SESSION =
    """{"access_token":"access-2","refresh_token":"refresh-2","expires_in":1,"token_type":"bearer",
       "user":{"id":"user-1","aud":"authenticated","email":"person@example.com"}}"""

private fun expiredSession(): UserSession = UserSession(
    accessToken = "access-1",
    refreshToken = "refresh-1",
    expiresIn = 3600,
    tokenType = "bearer",
    user = UserInfo(aud = "authenticated", id = "user-1", email = "person@example.com"),
    expiresAt = Clock.System.now() - 1.hours,
)

private suspend fun storeHolding(session: UserSession): MemorySessionStore =
    MemorySessionStore().also { StoredSessionManager(it).saveSession(session) }

private fun backendAnswering(store: MemorySessionStore, handler: MockRequestHandler) =
    SupabaseBackend(config, store, MockEngine(handler))

private fun Instant.isPast() = this < Clock.System.now()

// supabase-kt registers its Android lifecycle observer on Dispatchers.Main, which plain JVM tests lack.
// Set after runTest starts, so runTest keeps its own scheduler and the parked observer never runs.
@OptIn(ExperimentalCoroutinesApi::class)
private fun parkMainDispatcher() = Dispatchers.setMain(StandardTestDispatcher())

@OptIn(ExperimentalCoroutinesApi::class)
class SupabaseAuthProviderTest {
    @AfterTest
    fun restoreMainDispatcher() = Dispatchers.resetMain()

    @Test
    fun anOfflineStartKeepsTheStoredUserSignedIn() = runTest {
        parkMainDispatcher()
        val session = expiredSession()
        check(session.expiresAt.isPast())
        val backend = backendAnswering(storeHolding(session)) { throw IOException("offline") }

        val user = withContext(Dispatchers.Default) { backend.authProvider.restore() }

        assertEquals(AuthUser(id = "user-1", email = "person@example.com"), user)
    }

    @Test
    fun aStartWhoseRefreshIsRefusedSignsOut() = runTest {
        parkMainDispatcher()
        val store = storeHolding(expiredSession())
        val backend = backendAnswering(store) { respond(REFUSED_REFRESH, HttpStatusCode.BadRequest, jsonHeaders) }

        val user = withContext(Dispatchers.Default) { backend.authProvider.restore() }

        assertNull(user)
        assertNull(store.stored)
    }

    @Test
    fun aRefreshRefusedWhileSignedInEndsTheSession() = runTest {
        parkMainDispatcher()
        val backend = backendAnswering(MemorySessionStore()) { request ->
            val isPasswordSignIn = request.url.parameters["grant_type"] == "password"
            if (isPasswordSignIn) respond(SHORT_SESSION, HttpStatusCode.OK, jsonHeaders)
            else respond(REFUSED_REFRESH, HttpStatusCode.BadRequest, jsonHeaders)
        }

        withContext(Dispatchers.Default) {
            withTimeout(10.seconds) {
                backend.authProvider.signIn("person@example.com", "secret1")
                backend.authProvider.sessionEnded.first()
            }
        }
    }
}
