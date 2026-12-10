package io.github.mikhuov.expenses.core.session

interface SessionStore {
    suspend fun read(): String?
    suspend fun write(value: String)
    suspend fun clear()
}
