package io.github.mikhuov.expenses.core.settings

import io.github.mikhuov.expenses.core.api.ApiResult
import kotlinx.serialization.Serializable

interface SettingsApi {
    suspend fun settings(): ApiResult<UserSettings>

    suspend fun setMonthStartDay(day: Int): ApiResult<Unit>

    suspend fun setTimeZone(timeZone: String): ApiResult<Unit>
}

@Serializable
data class UserSettings(
    val locale: String,
    val monthStartDay: Int,
    val timeZone: String,
    val usualIncomeCents: Long,
    val typeCount: Int,
    val today: String,
)
