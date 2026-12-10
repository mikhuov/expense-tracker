package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.expenses.ExpenseInput
import io.github.mikhuov.expenses.core.expenses.FakeExpensesApi
import io.github.mikhuov.expenses.core.month.FakeMonthApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class FakeApisTest {
    @Test
    fun theScriptedAmountIsRefusedInTheBackendsShape() = runTest {
        val api = FakeExpensesApi(delayMs = 0)

        val result = api.add(ExpenseInput("e1", FakeExpensesApi.REFUSED_AMOUNT_CENTS, "t1", "2026-12-03", null))

        val expected = ApiResult.Refused(
            "invalid",
            listOf(
                FieldError("amount_cents", "too_large", mapOf("max_cents" to "10000000")),
                FieldError("spent_on", "in_future"),
            ),
        )
        assertEquals(expected, result)
    }

    @Test
    fun anExpenseOfTheSeededMonthCanBeOpened() = runTest {
        val seeded = FakeMonthApi.SEEDED_MONTH.expenses.first()

        val result = FakeExpensesApi(delayMs = 0).expense(seeded.id)

        assertEquals(ApiResult.Success(seeded), result)
    }

    @Test
    fun anUnknownExpenseIsNotFound() = runTest {
        val result = FakeExpensesApi(delayMs = 0).expense("missing")

        assertIs<ApiResult.Refused>(result)
        assertEquals("not_found", result.code)
    }
}
