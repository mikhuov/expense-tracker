package io.github.mikhuov.expenses.features.app

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.settings.SettingsApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

internal fun deviceTimeZone(): String = TimeZone.currentSystemDefault().id

internal fun deviceToday(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

internal suspend fun keepCurrent(
    settingsApi: SettingsApi,
    changes: Changes,
    isForeground: Flow<Boolean>,
    deviceZone: () -> String,
) {
    if (sendTimeZoneIfMoved(settingsApi, deviceZone())) changes.announce()
    isForeground.drop(1).filter { it }.collect {
        sendTimeZoneIfMoved(settingsApi, deviceZone())
        changes.announce()
    }
}

internal suspend fun sendTimeZoneIfMoved(api: SettingsApi, deviceZone: String): Boolean {
    val settings = api.settings()
    if (settings !is ApiResult.Success) return false
    if (settings.value.timeZone == deviceZone) return false
    return api.setTimeZone(deviceZone) is ApiResult.Success
}
