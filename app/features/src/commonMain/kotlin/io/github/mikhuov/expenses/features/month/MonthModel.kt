package io.github.mikhuov.expenses.features.month

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.format.DateText
import io.github.mikhuov.expenses.core.format.MoneyFormatter
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.income.IncomeApi
import io.github.mikhuov.expenses.core.month.MonthApi
import io.github.mikhuov.expenses.core.month.MonthView
import io.github.mikhuov.expenses.core.month.RecurringLine
import io.github.mikhuov.expenses.core.month.TypeSpending
import io.github.mikhuov.expenses.core.offline.PendingChange
import io.github.mikhuov.expenses.core.routing.MainTab
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.core.types.TypeColour
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptics
import io.github.mikhuov.expenses.features.calendar.CalendarCell
import io.github.mikhuov.expenses.features.calendar.CalendarDay
import io.github.mikhuov.expenses.features.calendar.wholeWeeks
import io.github.mikhuov.expenses.features.offline.ShownExpense
import io.github.mikhuov.expenses.features.offline.notCountedNote
import io.github.mikhuov.expenses.features.offline.pendingTag
import io.github.mikhuov.expenses.features.offline.touching
import io.github.mikhuov.expenses.features.offline.typeName
import io.github.mikhuov.expenses.features.offline.withPending
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

enum class MonthLayout { List, Calendar }

data class IncomeRow(val sourceId: String, val name: String, val amount: String)

data class RecurringRow(val id: String, val name: String, val detail: String, val amount: String, val isDue: Boolean)

data class MonthEntry(
    val id: String,
    val name: String,
    val colour: TypeColour,
    val amount: String,
    val tag: String?,
    val isExpense: Boolean,
)

data class DayGroup(val title: String, val entries: List<MonthEntry>)

data class FilterChip(val typeId: String?, val name: String, val colour: TypeColour?, val isSelected: Boolean)

data class MonthSummary(
    val income: String,
    val incomeLines: List<IncomeRow>,
    val isIncomeOpen: Boolean,
    val recurring: String,
    val recurringLines: List<RecurringRow>,
    val isRecurringOpen: Boolean,
    val other: String,
    val left: String,
    val isOverspent: Boolean,
    val notCounted: String?,
)

data class MonthContent(
    val range: String,
    val isEmpty: Boolean,
    val summary: MonthSummary,
    val layout: MonthLayout,
    val filters: List<FilterChip>,
    val groups: List<DayGroup>,
    val weekdays: List<String>,
    val weeks: List<List<CalendarCell>>,
    val selectedDay: DayGroup?,
)

data class MonthState(
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    val title: String? = null,
    val content: MonthContent? = null,
)

private data class Shown(
    val requested: String? = null,
    val view: MonthView? = null,
    val currentYear: Int? = null,
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    val layout: MonthLayout = MonthLayout.List,
    val filter: String? = null,
    val isIncomeOpen: Boolean = false,
    val isRecurringOpen: Boolean = false,
    val selectedDay: LocalDate? = null,
)

