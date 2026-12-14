package io.github.mikhuov.expenses.core.recurring

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.api.FAKE_DELAY_MS
import io.github.mikhuov.expenses.core.api.answerAfter
import kotlinx.coroutines.delay

class FakeRecurringApi(private val delayMs: Long = FAKE_DELAY_MS) : RecurringApi {
    override suspend fun recurring(): ApiResult<RecurringOverview> = answerAfter(delayMs, SEEDED_RECURRING)

    override suspend fun create(item: RecurringInput): ApiResult<String> {
        if (item.day == ALREADY_DUE_DAY && item.includeThisMonth == null) {
            delay(delayMs)
            return ALREADY_DUE
        }
        return answerAfter(delayMs, CREATED_ID)
    }

    override suspend fun update(id: String, item: RecurringInput): ApiResult<Unit> = answerAfter(delayMs, Unit)

    override suspend fun delete(id: String): ApiResult<Unit> = answerAfter(delayMs, Unit)

    companion object {
        const val CREATED_ID = "00000000-0000-0000-0000-0000000000f1"
        const val ALREADY_DUE_DAY = 1

        private val ALREADY_DUE = ApiResult.Refused(
            "invalid",
            listOf(FieldError("day", "already_due", mapOf("due_on" to "2026-12-01", "month" to "2026-12-01"))),
        )

        val SEEDED_RECURRING = RecurringOverview(
            usualIncomeCents = 320_000,
            totalCents = 115_000,
            freeCents = 205_000,
            items = listOf(
                RecurringItem("00000000-0000-0000-0000-0000000002a1", "Rent", 95_000, "00000000-0000-0000-0000-0000000000a1", "orange", 1, null),
                RecurringItem("00000000-0000-0000-0000-0000000002a2", "Electricity", 8500, "00000000-0000-0000-0000-0000000000a1", "orange", 15, null),
                RecurringItem("00000000-0000-0000-0000-0000000002a3", "Phone", 2500, "00000000-0000-0000-0000-0000000000a5", "violet", 5, null),
                RecurringItem("00000000-0000-0000-0000-0000000002a4", "Gym", 9000, "00000000-0000-0000-0000-0000000000a4", "blue", 1, null),
            ),
        )
    }
}
