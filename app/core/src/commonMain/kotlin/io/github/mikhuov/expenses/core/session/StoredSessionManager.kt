package io.github.mikhuov.expenses.core.session

import io.github.jan.supabase.auth.exception.NoSessionFoundException
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.serialization.json.Json
import io.github.jan.supabase.auth.SessionManager as SupabaseSessionManager

// UserSession.expiresAt defaults to "now + expiresIn", so without encodeDefaults a fresh session can be
// stored without its expiry time and come back looking valid for another full lifetime.
private val sessionJson = Json {
    encodeDefaults = true
    ignoreUnknownKeys = true
}

internal class StoredSessionManager(private val store: SessionStore) : SupabaseSessionManager {
    override suspend fun saveSession(session: UserSession) {
        store.write(sessionJson.encodeToString(UserSession.serializer(), session))
    }

    override suspend fun loadSession(): UserSession {
        val stored = store.read() ?: throw NoSessionFoundException()
        return try {
            sessionJson.decodeFromString(UserSession.serializer(), stored)
        } catch (_: IllegalArgumentException) {
            store.clear()
            throw NoSessionFoundException()
        }
    }

    override suspend fun deleteSession() {
        store.clear()
    }
}
