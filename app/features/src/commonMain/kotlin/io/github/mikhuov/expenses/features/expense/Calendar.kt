package io.github.mikhuov.expenses.features.expense

import io.github.mikhuov.expenses.core.format.DateText
import io.github.mikhuov.expenses.core.i18n.Strings
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

private const val DAYS_IN_WEEK = 7

data class CalendarDay(val date: String, val label: String, val isSelected: Boolean, val isToday: Boolean)

data class CalendarCell(val day: CalendarDay?)

data class CalendarState(val title: String, val weekdays: List<String>, val weeks: List<List<CalendarCell>>)

internal fun LocalDate.firstDayOfMonth(): LocalDate = LocalDate(year, month, 1)

internal fun calendar(shownMonth: LocalDate, selected: LocalDate, today: LocalDate, strings: Strings): CalendarState {
    val lastDay = shownMonth.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
    val days = (1..lastDay.day).map { day ->
        val date = LocalDate(shownMonth.year, shownMonth.month, day)
        CalendarCell(CalendarDay(date.toString(), day.toString(), isSelected = date == selected, isToday = date == today))
    }
    val leadingBlanks = List(shownMonth.dayOfWeek.isoDayNumber - 1) { CalendarCell(null) }
    val weeks = (leadingBlanks + days).chunked(DAYS_IN_WEEK).map { week -> week + List(DAYS_IN_WEEK - week.size) { CalendarCell(null) } }
    return CalendarState(
        title = DateText.monthAndYear(shownMonth, strings),
        weekdays = DateText.weekdays(strings),
        weeks = weeks,
    )
}
