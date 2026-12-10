package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.api.fieldErrorKey
import io.github.mikhuov.expenses.core.api.fieldErrorParams
import io.github.mikhuov.expenses.core.format.MoneyFormatter
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import kotlin.test.Test
import kotlin.test.assertEquals

class FieldErrorTest {
    @Test
    fun eachBackendCodeHasItsOwnText() {
        assertEquals(TranslationKey.ErrorFieldTooLarge, fieldErrorKey(FieldError("amount_cents", "too_large")))
        assertEquals(TranslationKey.ErrorFieldInFuture, fieldErrorKey(FieldError("spent_on", "in_future")))
        assertEquals(TranslationKey.ErrorFieldTaken, fieldErrorKey(FieldError("name", "taken")))
    }

    @Test
    fun anUnknownCodeFallsBackToTheGenericText() {
        assertEquals(TranslationKey.ErrorGeneric, fieldErrorKey(FieldError("name", "something_new")))
    }

    @Test
    fun aLimitInCentsIsShownAsMoney() {
        val params = fieldErrorParams(FieldError("amount_cents", "too_large", mapOf("max_cents" to "10000000")))

        assertEquals(MoneyFormatter.format(10_000_000), params["amount"])
    }

    @Test
    fun otherLimitsAreShownAsTheyCome() {
        val params = fieldErrorParams(FieldError("day", "out_of_range", mapOf("min" to "1", "max" to "28")))

        assertEquals(mapOf("min" to "1", "max" to "28"), params)
    }
}
