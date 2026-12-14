package io.github.mikhuov.expenses.features.recurring

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.format.AmountInput
import io.github.mikhuov.expenses.core.format.DateText
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.recurring.RecurringApi
import io.github.mikhuov.expenses.core.recurring.RecurringInput
import io.github.mikhuov.expenses.core.recurring.RecurringItem
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.core.types.ExpenseType
import io.github.mikhuov.expenses.core.types.TypesApi
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptic
import io.github.mikhuov.expenses.features.app.Haptics
import io.github.mikhuov.expenses.features.expense.FormPhase
import io.github.mikhuov.expenses.features.expense.TypeChip
import io.github.mikhuov.expenses.features.expense.toChip
import io.github.mikhuov.expenses.features.forms.DayOption
import io.github.mikhuov.expenses.features.forms.Submission
import io.github.mikhuov.expenses.features.forms.amountError
import io.github.mikhuov.expenses.features.forms.dayOptions
import io.github.mikhuov.expenses.features.forms.describe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

private const val NAME_FIELD = "name"
private const val AMOUNT_FIELD = "amount_cents"
private const val TYPE_FIELD = "type_id"
private const val DAY_FIELD = "day"
private const val LAST_MONTH_FIELD = "last_month"
private val FORM_FIELDS = setOf(NAME_FIELD, AMOUNT_FIELD, TYPE_FIELD, DAY_FIELD, LAST_MONTH_FIELD)
private const val ALREADY_DUE = "already_due"
private const val LAST_DAY_OF_MONTH = 31
private const val MONTHS_IN_YEAR = 12

data class MonthOption(val month: String, val label: String, val isSelected: Boolean)

data class LastMonthPicker(val title: String, val months: List<MonthOption>)

data class AlreadyDueQuestion(val title: String, val body: String, val include: String, val skip: String)

data class RecurringFormState(
    val phase: FormPhase = FormPhase.Loading,
    val title: String = "",
    val name: String = "",
    val nameError: String? = null,
    val amount: String = "",
    val amountError: String? = null,
    val types: List<TypeChip> = emptyList(),
    val typeError: String? = null,
    val day: String = "",
    val dayError: String? = null,
    val days: List<DayOption> = emptyList(),
    val lastMonth: String = "",
    val lastMonthError: String? = null,
    val lastMonthPicker: LastMonthPicker = LastMonthPicker("", emptyList()),
    val question: AlreadyDueQuestion? = null,
    val deleteTitle: String = "",
    val error: String? = null,
    val canSave: Boolean = false,
    val canDelete: Boolean = false,
)

private data class RecurringDraft(
    val name: String,
    val amountText: String,
    val typeId: String?,
    val day: Int?,
    val lastMonth: LocalDate?,
    val shownYear: Int,
    val phase: FormPhase = FormPhase.Loading,
    val types: List<ExpenseType> = emptyList(),
    val submission: Submission = Submission(),
)

