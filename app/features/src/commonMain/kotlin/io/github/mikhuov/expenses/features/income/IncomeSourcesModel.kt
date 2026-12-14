package io.github.mikhuov.expenses.features.income

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.format.MoneyFormatter
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.income.IncomeApi
import io.github.mikhuov.expenses.core.income.IncomeSource
import io.github.mikhuov.expenses.core.income.IncomeSources
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptics
import io.github.mikhuov.expenses.features.forms.newFormId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IncomeSourceRow(val sourceId: String, val name: String, val amount: String?)

data class IncomeSourcesState(
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    val total: String? = null,
    val rows: List<IncomeSourceRow> = emptyList(),
)

private data class Loaded(val isLoading: Boolean = true, val failed: Boolean = false, val sources: IncomeSources? = null)

class IncomeSourcesModel internal constructor(
    private val incomeApi: IncomeApi,
    private val navigator: Navigator,
    private val changes: Changes,
    private val haptics: Haptics,
    private val strings: StateFlow<Strings>,
    private val scope: CoroutineScope,
) {
    private val loaded = MutableStateFlow(Loaded())
    private var loading: Job? = null
    private var form: IncomeSourceFormModel? = null

    val state: StateFlow<IncomeSourcesState> = loaded.map(::sourcesState)
        .stateIn(scope, SharingStarted.Eagerly, IncomeSourcesState())

    init {
        scope.launch { changes.happened.collect { if (loaded.value.sources != null) refresh() } }
    }

    fun show() {
        if (navigator.state.value.current == Route.IncomeSources) return
        refresh()
        navigator.push(Route.IncomeSources)
    }

    fun refresh() {
        loading?.cancel()
        loaded.update { it.copy(isLoading = true, failed = false) }
        loading = scope.launch {
            val result = incomeApi.sources()
            loaded.update { current ->
                when (result) {
                    is ApiResult.Success -> Loaded(isLoading = false, sources = result.value)
                    is ApiResult.Refused, ApiResult.Unavailable -> current.copy(isLoading = false, failed = true)
                }
            }
        }
    }

    fun openNew() {
        open(null)
    }

    fun open(sourceId: String) {
        val source = loaded.value.sources?.sources?.firstOrNull { it.sourceId == sourceId } ?: return
        open(source)
    }

    fun form(formId: String): IncomeSourceFormModel? = form?.takeIf { it.formId == formId }

    private fun open(source: IncomeSource?) {
        if (navigator.state.value.sheet != null) return
        val model = IncomeSourceFormModel(newFormId(), source, incomeApi, navigator, changes, haptics, strings, scope)
        form = model
        navigator.present(model.route)
    }
}

private fun sourcesState(loaded: Loaded) = IncomeSourcesState(
    isLoading = loaded.isLoading,
    failed = loaded.failed,
    total = loaded.sources?.let { MoneyFormatter.format(it.usualTotalCents) },
    rows = loaded.sources?.sources.orEmpty().map { IncomeSourceRow(it.sourceId, it.name, it.usualCents?.let(MoneyFormatter::format)) },
)
