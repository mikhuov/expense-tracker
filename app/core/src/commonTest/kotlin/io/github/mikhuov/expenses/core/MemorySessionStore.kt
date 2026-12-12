package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.session.SessionStore

class MemorySessionStore(var stored: String? = null) : SessionStore {
    override suspend fun read(): String? = stored

    override suspend fun write(value: String) {
        stored = value
    }

    override suspend fun clear() {
        stored = null
    }
}