class MonthModel internal constructor(
    private val monthApi: MonthApi,
    private val incomeApi: IncomeApi,
    private val navigator: Navigator,
    private val changes: Changes,
    private val haptics: Haptics,
    private val strings: StateFlow<Strings>,
    pending: StateFlow<List<PendingChange>>,
    private val clock: () -> LocalDate,
    private val openNewExpense: (LocalDate?) -> Unit,
    private val scope: CoroutineScope,
) {
    private val shown = MutableStateFlow(Shown())
    private var loading: Job? = null
    private var incomeEditor: MonthIncomeModel? = null

    val state: StateFlow<MonthState> = combine(shown, strings, pending) { shown, strings, pending ->
        monthState(shown, strings, pending, clock())
    }
        .stateIn(scope, SharingStarted.Eagerly, MonthState())

    init {
        refresh()
        scope.launch { changes.happened.collect { refresh() } }
    }

    fun refresh() {
        val month = shown.value.requested
        shown.update { it.copy(isLoading = true, failed = false) }
        loading?.cancel()
        loading = scope.launch {
            val result = monthApi.month(month)
            shown.update { it.after(result) }
        }
    }

    fun showPreviousMonth() {
        step(-1)
    }

    fun showNextMonth() {
        step(1)
    }

    fun toggleIncome() {
        shown.update { it.copy(isIncomeOpen = !it.isIncomeOpen) }
    }

    fun toggleRecurring() {
        shown.update { it.copy(isRecurringOpen = !it.isRecurringOpen) }
    }

    fun showList() {
        shown.update { it.copy(layout = MonthLayout.List) }
    }

    fun showCalendar() {
        shown.update { it.copy(layout = MonthLayout.Calendar) }
    }

    fun filter(typeId: String?) {
        shown.update { it.copy(filter = typeId) }
    }

    fun selectDay(date: String) {
        shown.update { it.copy(selectedDay = LocalDate.parse(date)) }
    }

    fun addExpense() {
        val current = shown.value
        val view = current.view
        val isCalendar = current.layout == MonthLayout.Calendar && view != null && !current.failed
        openNewExpense(if (isCalendar) current.dayShownIn(view, clock()) else null)
    }

    fun showType(typeId: String) {
        val wasElsewhere = shown.value.requested != null
        shown.update { it.copy(requested = null, filter = typeId, layout = MonthLayout.List, selectedDay = null) }
        if (wasElsewhere) refresh()
        navigator.selectTab(MainTab.Month)
    }

    fun openIncome(sourceId: String) {
        val current = shown.value
        if (current.isLoading || navigator.state.value.sheet != null) return
        val view = current.view ?: return
        val line = view.income.lines.firstOrNull { it.sourceId == sourceId } ?: return
        val monthName = current.titleOf(LocalDate.parse(view.month), view.isCurrent, clock(), strings.value)
        incomeEditor = MonthIncomeModel(line, view.month, monthName, incomeApi, navigator, changes, haptics, strings, scope)
        navigator.present(Route.MonthIncome(view.month, sourceId))
    }

    fun incomeEditor(sourceId: String): MonthIncomeModel? = incomeEditor?.takeIf { it.sourceId == sourceId }

    private fun step(months: Int) {
        val current = shown.value
        val base = current.requested ?: current.view?.month ?: return
        val target = LocalDate.parse(base).plus(months, DateTimeUnit.MONTH).toString()
        shown.update { it.copy(requested = target, filter = null, selectedDay = null) }
        refresh()
    }
}

private fun Shown.after(result: ApiResult<MonthView>): Shown = when (result) {
    is ApiResult.Success -> copy(
        isLoading = false,
        failed = false,
        view = result.value,
        currentYear = if (result.value.isCurrent) LocalDate.parse(result.value.month).year else currentYear,
        filter = filter?.takeIf { typeId -> result.value.byType.any { it.typeId == typeId } },
    )
    is ApiResult.Refused, ApiResult.Unavailable -> copy(isLoading = false, failed = true)
}

private fun Shown.dayShownIn(view: MonthView, today: LocalDate): LocalDate {
    val first = LocalDate.parse(view.firstDay)
    val last = LocalDate.parse(view.lastDay)
    return selectedDay ?: today.takeIf { it in first..last } ?: first
}

private fun Shown.showsYear(month: LocalDate, isCurrent: Boolean, today: LocalDate): Boolean =
    !isCurrent && month.year != (currentYear ?: today.year)

private fun Shown.titleOf(month: LocalDate, isCurrent: Boolean, today: LocalDate, strings: Strings): String =
    DateText.monthTitle(month, showsYear(month, isCurrent, today), strings)

private fun monthState(shown: Shown, strings: Strings, pending: List<PendingChange>, today: LocalDate): MonthState {
    val view = shown.view.takeUnless { shown.failed }
    val requested = shown.requested?.let(LocalDate::parse)
    return MonthState(
        isLoading = shown.isLoading,
        failed = shown.failed,
        title = when {
            view != null -> shown.titleOf(LocalDate.parse(view.month), view.isCurrent, today, strings)
            requested != null -> shown.titleOf(requested, isCurrent = false, today, strings)
            else -> null
        },
        content = view?.toContent(shown, strings, pending, today),
    )
}

private fun MonthView.toContent(shown: Shown, strings: Strings, pending: List<PendingChange>, today: LocalDate): MonthContent {
    val first = LocalDate.parse(firstDay)
    val last = LocalDate.parse(lastDay)
    val selected = shown.dayShownIn(this, today)
    val filter = shown.filter?.takeIf { typeId -> byType.any { it.typeId == typeId } }
    val isShown = { day: String -> day in firstDay..lastDay }
    val listed = expenses.withPending(pending, isShown)
    return MonthContent(
        range = DateText.range(first, last, shown.showsYear(LocalDate.parse(month), isCurrent, today), strings),
        isEmpty = income.totalCents == 0L && listed.isEmpty() && recurring.lines.isEmpty(),
        summary = summary(shown, strings, pending.touching(expenses, isShown)),
        layout = shown.layout,
        filters = filterChips(byType, filter, strings),
        groups = listed
            .filter { filter == null || it.expense.typeId == filter }
            .groupBy { it.expense.spentOn }
            .map { (day, dayExpenses) ->
                DayGroup(DateText.dayHeading(LocalDate.parse(day), today, strings), dayExpenses.map { entry(it, strings) })
            },
        weekdays = DateText.weekdays(strings),
        weeks = calendarWeeks(first, last, selected, today),
        selectedDay = selectedDay(selected, listed, today, strings),
    )
}

