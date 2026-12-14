package io.github.mikhuov.expenses.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.AppCard
import io.github.mikhuov.expenses.design.BackButton
import io.github.mikhuov.expenses.design.DisplayText
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.ListRow
import io.github.mikhuov.expenses.design.NoteText
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.design.TotalRow
import io.github.mikhuov.expenses.features.income.IncomeSourcesModel
import io.github.mikhuov.expenses.t

@Composable
fun IncomeSourcesScreen(model: IncomeSourcesModel, onBack: () -> Unit) {
    val state by model.state.collectAsState()

    ScreenColumn {
        BackButton(label = t(TranslationKey.CommonBack), onClick = onBack)
        DisplayText(text = t(TranslationKey.IncomeSourcesTitle))
        val total = state.total
        when {
            total != null -> {
                AppCard(modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Regular), background = Tokens.Colors.OrangeLight) {
                    TotalRow(label = t(TranslationKey.IncomeSourcesTotal), amount = total, hasRule = false)
                }
                Eyebrow(text = t(TranslationKey.IncomeSourcesSources))
                state.rows.forEach { row ->
                    ListRow(label = row.name, value = row.amount, onClick = { model.open(row.sourceId) })
                }
                PillButton(label = t(TranslationKey.IncomeSourcesAdd), onClick = model::openNew)
                NoteText(text = t(TranslationKey.IncomeSourcesNote))
            }
            state.failed -> {
                ErrorNote(text = t(TranslationKey.ErrorUnavailable))
                PillButton(label = t(TranslationKey.CommonRetry), onClick = model::refresh)
            }
            else -> Eyebrow(text = t(TranslationKey.CommonLoading))
        }
    }
}
