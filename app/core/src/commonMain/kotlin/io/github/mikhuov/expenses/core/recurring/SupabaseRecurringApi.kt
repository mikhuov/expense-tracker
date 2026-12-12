package io.github.mikhuov.expenses.core.recurring

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.Rpc
import io.github.mikhuov.expenses.core.api.create
import io.github.mikhuov.expenses.core.api.read
import io.github.mikhuov.expenses.core.api.write
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class SupabaseRecurringApi(private val rpc: Rpc) : RecurringApi {
    override suspend fun recurring(): ApiResult<RecurringOverview> = rpc.read("get_recurring")

    override suspend fun create(item: RecurringInput): ApiResult<String> =
        rpc.create("create_recurring", buildJsonObject { putFields(item) })

    override suspend fun update(id: String, item: RecurringInput): ApiResult<Unit> =
        rpc.write("update_recurring", buildJsonObject {
            put("recurring_id", id)
            putFields(item)
        })

    override suspend fun delete(id: String): ApiResult<Unit> =
        rpc.write("delete_recurring", buildJsonObject { put("recurring_id", id) })
}

private fun JsonObjectBuilder.putFields(item: RecurringInput) {
    put("name", item.name)
    put("amount_cents", item.amountCents)
    put("type_id", item.typeId)
    put("day", item.day)
    put("last_month", item.lastMonth)
    put("include_this_month", item.includeThisMonth)
}
