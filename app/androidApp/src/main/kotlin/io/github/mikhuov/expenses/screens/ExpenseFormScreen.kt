package io.github.mikhuov.expenses.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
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
import io.github.mikhuov.expenses.design.UnavailableNotice
import io.github.mikhuov.expenses.features.expense.ExpenseFormModel
import io.github.mikhuov.expenses.features.expense.ExpenseFormState
import io.github.mikhuov.expenses.features.expense.FormPhase
import io.github.mikhuov.expenses.t

@Composable
fun ExpenseFormScreen(model: ExpenseFormModel, onBack: () -> Unit) {
    val state by model.state.collectAsState()

    ScreenColumn(modifier = Modifier.imePadding()) {
        BackButton(label = t(TranslationKey.CommonBack), onClick = onBack)
        DisplayText(text = state.title)
        when (state.phase) {
            FormPhase.Loading -> Eyebrow(text = t(TranslationKey.CommonLoading))
            FormPhase.LoadFailed -> {
                ErrorNote(text = t(TranslationKey.ErrorUnavailable))
                PillButton(label = t(TranslationKey.CommonRetry), onClick = model::load)
            }
            FormPhase.Unavailable -> UnavailableNotice(
                text = t(TranslationKey.ExpenseFormUnavailable),
                backLabel = t(TranslationKey.CommonBack),
                onBack = onBack,
            )
            FormPhase.Ready -> ExpenseFields(state, model)
        }
    }
}

@Composable
private fun ExpenseFields(state: ExpenseFormState, model: ExpenseFormModel) {
    AmountField(
        label = t(TranslationKey.ExpenseFormAmount),
        value = state.amount,
        onValueChange = model::onAmountChange,
        placeholder = t(TranslationKey.ExpenseFormAmountPlaceholder),
        error = state.amountError,
        focusOnOpen = state.focusAmount,
    )
    TypeChips(
        label = t(TranslationKey.ExpenseFormType),
        chips = state.types,
        onSelect = model::onTypeSelect,
        error = state.typeError,
        addLabel = t(TranslationKey.TypesAdd),
        onAdd = model::addType,
    )
    FieldButton(
        label = t(TranslationKey.ExpenseFormDate),
        value = state.date,
        onClick = model::openDatePicker,
        error = state.dateError,
    )
    AppTextField(
        label = t(TranslationKey.ExpenseFormNote),
        value = state.note,
        onValueChange = model::onNoteChange,
        placeholder = t(TranslationKey.ExpenseFormNotePlaceholder),
        error = state.noteError,
        isFreeText = true,
        imeAction = ImeAction.Done,
    )
    val error = state.error
    if (error != null) ErrorNote(text = error)
    PillButton(
        label = t(TranslationKey.ExpenseFormSave),
        onClick = model::save,
        variant = PillVariant.Accent,
        enabled = state.canSave,
        modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Small),
    )
    if (state.canDelete) {
        PillButton(
            label = t(TranslationKey.ExpenseFormDelete),
            onClick = model::askToDelete,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
