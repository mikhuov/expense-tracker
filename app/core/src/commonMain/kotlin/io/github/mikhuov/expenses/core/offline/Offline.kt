package io.github.mikhuov.expenses.core.offline

import io.github.mikhuov.expenses.core.expenses.ExpensesApi
import io.github.mikhuov.expenses.core.income.IncomeApi
import io.github.mikhuov.expenses.core.month.MonthApi
import io.github.mikhuov.expenses.core.recurring.RecurringApi
import io.github.mikhuov.expenses.core.settings.SettingsApi
import io.github.mikhuov.expenses.core.types.TypesApi
import kotlin.time.Clock
import kotlin.time.Instant

class Offline(
    store: LocalStore,
    userId: String,
    month: MonthApi,
    expenses: ExpensesApi,
    types: TypesApi,
    income: IncomeApi,
    recurring: RecurringApi,
    settings: SettingsApi,
    clock: () -> Instant = { Clock.System.now() },
) {
    private val files = UserFiles(store, userId)
    val queue = ExpenseQueue(files)
    val connection = Connection(queue, clock)
    private val cache = ReadCache(files, connection, queue, clock)
    val sync = ExpenseSync(expenses, queue, connection, clock)

    val monthApi: MonthApi = CachedMonthApi(month, cache)
    val typesApi: TypesApi = CachedTypesApi(types, cache)
    val incomeApi: IncomeApi = CachedIncomeApi(income, cache)
    val recurringApi: RecurringApi = CachedRecurringApi(recurring, cache)
    val settingsApi: SettingsApi = CachedSettingsApi(settings, cache)
    val expensesApi: ExpensesApi = OfflineExpensesApi(expenses, queue, sync, cache, connection)

    suspend fun saveTypesForLater() {
        typesApi.types()
    }

    suspend fun forget() {
        files.deleteAll()
    }
}
