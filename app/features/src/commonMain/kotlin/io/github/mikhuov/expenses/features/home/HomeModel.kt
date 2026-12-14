package io.github.mikhuov.expenses.features.home

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.expenses.Expense
import io.github.mikhuov.expenses.core.format.DateFormatter
import io.github.mikhuov.expenses.core.format.MoneyFormatter
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.month.MonthApi
import io.github.mikhuov.expenses.core.month.MonthSetup
import io.github.mikhuov.expenses.core.month.MonthView
import io.github.mikhuov.expenses.core.month.RecurringLine
import io.github.mikhuov.expenses.core.month.TypeSpending
import io.github.mikhuov.expenses.core.offline.PendingChange
import io.github.mikhuov.expenses.core.types.TypeColour
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.offline.ShownExpense
import io.github.mikhuov.expenses.features.offline.notCountedNote
import io.github.mikhuov.expenses.features.offline.touching
import io.github.mikhuov.expenses.features.offline.pendingTag
import io.github.mikhuov.expenses.features.offline.typeName
import io.github.mikhuov.expenses.features.offline.withPending
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val VISIBLE_TYPES = 4
private const val LATEST_EXPENSES = 3

data class TypeRow(val typeId: String, val name: String, val colour: TypeColour, val amount: String, val share: Float)

data class EntryRow(val id: String, val name: String, val date: String, val amount: String, val tag: String? = null)

enum class SetupStepKind { Income, Recurring, Expense }

data class SetupStep(val kind: SetupStepKind, val number: String, val label: String, val isDone: Boolean)

data class HomeContent(
    val left: String,
    val spent: String,
    val income: String,
    val daily: String,
    val daysLeft: Int,
    val spentShare: Float,
    val overspent: Boolean,
    val types: List<TypeRow>,
    val moreTypes: Int,
    val upcoming: List<EntryRow>,
    val latest: List<EntryRow>,
    val notCounted: String?,
    val setup: List<SetupStep>,
)

data class HomeState(
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    val content: HomeContent? = null,
)

private data class Loaded(val isLoading: Boolean = true, val failed: Boolean = false, val month: MonthView? = null)

class HomeModel(
    private val api: MonthApi,
    changes: Changes,
    strings: StateFlow<Strings>,
    pending: StateFlow<List<PendingChange>>,
    private val scope: CoroutineScope,
) {
    private val loaded = MutableStateFlow(Loaded())
    val state: StateFlow<HomeState> = combine(loaded, strings, pending, ::homeState)
        .stateIn(scope, SharingStarted.Eagerly, HomeState())

    init {
        refresh()
        scope.launch { changes.happened.collect { refresh() } }
    }

    fun refresh() {
        loaded.update { it.copy(isLoading = true, failed = false) }
        scope.launch {
            val result = api.month()
            loaded.update { current -> current.after(result) }
        }
    }
}

private fun Loaded.after(result: ApiResult<MonthView>): Loaded = when (result) {
    is ApiResult.Success -> Loaded(isLoading = false, month = result.value)
    is ApiResult.Refused, ApiResult.Unavailable -> copy(isLoading = false, failed = true)
}

private fun homeState(loaded: Loaded, strings: Strings, pending: List<PendingChange>) = HomeState(
    isLoading = loaded.isLoading,
    failed = loaded.failed,
    content = loaded.month?.toContent(strings, pending),
)

private fun MonthView.toContent(strings: Strings, pending: List<PendingChange>): HomeContent {
    val overspent = leftCents < 0
    val isShown = { day: String -> day >= firstDay }
    return HomeContent(
        left = MoneyFormatter.format(leftCents),
        spent = MoneyFormatter.format(spentCents),
        income = MoneyFormatter.format(income.totalCents),
        daily = MoneyFormatter.format(dailyCents ?: 0),
        daysLeft = daysLeft ?: 0,
        spentShare = (spentShare ?: fullWhen(overspent)).toFloat(),
        overspent = overspent,
        types = byType.take(VISIBLE_TYPES).map { it.toRow(strings) },
        moreTypes = (byType.size - VISIBLE_TYPES).coerceAtLeast(0),
        upcoming = recurring.lines.filterNot { it.isPaid }.map(RecurringLine::toRow),
        latest = expenses.withPending(pending, isShown).take(LATEST_EXPENSES).map { shown ->
            shown.expense.toRow(expenseName(shown, strings), pendingTag(shown.change, strings))
        },
        notCounted = notCountedNote(pending.touching(expenses, isShown), strings),
        setup = if (setup.hasIncome && setup.hasExpense) emptyList() else setupSteps(setup, strings),
    )
}

private fun setupSteps(setup: MonthSetup, strings: Strings): List<SetupStep> = listOf(
    Triple(SetupStepKind.Income, TranslationKey.HomeSetupIncome, setup.hasIncome),
    Triple(SetupStepKind.Recurring, TranslationKey.HomeSetupRecurring, setup.hasRecurring),
    Triple(SetupStepKind.Expense, TranslationKey.HomeSetupExpense, setup.hasExpense),
).mapIndexed { index, (kind, label, isDone) ->
    SetupStep(kind = kind, number = (index + 1).toString(), label = strings.text(label), isDone = isDone)
}

private fun fullWhen(overspent: Boolean): Double = if (overspent) 1.0 else 0.0

private fun MonthView.expenseName(shown: ShownExpense, strings: Strings): String {
    val expense = shown.expense
    if (!expense.note.isNullOrBlank()) return expense.note.orEmpty()
    val type = byType.firstOrNull { it.typeId == expense.typeId } ?: return shown.change?.typeName(strings).orEmpty()
    return type.displayName(strings)
}

private fun TypeSpending.displayName(strings: Strings): String =
    if (isBuiltin) strings.text(TranslationKey.TypeOther) else name

private fun TypeSpending.toRow(strings: Strings) = TypeRow(
    typeId = typeId,
    name = displayName(strings),
    colour = TypeColour.fromName(colour),
    amount = MoneyFormatter.format(spentCents),
    share = shareOfLargest.toFloat(),
)

private fun RecurringLine.toRow() =
    EntryRow(id = recurringId, name = name, date = DateFormatter.dayAndMonth(dueOn), amount = MoneyFormatter.format(amountCents))

private fun Expense.toRow(name: String, tag: String?) =
    EntryRow(id = id, name = name, date = DateFormatter.dayAndMonth(spentOn), amount = MoneyFormatter.format(amountCents), tag = tag)
