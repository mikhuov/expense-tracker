package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.i18n.AppLocale
import kotlin.test.Test
import kotlin.test.assertEquals

class AppLocaleTest {
    @Test
    fun anUnknownDeviceLanguageFallsBackToTheDefault() {
        assertEquals(AppLocale.Fi, AppLocale.fromCode("fi-FI"))
        assertEquals(AppLocale.Default, AppLocale.fromCode("sv"))
    }
}
