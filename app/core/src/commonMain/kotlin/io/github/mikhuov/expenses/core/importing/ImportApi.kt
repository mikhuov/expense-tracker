package io.github.mikhuov.expenses.core.importing

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FieldError
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

interface ImportApi {
    suspend fun preview(rows: List<ImportRow>): ApiResult<ImportCheck>

    suspend fun run(rows: List<ImportRow>): ApiResult<ImportCheck>

    suspend fun export(): ApiResult<Export>
}

object RowKind {
    const val EXPENSE = "expense"
    const val INCOME = "income"
}

@Serializable
data class ImportRow(
    val row: Int,
    val kind: String,
    val date: String,
    val type: String,
    val amountCents: Long,
    val note: String? = null,
)

@Serializable
data class ImportProblem(
    val row: Int,
    val field: String? = null,
    val code: String,
    val params: Map<String, JsonPrimitive> = emptyMap(),
) {
    fun asFieldError(): FieldError = FieldError(field, code, params.mapValues { it.value.content })
}

@Serializable
data class ImportCheck(val ready: Int, val duplicates: Int, val problems: List<ImportProblem> = emptyList())

@Serializable
data class ExportRow(val date: String, val type: String, val amountCents: Long, val note: String? = null)

@Serializable
data class Export(val expenses: List<ExportRow>, val incomes: List<ExportRow>)
