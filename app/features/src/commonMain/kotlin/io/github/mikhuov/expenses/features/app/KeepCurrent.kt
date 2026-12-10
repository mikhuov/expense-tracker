package io.github.mikhuov.expenses.features.app

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.settings.SettingsApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.datetime.TimeZone

internal fun deviceTimeZone(): String = TimeZone.currentSystemDefault().id

/**
 * Keeps the backend's day and the screens current. Days, months and the hourly recurring copies move on while
 * the app sits in the background, so coming back sends the time zone again and loads everything again.
 */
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

/** The backend reads the user's dates in their time zone, so a phone now in another zone sends it. */
internal suspend fun sendTimeZoneIfMoved(api: SettingsApi, deviceZone: String): Boolean {
    val settings = api.settings()
    if (settings !is ApiResult.Success) return false
    if (settings.value.timeZone == deviceZone) return false
    return api.setTimeZone(deviceZone) is ApiResult.Success
}
