package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.config.SupabaseBackend
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val TOKEN_LIFETIME_MS = 1_000L

private fun refusal(code: String, details: String = "[]") =
    """{"code":"$code","message":"$code","details":${quoted(details)},"hint":null}"""

private fun quoted(text: String) = "\"" + text.replace("\"", "\\\"") + "\""

private fun answeringRpc(status: HttpStatusCode, body: String): MockRequestHandler = { request ->
    if (request.url.encodedPath.startsWith("/rest/v1/rpc/")) respond(body, status, jsonHeaders)
    else respond("{}", HttpStatusCode.OK, jsonHeaders)
}

@OptIn(ExperimentalCoroutinesApi::class)
class RpcTest {
    @AfterTest
    fun restoreMainDispatcher() = Dispatchers.resetMain()

    @Test
    fun anAnswerIsDecoded() = runTest {
        parkMainDispatcher()
        val backend = SupabaseBackend(testConfig, signedInStore(), MockEngine(answeringRpc(HttpStatusCode.OK, """{"left_cents":140950}""")))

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
        val backend = SupabaseBackend(testConfig, signedInStore(), MockEngine(answeringRpc(HttpStatusCode.BadRequest, refusal("invalid", details))))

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
        val backend = SupabaseBackend(testConfig, store, MockEngine(answeringRpc(HttpStatusCode.BadRequest, refusal("session_ended"))))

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
        val backend = SupabaseBackend(testConfig, signedInStore(), MockEngine(answeringRpc(HttpStatusCode.BadRequest, refusal("not_signed_in"))))

        val result = withContext(Dispatchers.Default) {
            backend.authProvider.restore()
            backend.rpc.call("get_month") { }
        }

        assertEquals(ApiResult.Unavailable, result)
    }

    // A phone that slept through its token's expiry: the background refresh failed while the token was still
    // valid, so the session still counts as signed in. supabase-kt then refreshes before the request and, when
    // that fails too, throws its own exception.
    @Test
    fun anExpiredTokenThatCannotBeRefreshedIsUnavailable() = runTest {
        parkMainDispatcher()
        val backend = SupabaseBackend(testConfig, MemorySessionStore(), MockEngine { request ->
            val isPasswordSignIn = request.url.parameters["grant_type"] == "password"
            if (!isPasswordSignIn) throw IOException("offline")
            respond(SHORT_SESSION, HttpStatusCode.OK, jsonHeaders)
        })

        val result = withContext(Dispatchers.Default) {
            backend.authProvider.signIn("person@example.com", "secret1")
            delay(TOKEN_LIFETIME_MS + 500)
            backend.rpc.call("get_month") { }
        }

        assertEquals(ApiResult.Unavailable, result)
    }

    @Test
    fun noConnectionIsUnavailable() = runTest {
        parkMainDispatcher()
        val backend = SupabaseBackend(testConfig, signedInStore(), MockEngine { throw IOException("offline") })

        val result = withContext(Dispatchers.Default) {
            backend.authProvider.restore()
            backend.rpc.call("get_month") { }
        }

        assertEquals(ApiResult.Unavailable, result)
    }
}
