package io.github.mikhuov.expenses.features

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.i18n.Translator
import io.github.mikhuov.expenses.core.income.FakeIncomeApi
import io.github.mikhuov.expenses.core.month.FakeMonthApi
import io.github.mikhuov.expenses.core.month.MonthApi
import io.github.mikhuov.expenses.core.month.MonthView
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptics
import io.github.mikhuov.expenses.features.month.MonthModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

private class MonthAnswers(var view: MonthView) : MonthApi {
    override suspend fun month(month: String?): ApiResult<MonthView> = ApiResult.Success(view)
}

private fun TestScope.monthOf(api: MonthApi, changes: Changes = Changes(), today: LocalDate = LocalDate(2026, 12, 3)): MonthModel {
    val model = MonthModel(
        api, FakeIncomeApi(), Navigator(), changes, Haptics(), Translator(AppLocale.En).strings, MutableStateFlow(emptyList()), { today }, {}, backgroundScope,
    )
    runCurrent()
    return model
}

class MonthModelTest {
    private val seeded = FakeMonthApi.SEEDED_MONTH

    @Test
    fun aMonthStartingOnThe25thIsDrawnInWholeWeeksFromMonday() = runTest {
        val month = monthOf(MonthAnswers(seeded.copy(firstDay = "2026-11-25", lastDay = "2026-12-24")))

        val weeks = month.state.value.content!!.weeks
        val days = weeks.flatten().map { checkNotNull(it.day) }

        assertEquals(List(weeks.size) { 7 }, weeks.map { it.size })
        assertEquals("2026-11-23", days.first().date)
        assertEquals("2026-12-27", days.last().date)
        assertEquals(
            listOf("2026-11-23", "2026-11-24", "2026-12-25", "2026-12-26", "2026-12-27"),
            days.filter { it.isOutside }.map { it.date },
        )
    }

    @Test
    fun theCurrentMonthIsNamedWithoutAYearWhenItEndsInTheNextYear() = runTest {
        val january = seeded.copy(month = "2027-01-01", firstDay = "2026-12-25", lastDay = "2027-01-24", isCurrent = true)

        val month = monthOf(MonthAnswers(january), today = LocalDate(2026, 12, 28))

        assertEquals("January", month.state.value.title)
        assertEquals("25 Dec – 24 Jan", month.state.value.content!!.range)
    }

    @Test
    fun aFilterForATypeThatLeftTheMonthDoesNotComeBackWithIt() = runTest {
        val phone = seeded.byType.first { it.name == "Phone" }.typeId
        val api = MonthAnswers(seeded)
        val changes = Changes()
        val month = monthOf(api, changes)
        month.showType(phone)

        api.view = seeded.copy(byType = seeded.byType.filterNot { it.typeId == phone })
        changes.announce()
        runCurrent()
        api.view = seeded
        changes.announce()
        runCurrent()

        assertTrue(month.state.value.content!!.filters.first { it.typeId == null }.isSelected)
    }
}
