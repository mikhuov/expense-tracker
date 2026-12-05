package io.github.mikhuov.expenses.core.home

import io.github.mikhuov.expenses.core.api.ApiResult

data class HomeSummary(
    val leftCents: Long,
    val spentCents: Long,
    val incomeCents: Long,
    val spentShare: Double,
    val daysLeft: Int,
    val dailyCents: Long,
    val overspent: Boolean,
    val setupComplete: Boolean,
    val byType: List<TypeSpending>,
    val upcoming: List<HomeEntry>,
    val latest: List<HomeEntry>,
)

data class TypeSpending(
    val name: String,
    val colour: String,
    val spentCents: Long,
    val shareOfLargest: Double,
)

data class HomeEntry(
    val id: String,
    val name: String,
    val date: String,
    val amountCents: Long,
)

interface HomeApi {
    suspend fun home(): ApiResult<HomeSummary>
}
