package io.github.mikhuov.expenses.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.DayGrid
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.features.recurring.RecurringFormModel
import io.github.mikhuov.expenses.t

@Composable
fun RecurringDaySheet(model: RecurringFormModel) {
    val state by model.state.collectAsState()

    ScreenColumn {
        Eyebrow(text = t(TranslationKey.RecurringFormDay))
        DayGrid(days = state.days, onSelect = model::pickDay)
    }
}
