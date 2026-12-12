package io.github.mikhuov.expenses.core.expenses

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.Rpc
import io.github.mikhuov.expenses.core.api.read
import io.github.mikhuov.expenses.core.api.write
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class SupabaseExpensesApi(private val rpc: Rpc) : ExpensesApi {
    override suspend fun expense(id: String): ApiResult<Expense> =
        rpc.read("get_expense", buildJsonObject { put("expense_id", id) })

    override suspend fun add(expense: ExpenseInput): ApiResult<Unit> = rpc.write("add_expense", parametersOf(expense))

    override suspend fun update(expense: ExpenseInput): ApiResult<Unit> = rpc.write("update_expense", parametersOf(expense))

    override suspend fun delete(id: String): ApiResult<Unit> =
        rpc.write("delete_expense", buildJsonObject { put("expense_id", id) })
}

private fun parametersOf(expense: ExpenseInput): JsonObject = buildJsonObject {
    put("expense_id", expense.id)
    put("amount_cents", expense.amountCents)
    put("type_id", expense.typeId)
    put("spent_on", expense.spentOn)
    put("note", expense.note)
}
