package io.github.mikhuov.expenses.core.importing

import io.github.mikhuov.expenses.core.format.AmountInput
import kotlinx.datetime.LocalDate

private const val BYTE_ORDER_MARK = "﻿"
private const val LINE_END = "\r\n"
private const val QUOTE = '"'
private const val SEPARATOR = ','
private const val SPREADSHEET_SEPARATOR = ';'
private const val CENTS_PER_EURO = 100
private const val HEADER_ROW = 1
private val DATE = Regex("""\d{4}-\d{2}-\d{2}""")

object CsvColumn {
    const val DATE = "date"
    const val TYPE = "type"
    const val AMOUNT = "amount"
    const val NOTE = "note"
    const val KIND = "kind"

    val required = listOf(DATE, TYPE, AMOUNT, NOTE)
}

object CsvProblem {
    const val EMPTY = "empty_file"
    const val NO_ROWS = "no_rows"
    const val UNCLOSED_QUOTE = "unclosed_quote"
    const val MISSING_COLUMN = "missing_column"
    const val REQUIRED = "required"
    const val NOT_A_DATE = "not_a_date"
    const val NOT_AN_AMOUNT = "not_an_amount"
    const val UNKNOWN_KIND = "unknown_kind"
}

data class CsvReading(val rows: List<ImportRow>, val problems: List<ImportProblem>)

fun readCsv(text: String): CsvReading {
    val content = text.removePrefix(BYTE_ORDER_MARK)
    val parsed = records(content, separator(content))
    val records = parsed.records
    if (records.all { record -> record.all { it.isBlank() } }) {
        return CsvReading(emptyList(), listOf(ImportProblem(HEADER_ROW, code = CsvProblem.EMPTY)))
    }
    val header = records.first().map { it.trim().lowercase() }
    val missing = CsvColumn.required.filter { it !in header }
    if (missing.isNotEmpty()) {
        return CsvReading(emptyList(), missing.map { ImportProblem(HEADER_ROW, it, CsvProblem.MISSING_COLUMN) })
    }
    val rows = mutableListOf<ImportRow>()
    val problems = mutableListOf<ImportProblem>()
    records.withIndex().drop(1).forEach { (index, record) ->
        val row = index + 1
        if (index == parsed.unclosedRecord) {
            problems += ImportProblem(row, code = CsvProblem.UNCLOSED_QUOTE)
            return@forEach
        }
        if (record.all { it.isBlank() }) return@forEach
        val cells = header.zip(record.map(String::trim)).toMap()
        val found = rowProblems(row, cells)
        if (found.isEmpty()) rows += importRow(row, cells) else problems += found
    }
    if (rows.isEmpty() && problems.isEmpty()) problems += ImportProblem(HEADER_ROW, code = CsvProblem.NO_ROWS)
    return CsvReading(rows, problems)
}

fun writeCsv(export: Export): String = buildString {
    append(BYTE_ORDER_MARK)
    append(listOf(CsvColumn.DATE, CsvColumn.TYPE, CsvColumn.AMOUNT, CsvColumn.NOTE, CsvColumn.KIND).joinToString(","))
    append(LINE_END)
    val lines = export.incomes.map { it to RowKind.INCOME } + export.expenses.map { it to RowKind.EXPENSE }
    lines.sortedBy { (row, _) -> row.date }.forEach { (row, kind) ->
        append(listOf(row.date, row.type, amountText(row.amountCents), row.note.orEmpty(), kind).joinToString(",", transform = ::cell))
        append(LINE_END)
    }
}

private fun rowProblems(row: Int, cells: Map<String, String>): List<ImportProblem> {
    val date = cells[CsvColumn.DATE].orEmpty()
    val amount = cells[CsvColumn.AMOUNT].orEmpty()
    val kind = cells[CsvColumn.KIND].orEmpty().lowercase()
    return listOfNotNull(
        when {
            date.isEmpty() -> CsvProblem.REQUIRED
            !DATE.matches(date) || runCatching { LocalDate.parse(date) }.isFailure -> CsvProblem.NOT_A_DATE
            else -> null
        }?.let { ImportProblem(row, CsvColumn.DATE, it) },
        ImportProblem(row, CsvColumn.TYPE, CsvProblem.REQUIRED).takeIf { cells[CsvColumn.TYPE].isNullOrEmpty() },
        when {
            amount.isEmpty() -> CsvProblem.REQUIRED
            AmountInput.toCents(amount) == null -> CsvProblem.NOT_AN_AMOUNT
            else -> null
        }?.let { ImportProblem(row, CsvColumn.AMOUNT, it) },
        ImportProblem(row, CsvColumn.KIND, CsvProblem.UNKNOWN_KIND)
            .takeIf { kind.isNotEmpty() && kind != RowKind.EXPENSE && kind != RowKind.INCOME },
    )
}

private fun importRow(row: Int, cells: Map<String, String>) = ImportRow(
    row = row,
    kind = cells[CsvColumn.KIND].orEmpty().lowercase().ifEmpty { RowKind.EXPENSE },
    date = cells.getValue(CsvColumn.DATE),
    type = cells.getValue(CsvColumn.TYPE),
    amountCents = checkNotNull(AmountInput.toCents(cells.getValue(CsvColumn.AMOUNT))),
    note = cells[CsvColumn.NOTE]?.ifEmpty { null },
)

private class Records(val records: List<List<String>>, val unclosedRecord: Int?)

private fun separator(text: String): Char {
    val header = text.substringBefore('\n')
    return if (SPREADSHEET_SEPARATOR in header && SEPARATOR !in header) SPREADSHEET_SEPARATOR else SEPARATOR
}

private fun records(text: String, separator: Char): Records {
    val records = mutableListOf<List<String>>()
    var cells = mutableListOf<String>()
    val cell = StringBuilder()
    var isQuoted = false
    var isCellStart = true
    var index = 0
    while (index < text.length) {
        val char = text[index]
        val wasCellStart = isCellStart
        isCellStart = false
        when {
            isQuoted && char == QUOTE && text.getOrNull(index + 1) == QUOTE -> {
                cell.append(QUOTE)
                index++
            }
            isQuoted && char == QUOTE -> isQuoted = false
            wasCellStart && char == QUOTE -> isQuoted = true
            !isQuoted && char == separator -> {
                cells += cell.toString()
                cell.clear()
                isCellStart = true
            }
            !isQuoted && (char == '\n' || char == '\r') -> {
                if (char == '\r' && text.getOrNull(index + 1) == '\n') index++
                cells += cell.toString()
                cell.clear()
                records += cells
                cells = mutableListOf()
                isCellStart = true
            }
            else -> cell.append(char)
        }
        index++
    }
    val unclosedRecord = records.size.takeIf { isQuoted }
    if (cell.isNotEmpty() || cells.isNotEmpty() || isQuoted) {
        cells += cell.toString()
        records += cells
    }
    return Records(records, unclosedRecord)
}

private fun cell(value: String): String {
    val needsQuotes = value.any { it == QUOTE || it == SEPARATOR || it == '\n' || it == '\r' }
    return if (needsQuotes) "$QUOTE${value.replace("$QUOTE", "$QUOTE$QUOTE")}$QUOTE" else value
}

private fun amountText(cents: Long): String = "${cents / CENTS_PER_EURO}.${(cents % CENTS_PER_EURO).toString().padStart(2, '0')}"
