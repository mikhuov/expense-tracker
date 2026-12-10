package io.github.mikhuov.expenses.features

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.settings.FakeSettingsApi
import io.github.mikhuov.expenses.core.settings.SettingsApi
import io.github.mikhuov.expenses.core.settings.UserSettings
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.keepCurrent
import io.github.mikhuov.expenses.features.app.sendTimeZoneIfMoved
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class SettingsInZone(private val zone: String) : SettingsApi {
    val sentZones = mutableListOf<String>()

    override suspend fun settings(): ApiResult<UserSettings> =
        ApiResult.Success(FakeSettingsApi.SEEDED_SETTINGS.copy(timeZone = zone))

    override suspend fun setMonthStartDay(day: Int): ApiResult<Unit> = ApiResult.Success(Unit)

    override suspend fun setTimeZone(timeZone: String): ApiResult<Unit> {
        sentZones += timeZone
        return ApiResult.Success(Unit)
    }
}

class KeepCurrentTest {
    @Test
    fun aPhoneInAnotherZoneSendsItsZone() = runTest {
        val api = SettingsInZone("UTC")

        val moved = sendTimeZoneIfMoved(api, "Europe/Helsinki")

        assertTrue(moved)
        assertEquals(listOf("Europe/Helsinki"), api.sentZones)
    }

    @Test
    fun aPhoneInTheSameZoneSendsNothing() = runTest {
        val api = SettingsInZone("Europe/Helsinki")

        val moved = sendTimeZoneIfMoved(api, "Europe/Helsinki")

        assertFalse(moved)
        assertEquals(emptyList(), api.sentZones)
    }

    @Test
    fun comingBackToTheAppLoadsAgain() = runTest {
        val changes = Changes()
        var announcements = 0
        backgroundScope.launch { changes.happened.collect { announcements += 1 } }
        val foreground = MutableStateFlow(true)
        backgroundScope.launch { keepCurrent(SettingsInZone("Europe/Helsinki"), changes, foreground) { "Europe/Helsinki" } }
        runCurrent()

        foreground.value = false
        runCurrent()
        foreground.value = true
        runCurrent()

        assertEquals(1, announcements)
    }

    @Test
    fun comingBackInAnotherZoneSendsIt() = runTest {
        val api = SettingsInZone("Europe/Helsinki")
        var deviceZone = "Europe/Helsinki"
        val foreground = MutableStateFlow(true)
        backgroundScope.launch { keepCurrent(api, Changes(), foreground) { deviceZone } }
        runCurrent()

        foreground.value = false
        runCurrent()
        deviceZone = "America/New_York"
        foreground.value = true
        runCurrent()

        assertEquals(listOf("America/New_York"), api.sentZones)
    }
}
