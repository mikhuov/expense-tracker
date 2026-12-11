package io.github.mikhuov.expenses.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.DayGrid
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.NoteText
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.features.settings.SettingsModel
import io.github.mikhuov.expenses.t

@Composable
fun MonthStartDaySheet(model: SettingsModel) {
    val state by model.state.collectAsState()

    ScreenColumn {
        Eyebrow(text = t(TranslationKey.SettingsMonthStart))
        DayGrid(days = state.startDays, onSelect = model::pickMonthStart)
        NoteText(text = t(TranslationKey.SettingsMonthStartNote))
        val error = state.startDayError
        if (error != null) ErrorNote(text = error)
    }
}
