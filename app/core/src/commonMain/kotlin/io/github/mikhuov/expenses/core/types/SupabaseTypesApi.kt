package io.github.mikhuov.expenses.core.types

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.Rpc
import io.github.mikhuov.expenses.core.api.create
import io.github.mikhuov.expenses.core.api.read
import io.github.mikhuov.expenses.core.api.write
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class SupabaseTypesApi(private val rpc: Rpc) : TypesApi {
    override suspend fun types(): ApiResult<List<ExpenseType>> = rpc.read("get_types")

    override suspend fun create(type: TypeInput): ApiResult<String> =
        rpc.create("create_type", buildJsonObject { putFields(type) })

    override suspend fun update(id: String, type: TypeInput): ApiResult<Unit> =
        rpc.write("update_type", buildJsonObject {
            put("type_id", id)
            putFields(type)
        })

    override suspend fun delete(id: String): ApiResult<Unit> =
        rpc.write("delete_type", buildJsonObject { put("type_id", id) })
}

private fun JsonObjectBuilder.putFields(type: TypeInput) {
    put("name", type.name)
    put("colour", type.colour)
    put("is_indulgence", type.isIndulgence)
}
