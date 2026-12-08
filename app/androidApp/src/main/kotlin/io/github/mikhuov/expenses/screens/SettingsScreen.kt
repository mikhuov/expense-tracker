package io.github.mikhuov.expenses.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.mikhuov.expenses.LocalStrings
import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.BackButton
import io.github.mikhuov.expenses.design.DisplayText
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.PillVariant
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.features.settings.SettingsModel
import io.github.mikhuov.expenses.t

@Composable
fun SettingsScreen(model: SettingsModel, onOpenTypes: () -> Unit) {
    val currentLocale = LocalStrings.current.locale

    ScreenColumn {
        DisplayText(text = t(TranslationKey.SettingsTitle))
        Eyebrow(text = t(TranslationKey.SettingsLanguage))
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S)) {
            AppLocale.entries.forEach { locale ->
                val variant = if (locale == currentLocale) PillVariant.Solid else PillVariant.Outline
                PillButton(label = t(locale.labelKey()), onClick = { model.setLocale(locale) }, variant = variant)
            }
        }
        Spacer(modifier = Modifier.height(Tokens.Space.S))
        PillButton(label = t(TranslationKey.SettingsTypes), onClick = onOpenTypes, modifier = Modifier.fillMaxWidth())
        PillButton(label = t(TranslationKey.SettingsSignOut), onClick = model::signOut, modifier = Modifier.fillMaxWidth())
    }
}

private fun AppLocale.labelKey(): TranslationKey = when (this) {
    AppLocale.En -> TranslationKey.SettingsLanguageEnglish
    AppLocale.Fi -> TranslationKey.SettingsLanguageFinnish
}

@Composable
fun PlaceholderScreen(titleKey: TranslationKey, onBack: (() -> Unit)? = null, onClose: (() -> Unit)? = null) {
    ScreenColumn {
        if (onBack != null) BackButton(label = t(TranslationKey.CommonBack), onClick = onBack)
        DisplayText(text = t(titleKey))
        Eyebrow(text = t(TranslationKey.CommonNotBuiltYet))
        if (onClose != null) PillButton(label = t(TranslationKey.CommonClose), onClick = onClose)
    }
}
