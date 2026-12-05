package io.github.mikhuov.expenses.features.home

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.format.DateFormatter
import io.github.mikhuov.expenses.core.format.MoneyFormatter
import io.github.mikhuov.expenses.core.home.HomeApi
import io.github.mikhuov.expenses.core.home.HomeEntry
import io.github.mikhuov.expenses.core.home.HomeSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val VISIBLE_TYPES = 4

enum class TypeColour {
    Orange, Violet, Green, Blue, Yellow, Pink, Neutral;

    companion object {
        fun fromName(name: String): TypeColour =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: Neutral
    }
}

data class TypeRow(val name: String, val colour: TypeColour, val amount: String, val share: Float)

data class EntryRow(val id: String, val name: String, val date: String, val amount: String)

data class HomeContent(
    val left: String,
    val spent: String,
    val income: String,
    val daily: String,
    val daysLeft: Int,
    val spentShare: Float,
    val overspent: Boolean,
    val types: List<TypeRow>,
    val moreTypes: Int,
    val upcoming: List<EntryRow>,
    val latest: List<EntryRow>,
)

data class HomeState(
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    val content: HomeContent? = null,
)

class HomeModel(private val api: HomeApi, private val scope: CoroutineScope) {
    private val mutableState = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = mutableState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        mutableState.update { it.copy(isLoading = true, failed = false) }
        scope.launch {
            val result = api.home()
            mutableState.update { current -> current.after(result) }
        }
    }
}

private fun HomeState.after(result: ApiResult<HomeSummary>): HomeState = when (result) {
    is ApiResult.Success -> HomeState(isLoading = false, content = result.value.toContent())
    is ApiResult.Refused, ApiResult.Unavailable -> copy(isLoading = false, failed = true)
}

private fun HomeSummary.toContent() = HomeContent(
    left = MoneyFormatter.format(leftCents),
    spent = MoneyFormatter.format(spentCents),
    income = MoneyFormatter.format(incomeCents),
    daily = MoneyFormatter.format(dailyCents),
    daysLeft = daysLeft,
    spentShare = spentShare.toFloat(),
    overspent = overspent,
    types = byType.take(VISIBLE_TYPES).map {
        TypeRow(it.name, TypeColour.fromName(it.colour), MoneyFormatter.format(it.spentCents), it.shareOfLargest.toFloat())
    },
    moreTypes = (byType.size - VISIBLE_TYPES).coerceAtLeast(0),
    upcoming = upcoming.map(HomeEntry::toRow),
    latest = latest.map(HomeEntry::toRow),
)

private fun HomeEntry.toRow() =
    EntryRow(id = id, name = name, date = DateFormatter.dayAndMonth(date), amount = MoneyFormatter.format(amountCents))
