package io.github.mikhuov.expenses.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.MonthGrid
import io.github.mikhuov.expenses.design.MonthHeader
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.features.recurring.RecurringFormModel
import io.github.mikhuov.expenses.t

@Composable
fun RecurringLastMonthSheet(model: RecurringFormModel) {
    val state by model.state.collectAsState()
    val picker = state.lastMonthPicker

    ScreenColumn {
        Eyebrow(text = t(TranslationKey.RecurringFormLastMonth))
        MonthHeader(
            title = picker.title,
            previousLabel = t(TranslationKey.CommonPrevious),
            nextLabel = t(TranslationKey.CommonNext),
            onPrevious = model::showPreviousYear,
            onNext = model::showNextYear,
        )
        MonthGrid(months = picker.months, onSelect = model::pickLastMonth)
        PillButton(label = t(TranslationKey.RecurringFormNoEnd), onClick = model::clearLastMonth, modifier = Modifier.fillMaxWidth())
    }
}
