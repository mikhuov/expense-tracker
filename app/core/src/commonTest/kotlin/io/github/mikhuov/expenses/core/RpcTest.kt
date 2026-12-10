package io.github.mikhuov.expenses.core

import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.config.BackendConfig
import io.github.mikhuov.expenses.core.config.SupabaseBackend
import io.github.mikhuov.expenses.core.session.StoredSessionManager
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

private val config = BackendConfig("https://project.supabase.co", "sb_publishable_test")
private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

private fun refusal(code: String, details: String = "[]") =
    """{"code":"$code","message":"$code","details":${quoted(details)},"hint":null}"""

private fun quoted(text: String) = "\"" + text.replace("\"", "\\\"") + "\""

private fun liveSession(): UserSession = UserSession(
    accessToken = "access-1",
    refreshToken = "refresh-1",
    expiresIn = 3600,
    tokenType = "bearer",
    user = UserInfo(aud = "authenticated", id = "user-1", email = "person@example.com"),
    expiresAt = Clock.System.now() + 1.hours,
)

private suspend fun signedInStore(): MemorySessionStore =
    MemorySessionStore().also { StoredSessionManager(it).saveSession(liveSession()) }

private fun answeringRpc(status: HttpStatusCode, body: String): MockRequestHandler = { request ->
    if (request.url.encodedPath.startsWith("/rest/v1/rpc/")) respond(body, status, jsonHeaders)
    else respond("{}", HttpStatusCode.OK, jsonHeaders)
}

// supabase-kt registers its Android lifecycle observer on Dispatchers.Main, which plain JVM tests lack.
@OptIn(ExperimentalCoroutinesApi::class)
private fun parkMainDispatcher() = Dispatchers.setMain(StandardTestDispatcher())

@OptIn(ExperimentalCoroutinesApi::class)
class RpcTest {
    @AfterTest
    fun restoreMainDispatcher() = Dispatchers.resetMain()

    @Test
    fun anAnswerIsDecoded() = runTest {
        parkMainDispatcher()
        val backend = SupabaseBackend(config, signedInStore(), MockEngine(answeringRpc(HttpStatusCode.OK, """{"left_cents":140950}""")))

        val result = withContext(Dispatchers.Default) {
            backend.authProvider.restore()
            backend.rpc.call("get_month") { it.jsonObject.getValue("left_cents").jsonPrimitive.int }
        }

        assertEquals(ApiResult.Success(140950), result)
    }

    @Test
    fun aRefusalCarriesItsFieldErrors() = runTest {
        parkMainDispatcher()
        val details = """[{"field":"amount_cents","code":"too_large","params":{"max_cents":10000000}},{"field":"spent_on","code":"in_future","params":{}}]"""
        val backend = SupabaseBackend(config, signedInStore(), MockEngine(answeringRpc(HttpStatusCode.BadRequest, refusal("invalid", details))))

        val result = withContext(Dispatchers.Default) {
            backend.authProvider.restore()
            backend.rpc.call("add_expense") { }
        }

        val expected = ApiResult.Refused(
            "invalid",
            listOf(
                FieldError("amount_cents", "too_large", mapOf("max_cents" to "10000000")),
                FieldError("spent_on", "in_future"),
            ),
        )
        assertEquals(expected, result)
    }

    @Test
    fun anEndedSessionIsClearedSoTheAppSignsOut() = runTest {
        parkMainDispatcher()
        val store = signedInStore()
        val backend = SupabaseBackend(config, store, MockEngine(answeringRpc(HttpStatusCode.BadRequest, refusal("session_ended"))))

        val result = withContext(Dispatchers.Default) {
            backend.authProvider.restore()
            backend.rpc.call("get_month") { }
        }

        assertEquals(ApiResult.Refused("session_ended"), result)
        assertNull(store.stored)
    }

    @Test
    fun aRequestBeforeTheSessionIsReadyIsTemporary() = runTest {
        parkMainDispatcher()
        val backend = SupabaseBackend(config, signedInStore(), MockEngine(answeringRpc(HttpStatusCode.BadRequest, refusal("not_signed_in"))))

        val result = withContext(Dispatchers.Default) {
            backend.authProvider.restore()
            backend.rpc.call("get_month") { }
        }

        assertEquals(ApiResult.Unavailable, result)
    }

    @Test
    fun noConnectionIsUnavailable() = runTest {
        parkMainDispatcher()
        val backend = SupabaseBackend(config, signedInStore(), MockEngine { throw IOException("offline") })

        val result = withContext(Dispatchers.Default) {
            backend.authProvider.restore()
            backend.rpc.call("get_month") { }
        }

        assertEquals(ApiResult.Unavailable, result)
    }
}
