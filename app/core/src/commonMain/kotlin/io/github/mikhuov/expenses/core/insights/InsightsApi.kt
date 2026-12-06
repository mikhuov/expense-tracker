package io.github.mikhuov.expenses.core.insights

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.i18n.AppLocale

data class Quip(val id: String, val text: String)

interface InsightsApi {
    suspend fun nextQuip(locale: AppLocale): ApiResult<Quip?>
}

class FakeInsightsApi : InsightsApi {
    private var served = 0

    override suspend fun nextQuip(locale: AppLocale): ApiResult<Quip?> {
        val text = SEEDED_QUIPS[served % SEEDED_QUIPS.size]
        served += 1
        return ApiResult.Success(Quip(id = "fake-quip-$served", text = text))
    }

    companion object {
        val SEEDED_QUIPS = listOf(
            "Food is up a third on your usual. Somebody found a new lunch place.",
            "Most of your fun money leaves on Fridays. Consistent, at least.",
            "Three days without spending a cent. A personal best this month.",
            "Every December the gifts triple. This one is on schedule.",
        )
    }
}
