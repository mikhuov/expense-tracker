package io.github.mikhuov.expenses.features.app

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.settings.SettingsApi
import kotlinx.datetime.TimeZone

internal fun deviceTimeZone(): String = TimeZone.currentSystemDefault().id

/** The backend reads the user's dates in their time zone, so a phone now in another zone sends it. */
internal suspend fun sendTimeZoneIfMoved(api: SettingsApi, deviceZone: String): Boolean {
    val settings = api.settings()
    if (settings !is ApiResult.Success) return false
    if (settings.value.timeZone == deviceZone) return false
    return api.setTimeZone(deviceZone) is ApiResult.Success
}
