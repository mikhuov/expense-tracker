package io.github.mikhuov.expenses.core.types

import io.github.mikhuov.expenses.core.api.ApiResult
import kotlinx.serialization.Serializable

interface TypesApi {
    /** Most used first; the built-in type comes last. */
    suspend fun types(): ApiResult<List<ExpenseType>>

    /** Answers the new type's id. */
    suspend fun create(type: TypeInput): ApiResult<String>

    suspend fun update(id: String, type: TypeInput): ApiResult<Unit>

    /** The type's expenses and recurring items move to the built-in type. */
    suspend fun delete(id: String): ApiResult<Unit>
}

@Serializable
data class ExpenseType(
    val typeId: String,
    val name: String,
    val colour: String,
    val isBuiltin: Boolean,
    val isIndulgence: Boolean,
    val expenseCount: Int,
)

data class TypeInput(val name: String, val colour: String, val isIndulgence: Boolean)
