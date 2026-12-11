package io.github.mikhuov.expenses.core.offline

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.income.IncomeApi
import io.github.mikhuov.expenses.core.income.IncomeSources
import io.github.mikhuov.expenses.core.month.MonthApi
import io.github.mikhuov.expenses.core.month.MonthView
import io.github.mikhuov.expenses.core.recurring.RecurringApi
import io.github.mikhuov.expenses.core.recurring.RecurringOverview
import io.github.mikhuov.expenses.core.settings.SettingsApi
import io.github.mikhuov.expenses.core.settings.UserSettings
import io.github.mikhuov.expenses.core.types.ExpenseType
import io.github.mikhuov.expenses.core.types.TypesApi

internal class CachedMonthApi(private val inner: MonthApi, private val cache: ReadCache) : MonthApi {
    override suspend fun month(month: String?): ApiResult<MonthView> = cache.month(month) { inner.month(month) }
}

internal class CachedTypesApi(private val inner: TypesApi, private val cache: ReadCache) : TypesApi by inner {
    override suspend fun types(): ApiResult<List<ExpenseType>> = cache.types { inner.types() }
}

internal class CachedIncomeApi(private val inner: IncomeApi, private val cache: ReadCache) : IncomeApi by inner {
    override suspend fun sources(): ApiResult<IncomeSources> = cache.read("income", IncomeSources.serializer()) { inner.sources() }
}

internal class CachedRecurringApi(private val inner: RecurringApi, private val cache: ReadCache) : RecurringApi by inner {
    override suspend fun recurring(): ApiResult<RecurringOverview> =
        cache.read("recurring", RecurringOverview.serializer()) { inner.recurring() }
}

internal class CachedSettingsApi(private val inner: SettingsApi, private val cache: ReadCache) : SettingsApi by inner {
    override suspend fun settings(): ApiResult<UserSettings> = cache.read("settings", UserSettings.serializer()) { inner.settings() }
}
