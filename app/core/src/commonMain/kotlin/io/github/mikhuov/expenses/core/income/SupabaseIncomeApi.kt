package io.github.mikhuov.expenses.core.income

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.Rpc
import io.github.mikhuov.expenses.core.api.create
import io.github.mikhuov.expenses.core.api.read
import io.github.mikhuov.expenses.core.api.write
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class SupabaseIncomeApi(private val rpc: Rpc) : IncomeApi {
    override suspend fun sources(): ApiResult<IncomeSources> = rpc.read("get_income_sources")

    override suspend fun create(name: String, usualCents: Long): ApiResult<String> =
        rpc.create("create_income_source", buildJsonObject {
            put("name", name)
            put("usual_cents", usualCents)
        })

    override suspend fun update(sourceId: String, name: String, usualCents: Long): ApiResult<Unit> =
        rpc.write("update_income_source", buildJsonObject {
            put("source_id", sourceId)
            put("name", name)
            put("usual_cents", usualCents)
        })

    override suspend fun delete(sourceId: String): ApiResult<Unit> =
        rpc.write("delete_income_source", buildJsonObject { put("source_id", sourceId) })

    override suspend fun setMonthAmount(sourceId: String, month: String, amountCents: Long): ApiResult<Unit> =
        rpc.write("set_month_income", buildJsonObject {
            put("source_id", sourceId)
            put("month", month)
            put("amount_cents", amountCents)
        })

    override suspend fun clearMonthAmount(sourceId: String, month: String): ApiResult<Unit> =
        rpc.write("clear_month_income", buildJsonObject {
            put("source_id", sourceId)
            put("month", month)
        })
}
