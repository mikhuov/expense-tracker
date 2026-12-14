package io.github.mikhuov.expenses.core.importing

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.Rpc
import io.github.mikhuov.expenses.core.api.read
import io.github.mikhuov.expenses.core.api.wireJson
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject

internal class SupabaseImportApi(private val rpc: Rpc) : ImportApi {
    override suspend fun preview(rows: List<ImportRow>): ApiResult<ImportCheck> = rpc.read("preview_import", parameters(rows))

    override suspend fun run(rows: List<ImportRow>): ApiResult<ImportCheck> = rpc.read("run_import", parameters(rows))

    override suspend fun export(): ApiResult<Export> = rpc.read("get_export")

    private fun parameters(rows: List<ImportRow>): JsonObject = buildJsonObject {
        put("rows", wireJson.encodeToJsonElement(ListSerializer(ImportRow.serializer()), rows))
    }
}
