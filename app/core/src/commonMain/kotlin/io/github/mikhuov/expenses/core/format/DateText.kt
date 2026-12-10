package io.github.mikhuov.expenses.core.format

import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

private val MONTH_NAMES = listOf(
    TranslationKey.MonthName1, TranslationKey.MonthName2, TranslationKey.MonthName3, TranslationKey.MonthName4,
    TranslationKey.MonthName5, TranslationKey.MonthName6, TranslationKey.MonthName7, TranslationKey.MonthName8,
    TranslationKey.MonthName9, TranslationKey.MonthName10, TranslationKey.MonthName11, TranslationKey.MonthName12,
)

private val MONTH_SHORT_NAMES = listOf(
    TranslationKey.MonthShort1, TranslationKey.MonthShort2, TranslationKey.MonthShort3, TranslationKey.MonthShort4,
    TranslationKey.MonthShort5, TranslationKey.MonthShort6, TranslationKey.MonthShort7, TranslationKey.MonthShort8,
    TranslationKey.MonthShort9, TranslationKey.MonthShort10, TranslationKey.MonthShort11, TranslationKey.MonthShort12,
)

private val WEEKDAY_SHORT_NAMES = listOf(
    TranslationKey.WeekdayShort1, TranslationKey.WeekdayShort2, TranslationKey.WeekdayShort3, TranslationKey.WeekdayShort4,
    TranslationKey.WeekdayShort5, TranslationKey.WeekdayShort6, TranslationKey.WeekdayShort7,
)

object DateText {
    fun monthAndYear(date: LocalDate, strings: Strings): String {
        val month = strings.text(MONTH_NAMES[date.month.number - 1])
        return strings.text(TranslationKey.CalendarTitle, mapOf("month" to month, "year" to date.year.toString()))
    }

    fun weekdays(strings: Strings): List<String> = WEEKDAY_SHORT_NAMES.map(strings::text)

    fun dayAndMonth(date: LocalDate, today: LocalDate, strings: Strings): String {
        val params = mapOf(
            "day" to date.day.toString(),
            "month" to strings.text(MONTH_SHORT_NAMES[date.month.number - 1]),
            "monthNumber" to date.month.number.toString(),
            "year" to date.year.toString(),
        )
        val key = if (date.year == today.year) TranslationKey.DateDayMonth else TranslationKey.DateDayMonthYear
        return strings.text(key, params)
    }
}
