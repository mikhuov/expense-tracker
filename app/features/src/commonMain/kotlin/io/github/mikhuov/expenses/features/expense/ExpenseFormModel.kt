package io.github.mikhuov.expenses.features.expense

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.api.errorMessageKey
import io.github.mikhuov.expenses.core.api.fieldErrorKey
import io.github.mikhuov.expenses.core.api.fieldErrorParams
import io.github.mikhuov.expenses.core.expenses.Expense
import io.github.mikhuov.expenses.core.expenses.ExpenseInput
import io.github.mikhuov.expenses.core.expenses.ExpensesApi
import io.github.mikhuov.expenses.core.format.AmountInput
import io.github.mikhuov.expenses.core.format.DateText
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.offline.Refusal
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.core.types.ExpenseType
import io.github.mikhuov.expenses.core.types.TypeColour
import io.github.mikhuov.expenses.core.types.TypesApi
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptic
import io.github.mikhuov.expenses.features.app.Haptics
import io.github.mikhuov.expenses.features.calendar.CalendarState
import io.github.mikhuov.expenses.features.calendar.calendar
import io.github.mikhuov.expenses.features.calendar.firstDayOfMonth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

private const val AMOUNT_FIELD = "amount_cents"
private const val TYPE_FIELD = "type_id"
private const val DATE_FIELD = "spent_on"
private const val NOTE_FIELD = "note"
private val FORM_FIELDS = setOf(AMOUNT_FIELD, TYPE_FIELD, DATE_FIELD, NOTE_FIELD)
private const val NOT_FOUND = "not_found"

enum class FormPhase { Loading, Ready, Unavailable, LoadFailed }

data class TypeChip(val id: String, val name: String, val colour: TypeColour, val isSelected: Boolean)

data class ExpenseFormState(
    val phase: FormPhase = FormPhase.Loading,
    val title: String = "",
    val amount: String = "",
    val amountError: String? = null,
    val focusAmount: Boolean = false,
    val types: List<TypeChip> = emptyList(),
    val typeError: String? = null,
    val date: String = "",
    val dateError: String? = null,
    val note: String = "",
    val noteError: String? = null,
    val error: String? = null,
    val canSave: Boolean = false,
    val canDelete: Boolean = false,
    val calendar: CalendarState? = null,
)

private data class Draft(
    val spentOn: LocalDate,
    val shownMonth: LocalDate,
    val phase: FormPhase = FormPhase.Loading,
    val amountText: String = "",
    val typeId: String? = null,
    val note: String = "",
    val types: List<ExpenseType> = emptyList(),
    val isSaving: Boolean = false,
    val refusal: List<FieldError> = emptyList(),
    val failure: TranslationKey? = null,
)

class ExpenseFormModel internal constructor(
    val expenseId: String,
    private val isNew: Boolean,
    private val expensesApi: ExpensesApi,
    private val typesApi: TypesApi,
    private val navigator: Navigator,
    private val changes: Changes,
    private val haptics: Haptics,
    private val openNewType: (List<ExpenseType>, (String) -> Unit) -> Unit,
    strings: StateFlow<Strings>,
    clock: () -> LocalDate,
    day: LocalDate?,
    private val refusalOf: suspend (String) -> Refusal?,
    private val scope: CoroutineScope,
) {
    private val today = clock()
    private val route = Route.ExpenseForm(expenseId, isNew)
    private val draft = MutableStateFlow((day ?: today).let { Draft(spentOn = it, shownMonth = it.firstDayOfMonth()) })
    val state: StateFlow<ExpenseFormState> = combine(draft, strings, ::formState)
        .stateIn(scope, SharingStarted.WhileSubscribed(), formState(draft.value, strings.value))

    init {
        load()
    }

    fun load() {
        draft.update { it.copy(phase = FormPhase.Loading) }
        scope.launch {
            val types = typesApi.types()
            val expense = if (isNew) null else expensesApi.expense(expenseId)
            val refusal = if (isNew) null else refusalOf(expenseId)
            draft.update { it.loaded(types, expense).refusedBy(refusal) }
        }
    }

    fun onAmountChange(text: String) {
        draft.update { it.copy(amountText = text, refusal = it.refusal.without(AMOUNT_FIELD), failure = null) }
    }

    fun onTypeSelect(typeId: String) {
        draft.update { it.copy(typeId = typeId, refusal = it.refusal.without(TYPE_FIELD), failure = null) }
    }

    fun addType() {
        val current = draft.value
        if (current.phase != FormPhase.Ready || current.isSaving) return
        openNewType(current.types) { typeId -> showCreatedType(typeId) }
    }

    private fun showCreatedType(typeId: String) {
        scope.launch {
            val types = typesApi.types()
            if (types !is ApiResult.Success) return@launch
            val isListed = types.value.any { it.typeId == typeId }
            draft.update { current ->
                if (!isListed) return@update current.copy(types = types.value)
                current.copy(types = types.value, typeId = typeId, refusal = current.refusal.without(TYPE_FIELD), failure = null)
            }
        }
    }

    fun onNoteChange(text: String) {
        draft.update { it.copy(note = text, refusal = it.refusal.without(NOTE_FIELD), failure = null) }
    }

    fun openDatePicker() {
        draft.update { it.copy(shownMonth = it.spentOn.firstDayOfMonth()) }
        navigator.present(Route.ExpenseDate(expenseId))
    }

    fun showPreviousMonth() {
        draft.update { it.copy(shownMonth = it.shownMonth.minus(1, DateTimeUnit.MONTH)) }
    }

    fun showNextMonth() {
        draft.update { it.copy(shownMonth = it.shownMonth.plus(1, DateTimeUnit.MONTH)) }
    }

    fun pickDate(date: String) {
        draft.update { it.copy(spentOn = LocalDate.parse(date), refusal = it.refusal.without(DATE_FIELD), failure = null) }
        navigator.dismissSheet()
    }

    fun save() {
        val current = draft.value
        val input = current.input(expenseId) ?: return
        if (current.isSaving) return
        draft.update { it.copy(isSaving = true, failure = null) }
        scope.launch {
            val result = if (isNew) expensesApi.add(input) else expensesApi.update(input)
            finish(result, Haptic.Success)
        }
    }

    fun askToDelete() {
        navigator.showDialog(Route.DeleteExpense(expenseId))
    }

    fun cancelDelete() {
        navigator.dismissDialog()
    }

    fun confirmDelete() {
        navigator.dismissDialog()
        if (draft.value.isSaving) return
        draft.update { it.copy(isSaving = true, failure = null) }
        scope.launch { finish(expensesApi.delete(expenseId), Haptic.Impact) }
    }

    private fun finish(result: ApiResult<Unit>, haptic: Haptic) {
        draft.update { it.after(result) }
        if (result !is ApiResult.Success) return
        haptics.play(haptic)
        changes.announce()
        navigator.leave(route)
    }

    private fun formState(draft: Draft, strings: Strings): ExpenseFormState {
        fun errorFor(field: String): String? = draft.refusal.firstOrNull { it.field == field }?.let { strings.describe(it) }
        return ExpenseFormState(
            phase = draft.phase,
            title = strings.text(if (isNew) TranslationKey.ExpenseFormNewTitle else TranslationKey.ExpenseFormEditTitle),
            amount = draft.amountText,
            amountError = unreadableAmountError(draft.amountText, strings) ?: errorFor(AMOUNT_FIELD),
            focusAmount = isNew,
            types = draft.types.map { it.toChip(strings, draft.typeId) },
            typeError = errorFor(TYPE_FIELD),
            date = dateLabel(draft.spentOn, strings),
            dateError = errorFor(DATE_FIELD),
            note = draft.note,
            noteError = errorFor(NOTE_FIELD),
            error = draft.failure?.let(strings::text) ?: draft.refusal.firstOrNull { it.field !in FORM_FIELDS }?.let { strings.describe(it) },
            canSave = draft.phase == FormPhase.Ready && !draft.isSaving && draft.input(expenseId) != null,
            canDelete = !isNew && draft.phase == FormPhase.Ready && !draft.isSaving,
            calendar = calendar(draft.shownMonth, draft.spentOn, today, strings),
        )
    }

    private fun dateLabel(date: LocalDate, strings: Strings): String {
        val dayAndMonth = mapOf("date" to DateText.dayAndMonth(date, today, strings))
        return when (date) {
            today -> strings.text(TranslationKey.ExpenseFormToday, dayAndMonth)
            today.minus(1, DateTimeUnit.DAY) -> strings.text(TranslationKey.ExpenseFormYesterday, dayAndMonth)
            else -> DateText.dayAndMonth(date, today, strings)
        }
    }
}

