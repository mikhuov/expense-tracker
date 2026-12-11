package io.github.mikhuov.expenses.core.importing

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FAKE_DELAY_MS
import io.github.mikhuov.expenses.core.api.answerAfter
import io.github.mikhuov.expenses.core.expenses.FakeExpensesApi
import kotlinx.serialization.json.JsonPrimitive

class FakeImportApi(private val delayMs: Long = FAKE_DELAY_MS) : ImportApi {
    override suspend fun preview(rows: List<ImportRow>): ApiResult<ImportCheck> = answerAfter(delayMs, check(rows))

    override suspend fun run(rows: List<ImportRow>): ApiResult<ImportCheck> = answerAfter(delayMs, check(rows))

    override suspend fun export(): ApiResult<Export> = answerAfter(delayMs, SEEDED_EXPORT)

    private fun check(rows: List<ImportRow>): ImportCheck {
        val refused = rows.filter { it.amountCents == FakeExpensesApi.REFUSED_AMOUNT_CENTS }
        return ImportCheck(
            ready = rows.size - refused.size,
            duplicates = 0,
            problems = refused.map { ImportProblem(it.row, "amount", "too_large", mapOf("max_cents" to JsonPrimitive(MAX_CENTS))) },
        )
    }

    companion object {
        private const val MAX_CENTS = 10_000_000

        val SEEDED_EXPORT = Export(
            expenses = listOf(
                ExportRow("2026-12-02", "Groceries", 6_430),
                ExportRow("2026-12-03", "Food", 1_250, "Lunch, with a colleague"),
            ),
            incomes = listOf(ExportRow("2026-11-25", "Salary", 320_000)),
        )
    }
}
