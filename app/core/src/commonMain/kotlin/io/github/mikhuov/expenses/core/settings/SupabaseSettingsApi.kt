package io.github.mikhuov.expenses.core.settings

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.Rpc
import io.github.mikhuov.expenses.core.api.read
import io.github.mikhuov.expenses.core.api.write
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class SupabaseSettingsApi(private val rpc: Rpc) : SettingsApi {
    override suspend fun settings(): ApiResult<UserSettings> = rpc.read("get_settings")

    override suspend fun setMonthStartDay(day: Int): ApiResult<Unit> =
        rpc.write("set_month_start_day", buildJsonObject { put("day", day) })

    override suspend fun setTimeZone(timeZone: String): ApiResult<Unit> =
        rpc.write("set_time_zone", buildJsonObject { put("time_zone", timeZone) })
}
