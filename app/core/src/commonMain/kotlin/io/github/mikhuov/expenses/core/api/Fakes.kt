package io.github.mikhuov.expenses.core.api

import kotlinx.coroutines.delay

/** How long a fake waits before answering, so loading states show as they do against the backend. */
const val FAKE_DELAY_MS = 300L

internal val NOT_FOUND = ApiResult.Refused("not_found")

/** Answers [value] after [delayMs], the way a fake stands in for the backend. */
internal suspend fun <T> answerAfter(delayMs: Long, value: T): ApiResult<T> {
    delay(delayMs)
    return ApiResult.Success(value)
}
