package io.github.mikhuov.expenses.core.api

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.postgrest
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonPrimitive

private const val SESSION_ENDED = "session_ended"
private const val POSTGREST_CODE_PREFIX = "PGRST"

// A request that went out before the session was ready: no user yet, or the publishable key's role.
private val TEMPORARY_CODES = setOf("not_signed_in", "42501")

// Wire types use Kotlin names; the backend's answers use snake_case keys.
@OptIn(ExperimentalSerializationApi::class)
internal val wireJson = Json {
    ignoreUnknownKeys = true
    namingStrategy = JsonNamingStrategy.SnakeCase
}

internal val noParameters = JsonObject(emptyMap())

/** Calls a database function and turns its answer, a refusal or a lost connection into an [ApiResult]. */
internal class Rpc(private val client: SupabaseClient) {
    suspend fun <T> call(
        function: String,
        parameters: JsonObject = noParameters,
        decode: (JsonElement) -> T,
    ): ApiResult<T> {
        val body = try {
            client.postgrest.rpc(function, parameters).data
        } catch (refusal: PostgrestRestException) {
            return refused(refusal)
        } catch (_: RestException) {
            return ApiResult.Unavailable
        } catch (_: HttpRequestTimeoutException) {
            return ApiResult.Unavailable
        } catch (_: HttpRequestException) {
            return ApiResult.Unavailable
        }
        return decoded(body, decode)
    }

    private fun <T> decoded(body: String, decode: (JsonElement) -> T): ApiResult<T> =
        try {
            ApiResult.Success(decode(parse(body)))
        } catch (_: IllegalArgumentException) {
            ApiResult.Unavailable
        }

    // Clearing an ended session signs the app out through the session's own "ended" signal.
    private suspend fun refused(refusal: PostgrestRestException): ApiResult<Nothing> {
        val code = refusal.code ?: return ApiResult.Unavailable
        if (code == SESSION_ENDED) client.auth.clearSession()
        if (code in TEMPORARY_CODES || code.startsWith(POSTGREST_CODE_PREFIX)) return ApiResult.Unavailable
        return ApiResult.Refused(code, fieldErrors(refusal.details))
    }
}

internal suspend inline fun <reified T> Rpc.read(function: String, parameters: JsonObject = noParameters): ApiResult<T> =
    call(function, parameters) { wireJson.decodeFromJsonElement<T>(it) }

internal suspend fun Rpc.write(function: String, parameters: JsonObject): ApiResult<Unit> =
    call(function, parameters) { }

/** For a function that creates something and answers with its new id. */
internal suspend fun Rpc.create(function: String, parameters: JsonObject): ApiResult<String> =
    call(function, parameters) { it.jsonPrimitive.content }

private fun parse(body: String): JsonElement = if (body.isBlank()) JsonNull else Json.parseToJsonElement(body)

// The backend sends the field errors as JSON text in "details".
private fun fieldErrors(details: JsonElement?): List<FieldError> {
    val text = (details as? JsonPrimitive)?.contentOrNull ?: return emptyList()
    val entries = runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonArray ?: return emptyList()
    return entries.mapNotNull { entry -> (entry as? JsonObject)?.let(::fieldError) }
}

private fun fieldError(entry: JsonObject): FieldError? {
    val code = (entry["code"] as? JsonPrimitive)?.contentOrNull ?: return null
    val field = (entry["field"] as? JsonPrimitive)?.contentOrNull
    val params = (entry["params"] as? JsonObject).orEmpty()
    return FieldError(field, code, params.mapValues { (_, value) -> (value as? JsonPrimitive)?.content.orEmpty() })
}
