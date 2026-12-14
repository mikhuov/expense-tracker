package io.github.mikhuov.expenses.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.DisplayText
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.support.FileSharer
import io.github.mikhuov.expenses.design.ListRow
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.features.settings.SettingsModel
import io.github.mikhuov.expenses.t

@Composable
fun SettingsScreen(model: SettingsModel, onOpenIncome: () -> Unit, onOpenTypes: () -> Unit) {
    val state by model.state.collectAsState()
    FileSharer(
        file = state.exportFile,
        onShown = model::exportShown,
        onFailed = model::exportFailed,
        onLeft = model::settingsLeft,
    )

    ScreenColumn {
        DisplayText(text = t(TranslationKey.SettingsTitle))
        if (state.failed) {
            ErrorNote(text = t(TranslationKey.ErrorUnavailable))
            PillButton(label = t(TranslationKey.CommonRetry), onClick = model::refresh)
        }
        Eyebrow(text = t(TranslationKey.SettingsGeneral))
        ListRow(label = t(TranslationKey.SettingsLanguage), value = state.language, onClick = model::openLanguage)
        ListRow(label = t(TranslationKey.SettingsMonthlyIncome), value = state.income, onClick = onOpenIncome)
        ListRow(label = t(TranslationKey.SettingsMonthStart), value = state.monthStart, onClick = model::openMonthStart)
        ListRow(label = t(TranslationKey.SettingsTypes), value = state.typeCount, onClick = onOpenTypes)
        Eyebrow(text = t(TranslationKey.SettingsSecurity))
        ListRow(label = t(TranslationKey.SettingsChangePassword), onClick = model::openChangePassword)
        Eyebrow(text = t(TranslationKey.SettingsData))
        ListRow(label = t(TranslationKey.SettingsImportCsv), onClick = model::openImport)
        ListRow(label = t(TranslationKey.SettingsExportCsv), value = state.export, onClick = model::export)
        ListRow(label = t(TranslationKey.SettingsSyncNow), value = state.sync, onClick = model::syncNow)
        ListRow(label = t(TranslationKey.SettingsSignOut), hasRule = false, onClick = model::signOut)
    }
}
