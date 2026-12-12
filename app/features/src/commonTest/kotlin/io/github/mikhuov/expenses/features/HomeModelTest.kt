package io.github.mikhuov.expenses.features

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.i18n.Translator
import io.github.mikhuov.expenses.core.month.FakeMonthApi
import io.github.mikhuov.expenses.core.month.MonthApi
import io.github.mikhuov.expenses.core.month.MonthView
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.home.HomeModel
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

private class CountingMonthApi : MonthApi {
    var loads = 0

    override suspend fun month(month: String?): ApiResult<MonthView> {
        loads += 1
        return ApiResult.Success(FakeMonthApi.SEEDED_MONTH)
    }
}

class HomeModelTest {
    @Test
    fun aChangeLoadsTheMonthAgain() = runTest {
        val api = CountingMonthApi()
        val changes = Changes()
        HomeModel(api, changes, Translator(AppLocale.En).strings, backgroundScope)
        runCurrent()

        changes.announce()
        runCurrent()

        assertEquals(2, api.loads)
    }
}
