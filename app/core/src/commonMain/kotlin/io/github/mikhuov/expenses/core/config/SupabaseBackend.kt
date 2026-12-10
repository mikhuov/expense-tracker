package io.github.mikhuov.expenses.core.config

import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.mikhuov.expenses.core.api.Rpc
import io.github.mikhuov.expenses.core.insights.InsightsApi
import io.github.mikhuov.expenses.core.insights.SupabaseInsightsApi
import io.github.mikhuov.expenses.core.session.AuthProvider
import io.github.mikhuov.expenses.core.session.SessionStore
import io.github.mikhuov.expenses.core.session.StoredSessionManager
import io.github.mikhuov.expenses.core.session.SupabaseAuthProvider
import io.ktor.client.engine.HttpClientEngine

class SupabaseBackend(config: BackendConfig, sessionStore: SessionStore, httpEngine: HttpClientEngine? = null) {
    private val client = createSupabaseClient(config.url, config.publishableKey) {
        this.httpEngine = httpEngine
        install(Auth) {
            sessionManager = StoredSessionManager(sessionStore)
            codeVerifierCache = MemoryCodeVerifierCache()
        }
        install(Functions)
        install(Postgrest)
    }

    internal val rpc = Rpc(client)
    val authProvider: AuthProvider = SupabaseAuthProvider(client)
    val insightsApi: InsightsApi = SupabaseInsightsApi(client)
}