class RecurringFormModel internal constructor(
    val formId: String,
    private val item: RecurringItem?,
    private val recurringApi: RecurringApi,
    private val typesApi: TypesApi,
    private val navigator: Navigator,
    private val changes: Changes,
    private val haptics: Haptics,
    strings: StateFlow<Strings>,
    clock: () -> LocalDate,
    private val scope: CoroutineScope,
) {
    internal val route = Route.RecurringForm(formId)
    private val today = clock()
    private val draft = MutableStateFlow(
        RecurringDraft(
            name = item?.name.orEmpty(),
            amountText = item?.let { AmountInput.toText(it.amountCents) }.orEmpty(),
            typeId = item?.typeId,
            day = item?.day,
            lastMonth = item?.lastMonth?.let(LocalDate::parse),
            shownYear = today.year,
        ),
    )
    val state: StateFlow<RecurringFormState> = combine(draft, strings, ::formState)
        .stateIn(scope, SharingStarted.WhileSubscribed(), formState(draft.value, strings.value))

    init {
        load()
    }

    fun load() {
        draft.update { it.copy(phase = FormPhase.Loading) }
        scope.launch {
            val result = typesApi.types()
            draft.update {
                if (result is ApiResult.Success) it.copy(phase = FormPhase.Ready, types = result.value) else it.copy(phase = FormPhase.LoadFailed)
            }
        }
    }

    fun onNameChange(text: String) {
        draft.update { it.copy(name = text, submission = it.submission.edited(NAME_FIELD)) }
    }

    fun onAmountChange(text: String) {
        draft.update { it.copy(amountText = text, submission = it.submission.edited(AMOUNT_FIELD)) }
    }

    fun onTypeSelect(typeId: String) {
        draft.update { it.copy(typeId = typeId, submission = it.submission.edited(TYPE_FIELD)) }
    }

    fun openDayPicker() {
        navigator.present(Route.RecurringDay(formId))
    }

    fun pickDay(day: Int) {
        draft.update { it.copy(day = day, submission = it.submission.edited(DAY_FIELD)) }
        navigator.dismissSheet(Route.RecurringDay(formId))
    }

    fun openLastMonthPicker() {
        draft.update { it.copy(shownYear = it.lastMonth?.year ?: today.year) }
        navigator.present(Route.RecurringLastMonth(formId))
    }

    fun showPreviousYear() {
        draft.update { it.copy(shownYear = it.shownYear - 1) }
    }

    fun showNextYear() {
        draft.update { it.copy(shownYear = it.shownYear + 1) }
    }

    fun pickLastMonth(month: String) {
        setLastMonth(LocalDate.parse(month))
    }

    fun clearLastMonth() {
        setLastMonth(null)
    }

    fun save() {
        send(includeThisMonth = null)
    }

    fun includeThisMonth() {
        navigator.dismissDialog()
        send(includeThisMonth = true)
    }

    fun startNextMonth() {
        navigator.dismissDialog()
        send(includeThisMonth = false)
    }

    fun askToDelete() {
        if (item == null) return
        navigator.showDialog(Route.DeleteRecurring(formId))
    }

    fun cancelDelete() {
        navigator.dismissDialog()
    }

    fun confirmDelete() {
        navigator.dismissDialog()
        val id = item?.recurringId ?: return
        if (draft.value.submission.isSaving) return
        draft.update { it.copy(submission = it.submission.started()) }
        scope.launch { finish(recurringApi.delete(id), Haptic.Impact) }
    }

    private fun setLastMonth(month: LocalDate?) {
        draft.update { it.copy(lastMonth = month, submission = it.submission.edited(LAST_MONTH_FIELD)) }
        navigator.dismissSheet(Route.RecurringLastMonth(formId))
    }

    private fun send(includeThisMonth: Boolean?) {
        val current = draft.value
        val input = current.input(includeThisMonth) ?: return
        if (current.submission.isSaving) return
        draft.update { it.copy(submission = it.submission.started()) }
        scope.launch {
            val result = if (item == null) recurringApi.create(input) else recurringApi.update(item.recurringId, input)
            finish(result, Haptic.Success)
        }
    }

    private fun finish(result: ApiResult<*>, haptic: Haptic) {
        draft.update { it.copy(submission = it.submission.after(result)) }
        if (result is ApiResult.Success) {
            haptics.play(haptic)
            changes.announce()
            navigator.leave(route)
            return
        }
        val asks = draft.value.submission.refused(DAY_FIELD, ALREADY_DUE)?.let(::dueDates) != null
        if (asks && navigator.state.value.current == route) navigator.showDialog(Route.RecurringAlreadyDue(formId))
    }

    private fun formState(draft: RecurringDraft, strings: Strings): RecurringFormState {
        val submission = draft.submission
        val question = submission.refused(DAY_FIELD, ALREADY_DUE)?.let { alreadyDueQuestion(it, strings) }
        val dayRefusal = submission.refusal.firstOrNull { it.field == DAY_FIELD && !(it.code == ALREADY_DUE && question != null) }
        return RecurringFormState(
            phase = draft.phase,
            title = strings.text(if (item == null) TranslationKey.RecurringFormNewTitle else TranslationKey.RecurringFormEditTitle),
            name = draft.name,
            nameError = submission.errorFor(NAME_FIELD, strings),
            amount = draft.amountText,
            amountError = strings.amountError(draft.amountText, submission, AMOUNT_FIELD),
            types = draft.types.map { it.toChip(strings, draft.typeId) },
            typeError = submission.errorFor(TYPE_FIELD, strings),
            day = draft.day?.let { DateText.ordinalDay(it, strings) } ?: strings.text(TranslationKey.RecurringFormChooseDay),
            dayError = dayRefusal?.let(strings::describe),
            days = dayOptions(LAST_DAY_OF_MONTH, draft.day),
            lastMonth = draft.lastMonth?.let { DateText.monthTitle(it, withYear = true, strings) }
                ?: strings.text(TranslationKey.RecurringFormNoEnd),
            lastMonthError = submission.errorFor(LAST_MONTH_FIELD, strings),
            lastMonthPicker = LastMonthPicker(
                title = draft.shownYear.toString(),
                months = (1..MONTHS_IN_YEAR).map { number ->
                    val month = LocalDate(draft.shownYear, number, 1)
                    MonthOption(month.toString(), DateText.shortMonth(month, strings), month == draft.lastMonth)
                },
            ),
            question = question,
            deleteTitle = strings.text(TranslationKey.DeleteRecurringTitle, mapOf("name" to item?.name.orEmpty())),
            error = submission.otherError(FORM_FIELDS, strings),
            canSave = draft.phase == FormPhase.Ready && !submission.isSaving && draft.input(includeThisMonth = null) != null,
            canDelete = item != null && draft.phase == FormPhase.Ready && !submission.isSaving,
        )
    }
}

private fun dueDates(error: FieldError): Pair<LocalDate, LocalDate>? {
    val month = error.params["month"]?.let(LocalDate::parse) ?: return null
    val dueOn = error.params["due_on"]?.let(LocalDate::parse) ?: return null
    return month to dueOn
}

private fun alreadyDueQuestion(error: FieldError, strings: Strings): AlreadyDueQuestion? {
    val (month, dueOn) = dueDates(error) ?: return null
    val monthName = mapOf("month" to DateText.monthName(month, strings))
    return AlreadyDueQuestion(
        title = strings.text(TranslationKey.RecurringDueTitle, monthName),
        body = strings.text(TranslationKey.RecurringDueBody, mapOf("day" to DateText.ordinalDay(dueOn.day, strings))),
        include = strings.text(TranslationKey.RecurringDueInclude),
        skip = strings.text(TranslationKey.RecurringDueSkip),
    )
}

private fun RecurringDraft.input(includeThisMonth: Boolean?): RecurringInput? {
    if (name.isBlank()) return null
    val amountCents = AmountInput.toCents(amountText) ?: return null
    val chosenType = typeId ?: return null
    val chosenDay = day ?: return null
    return RecurringInput(
        name = name.trim(),
        amountCents = amountCents,
        typeId = chosenType,
        day = chosenDay,
        lastMonth = lastMonth?.toString(),
        includeThisMonth = includeThisMonth,
    )
}
