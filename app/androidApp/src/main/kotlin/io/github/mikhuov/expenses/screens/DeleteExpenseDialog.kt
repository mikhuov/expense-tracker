package io.github.mikhuov.expenses.screens

import androidx.compose.runtime.Composable
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.ConfirmDialog
import io.github.mikhuov.expenses.features.expense.ExpenseFormModel
import io.github.mikhuov.expenses.t

@Composable
fun DeleteExpenseDialog(model: ExpenseFormModel) {
    ConfirmDialog(
        title = t(TranslationKey.DeleteExpenseTitle),
        message = t(TranslationKey.DeleteExpenseBody),
        confirmLabel = t(TranslationKey.DeleteExpenseConfirm),
        cancelLabel = t(TranslationKey.CommonCancel),
        onConfirm = model::confirmDelete,
        onCancel = model::cancelDelete,
    )
}
