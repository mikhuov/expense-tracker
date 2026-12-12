package io.github.mikhuov.expenses.core.income

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FAKE_DELAY_MS
import io.github.mikhuov.expenses.core.api.answerAfter

class FakeIncomeApi(private val delayMs: Long = FAKE_DELAY_MS) : IncomeApi {
    override suspend fun sources(): ApiResult<IncomeSources> = answerAfter(delayMs, SEEDED_SOURCES)

    override suspend fun create(name: String, usualCents: Long): ApiResult<String> = answerAfter(delayMs, CREATED_ID)

    override suspend fun update(sourceId: String, name: String, usualCents: Long): ApiResult<Unit> = answerAfter(delayMs, Unit)

    override suspend fun delete(sourceId: String): ApiResult<Unit> = answerAfter(delayMs, Unit)

    override suspend fun setMonthAmount(sourceId: String, month: String, amountCents: Long): ApiResult<Unit> =
        answerAfter(delayMs, Unit)

    override suspend fun clearMonthAmount(sourceId: String, month: String): ApiResult<Unit> = answerAfter(delayMs, Unit)

    companion object {
        const val CREATED_ID = "00000000-0000-0000-0000-0000000000f1"

        val SEEDED_SOURCES = IncomeSources(
            usualTotalCents = 320_000,
            sources = listOf(
                IncomeSource("00000000-0000-0000-0000-0000000001a1", "Salary", 290_000),
                IncomeSource("00000000-0000-0000-0000-0000000001a2", "Side job", 30_000),
            ),
        )
    }
}
