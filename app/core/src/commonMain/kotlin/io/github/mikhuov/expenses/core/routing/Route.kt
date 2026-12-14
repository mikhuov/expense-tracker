package io.github.mikhuov.expenses.core.routing

sealed interface Route {
    data object Home : Route
    data object Month : Route
    data object Recurring : Route
    data object Settings : Route
    data object Types : Route
    data object IncomeSources : Route
    data object ChangePassword : Route
    data object ImportCsv : Route
    data object Language : Route
    data object MonthStartDay : Route
    data object SignOutUnsynced : Route
    data class ExpenseForm(val expenseId: String, val isNew: Boolean) : Route
    data class ExpenseDate(val expenseId: String) : Route
    data class DeleteExpense(val expenseId: String) : Route
    data class MonthIncome(val month: String, val sourceId: String) : Route
    data class RecurringForm(val formId: String) : Route
    data class RecurringDay(val formId: String) : Route
    data class RecurringLastMonth(val formId: String) : Route
    data class RecurringAlreadyDue(val formId: String) : Route
    data class DeleteRecurring(val formId: String) : Route
    data class TypeForm(val formId: String) : Route
    data class DeleteType(val formId: String) : Route
    data class IncomeSourceForm(val formId: String) : Route
    data class DeleteIncomeSource(val formId: String) : Route
}

enum class MainTab(val root: Route) {
    Home(Route.Home),
    Month(Route.Month),
    Recurring(Route.Recurring),
    Settings(Route.Settings),
}

enum class NavigationDirection { Forward, Back, Tab, Sheet, Root }
