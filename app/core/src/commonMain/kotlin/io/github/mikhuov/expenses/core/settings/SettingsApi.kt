package io.github.mikhuov.expenses.core.settings

import io.github.mikhuov.expenses.core.api.ApiResult
import kotlinx.serialization.Serializable

interface SettingsApi {
    suspend fun settings(): ApiResult<UserSettings>

    /** The day, from 1 to 28, each month starts on; a month is named after the calendar month it ends in. */
    suspend fun setMonthStartDay(day: Int): ApiResult<Unit>

    /** An IANA zone such as "Europe/Helsinki"; the backend reads the user's dates in it. */
    suspend fun setTimeZone(timeZone: String): ApiResult<Unit>
}

/** [today] is the user's own date, in their time zone. */
@Serializable
data class UserSettings(
    val locale: String,
    val monthStartDay: Int,
    val timeZone: String,
    val usualIncomeCents: Long,
    val typeCount: Int,
    val today: String,
)
