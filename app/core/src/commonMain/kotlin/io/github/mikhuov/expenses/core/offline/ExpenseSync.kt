package io.github.mikhuov.expenses.core.offline

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.expenses.ExpensesApi
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Instant

private const val NOT_FOUND = "not_found"
private const val SESSION_ENDED = "session_ended"

class ExpenseSync internal constructor(
    private val api: ExpensesApi,
    private val queue: ExpenseQueue,
    private val connection: Connection,
    private val clock: () -> Instant,
) {
    private val mutex = Mutex()

    suspend fun syncAll(): Boolean = mutex.withLock {
        var sentAny = false
        for (change in queue.all().filter { it.isWaiting }) {
            when (send(change)) {
                ApiResult.Unavailable -> break
                is ApiResult.Success -> sentAny = true
                is ApiResult.Refused -> Unit
            }
        }
        sentAny
    }

    internal suspend fun sendNow(expenseId: String): ApiResult<Unit> = mutex.withLock {
        val change = queue.entry(expenseId) ?: return@withLock ApiResult.Success(Unit)
        val refusal = change.refusal
        when {
            refusal != null -> ApiResult.Refused(refusal.code, refusal.errors)
            change.isWaiting -> send(change)
            else -> ApiResult.Success(Unit)
        }
    }

    private suspend fun send(change: PendingChange): ApiResult<Unit> {
        val result = when (change.kind) {
            ChangeKind.Add -> api.add(checkNotNull(change.input))
            ChangeKind.Update -> api.update(checkNotNull(change.input))
            ChangeKind.Delete -> api.delete(change.expenseId)
        }
        if (result is ApiResult.Refused && result.code == SESSION_ENDED) return ApiResult.Unavailable
        when (result) {
            is ApiResult.Success -> {
                queue.markSent(change, clock().toEpochMilliseconds())
                connection.reached()
            }
            is ApiResult.Refused -> {
                if (result.code == NOT_FOUND) queue.remove(change) else queue.refuse(change, Refusal(result.code, result.errors))
                connection.reached()
            }
            ApiResult.Unavailable -> connection.lost()
        }
        return result
    }
}
