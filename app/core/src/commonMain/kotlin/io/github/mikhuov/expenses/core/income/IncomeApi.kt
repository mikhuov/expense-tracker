package io.github.mikhuov.expenses.core.income

import io.github.mikhuov.expenses.core.api.ApiResult
import kotlinx.serialization.Serializable

interface IncomeApi {
    suspend fun sources(): ApiResult<IncomeSources>

    suspend fun create(name: String, usualCents: Long): ApiResult<String>

    suspend fun update(sourceId: String, name: String, usualCents: Long): ApiResult<Unit>

    suspend fun delete(sourceId: String): ApiResult<Unit>

    suspend fun setMonthAmount(sourceId: String, month: String, amountCents: Long): ApiResult<Unit>

    suspend fun clearMonthAmount(sourceId: String, month: String): ApiResult<Unit>
}

@Serializable
data class IncomeSources(val usualTotalCents: Long, val sources: List<IncomeSource>)

@Serializable
data class IncomeSource(val sourceId: String, val name: String, val usualCents: Long? = null)
