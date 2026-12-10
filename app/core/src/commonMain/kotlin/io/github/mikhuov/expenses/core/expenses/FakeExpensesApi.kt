package io.github.mikhuov.expenses.core.expenses

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FAKE_DELAY_MS
import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.api.NOT_FOUND
import io.github.mikhuov.expenses.core.api.answerAfter
import io.github.mikhuov.expenses.core.month.FakeMonthApi
import kotlinx.coroutines.delay

/** Opens the seeded month's expenses and accepts every save, except the one scripted refusal. */
class FakeExpensesApi(private val delayMs: Long = FAKE_DELAY_MS) : ExpensesApi {
    override suspend fun expense(id: String): ApiResult<Expense> {
        val seeded = FakeMonthApi.SEEDED_MONTH.expenses.firstOrNull { it.id == id }
        if (seeded == null) {
            delay(delayMs)
            return NOT_FOUND
        }
        return answerAfter(delayMs, seeded)
    }

    override suspend fun add(expense: ExpenseInput): ApiResult<Unit> = saved(expense)

    override suspend fun update(expense: ExpenseInput): ApiResult<Unit> = saved(expense)

    override suspend fun delete(id: String): ApiResult<Unit> = answerAfter(delayMs, Unit)

    private suspend fun saved(expense: ExpenseInput): ApiResult<Unit> {
        if (expense.amountCents == REFUSED_AMOUNT_CENTS) {
            delay(delayMs)
            return SCRIPTED_REFUSAL
        }
        return answerAfter(delayMs, Unit)
    }

    companion object {
        /** Saving this amount is refused, so a form's field errors can be seen without the backend. */
        const val REFUSED_AMOUNT_CENTS = 250_000L

        private val SCRIPTED_REFUSAL = ApiResult.Refused(
            "invalid",
            listOf(
                FieldError("amount_cents", "too_large", mapOf("max_cents" to "10000000")),
                FieldError("spent_on", "in_future"),
            ),
        )
    }
}
