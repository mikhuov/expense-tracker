package io.github.mikhuov.expenses.features.importing

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.errorMessageKey
import io.github.mikhuov.expenses.core.api.fieldErrorKey
import io.github.mikhuov.expenses.core.api.fieldErrorParams
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.importing.CsvProblem
import io.github.mikhuov.expenses.core.importing.CsvReading
import io.github.mikhuov.expenses.core.importing.ImportApi
import io.github.mikhuov.expenses.core.importing.ImportCheck
import io.github.mikhuov.expenses.core.importing.ImportProblem
import io.github.mikhuov.expenses.core.importing.readCsv
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptic
import io.github.mikhuov.expenses.features.app.Haptics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SHOWN_PROBLEMS = 50
private const val ROWS_FIELD = "rows"
private const val TOO_MANY = "too_many"

data class ImportState(
    val title: String = "",
    val isExplaining: Boolean = true,
    val busy: String? = null,
    val summary: ImportSummary? = null,
    val done: String? = null,
    val error: String? = null,
    val canRetry: Boolean = false,
    val chooseLabel: String = "",
    val isChooseMain: Boolean = true,
    val canChoose: Boolean = true,
    val isPickingFile: Boolean = false,
)

data class ImportSummary(
    val ready: String,
    val duplicates: String,
    val unreadable: String,
    val problems: List<ProblemLine>,
    val moreProblems: String?,
    val addLabel: String,
    val canAdd: Boolean,
)

data class ProblemLine(val title: String, val message: String)

private enum class Step { Check, Add }

private data class Progress(
    val reading: CsvReading? = null,
    val check: ImportCheck? = null,
    val working: Step? = null,
    val failed: Step? = null,
    val failure: ApiResult<Nothing>? = null,
    val added: Int? = null,
    val isFileUnreadable: Boolean = false,
    val isPickingFile: Boolean = false,
)

class ImportModel internal constructor(
    private val api: ImportApi,
    private val changes: Changes,
    private val haptics: Haptics,
    strings: StateFlow<Strings>,
    private val scope: CoroutineScope,
) {
    private val progress = MutableStateFlow(Progress())
    val state: StateFlow<ImportState> = combine(progress, strings, ::importState)
        .stateIn(scope, SharingStarted.WhileSubscribed(), importState(progress.value, strings.value))

    fun chooseFile() {
        if (progress.value.working != null) return
        progress.update { it.copy(isPickingFile = true) }
    }

    fun pickerClosed() {
        progress.update { it.copy(isPickingFile = false) }
    }

    fun fileChosen(text: String?) {
        if (progress.value.working != null) return
        if (text == null) {
            progress.value = Progress(isFileUnreadable = true)
            return
        }
        val reading = readCsv(text)
        if (reading.rows.isEmpty()) {
            progress.value = Progress(reading = reading, check = ImportCheck(ready = 0, duplicates = 0))
            return
        }
        progress.value = Progress(reading = reading)
        check()
    }

    fun add() {
        val current = progress.value
        val check = current.check ?: return
        if (current.working != null || current.added != null || check.ready == 0) return
        send(Step.Add)
    }

    fun retry() {
        val failed = progress.value.failed ?: return
        if (progress.value.working == null) send(failed)
    }

    private fun check() = send(Step.Check)

    private fun send(step: Step) {
        val rows = progress.value.reading?.rows ?: return
        progress.update { it.copy(working = step, failed = null, failure = null) }
        scope.launch {
            val result = if (step == Step.Check) api.preview(rows) else api.run(rows)
            progress.update { current ->
                when {
                    result !is ApiResult.Success -> current.copy(working = null, failed = step, failure = result as ApiResult<Nothing>)
                    step == Step.Check -> current.copy(working = null, check = result.value)
                    else -> current.copy(working = null, added = result.value.ready)
                }
            }
            if (step == Step.Add && result is ApiResult.Success) {
                haptics.play(Haptic.Success)
                changes.announce()
            }
        }
    }
}

