package io.github.mikhuov.expenses.features.recurring

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.format.DateText
import io.github.mikhuov.expenses.core.format.MoneyFormatter
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.recurring.RecurringApi
import io.github.mikhuov.expenses.core.recurring.RecurringItem
import io.github.mikhuov.expenses.core.recurring.RecurringOverview
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.core.types.TypeColour
import io.github.mikhuov.expenses.core.types.TypesApi
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptics
import io.github.mikhuov.expenses.features.forms.newFormId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

data class MonthlyExpenseRow(val id: String, val name: String, val colour: TypeColour, val day: String, val amount: String)

data class RecurringContent(
    val free: String,
    val isOverspent: Boolean,
    val income: String,
    val items: List<MonthlyExpenseRow>,
)

data class RecurringState(
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    val content: RecurringContent? = null,
)

private data class Loaded(val isLoading: Boolean = true, val failed: Boolean = false, val overview: RecurringOverview? = null)

class RecurringModel internal constructor(
    private val recurringApi: RecurringApi,
    private val typesApi: TypesApi,
    private val navigator: Navigator,
    private val changes: Changes,
    private val haptics: Haptics,
    private val strings: StateFlow<Strings>,
    private val clock: () -> LocalDate,
    private val scope: CoroutineScope,
) {
    private val loaded = MutableStateFlow(Loaded())
    private var loading: Job? = null
    private var form: RecurringFormModel? = null

    val state: StateFlow<RecurringState> = combine(loaded, strings, ::recurringState)
        .stateIn(scope, SharingStarted.Eagerly, RecurringState())

    init {
        refresh()
        scope.launch { changes.happened.collect { refresh() } }
    }

    fun refresh() {
        loading?.cancel()
        loaded.update { it.copy(isLoading = true, failed = false) }
        loading = scope.launch {
            val result = recurringApi.recurring()
            loaded.update { current ->
                when (result) {
                    is ApiResult.Success -> Loaded(isLoading = false, overview = result.value)
                    is ApiResult.Refused, ApiResult.Unavailable -> current.copy(isLoading = false, failed = true)
                }
            }
        }
    }

    fun openNew() {
        open(null)
    }

    fun open(recurringId: String) {
        val item = loaded.value.overview?.items?.firstOrNull { it.recurringId == recurringId } ?: return
        open(item)
    }

    fun form(formId: String): RecurringFormModel? = form?.takeIf { it.formId == formId }

    private fun open(item: RecurringItem?) {
        if (navigator.state.value.current is Route.RecurringForm) return
        val model = RecurringFormModel(
            formId = newFormId(),
            item = item,
            recurringApi = recurringApi,
            typesApi = typesApi,
            navigator = navigator,
            changes = changes,
            haptics = haptics,
            strings = strings,
            clock = clock,
            scope = scope,
        )
        form = model
        navigator.push(model.route)
    }
}

private fun recurringState(loaded: Loaded, strings: Strings) = RecurringState(
    isLoading = loaded.isLoading,
    failed = loaded.failed,
    content = loaded.overview?.let { overview ->
        RecurringContent(
            free = MoneyFormatter.format(overview.freeCents),
            isOverspent = overview.freeCents < 0,
            income = MoneyFormatter.format(overview.usualIncomeCents),
            items = overview.items.map { it.toRow(strings) },
        )
    },
)

private fun RecurringItem.toRow(strings: Strings) = MonthlyExpenseRow(
    id = recurringId,
    name = name,
    colour = TypeColour.fromName(colour),
    day = DateText.ordinalDay(day, strings),
    amount = MoneyFormatter.format(amountCents),
)
