package io.github.mikhuov.expenses.core.api

import io.github.mikhuov.expenses.core.expenses.Expense
import io.github.mikhuov.expenses.core.expenses.ExpenseInput
import io.github.mikhuov.expenses.core.expenses.ExpensesApi
import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.importing.Export
import io.github.mikhuov.expenses.core.importing.ImportApi
import io.github.mikhuov.expenses.core.importing.ImportCheck
import io.github.mikhuov.expenses.core.importing.ImportRow
import io.github.mikhuov.expenses.core.income.IncomeApi
import io.github.mikhuov.expenses.core.income.IncomeSources
import io.github.mikhuov.expenses.core.insights.InsightsApi
import io.github.mikhuov.expenses.core.insights.Quip
import io.github.mikhuov.expenses.core.month.MonthApi
import io.github.mikhuov.expenses.core.month.MonthView
import io.github.mikhuov.expenses.core.recurring.RecurringApi
import io.github.mikhuov.expenses.core.recurring.RecurringInput
import io.github.mikhuov.expenses.core.recurring.RecurringOverview
import io.github.mikhuov.expenses.core.settings.SettingsApi
import io.github.mikhuov.expenses.core.settings.UserSettings
import io.github.mikhuov.expenses.core.types.ExpenseType
import io.github.mikhuov.expenses.core.types.TypeInput
import io.github.mikhuov.expenses.core.types.TypesApi

class Unreachable : MonthApi, ExpensesApi, TypesApi, IncomeApi, RecurringApi, SettingsApi, InsightsApi, ImportApi {
    override suspend fun month(month: String?): ApiResult<MonthView> = ApiResult.Unavailable
    override suspend fun expense(id: String): ApiResult<Expense> = ApiResult.Unavailable
    override suspend fun add(expense: ExpenseInput): ApiResult<Unit> = ApiResult.Unavailable
    override suspend fun update(expense: ExpenseInput): ApiResult<Unit> = ApiResult.Unavailable
    override suspend fun delete(id: String): ApiResult<Unit> = ApiResult.Unavailable
    override suspend fun types(): ApiResult<List<ExpenseType>> = ApiResult.Unavailable
    override suspend fun create(type: TypeInput): ApiResult<String> = ApiResult.Unavailable
    override suspend fun update(id: String, type: TypeInput): ApiResult<Unit> = ApiResult.Unavailable
    override suspend fun sources(): ApiResult<IncomeSources> = ApiResult.Unavailable
    override suspend fun create(name: String, usualCents: Long): ApiResult<String> = ApiResult.Unavailable
    override suspend fun update(sourceId: String, name: String, usualCents: Long): ApiResult<Unit> = ApiResult.Unavailable
    override suspend fun setMonthAmount(sourceId: String, month: String, amountCents: Long): ApiResult<Unit> = ApiResult.Unavailable
    override suspend fun clearMonthAmount(sourceId: String, month: String): ApiResult<Unit> = ApiResult.Unavailable
    override suspend fun recurring(): ApiResult<RecurringOverview> = ApiResult.Unavailable
    override suspend fun create(item: RecurringInput): ApiResult<String> = ApiResult.Unavailable
    override suspend fun update(id: String, item: RecurringInput): ApiResult<Unit> = ApiResult.Unavailable
    override suspend fun settings(): ApiResult<UserSettings> = ApiResult.Unavailable
    override suspend fun setMonthStartDay(day: Int): ApiResult<Unit> = ApiResult.Unavailable
    override suspend fun setTimeZone(timeZone: String): ApiResult<Unit> = ApiResult.Unavailable
    override suspend fun nextQuip(locale: AppLocale): ApiResult<Quip?> = ApiResult.Unavailable
    override suspend fun preview(rows: List<ImportRow>): ApiResult<ImportCheck> = ApiResult.Unavailable
    override suspend fun run(rows: List<ImportRow>): ApiResult<ImportCheck> = ApiResult.Unavailable
    override suspend fun export(): ApiResult<Export> = ApiResult.Unavailable
}
