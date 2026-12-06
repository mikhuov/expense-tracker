package io.github.mikhuov.expenses.core.insights

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

private const val QUIP_FUNCTION = "quip"

internal class SupabaseInsightsApi(private val client: SupabaseClient) : InsightsApi {
    override suspend fun nextQuip(locale: AppLocale): ApiResult<Quip?> =
        try {
            val response = client.functions.invoke(QUIP_FUNCTION, buildJsonObject { put("locale", locale.code) })
            if (response.status == HttpStatusCode.NoContent) ApiResult.Success(null) else parse(response.bodyAsText())
        } catch (refusal: RestException) {
            ApiResult.Refused(refusal.error)
        } catch (_: HttpRequestTimeoutException) {
            ApiResult.Unavailable
        } catch (_: HttpRequestException) {
            ApiResult.Unavailable
        }

    private fun parse(body: String): ApiResult<Quip?> {
        val fields = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull()
        val id = fields?.get("id")?.jsonPrimitive?.content
        val text = fields?.get("text")?.jsonPrimitive?.content
        if (id == null || text == null) return ApiResult.Unavailable
        return ApiResult.Success(Quip(id = id, text = text))
    }
}
