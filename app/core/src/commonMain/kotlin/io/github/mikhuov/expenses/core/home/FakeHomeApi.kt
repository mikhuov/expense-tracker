package io.github.mikhuov.expenses.core.home

import io.github.mikhuov.expenses.core.api.ApiResult
import kotlinx.coroutines.delay

class FakeHomeApi(private val delayMs: Long = DEFAULT_DELAY_MS) : HomeApi {
    override suspend fun home(): ApiResult<HomeSummary> {
        delay(delayMs)
        return ApiResult.Success(SEEDED_SUMMARY)
    }

    companion object {
        const val DEFAULT_DELAY_MS = 300L

        val SEEDED_SUMMARY = HomeSummary(
            leftCents = 135_370,
            spentCents = 184_630,
            incomeCents = 320_000,
            spentShare = 0.58,
            daysLeft = 27,
            dailyCents = 5_014,
            overspent = false,
            setupComplete = true,
            byType = listOf(
                TypeSpending("Rent", "violet", 95_000, 1.0),
                TypeSpending("Food", "orange", 41_260, 0.43),
                TypeSpending("Transport", "blue", 14_820, 0.16),
                TypeSpending("Fun", "pink", 12_050, 0.13),
                TypeSpending("Health", "green", 9_800, 0.10),
                TypeSpending("Home", "yellow", 7_200, 0.08),
                TypeSpending("Other", "neutral", 4_500, 0.05),
            ),
            upcoming = listOf(
                HomeEntry("upcoming-electricity", "Electricity", "2026-12-15", 6_490),
                HomeEntry("upcoming-phone", "Phone", "2026-12-20", 2_490),
                HomeEntry("upcoming-gym", "Gym", "2026-12-28", 3_900),
            ),
            latest = listOf(
                HomeEntry("expense-groceries", "Groceries", "2026-12-04", 3_845),
                HomeEntry("expense-coffee", "Coffee", "2026-12-03", 420),
                HomeEntry("expense-bus", "Bus ticket", "2026-12-02", 310),
                HomeEntry("expense-rent", "Rent", "2026-12-01", 95_000),
            ),
        )
    }
}
