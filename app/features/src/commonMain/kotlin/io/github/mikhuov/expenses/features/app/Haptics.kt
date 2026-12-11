package io.github.mikhuov.expenses.features.app

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

enum class Haptic { Success, Impact }

class Haptics internal constructor() {
    private val wanted = MutableSharedFlow<Haptic>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val requests: SharedFlow<Haptic> = wanted.asSharedFlow()

    internal fun play(haptic: Haptic) {
        wanted.tryEmit(haptic)
    }
}
