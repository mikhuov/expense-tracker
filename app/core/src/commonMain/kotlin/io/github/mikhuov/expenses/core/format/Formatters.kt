package io.github.mikhuov.expenses.core.format

import kotlin.math.abs

private const val NO_BREAK_SPACE = " "
private const val MINUS = "−"
private const val CENTS_PER_EURO = 100

object MoneyFormatter {
    fun format(cents: Long): String {
        val absolute = abs(cents)
        val euros = (absolute / CENTS_PER_EURO).toString()
        val remainder = (absolute % CENTS_PER_EURO).toString().padStart(2, '0')
        val grouped = euros.reversed().chunked(3).joinToString(NO_BREAK_SPACE).reversed()
        val sign = if (cents < 0) MINUS else ""
        return "$sign$grouped,$remainder$NO_BREAK_SPACE€"
    }

    fun wholeEuros(cents: Long): String {
        val euros = (abs(cents) + CENTS_PER_EURO / 2) / CENTS_PER_EURO
        val sign = if (cents < 0) MINUS else ""
        return sign + euros.toString().reversed().chunked(3).joinToString(NO_BREAK_SPACE).reversed()
    }
}

object DateFormatter {
    fun dayAndMonth(isoDate: String): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return isoDate
        val day = parts[2].toIntOrNull() ?: return isoDate
        val month = parts[1].toIntOrNull() ?: return isoDate
        return "$day.$month."
    }
}
