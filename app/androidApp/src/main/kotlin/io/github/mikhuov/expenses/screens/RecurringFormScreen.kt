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
import io.github.mikhuov.expenses.design.BackButton
import io.github.mikhuov.expenses.design.DisplayText
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.FieldButton
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.PillVariant
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.design.TypeChips
import io.github.mikhuov.expenses.features.expense.FormPhase
import io.github.mikhuov.expenses.features.recurring.RecurringFormModel
import io.github.mikhuov.expenses.features.recurring.RecurringFormState
import io.github.mikhuov.expenses.t

@Composable
fun RecurringFormScreen(model: RecurringFormModel, onBack: () -> Unit) {
    val state by model.state.collectAsState()

    ScreenColumn(modifier = Modifier.imePadding()) {
        BackButton(label = t(TranslationKey.CommonBack), onClick = onBack)
        DisplayText(text = state.title)
        when (state.phase) {
            FormPhase.Loading -> Eyebrow(text = t(TranslationKey.CommonLoading))
            FormPhase.LoadFailed, FormPhase.Unavailable -> {
                ErrorNote(text = t(TranslationKey.ErrorUnavailable))
                PillButton(label = t(TranslationKey.CommonRetry), onClick = model::load)
            }
            FormPhase.Ready -> RecurringFields(state, model)
        }
    }
}

@Composable
private fun RecurringFields(state: RecurringFormState, model: RecurringFormModel) {
    AppTextField(
        label = t(TranslationKey.RecurringFormName),
        value = state.name,
        onValueChange = model::onNameChange,
        placeholder = t(TranslationKey.RecurringFormNamePlaceholder),
        error = state.nameError,
        isFreeText = true,
    )
    AmountField(
        label = t(TranslationKey.RecurringFormAmount),
        value = state.amount,
        onValueChange = model::onAmountChange,
        placeholder = t(TranslationKey.ExpenseFormAmountPlaceholder),
        error = state.amountError,
    )
    FieldButton(
        label = t(TranslationKey.RecurringFormDay),
        value = state.day,
        onClick = model::openDayPicker,
        error = state.dayError,
    )
    TypeChips(
        label = t(TranslationKey.RecurringFormType),
        chips = state.types,
        onSelect = model::onTypeSelect,
        error = state.typeError,
    )
    FieldButton(
        label = t(TranslationKey.RecurringFormLastMonth),
        value = state.lastMonth,
        onClick = model::openLastMonthPicker,
        error = state.lastMonthError,
    )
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
        PillButton(
            label = t(TranslationKey.RecurringFormDelete),
            onClick = model::askToDelete,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
