package io.github.mikhuov.expenses.core.month

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.Rpc
import io.github.mikhuov.expenses.core.api.read
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class SupabaseMonthApi(private val rpc: Rpc) : MonthApi {
    override suspend fun month(month: String?): ApiResult<MonthView> =
        rpc.read("get_month", buildJsonObject { put("month", month) })
}
