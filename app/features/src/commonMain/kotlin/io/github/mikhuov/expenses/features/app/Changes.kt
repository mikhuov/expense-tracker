package io.github.mikhuov.expenses.features.app

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class Changes {
    private val announcements = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val happened: SharedFlow<Unit> = announcements.asSharedFlow()

    fun announce() {
        announcements.tryEmit(Unit)
    }
}
