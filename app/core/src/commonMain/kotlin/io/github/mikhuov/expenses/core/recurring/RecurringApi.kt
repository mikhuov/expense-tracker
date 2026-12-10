package io.github.mikhuov.expenses.core.recurring

import io.github.mikhuov.expenses.core.api.ApiResult
import kotlinx.serialization.Serializable

interface RecurringApi {
    suspend fun recurring(): ApiResult<RecurringOverview>

    suspend fun create(item: RecurringInput): ApiResult<String>

    suspend fun update(id: String, item: RecurringInput): ApiResult<Unit>

    suspend fun delete(id: String): ApiResult<Unit>
}

@Serializable
data class RecurringOverview(
    val usualIncomeCents: Long,
    val totalCents: Long,
    val freeCents: Long,
    val items: List<RecurringItem>,
)

@Serializable
data class RecurringItem(
    val recurringId: String,
    val name: String,
    val amountCents: Long,
    val typeId: String,
    val colour: String,
    val day: Int,
    val lastMonth: String? = null,
)

/** A null [includeThisMonth] lets the backend ask: it refuses with "already_due" when the day has passed. */
data class RecurringInput(
    val name: String,
    val amountCents: Long,
    val typeId: String,
    val day: Int,
    val lastMonth: String?,
    val includeThisMonth: Boolean?,
)
