package io.github.mikhuov.expenses.core.income

import io.github.mikhuov.expenses.core.api.ApiResult
import kotlinx.serialization.Serializable

interface IncomeApi {
    /** The sources with their usual amounts for the current month. */
    suspend fun sources(): ApiResult<IncomeSources>

    /** Answers the new source's id. Its usual amount counts from the current month on. */
    suspend fun create(name: String, usualCents: Long): ApiResult<String>

    /** A new usual amount counts from the current month on; earlier months keep theirs. */
    suspend fun update(sourceId: String, name: String, usualCents: Long): ApiResult<Unit>

    /** The source ends with the current month; earlier months keep it. */
    suspend fun delete(sourceId: String): ApiResult<Unit>

    /** Sets what the source paid in one month, in place of the usual amount. */
    suspend fun setMonthAmount(sourceId: String, month: String, amountCents: Long): ApiResult<Unit>

    /** Goes back to the usual amount for that month. */
    suspend fun clearMonthAmount(sourceId: String, month: String): ApiResult<Unit>
}

@Serializable
data class IncomeSources(val usualTotalCents: Long, val sources: List<IncomeSource>)

@Serializable
data class IncomeSource(val sourceId: String, val name: String, val usualCents: Long)
