package io.github.mikhuov.expenses.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.AppCard
import io.github.mikhuov.expenses.design.DisplayText
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.ListRow
import io.github.mikhuov.expenses.design.NoteText
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.PillVariant
import io.github.mikhuov.expenses.design.RowGroup
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.design.TitleText
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.design.TypeChips
import io.github.mikhuov.expenses.features.settings.SettingsModel
import io.github.mikhuov.expenses.features.types.TypesModel
import io.github.mikhuov.expenses.support.FileSharer
import io.github.mikhuov.expenses.t

@Composable
fun SettingsScreen(model: SettingsModel, types: TypesModel, onOpenIncome: () -> Unit) {
    val state by model.state.collectAsState()
    val typesState by types.state.collectAsState()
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
        AppCard(modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Regular), background = Tokens.Colors.OrangeLight) {
            TitleText(text = t(TranslationKey.SettingsTypes))
            Spacer(modifier = Modifier.height(Tokens.Space.Xs))
            NoteText(text = t(TranslationKey.SettingsTypesNote))
            Spacer(modifier = Modifier.height(Tokens.Space.M))
            TypeChips(
                label = null,
                chips = typesState.chips,
                onSelect = types::pick,
                addLabel = t(TranslationKey.TypesAdd),
                onAdd = types::openNew,
                isChoice = false,
            )
            Spacer(modifier = Modifier.height(Tokens.Space.M))
            PillButton(
                label = t(TranslationKey.SettingsManageTypes),
                onClick = types::show,
                variant = PillVariant.Solid,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Eyebrow(text = t(TranslationKey.SettingsYourMonth))
        RowGroup {
            ListRow(label = t(TranslationKey.SettingsMonthlyIncome), value = state.income, onClick = onOpenIncome)
            ListRow(label = t(TranslationKey.SettingsMonthStart), value = state.monthStart, hasRule = false, onClick = model::openMonthStart)
        }
        Eyebrow(text = t(TranslationKey.SettingsAccount))
        RowGroup {
            ListRow(label = t(TranslationKey.SettingsLanguage), value = state.language, onClick = model::openLanguage)
            ListRow(label = t(TranslationKey.SettingsChangePassword), hasRule = false, onClick = model::openChangePassword)
        }
        Eyebrow(text = t(TranslationKey.SettingsData))
        RowGroup {
            ListRow(label = t(TranslationKey.SettingsImportCsv), onClick = model::openImport)
            ListRow(label = t(TranslationKey.SettingsExportCsv), value = state.export, onClick = model::export)
            ListRow(label = t(TranslationKey.SettingsSyncNow), value = state.sync, hasRule = false, onClick = model::syncNow)
        }
        PillButton(label = t(TranslationKey.SettingsSignOut), onClick = model::signOut, modifier = Modifier.fillMaxWidth())
    }
}
