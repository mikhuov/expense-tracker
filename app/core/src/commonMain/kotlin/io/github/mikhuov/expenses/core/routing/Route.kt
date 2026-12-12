package io.github.mikhuov.expenses.core.routing

sealed interface Route {
    data object Home : Route
    data object Month : Route
    data object Recurring : Route
    data object Settings : Route
    data object Types : Route
    data class ExpenseForm(val expenseId: String, val isNew: Boolean) : Route
    data class ExpenseDate(val expenseId: String) : Route
    data class DeleteExpense(val expenseId: String) : Route
    data class MonthIncome(val month: String, val sourceId: String) : Route
}

enum class MainTab(val root: Route) {
    Home(Route.Home),
    Month(Route.Month),
    Recurring(Route.Recurring),
    Settings(Route.Settings),
}

enum class NavigationDirection { Forward, Back, Tab, Sheet, Root }
