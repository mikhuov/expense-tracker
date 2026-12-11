package io.github.mikhuov.expenses.core.offline

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Instant

data class ConnectionState(
    val isOffline: Boolean = false,
    val dataFrom: Instant? = null,
    val syncedAt: Instant? = null,
)

class Connection internal constructor(private val queue: ExpenseQueue, private val clock: () -> Instant) {
    private val mutableState = MutableStateFlow(ConnectionState())
    val state: StateFlow<ConnectionState> = mutableState.asStateFlow()

    internal fun reached() {
        val isBehind = queue.pending.value.any { it.isWaiting }
        mutableState.update { ConnectionState(syncedAt = if (isBehind) it.syncedAt else clock()) }
    }

    internal fun lost() {
        mutableState.update { it.copy(isOffline = true) }
    }

    internal fun showing(savedAt: Instant) {
        mutableState.update { it.copy(isOffline = true, dataFrom = listOfNotNull(it.dataFrom, savedAt).min()) }
    }
}