private fun filterChips(types: List<TypeSpending>, filter: String?, strings: Strings): List<FilterChip> {
    if (types.isEmpty()) return emptyList()
    val all = FilterChip(null, strings.text(TranslationKey.MonthAll), null, filter == null)
    return listOf(all) + types.map { FilterChip(it.typeId, it.displayName(strings), TypeColour.fromName(it.colour), it.typeId == filter) }
}

private fun MonthView.summary(shown: Shown, strings: Strings, pending: List<PendingChange>) = MonthSummary(
    income = MoneyFormatter.format(income.totalCents),
    incomeLines = income.lines.map { IncomeRow(it.sourceId, it.name, MoneyFormatter.format(it.amountCents)) },
    isIncomeOpen = shown.isIncomeOpen,
    recurring = MoneyFormatter.format(-recurring.totalCents),
    recurringLines = recurring.lines.map { it.toRow(strings) },
    isRecurringOpen = shown.isRecurringOpen,
    other = MoneyFormatter.format(-otherCents),
    left = MoneyFormatter.format(leftCents),
    isOverspent = leftCents < 0,
    notCounted = notCountedNote(pending, strings),
)

private fun RecurringLine.toRow(strings: Strings): RecurringRow {
    val day = DateText.ordinalDay(LocalDate.parse(dueOn).day, strings)
    return RecurringRow(
        id = recurringId,
        name = name,
        detail = if (isPaid) day else strings.text(TranslationKey.MonthDueOn, mapOf("day" to day)),
        amount = MoneyFormatter.format(amountCents),
        isDue = !isPaid,
    )
}

private fun MonthView.entry(shown: ShownExpense, strings: Strings): MonthEntry {
    val expense = shown.expense
    val type = byType.firstOrNull { it.typeId == expense.typeId }
    val colour = type?.colour ?: shown.change?.type?.colour
    return MonthEntry(
        id = expense.id,
        name = expense.note?.takeIf { it.isNotBlank() } ?: type?.displayName(strings) ?: shown.change?.typeName(strings).orEmpty(),
        colour = colour?.let(TypeColour::fromName) ?: TypeColour.Neutral,
        amount = MoneyFormatter.format(expense.amountCents),
        tag = pendingTag(shown.change, strings) ?: strings.text(TranslationKey.MonthTagMonthly).takeIf { expense.isRecurring },
        isExpense = true,
    )
}

private fun MonthView.calendarWeeks(first: LocalDate, last: LocalDate, selected: LocalDate, today: LocalDate): List<List<CalendarCell>> {
    val byDay = days.associateBy { it.day }
    return wholeWeeks(first, last).map { week ->
        week.map { date ->
            val isOutside = date < first || date > last
            val day = byDay[date.toString()]
            val spent = day?.spentCents ?: 0
            val due = day?.dueCents ?: 0
            CalendarCell(
                CalendarDay(
                    date = date.toString(),
                    label = date.day.toString(),
                    isSelected = date == selected,
                    isToday = date == today && !isOutside,
                    amount = when {
                        isOutside -> null
                        spent > 0 -> MoneyFormatter.format(spent)
                        due > 0 -> MoneyFormatter.format(due)
                        else -> null
                    },
                    isAmountDue = spent == 0L && due > 0,
                    isOutside = isOutside,
                ),
            )
        }
    }
}

private fun MonthView.selectedDay(date: LocalDate, listed: List<ShownExpense>, today: LocalDate, strings: Strings): DayGroup {
    val day = date.toString()
    val spent = days.firstOrNull { it.day == day }?.spentCents ?: 0
    val heading = DateText.dayHeading(date, today, strings)
    val dueLines = recurring.lines.filter { !it.isPaid && it.dueOn == day }.map { line ->
        MonthEntry(
            id = line.recurringId,
            name = line.name,
            colour = TypeColour.fromName(line.colour),
            amount = MoneyFormatter.format(line.amountCents),
            tag = strings.text(TranslationKey.MonthTagDue),
            isExpense = false,
        )
    }
    return DayGroup(
        title = strings.text(TranslationKey.MonthDayTotal, mapOf("day" to heading, "amount" to MoneyFormatter.format(spent))),
        entries = listed.filter { it.expense.spentOn == day }.map { entry(it, strings) } + dueLines,
    )
}

private fun TypeSpending.displayName(strings: Strings): String =
    if (isBuiltin) strings.text(TranslationKey.TypeOther) else name