private fun importState(progress: Progress, strings: Strings): ImportState {
    val check = progress.check
    val isWorking = progress.working != null
    return ImportState(
        title = strings.text(if (check == null || progress.added != null) TranslationKey.ImportTitle else TranslationKey.ImportCheckTitle),
        isExplaining = progress.reading == null,
        busy = when (progress.working) {
            Step.Check -> strings.text(TranslationKey.ImportChecking)
            Step.Add -> strings.text(TranslationKey.ImportAdding)
            null -> null
        },
        summary = check?.takeIf { progress.added == null }?.let { summary(progress, it, isWorking, strings) },
        done = progress.added?.let { added ->
            if (added == 1) strings.text(TranslationKey.ImportDoneOne)
            else strings.text(TranslationKey.ImportDoneMany, mapOf("count" to added.toString()))
        },
        error = errorText(progress, strings),
        canRetry = progress.failed == Step.Check,
        chooseLabel = strings.text(if (progress.reading == null) TranslationKey.ImportChoose else TranslationKey.ImportChooseAnother),
        isChooseMain = check == null,
        canChoose = !isWorking,
        isPickingFile = progress.isPickingFile,
    )
}

private fun summary(progress: Progress, check: ImportCheck, isWorking: Boolean, strings: Strings): ImportSummary {
    val problems = (progress.reading?.problems.orEmpty() + check.problems).sortedBy { it.row }
    val hidden = problems.size - SHOWN_PROBLEMS
    return ImportSummary(
        ready = check.ready.toString(),
        duplicates = check.duplicates.toString(),
        unreadable = problems.distinctBy { it.row }.size.toString(),
        problems = problems.take(SHOWN_PROBLEMS).map { it.line(strings) },
        moreProblems = strings.text(TranslationKey.ImportMoreProblems, mapOf("count" to hidden.toString())).takeIf { hidden > 0 },
        addLabel = if (check.ready == 1) strings.text(TranslationKey.ImportAddOne)
        else strings.text(TranslationKey.ImportAddMany, mapOf("count" to check.ready.toString())),
        canAdd = check.ready > 0 && !isWorking,
    )
}

private fun ImportProblem.line(strings: Strings): ProblemLine {
    val column = field
    val title = if (column == null || code == CsvProblem.MISSING_COLUMN) {
        strings.text(TranslationKey.ImportRow, mapOf("row" to row.toString()))
    } else {
        strings.text(TranslationKey.ImportRowColumn, mapOf("row" to row.toString(), "column" to column))
    }
    val message = when (code) {
        CsvProblem.EMPTY -> strings.text(TranslationKey.ImportProblemEmpty)
        CsvProblem.NO_ROWS -> strings.text(TranslationKey.ImportProblemNoRows)
        CsvProblem.UNCLOSED_QUOTE -> strings.text(TranslationKey.ImportProblemUnclosedQuote)
        CsvProblem.MISSING_COLUMN -> strings.text(TranslationKey.ImportProblemMissingColumn, mapOf("column" to column.orEmpty()))
        CsvProblem.NOT_A_DATE -> strings.text(TranslationKey.ImportProblemNotADate)
        CsvProblem.NOT_AN_AMOUNT -> strings.text(TranslationKey.ErrorFieldNotAnAmount)
        CsvProblem.UNKNOWN_KIND -> strings.text(TranslationKey.ImportProblemUnknownKind)
        else -> asFieldError().let { strings.text(fieldErrorKey(it), fieldErrorParams(it)) }
    }
    return ProblemLine(title, message)
}

private fun errorText(progress: Progress, strings: Strings): String? {
    if (progress.isFileUnreadable) return strings.text(TranslationKey.ImportFileUnreadable)
    return when (val failure = progress.failure) {
        null, is ApiResult.Success -> null
        ApiResult.Unavailable -> strings.text(TranslationKey.ErrorUnavailable)
        is ApiResult.Refused -> {
            val tooMany = failure.errors.firstOrNull { it.field == ROWS_FIELD && it.code == TOO_MANY }
            if (tooMany != null) strings.text(TranslationKey.ImportTooMany, tooMany.params)
            else strings.text(errorMessageKey(failure.code))
        }
    }
}
