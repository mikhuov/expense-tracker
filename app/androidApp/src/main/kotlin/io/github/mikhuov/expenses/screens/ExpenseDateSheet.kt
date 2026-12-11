package io.github.mikhuov.expenses.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.CalendarGrid
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.MonthHeader
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.features.expense.ExpenseFormModel
import io.github.mikhuov.expenses.t

@Composable
fun ExpenseDateSheet(model: ExpenseFormModel) {
    val state by model.state.collectAsState()
    val calendar = state.calendar ?: return

    ScreenColumn {
        Eyebrow(text = t(TranslationKey.ExpenseDateTitle))
        MonthHeader(
            title = calendar.title,
            previousLabel = t(TranslationKey.CommonPrevious),
            nextLabel = t(TranslationKey.CommonNext),
            onPrevious = model::showPreviousMonth,
            onNext = model::showNextMonth,
        )
        CalendarGrid(weekdays = calendar.weekdays, weeks = calendar.weeks, onSelect = model::pickDate)
    }
}
