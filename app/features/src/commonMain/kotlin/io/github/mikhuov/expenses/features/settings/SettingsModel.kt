package io.github.mikhuov.expenses.features.settings

import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.i18n.Translator
import io.github.mikhuov.expenses.core.session.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class SettingsModel(
    private val session: SessionManager,
    private val translator: Translator,
    private val appScope: CoroutineScope,
) {
    fun setLocale(locale: AppLocale) {
        translator.setLocale(locale)
    }

    fun signOut() {
        appScope.launch { session.signOut() }
    }
}
