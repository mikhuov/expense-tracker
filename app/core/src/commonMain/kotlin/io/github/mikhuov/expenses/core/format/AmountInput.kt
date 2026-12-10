package io.github.mikhuov.expenses.core.format

private const val CENTS_PER_EURO = 100
private const val MAX_EURO_DIGITS = 12
private const val AMOUNT_SEPARATOR = '+'
private val TERM = Regex("""(\d{1,$MAX_EURO_DIGITS})(?:[.,](\d{1,2}))?""")

object AmountInput {
    /** Reads an amount as typed, e.g. "8,46 + 1,35"; null when the text is not an amount. */
    fun toCents(text: String): Long? {
        val compact = text.filterNot { it.isWhitespace() || it == '€' }
        if (compact.isEmpty()) return null
        val terms = compact.split(AMOUNT_SEPARATOR)
        val cents = terms.mapNotNull(::termToCents)
        if (cents.size != terms.size) return null
        return cents.sum()
    }

    private fun termToCents(term: String): Long? {
        val match = TERM.matchEntire(term) ?: return null
        val euros = match.groupValues[1].toLong()
        val cents = match.groupValues[2].padEnd(2, '0').toLong()
        return euros * CENTS_PER_EURO + cents
    }
}
