package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.format.DateFormatter
import io.github.mikhuov.expenses.core.format.MoneyFormatter
import kotlin.test.Test
import kotlin.test.assertEquals

class FormattersTest {
    @Test
    fun moneyGroupsThousandsAndKeepsTwoDecimals() {
        assertEquals("1 353,70 €", MoneyFormatter.format(135_370))
        assertEquals("0,05 €", MoneyFormatter.format(5))
        assertEquals("1 000 000,00 €", MoneyFormatter.format(100_000_000))
    }

    @Test
    fun negativeMoneyUsesAMinusSign() {
        assertEquals("−12,30 €", MoneyFormatter.format(-1_230))
    }

    @Test
    fun dateShowsDayAndMonthAndLeavesUnknownTextAlone() {
        assertEquals("4.12.", DateFormatter.dayAndMonth("2026-12-04"))
        assertEquals("soon", DateFormatter.dayAndMonth("soon"))
    }
}
