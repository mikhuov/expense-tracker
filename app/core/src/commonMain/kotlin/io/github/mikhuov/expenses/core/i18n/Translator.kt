package io.github.mikhuov.expenses.core.i18n

import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.i18n.generated.bundledTranslations
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLocale(val code: String) {
    En("en"),
    Fi("fi");

    companion object {
        val Default = En

        fun fromCode(code: String): AppLocale =
            entries.firstOrNull { code.lowercase().startsWith(it.code) } ?: Default
    }
}

class Strings internal constructor(
    val locale: AppLocale,
    private val remote: Map<String, String>,
    private val bundled: Map<String, Map<String, String>>,
) {
    fun text(key: TranslationKey): String = text(key, emptyMap())

    fun text(key: TranslationKey, params: Map<String, String>): String {
        val template = remote[key.id]
            ?: bundled[locale.code]?.get(key.id)
            ?: bundled[AppLocale.Default.code]?.get(key.id)
            ?: key.id
        return params.entries.fold(template) { text, (name, value) -> text.replace("{$name}", value) }
    }
}

class Translator internal constructor(
    initialLocale: AppLocale,
    private val bundled: Map<String, Map<String, String>>,
) {
    constructor(initialLocale: AppLocale) : this(initialLocale, bundledTranslations)

    private val remoteTables = mutableMapOf<AppLocale, Map<String, String>>()
    private val mutableStrings = MutableStateFlow(stringsFor(initialLocale))
    val strings: StateFlow<Strings> = mutableStrings.asStateFlow()

    fun setLocale(locale: AppLocale) {
        mutableStrings.value = stringsFor(locale)
    }

    internal fun setRemoteTable(locale: AppLocale, table: Map<String, String>) {
        remoteTables[locale] = table
        if (mutableStrings.value.locale == locale) mutableStrings.value = stringsFor(locale)
    }

    private fun stringsFor(locale: AppLocale): Strings =
        Strings(locale, remoteTables[locale].orEmpty(), bundled)
}
