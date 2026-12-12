package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.format.AmountInput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AmountInputTest {
    @Test
    fun aCommaOrAPointMarksTheCents() {
        assertEquals(846L, AmountInput.toCents("8,46"))
        assertEquals(1250L, AmountInput.toCents("12.5"))
    }

    @Test
    fun wholeEurosNeedNoCents() {
        assertEquals(1200L, AmountInput.toCents("12"))
    }

    @Test
    fun amountsJoinedWithAPlusAreAddedUp() {
        assertEquals(981L, AmountInput.toCents("8,46+1,35"))
        assertEquals(1700L, AmountInput.toCents("12 + 5"))
    }

    @Test
    fun spacesAndTheEuroSignAreIgnored() {
        assertEquals(1200L, AmountInput.toCents(" 12 "))
        assertEquals(1200L, AmountInput.toCents("€12"))
        assertEquals(123450L, AmountInput.toCents("1 234,50 €"))
    }

    @Test
    fun textThatIsNotAnAmountIsNotRead() {
        listOf("", "   ", "1.2.3", "12,345", "+", "5+", "+5", "-5", "12.", ",5", "abc", "1e3").forEach { text ->
            assertNull(AmountInput.toCents(text), "\"$text\" should not be read")
        }
    }

    @Test
    fun anAmountTooLongToHoldIsNotRead() {
        assertNull(AmountInput.toCents("99999999999999999999"))
    }
}
