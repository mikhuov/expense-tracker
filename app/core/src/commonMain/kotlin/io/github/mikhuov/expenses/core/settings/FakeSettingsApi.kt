package io.github.mikhuov.expenses.core.settings

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FAKE_DELAY_MS
import io.github.mikhuov.expenses.core.api.answerAfter

class FakeSettingsApi(private val delayMs: Long = FAKE_DELAY_MS) : SettingsApi {
    override suspend fun settings(): ApiResult<UserSettings> = answerAfter(delayMs, SEEDED_SETTINGS)

    override suspend fun setMonthStartDay(day: Int): ApiResult<Unit> = answerAfter(delayMs, Unit)

    override suspend fun setTimeZone(timeZone: String): ApiResult<Unit> = answerAfter(delayMs, Unit)

    companion object {
        val SEEDED_SETTINGS = UserSettings(
            locale = "en",
            monthStartDay = 25,
            timeZone = "Europe/Helsinki",
            usualIncomeCents = 320_000,
            typeCount = 6,
            today = "2026-12-03",
        )
    }
}
