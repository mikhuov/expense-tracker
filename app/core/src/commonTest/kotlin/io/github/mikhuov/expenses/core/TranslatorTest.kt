package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.i18n.Translator
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import kotlin.test.Test
import kotlin.test.assertEquals

class TranslatorTest {
    private val bundled = mapOf(
        "en" to mapOf("signIn.title" to "Sign in", "home.daysLeft" to "{count} days left"),
        "fi" to mapOf("signIn.title" to "Kirjaudu"),
    )

    @Test
    fun usesTheCurrentLocaleThenTheDefaultLocale() {
        val strings = Translator(AppLocale.Fi, bundled).strings.value
        assertEquals("Kirjaudu", strings.text(TranslationKey.SignInTitle))
        assertEquals("3 days left", strings.text(TranslationKey.HomeDaysLeft, mapOf("count" to "3")))
    }

    @Test
    fun aRemoteTableOverridesTheBundledText() {
        val translator = Translator(AppLocale.Fi, bundled)
        translator.setRemoteTable(AppLocale.Fi, mapOf("signIn.title" to "Sisään"))
        assertEquals("Sisään", translator.strings.value.text(TranslationKey.SignInTitle))
    }

    @Test
    fun changingTheLocaleEmitsNewStrings() {
        val translator = Translator(AppLocale.En, bundled)
        translator.setLocale(AppLocale.Fi)
        assertEquals(AppLocale.Fi, translator.strings.value.locale)
        assertEquals("Kirjaudu", translator.strings.value.text(TranslationKey.SignInTitle))
    }

    @Test
    fun anUnknownDeviceLanguageFallsBackToTheDefault() {
        assertEquals(AppLocale.Fi, AppLocale.fromCode("fi-FI"))
        assertEquals(AppLocale.Default, AppLocale.fromCode("sv"))
    }
}
