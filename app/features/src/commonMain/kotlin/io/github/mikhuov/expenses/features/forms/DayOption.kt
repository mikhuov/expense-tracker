package io.github.mikhuov.expenses.features.forms

data class DayOption(val day: Int, val label: String, val isSelected: Boolean)

internal fun dayOptions(lastDay: Int, selected: Int?): List<DayOption> =
    (1..lastDay).map { DayOption(day = it, label = it.toString(), isSelected = it == selected) }
