package io.github.mikhuov.expenses.core.insights

import io.github.mikhuov.expenses.core.api.ApiResult

data class Quip(val id: String, val text: String)

interface InsightsApi {
    suspend fun quips(): ApiResult<List<Quip>>
}

class FakeInsightsApi : InsightsApi {
    override suspend fun quips(): ApiResult<List<Quip>> = ApiResult.Success(SEEDED_QUIPS)

    companion object {
        val SEEDED_QUIPS = listOf(
            Quip("quip-food", "Food is up a third on your usual. Somebody found a new lunch place."),
            Quip("quip-friday", "Most of your fun money leaves on Fridays. Consistent, at least."),
            Quip("quip-streak", "Three days without spending a cent. A personal best this month."),
            Quip("quip-december", "Every December the gifts triple. This one is on schedule."),
        )
    }
}
