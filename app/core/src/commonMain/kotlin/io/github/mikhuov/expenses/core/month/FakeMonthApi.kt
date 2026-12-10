package io.github.mikhuov.expenses.core.month

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FAKE_DELAY_MS
import io.github.mikhuov.expenses.core.api.answerAfter
import io.github.mikhuov.expenses.core.expenses.Expense

/** Answers every month with the seeded December, as the backend answered it for a made-up user on the 3rd. */
class FakeMonthApi(private val delayMs: Long = FAKE_DELAY_MS) : MonthApi {
    override suspend fun month(month: String?): ApiResult<MonthView> = answerAfter(delayMs, SEEDED_MONTH)

    companion object {
        val SEEDED_MONTH = MonthView(
            month = "2026-12-01",
            firstDay = "2026-11-25",
            lastDay = "2026-12-24",
            previousMonth = "2026-11-01",
            nextMonth = "2027-01-01",
            isCurrent = true,
            income = MonthIncome(
                totalCents = 320_000,
                lines = listOf(
                    IncomeLine("00000000-0000-0000-0000-0000000001a1", "Salary", 290_000, 290_000, isChanged = false),
                    IncomeLine("00000000-0000-0000-0000-0000000001a2", "Side job", 30_000, 30_000, isChanged = false),
                ),
            ),
            recurring = MonthRecurring(
                totalCents = 115_000,
                lines = listOf(
                    RecurringLine("00000000-0000-0000-0000-0000000002a4", "375f2966-a2dd-4e77-b127-bd000bd28c49", "Gym", "blue", "2026-12-01", 9000, isPaid = true),
                    RecurringLine("00000000-0000-0000-0000-0000000002a1", "2a888c6f-0d32-4913-bb81-87ab135868a6", "Rent", "orange", "2026-12-01", 95_000, isPaid = true),
                    RecurringLine("00000000-0000-0000-0000-0000000002a3", null, "Phone", "violet", "2026-12-05", 2500, isPaid = false),
                    RecurringLine("00000000-0000-0000-0000-0000000002a2", null, "Electricity", "orange", "2026-12-15", 8500, isPaid = false),
                ),
            ),
            otherCents = 64_050,
            spentCents = 179_050,
            leftCents = 140_950,
            spentShare = 0.5595,
            daysLeft = 21,
            dailyCents = 6700,
            byType = listOf(
                TypeSpending("00000000-0000-0000-0000-0000000000a1", "Home", "orange", isBuiltin = false, 103_500, 1.0),
                TypeSpending("157aa445-ad4c-4125-9c3c-61deddf65f27", "Other", "neutral", isBuiltin = true, 27_870, 0.2693),
                TypeSpending("00000000-0000-0000-0000-0000000000a2", "Food", "green", isBuiltin = false, 26_580, 0.2568),
                TypeSpending("00000000-0000-0000-0000-0000000000a3", "Beer", "yellow", isBuiltin = false, 9600, 0.0928),
                TypeSpending("00000000-0000-0000-0000-0000000000a4", "Sport", "blue", isBuiltin = false, 9000, 0.087),
                TypeSpending("00000000-0000-0000-0000-0000000000a5", "Phone", "violet", isBuiltin = false, 2500, 0.0242),
            ),
            days = listOf(
                MonthDay("2026-11-25", 3, 4200, 0),
                MonthDay("2026-11-26", 4, 1200, 0),
                MonthDay("2026-11-27", 5, 4800, 0),
                MonthDay("2026-11-28", 6, 8600, 0),
                MonthDay("2026-11-29", 7, 7100, 0),
                MonthDay("2026-11-30", 1, 29_670, 0),
                MonthDay("2026-12-01", 2, 104_000, 0),
                MonthDay("2026-12-02", 3, 6430, 0),
                MonthDay("2026-12-03", 4, 2050, 0),
                MonthDay("2026-12-04", 5, 0, 0),
                MonthDay("2026-12-05", 6, 0, 2500),
                MonthDay("2026-12-06", 7, 0, 0),
                MonthDay("2026-12-07", 1, 0, 0),
                MonthDay("2026-12-08", 2, 0, 0),
                MonthDay("2026-12-09", 3, 0, 0),
                MonthDay("2026-12-10", 4, 0, 0),
                MonthDay("2026-12-11", 5, 0, 0),
                MonthDay("2026-12-12", 6, 0, 0),
                MonthDay("2026-12-13", 7, 0, 0),
                MonthDay("2026-12-14", 1, 0, 0),
                MonthDay("2026-12-15", 2, 0, 8500),
                MonthDay("2026-12-16", 3, 0, 0),
                MonthDay("2026-12-17", 4, 0, 0),
                MonthDay("2026-12-18", 5, 0, 0),
                MonthDay("2026-12-19", 6, 0, 0),
                MonthDay("2026-12-20", 7, 0, 0),
                MonthDay("2026-12-21", 1, 0, 0),
                MonthDay("2026-12-22", 2, 0, 0),
                MonthDay("2026-12-23", 3, 0, 0),
                MonthDay("2026-12-24", 4, 0, 0),
            ),
            expenses = listOf(
                Expense("841970c9-75a4-4f87-8bed-45ddeb15c283", "00000000-0000-0000-0000-0000000000a3", "2026-12-03", 800, null, isRecurring = false),
                Expense("fd6edf36-d174-4782-9a9c-20230c72c602", "00000000-0000-0000-0000-0000000000a2", "2026-12-03", 1250, "Lunch", isRecurring = false),
                Expense("16257fc4-98e4-462b-a102-3b595ede05b7", "00000000-0000-0000-0000-0000000000a2", "2026-12-02", 6430, "Groceries", isRecurring = false),
                Expense("375f2966-a2dd-4e77-b127-bd000bd28c49", "00000000-0000-0000-0000-0000000000a4", "2026-12-01", 9000, "Gym", isRecurring = true),
                Expense("2a888c6f-0d32-4913-bb81-87ab135868a6", "00000000-0000-0000-0000-0000000000a1", "2026-12-01", 95_000, "Rent", isRecurring = true),
                Expense("a485cb2b-1b1e-48e9-aabb-51b9bbf98d45", "157aa445-ad4c-4125-9c3c-61deddf65f27", "2026-11-30", 27_870, "Train tickets", isRecurring = false),
                Expense("664ce8a1-6c43-41ef-97d2-fd54cc8eb35f", "00000000-0000-0000-0000-0000000000a2", "2026-11-30", 1800, null, isRecurring = false),
                Expense("e1b4be74-98b0-4944-832d-b5d8af524b3b", "00000000-0000-0000-0000-0000000000a3", "2026-11-29", 4000, null, isRecurring = false),
                Expense("075dda6b-367d-4b60-b353-6e65ff1fd3c2", "00000000-0000-0000-0000-0000000000a2", "2026-11-29", 3100, null, isRecurring = false),
                Expense("c969e46f-e15a-49ce-b1e0-3774602ecf05", "00000000-0000-0000-0000-0000000000a2", "2026-11-28", 8600, "Groceries", isRecurring = false),
                Expense("3f5a28b3-6a50-47e4-a3c1-97f6177bc3ee", "00000000-0000-0000-0000-0000000000a3", "2026-11-27", 4800, null, isRecurring = false),
                Expense("e6399df7-59fc-41ef-b384-f113213069ba", "00000000-0000-0000-0000-0000000000a2", "2026-11-26", 1200, null, isRecurring = false),
                Expense("96f874f8-3739-4490-a672-5d99b429ab41", "00000000-0000-0000-0000-0000000000a2", "2026-11-25", 4200, "Groceries", isRecurring = false),
            ),
            setup = MonthSetup(hasIncome = true, hasRecurring = true, hasExpense = true),
        )
    }
}