private fun Draft.loaded(types: ApiResult<List<ExpenseType>>, expense: ApiResult<Expense>?): Draft {
    if (expense is ApiResult.Refused && expense.code == NOT_FOUND) return copy(phase = FormPhase.Unavailable)
    if (types !is ApiResult.Success) return copy(phase = FormPhase.LoadFailed)
    if (expense == null) return copy(phase = FormPhase.Ready, types = types.value)
    if (expense !is ApiResult.Success) return copy(phase = FormPhase.LoadFailed)
    val saved = expense.value
    val spentOn = LocalDate.parse(saved.spentOn)
    return copy(
        phase = FormPhase.Ready,
        types = types.value,
        amountText = AmountInput.toText(saved.amountCents),
        typeId = saved.typeId,
        spentOn = spentOn,
        shownMonth = spentOn.firstDayOfMonth(),
        note = saved.note.orEmpty(),
    )
}

private fun Draft.refusedBy(refusal: Refusal?): Draft = when {
    refusal == null -> this
    refusal.errors.isEmpty() -> copy(failure = errorMessageKey(refusal.code))
    else -> copy(refusal = refusal.errors)
}

private fun Draft.input(expenseId: String): ExpenseInput? {
    val amountCents = AmountInput.toCents(amountText) ?: return null
    val chosenType = typeId ?: return null
    return ExpenseInput(
        id = expenseId,
        amountCents = amountCents,
        typeId = chosenType,
        spentOn = spentOn.toString(),
        note = note.ifBlank { null },
    )
}

private fun Draft.after(result: ApiResult<Unit>): Draft = when (result) {
    is ApiResult.Success -> this
    ApiResult.Unavailable -> copy(isSaving = false, failure = TranslationKey.ErrorUnavailable)
    is ApiResult.Refused -> when {
        result.code == NOT_FOUND -> copy(isSaving = false, phase = FormPhase.Unavailable)
        result.errors.isNotEmpty() -> copy(isSaving = false, refusal = result.errors)
        else -> copy(isSaving = false, failure = errorMessageKey(result.code))
    }
}

private fun List<FieldError>.without(field: String): List<FieldError> = filterNot { it.field == field }

private fun Strings.describe(error: FieldError): String = text(fieldErrorKey(error), fieldErrorParams(error))

private fun unreadableAmountError(text: String, strings: Strings): String? =
    strings.text(TranslationKey.ErrorFieldNotAnAmount).takeIf { AmountInput.isUnreadable(text) }

internal fun ExpenseType.toChip(strings: Strings, selectedId: String?) = TypeChip(
    id = typeId,
    name = if (isBuiltin) strings.text(TranslationKey.TypeOther) else name,
    colour = TypeColour.fromName(colour),
    isSelected = typeId == selectedId,
)
