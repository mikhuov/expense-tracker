package io.github.mikhuov.expenses.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.mikhuov.expenses.design.ConfirmDialog
import io.github.mikhuov.expenses.features.recurring.RecurringFormModel

@Composable
fun RecurringAlreadyDueDialog(model: RecurringFormModel) {
    val state by model.state.collectAsState()
    val question = state.question ?: return

    ConfirmDialog(
        title = question.title,
        message = question.body,
        confirmLabel = question.include,
        cancelLabel = question.skip,
        onConfirm = model::includeThisMonth,
        onCancel = model::startNextMonth,
    )
}
