package io.github.mikhuov.expenses.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.AmountField
import io.github.mikhuov.expenses.design.AppTextField
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.NoteText
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.PillVariant
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.design.TitleText
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.features.income.IncomeSourceFormModel
import io.github.mikhuov.expenses.t

@Composable
fun IncomeSourceFormSheet(model: IncomeSourceFormModel) {
    val state by model.state.collectAsState()

    ScreenColumn(modifier = Modifier.imePadding()) {
        TitleText(text = state.title)
        AppTextField(
            label = t(TranslationKey.IncomeSourceName),
            value = state.name,
            onValueChange = model::onNameChange,
            placeholder = t(TranslationKey.IncomeSourceNamePlaceholder),
            error = state.nameError,
            isFreeText = true,
        )
        AmountField(
            label = t(TranslationKey.IncomeSourceAmount),
            value = state.amount,
            onValueChange = model::onAmountChange,
            placeholder = t(TranslationKey.ExpenseFormAmountPlaceholder),
            error = state.amountError,
        )
        NoteText(text = t(TranslationKey.IncomeSourceAmountNote))
        val error = state.error
        if (error != null) ErrorNote(text = error)
        PillButton(
            label = t(TranslationKey.CommonSave),
            onClick = model::save,
            variant = PillVariant.Accent,
            enabled = state.canSave,
            modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Small),
        )
        if (state.canDelete) {
            PillButton(label = t(TranslationKey.IncomeSourceDelete), onClick = model::askToDelete, modifier = Modifier.fillMaxWidth())
        }
    }
}
