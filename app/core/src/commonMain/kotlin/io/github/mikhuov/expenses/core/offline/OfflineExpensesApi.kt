package io.github.mikhuov.expenses.core.offline

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.NOT_FOUND
import io.github.mikhuov.expenses.core.expenses.Expense
import io.github.mikhuov.expenses.core.expenses.ExpenseInput
import io.github.mikhuov.expenses.core.expenses.ExpensesApi

private const val NOT_SAVED = "not_saved"

internal class OfflineExpensesApi(
    private val inner: ExpensesApi,
    private val queue: ExpenseQueue,
    private val sync: ExpenseSync,
    private val cache: ReadCache,
    private val connection: Connection,
) : ExpensesApi {
    override suspend fun expense(id: String): ApiResult<Expense> {
        val pending = queue.entry(id)
        if (pending != null) return pending.asExpense()?.let { ApiResult.Success(it) } ?: NOT_FOUND
        val result = inner.expense(id)
        if (result != ApiResult.Unavailable) return result
        connection.lost()
        return cache.savedExpense(id)?.let { ApiResult.Success(it) } ?: result
    }

    override suspend fun add(expense: ExpenseInput): ApiResult<Unit> =
        write(PendingChange(expense.id, ChangeKind.Add, expense, cache.savedType(expense.typeId)?.forPending()))

    override suspend fun update(expense: ExpenseInput): ApiResult<Unit> =
        write(PendingChange(expense.id, ChangeKind.Update, expense, cache.savedType(expense.typeId)?.forPending()))

    override suspend fun delete(id: String): ApiResult<Unit> = write(PendingChange(id, ChangeKind.Delete))

    private suspend fun write(change: PendingChange): ApiResult<Unit> {
        val previous = queue.entry(change.expenseId)
        if (!queue.put(change)) return ApiResult.Refused(NOT_SAVED)
        val result = sync.sendNow(change.expenseId)
        if (result is ApiResult.Refused) {
            when {
                previous == null -> queue.forget(change.expenseId)
                previous.refusal == null -> queue.restore(previous)
            }
        }
        return if (result == ApiResult.Unavailable) ApiResult.Success(Unit) else result
    }
}
