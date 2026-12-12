package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.api.wireJson
import io.github.mikhuov.expenses.core.month.MonthDay
import io.github.mikhuov.expenses.core.month.MonthView
import io.github.mikhuov.expenses.core.month.RecurringLine
import io.github.mikhuov.expenses.core.month.TypeSpending
import io.github.mikhuov.expenses.core.expenses.Expense
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

// What get_month answered for a made-up user, trimmed to two of each list.
private const val CURRENT_MONTH = """{"days": [{"day": "2026-11-25", "weekday": 3, "due_cents": 0, "spent_cents": 4200}, {"day": "2026-11-26", "weekday": 4, "due_cents": 0, "spent_cents": 1200}], "month": "2026-12-01", "setup": {"has_income": true, "has_expense": true, "has_recurring": true}, "income": {"lines": [{"name": "Salary", "source_id": "00000000-0000-0000-0000-0000000001a1", "is_changed": false, "usual_cents": 290000, "amount_cents": 290000}], "total_cents": 320000}, "by_type": [{"name": "Home", "colour": "orange", "type_id": "00000000-0000-0000-0000-0000000000a1", "is_builtin": false, "spent_cents": 103500, "share_of_largest": 1.0}, {"name": "Other", "colour": "neutral", "type_id": "157aa445-ad4c-4125-9c3c-61deddf65f27", "is_builtin": true, "spent_cents": 27870, "share_of_largest": 0.2693}], "expenses": [{"id": "841970c9-75a4-4f87-8bed-45ddeb15c283", "note": null, "type_id": "00000000-0000-0000-0000-0000000000a3", "spent_on": "2026-12-03", "amount_cents": 800, "is_recurring": false}, {"id": "375f2966-a2dd-4e77-b127-bd000bd28c49", "note": "Gym", "type_id": "00000000-0000-0000-0000-0000000000a4", "spent_on": "2026-12-01", "amount_cents": 9000, "is_recurring": true}], "last_day": "2026-12-24", "days_left": 21, "first_day": "2026-11-25", "recurring": {"lines": [{"name": "Gym", "colour": "blue", "due_on": "2026-12-01", "is_paid": true, "expense_id": "375f2966-a2dd-4e77-b127-bd000bd28c49", "amount_cents": 9000, "recurring_id": "00000000-0000-0000-0000-0000000002a4"}, {"name": "Phone", "colour": "violet", "due_on": "2026-12-05", "is_paid": false, "expense_id": null, "amount_cents": 2500, "recurring_id": "00000000-0000-0000-0000-0000000002a3"}], "total_cents": 115000}, "is_current": true, "left_cents": 140950, "next_month": "2027-01-01", "daily_cents": 6700, "other_cents": 64050, "spent_cents": 179050, "spent_share": 0.5595, "previous_month": "2026-11-01"}"""
private const val PAST_MONTH = """{"days": [{"day": "2026-10-25", "weekday": 7, "due_cents": 0, "spent_cents": 0}], "month": "2026-11-01", "setup": {"has_income": true, "has_expense": true, "has_recurring": true}, "income": {"lines": [{"name": "Salary", "source_id": "00000000-0000-0000-0000-0000000001a1", "is_changed": false, "usual_cents": 290000, "amount_cents": 290000}, {"name": "Side job", "source_id": "00000000-0000-0000-0000-0000000001a2", "is_changed": true, "usual_cents": 30000, "amount_cents": 45000}], "total_cents": 335000}, "by_type": [{"name": "Food", "colour": "green", "type_id": "00000000-0000-0000-0000-0000000000a2", "is_builtin": false, "spent_cents": 450000, "share_of_largest": 1.0}], "expenses": [{"id": "8339d9d9-f1b3-46bc-8c45-2cdd2cafd7e1", "note": "Flights", "type_id": "00000000-0000-0000-0000-0000000000a2", "spent_on": "2026-11-24", "amount_cents": 50000, "is_recurring": false}], "last_day": "2026-11-24", "days_left": null, "first_day": "2026-10-25", "recurring": {"lines": [], "total_cents": 0}, "is_current": false, "left_cents": -115000, "next_month": "2026-12-01", "daily_cents": null, "other_cents": 450000, "spent_cents": 450000, "spent_share": 1.3433, "previous_month": "2026-10-01"}"""

private fun decode(text: String): MonthView = wireJson.decodeFromString(MonthView.serializer(), text)

class MonthWireTest {
    @Test
    fun theCurrentMonthCarriesItsTotals() {
        val month = decode(CURRENT_MONTH)

        assertEquals("2026-12-01", month.month)
        assertEquals(320_000L, month.income.totalCents)
        assertEquals(115_000L, month.recurring.totalCents)
        assertEquals(64_050L, month.otherCents)
        assertEquals(140_950L, month.leftCents)
        assertEquals(0.5595, month.spentShare)
        assertEquals(21, month.daysLeft)
        assertEquals(6_700L, month.dailyCents)
    }

    @Test
    fun theCurrentMonthCarriesItsLines() {
        val month = decode(CURRENT_MONTH)

        assertEquals(
            RecurringLine("00000000-0000-0000-0000-0000000002a3", null, "Phone", "violet", "2026-12-05", 2_500, isPaid = false),
            month.recurring.lines[1],
        )
        assertEquals(
            TypeSpending("157aa445-ad4c-4125-9c3c-61deddf65f27", "Other", "neutral", isBuiltin = true, 27_870, 0.2693),
            month.byType[1],
        )
        assertEquals(MonthDay("2026-11-25", 3, 4_200, 0), month.days[0])
        assertEquals(
            Expense("841970c9-75a4-4f87-8bed-45ddeb15c283", "00000000-0000-0000-0000-0000000000a3", "2026-12-03", 800, null, isRecurring = false),
            month.expenses[0],
        )
    }

    @Test
    fun aPastMonthHasNoDaysLeftNorADailyAmount() {
        val month = decode(PAST_MONTH)

        assertFalse(month.isCurrent)
        assertNull(month.daysLeft)
        assertNull(month.dailyCents)
    }
}
