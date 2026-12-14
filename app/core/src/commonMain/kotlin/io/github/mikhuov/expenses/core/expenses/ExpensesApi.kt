package io.github.mikhuov.expenses.core.expenses

import io.github.mikhuov.expenses.core.api.ApiResult
import kotlinx.serialization.Serializable

interface ExpensesApi {
    suspend fun expense(id: String): ApiResult<Expense>

    suspend fun add(expense: ExpenseInput): ApiResult<Unit>

    suspend fun update(expense: ExpenseInput): ApiResult<Unit>

    suspend fun delete(id: String): ApiResult<Unit>
}

@Serializable
data class Expense(
    val id: String,
    val typeId: String,
    val spentOn: String,
    val amountCents: Long,
    val note: String? = null,
    val isRecurring: Boolean,
)

@Serializable
data class ExpenseInput(
    val id: String,
    val amountCents: Long,
    val typeId: String,
    val spentOn: String,
    val note: String?,
)
