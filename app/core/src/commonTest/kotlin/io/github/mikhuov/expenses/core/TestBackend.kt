package io.github.mikhuov.expenses.core

import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import io.github.mikhuov.expenses.core.config.BackendConfig
import io.github.mikhuov.expenses.core.config.SupabaseBackend
import io.github.mikhuov.expenses.core.session.StoredSessionManager
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

internal val testConfig = BackendConfig("https://project.supabase.co", "sb_publishable_test")
/** A password sign-in's answer whose access token lasts one second. */
internal const val SHORT_SESSION =
    """{"access_token":"access-2","refresh_token":"refresh-2","expires_in":1,"token_type":"bearer",
       "user":{"id":"user-1","aud":"authenticated","email":"person@example.com"}}"""

internal val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

internal fun liveSession(): UserSession = UserSession(
    accessToken = "access-1",
    refreshToken = "refresh-1",
    expiresIn = 3600,
    tokenType = "bearer",
    user = UserInfo(aud = "authenticated", id = "user-1", email = "person@example.com"),
    expiresAt = Clock.System.now() + 1.hours,
)

internal fun expiredSession(): UserSession = liveSession().copy(expiresAt = Clock.System.now() - 1.hours)

internal suspend fun signedInStore(): MemorySessionStore =
    MemorySessionStore().also { StoredSessionManager(it).saveSession(liveSession()) }

internal suspend fun signedInBackend(handler: MockRequestHandler): SupabaseBackend =
    SupabaseBackend(testConfig, signedInStore(), MockEngine(handler)).also { it.authProvider.restore() }

// supabase-kt registers its Android lifecycle observer on Dispatchers.Main, which plain JVM tests lack.
// Set after runTest starts, so runTest keeps its own scheduler and the parked observer never runs.
@OptIn(ExperimentalCoroutinesApi::class)
internal fun parkMainDispatcher() = Dispatchers.setMain(StandardTestDispatcher())
