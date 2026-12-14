package io.github.mikhuov.expenses.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.ConfirmDialog
import io.github.mikhuov.expenses.features.income.IncomeSourceFormModel
import io.github.mikhuov.expenses.t

@Composable
fun DeleteIncomeSourceDialog(model: IncomeSourceFormModel) {
    val state by model.state.collectAsState()

    ConfirmDialog(
        title = state.deleteTitle,
        message = t(TranslationKey.DeleteIncomeSourceBody),
        confirmLabel = t(TranslationKey.CommonDelete),
        cancelLabel = t(TranslationKey.CommonCancel),
        onConfirm = model::confirmDelete,
        onCancel = model::cancelDelete,
    )
}
