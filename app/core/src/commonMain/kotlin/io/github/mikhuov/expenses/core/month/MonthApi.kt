package io.github.mikhuov.expenses.core.month

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.expenses.Expense
import kotlinx.serialization.Serializable

interface MonthApi {
    suspend fun month(month: String? = null): ApiResult<MonthView>
}

@Serializable
data class MonthView(
    val month: String,
    val firstDay: String,
    val lastDay: String,
    val previousMonth: String,
    val nextMonth: String,
    val isCurrent: Boolean,
    val income: MonthIncome,
    val recurring: MonthRecurring,
    val otherCents: Long,
    val spentCents: Long,
    val leftCents: Long,
    val spentShare: Double? = null,
    val daysLeft: Int? = null,
    val dailyCents: Long? = null,
    val byType: List<TypeSpending>,
    val days: List<MonthDay>,
    val expenses: List<Expense>,
    val setup: MonthSetup,
)

@Serializable
data class MonthIncome(val totalCents: Long, val lines: List<IncomeLine>)

@Serializable
data class IncomeLine(
    val sourceId: String,
    val name: String,
    val amountCents: Long,
    val usualCents: Long? = null,
    val isChanged: Boolean,
)

@Serializable
data class MonthRecurring(val totalCents: Long, val lines: List<RecurringLine>)

@Serializable
data class RecurringLine(
    val recurringId: String,
    val expenseId: String? = null,
    val name: String,
    val colour: String,
    val dueOn: String,
    val amountCents: Long,
    val isPaid: Boolean,
)

@Serializable
data class TypeSpending(
    val typeId: String,
    val name: String,
    val colour: String,
    val isBuiltin: Boolean,
    val spentCents: Long,
    val shareOfLargest: Double,
)

/** [weekday] runs from 1 (Monday) to 7 (Sunday). */
@Serializable
data class MonthDay(val day: String, val weekday: Int, val spentCents: Long, val dueCents: Long)

@Serializable
data class MonthSetup(val hasIncome: Boolean, val hasRecurring: Boolean, val hasExpense: Boolean)
