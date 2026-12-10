package io.github.mikhuov.expenses.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.AmountField
import io.github.mikhuov.expenses.design.AppCard
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.LedgerRow
import io.github.mikhuov.expenses.design.NoteText
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.PillVariant
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.design.TitleText
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.features.month.MonthIncomeModel
import io.github.mikhuov.expenses.t

@Composable
fun MonthIncomeSheet(model: MonthIncomeModel) {
    val state by model.state.collectAsState()

    ScreenColumn(modifier = Modifier.imePadding()) {
        Eyebrow(text = state.eyebrow)
        TitleText(text = state.title)
        AmountField(
            label = t(TranslationKey.MonthIncomeAmount),
            value = state.amount,
            onValueChange = model::onAmountChange,
            placeholder = t(TranslationKey.ExpenseFormAmountPlaceholder),
            error = state.amountError,
        )
        val usual = state.usual
        if (usual != null) {
            AppCard(modifier = Modifier.fillMaxWidth(), background = Tokens.Colors.VioletLight, isRaised = false) {
                LedgerRow(label = t(TranslationKey.MonthIncomeUsual), amount = usual)
            }
        }
        NoteText(text = state.note)
        val error = state.error
        if (error != null) ErrorNote(text = error)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.Space.Xs)) {
            PillButton(
                label = t(TranslationKey.MonthIncomeUseUsual),
                onClick = model::useUsual,
                enabled = state.canUseUsual,
                modifier = Modifier.weight(1f),
            )
            PillButton(
                label = t(TranslationKey.MonthIncomeSave),
                onClick = model::save,
                variant = PillVariant.Accent,
                enabled = state.canSave,
                modifier = Modifier.weight(1f).padding(end = Tokens.Shadow.Small),
            )
        }
    }
}
