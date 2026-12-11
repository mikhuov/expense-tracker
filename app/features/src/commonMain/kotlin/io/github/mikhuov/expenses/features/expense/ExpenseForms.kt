package io.github.mikhuov.expenses.features.expense

import io.github.mikhuov.expenses.core.expenses.ExpensesApi
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.offline.Refusal
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.core.types.TypesApi
import io.github.mikhuov.expenses.features.app.Changes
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
    private val strings: StateFlow<Strings>,
    private val today: () -> LocalDate,
    private val refusalOf: suspend (String) -> Refusal?,
    private val scope: CoroutineScope,
) {
    private val open = mutableMapOf<Route.ExpenseForm, ExpenseFormModel>()

    fun model(expenseId: String): ExpenseFormModel? = open.entries.firstOrNull { it.key.expenseId == expenseId }?.value

    @OptIn(ExperimentalUuidApi::class)
    fun openNew() {
        open(Route.ExpenseForm(Uuid.random().toString(), isNew = true))
    }

    fun openExisting(expenseId: String) {
        open(Route.ExpenseForm(expenseId, isNew = false))
    }

    private fun open(route: Route.ExpenseForm) {
        if (navigator.state.value.current is Route.ExpenseForm) return
        forgetFormsNoLongerShown()
        open[route] = ExpenseFormModel(
            expenseId = route.expenseId,
            isNew = route.isNew,
            expensesApi = expensesApi,
            typesApi = typesApi,
            navigator = navigator,
            changes = changes,
            strings = strings,
            clock = today,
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
