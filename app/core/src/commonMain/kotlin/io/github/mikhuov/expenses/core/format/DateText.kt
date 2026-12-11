package io.github.mikhuov.expenses.core.format

import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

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

    fun monthName(month: LocalDate, strings: Strings): String = strings.text(MONTH_NAMES[month.month.number - 1])

    fun shortMonth(month: LocalDate, strings: Strings): String =
        strings.text(MONTH_SHORT_NAMES[month.month.number - 1]).replaceFirstChar { it.uppercaseChar() }

    fun weekdays(strings: Strings): List<String> = WEEKDAY_SHORT_NAMES.map(strings::text)

    fun dayAndMonth(date: LocalDate, today: LocalDate, strings: Strings): String =
        dayAndMonth(date, date.year != today.year, strings)

    private fun dayAndMonth(date: LocalDate, withYear: Boolean, strings: Strings): String {
        val params = mapOf(
            "day" to date.day.toString(),
            "month" to strings.text(MONTH_SHORT_NAMES[date.month.number - 1]),
            "monthNumber" to date.month.number.toString(),
            "year" to date.year.toString(),
        )
        val key = if (withYear) TranslationKey.DateDayMonthYear else TranslationKey.DateDayMonth
        return strings.text(key, params)
    }

    fun moment(instant: Instant, zone: TimeZone, today: LocalDate, strings: Strings): String {
        val local = instant.toLocalDateTime(zone)
        val time = strings.text(TranslationKey.DateTime, mapOf("hour" to local.hour.toString(), "minute" to local.minute.toString().padStart(2, '0')))
        if (local.date == today) return time
        return strings.text(TranslationKey.DateDayTime, mapOf("date" to dayAndMonth(local.date, today, strings), "time" to time))
    }

    fun monthTitle(month: LocalDate, withYear: Boolean, strings: Strings): String {
        val title = if (withYear) monthAndYear(month, strings) else strings.text(MONTH_NAMES[month.month.number - 1])
        return title.replaceFirstChar { it.uppercaseChar() }
    }

    fun range(firstDay: LocalDate, lastDay: LocalDate, withYear: Boolean, strings: Strings): String {
        val fromYear = withYear && firstDay.year != lastDay.year
        return strings.text(
            TranslationKey.MonthRange,
            mapOf("from" to dayAndMonth(firstDay, fromYear, strings), "to" to dayAndMonth(lastDay, withYear, strings)),
        )
    }

    fun dayHeading(date: LocalDate, today: LocalDate, strings: Strings): String {
        if (date == today) return strings.text(TranslationKey.DayToday)
        if (date == today.minus(1, DateTimeUnit.DAY)) return strings.text(TranslationKey.DayYesterday)
        val params = mapOf(
            "weekday" to strings.text(WEEKDAY_SHORT_NAMES[date.dayOfWeek.isoDayNumber - 1]),
            "day" to date.day.toString(),
            "month" to strings.text(MONTH_SHORT_NAMES[date.month.number - 1]),
            "monthNumber" to date.month.number.toString(),
            "year" to date.year.toString(),
        )
        val key = if (date.year == today.year) TranslationKey.DateWeekdayDayMonth else TranslationKey.DateWeekdayDayMonthYear
        return strings.text(key, params)
    }

    fun ordinalDay(day: Int, strings: Strings): String {
        val key = when {
            day % 100 in 11..13 -> TranslationKey.OrdinalOther
            day % 10 == 1 -> TranslationKey.OrdinalOne
            day % 10 == 2 -> TranslationKey.OrdinalTwo
            day % 10 == 3 -> TranslationKey.OrdinalFew
            else -> TranslationKey.OrdinalOther
        }
        return strings.text(key, mapOf("day" to day.toString()))
    }
}
