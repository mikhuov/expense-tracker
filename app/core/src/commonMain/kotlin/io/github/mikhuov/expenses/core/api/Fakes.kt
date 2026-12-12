package io.github.mikhuov.expenses.core.api

import kotlinx.coroutines.delay

const val FAKE_DELAY_MS = 300L

internal val NOT_FOUND = ApiResult.Refused("not_found")

internal suspend fun <T> answerAfter(delayMs: Long, value: T): ApiResult<T> {
    delay(delayMs)
    return ApiResult.Success(value)
}
