package io.github.mikhuov.expenses.features.expense

import io.github.mikhuov.expenses.core.expenses.ExpensesApi
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.offline.Refusal
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.core.types.TypesApi
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptics
import io.github.mikhuov.expenses.features.types.TypesModel
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate

class ExpenseForms internal constructor(
    private val expensesApi: ExpensesApi,
    private val typesApi: TypesApi,
    private val navigator: Navigator,
    private val changes: Changes,
    private val haptics: Haptics,
    private val types: TypesModel,
    private val strings: StateFlow<Strings>,
    private val today: () -> LocalDate,
    private val refusalOf: suspend (String) -> Refusal?,
    private val scope: CoroutineScope,
) {
    private val open = mutableMapOf<Route.ExpenseForm, ExpenseFormModel>()

    fun model(expenseId: String): ExpenseFormModel? = open.entries.firstOrNull { it.key.expenseId == expenseId }?.value

    fun openNew() {
        openNew(on = null)
    }

    @OptIn(ExperimentalUuidApi::class)
    internal fun openNew(on: LocalDate?) {
        open(Route.ExpenseForm(Uuid.random().toString(), isNew = true), on)
    }

    fun openExisting(expenseId: String) {
        open(Route.ExpenseForm(expenseId, isNew = false), day = null)
    }

    private fun open(route: Route.ExpenseForm, day: LocalDate?) {
        if (navigator.state.value.current is Route.ExpenseForm) return
        forgetFormsNoLongerShown()
        open[route] = ExpenseFormModel(
            expenseId = route.expenseId,
            isNew = route.isNew,
            expensesApi = expensesApi,
            typesApi = typesApi,
            navigator = navigator,
            changes = changes,
            haptics = haptics,
            openNewType = types::openNewFor,
            strings = strings,
            clock = today,
            day = day,
            refusalOf = refusalOf,
            scope = scope,
        )
        navigator.push(route)
    }

    private fun forgetFormsNoLongerShown() {
        val navigation = navigator.state.value
        open.keys.removeAll { !navigation.contains(it) }
    }
}
