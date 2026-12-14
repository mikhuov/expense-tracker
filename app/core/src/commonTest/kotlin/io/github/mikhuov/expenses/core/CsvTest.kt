package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.importing.CsvProblem
import io.github.mikhuov.expenses.core.importing.Export
import io.github.mikhuov.expenses.core.importing.ExportRow
import io.github.mikhuov.expenses.core.importing.ImportProblem
import io.github.mikhuov.expenses.core.importing.ImportRow
import io.github.mikhuov.expenses.core.importing.RowKind
import io.github.mikhuov.expenses.core.importing.readCsv
import io.github.mikhuov.expenses.core.importing.writeCsv
import kotlin.test.Test
import kotlin.test.assertEquals

class CsvTest {
    @Test
    fun aSpreadsheetFileIsReadWithTheRowNumbersTheSpreadsheetShows() {
        val text = "﻿Date,Type,Amount,Note,Kind\r\n" +
            "2026-01-31,Food,\"8,46+1,35\",\"Lunch, \"\"the usual\"\"\",\r\n" +
            "\r\n" +
            "2026-02-30,Food,12,,expense\r\n" +
            "2026-02-01,Food,12.5x,,\r\n" +
            "2026-02-25,Salary,3200,,INCOME\r\n" +
            "2026-02-03,Kahvi,\"3,20\",\"Monday\nmorning\",expense\r\n"

        val reading = readCsv(text)

        assertEquals(
            listOf(
                ImportRow(2, RowKind.EXPENSE, "2026-01-31", "Food", 981, "Lunch, \"the usual\""),
                ImportRow(6, RowKind.INCOME, "2026-02-25", "Salary", 320_000),
                ImportRow(7, RowKind.EXPENSE, "2026-02-03", "Kahvi", 320, "Monday\nmorning"),
            ),
            reading.rows,
        )
        assertEquals(
            listOf(ImportProblem(4, "date", CsvProblem.NOT_A_DATE), ImportProblem(5, "amount", CsvProblem.NOT_AN_AMOUNT)),
            reading.problems,
        )
    }

    @Test
    fun aQuoteInsideACellDoesNotSwallowTheRowsAfterIt() {
        val text = "date,type,amount,note\n" +
            "2026-11-02,Food,4.50,12\" pizza\n" +
            "2026-11-03,Food,3.20,\n" +
            "2026-11-04,Food,1,\"never closed\n" +
            "2026-11-05,Food,2,\n"

        val reading = readCsv(text)

        assertEquals(
            listOf(
                ImportRow(2, RowKind.EXPENSE, "2026-11-02", "Food", 450, "12\" pizza"),
                ImportRow(3, RowKind.EXPENSE, "2026-11-03", "Food", 320),
            ),
            reading.rows,
        )
        assertEquals(listOf(ImportProblem(4, code = CsvProblem.UNCLOSED_QUOTE)), reading.problems)
    }

    @Test
    fun aFileSavedByFinnishExcelIsRead() {
        val text = "date;type;amount;note\r\n2026-11-02;Ruoka;4,50;Lidl, iso kauppa\r\n"

        assertEquals(
            listOf(ImportRow(2, RowKind.EXPENSE, "2026-11-02", "Ruoka", 450, "Lidl, iso kauppa")),
            readCsv(text).rows,
        )
    }

    @Test
    fun anExportReadsBackAsTheSameRows() {
        val export = Export(
            expenses = listOf(
                ExportRow("2026-03-02", "Kalja", 1_205, "Terassi, \"vihdoin\"\nja aurinko"),
                ExportRow("2026-03-03", "Other", 5, "Two\nlines"),
            ),
            incomes = listOf(ExportRow("2026-02-25", "Palkka", 320_000)),
        )

        val rows = readCsv(writeCsv(export)).rows

        assertEquals(
            listOf(
                ImportRow(2, RowKind.INCOME, "2026-02-25", "Palkka", 320_000),
                ImportRow(3, RowKind.EXPENSE, "2026-03-02", "Kalja", 1_205, "Terassi, \"vihdoin\"\nja aurinko"),
                ImportRow(4, RowKind.EXPENSE, "2026-03-03", "Other", 5, "Two\nlines"),
            ),
            rows,
        )
    }
}
