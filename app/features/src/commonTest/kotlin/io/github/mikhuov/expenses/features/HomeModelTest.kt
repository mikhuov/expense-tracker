package io.github.mikhuov.expenses.features

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.format.MoneyFormatter
import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.i18n.Translator
import io.github.mikhuov.expenses.core.month.FakeMonthApi
import io.github.mikhuov.expenses.core.month.MonthApi
import io.github.mikhuov.expenses.core.month.MonthView
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.home.EntryRow
import io.github.mikhuov.expenses.features.home.HomeModel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

private class CountingMonthApi : MonthApi {
    var loads = 0

    override suspend fun month(month: String?): ApiResult<MonthView> {
        loads += 1
        return ApiResult.Success(FakeMonthApi.SEEDED_MONTH)
    }
}

private fun TestScope.homeIn(locale: AppLocale, api: MonthApi = FakeMonthApi(delayMs = 0), changes: Changes = Changes()) =
    HomeModel(api, changes, Translator(locale).strings, backgroundScope).also { runCurrent() }

class HomeModelTest {
    @Test
    fun theSeededDecemberShowsItsTotals() = runTest {
        val content = checkNotNull(homeIn(AppLocale.En).state.value.content)

        assertEquals(MoneyFormatter.format(140_950), content.left)
        assertEquals(MoneyFormatter.format(179_050), content.spent)
        assertEquals(MoneyFormatter.format(320_000), content.income)
        assertEquals(MoneyFormatter.format(6_700), content.daily)
        assertEquals(21, content.daysLeft)
        assertEquals(0.5595f, content.spentShare)
        assertFalse(content.overspent)
    }

    @Test
    fun theLargestTypesShowAndTheRestAreCounted() = runTest {
        val content = checkNotNull(homeIn(AppLocale.En).state.value.content)

        assertEquals(listOf("Home", "Other", "Food", "Beer"), content.types.map { it.name })
        assertEquals(2, content.moreTypes)
    }

    @Test
    fun theBuiltInTypeIsNamedInTheUsersLanguage() = runTest {
        val content = checkNotNull(homeIn(AppLocale.Fi).state.value.content)

        assertEquals("Muu", content.types[1].name)
    }

    @Test
    fun recurringStillDueIsComingUp() = runTest {
        val content = checkNotNull(homeIn(AppLocale.En).state.value.content)

        val expected = listOf(
            EntryRow("00000000-0000-0000-0000-0000000002a3", "Phone", "5.12.", MoneyFormatter.format(2_500)),
            EntryRow("00000000-0000-0000-0000-0000000002a2", "Electricity", "15.12.", MoneyFormatter.format(8_500)),
        )
        assertEquals(expected, content.upcoming)
    }

    @Test
    fun theThreeNewestExpensesShowByTheirNoteOrElseTheirType() = runTest {
        val content = checkNotNull(homeIn(AppLocale.En).state.value.content)

        assertEquals(listOf("Beer", "Lunch", "Groceries"), content.latest.map { it.name })
        assertEquals(listOf("3.12.", "3.12.", "2.12."), content.latest.map { it.date })
    }

    @Test
    fun aChangeLoadsTheMonthAgain() = runTest {
        val api = CountingMonthApi()
        val changes = Changes()
        homeIn(AppLocale.En, api, changes)

        changes.announce()
        runCurrent()

        assertEquals(2, api.loads)
    }
}
