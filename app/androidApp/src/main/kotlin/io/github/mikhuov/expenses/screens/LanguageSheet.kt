package io.github.mikhuov.expenses.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.ListRow
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.features.settings.SettingsModel
import io.github.mikhuov.expenses.t

@Composable
fun LanguageSheet(model: SettingsModel) {
    val state by model.state.collectAsState()

    ScreenColumn {
        Eyebrow(text = t(TranslationKey.SettingsLanguage))
        state.languages.forEach { language ->
            ListRow(label = language.label, isSelected = language.isSelected, onClick = { model.setLocale(language.locale) })
        }
    }
}
