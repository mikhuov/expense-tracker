package io.github.mikhuov.expenses.core.config

import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.mikhuov.expenses.core.insights.InsightsApi
import io.github.mikhuov.expenses.core.insights.SupabaseInsightsApi
import io.github.mikhuov.expenses.core.session.AuthProvider
import io.github.mikhuov.expenses.core.session.SupabaseAuthProvider

class SupabaseBackend(config: BackendConfig) {
    private val client = createSupabaseClient(config.url, config.publishableKey) {
        install(Auth)
        install(Functions)
    }

    val authProvider: AuthProvider = SupabaseAuthProvider(client)
    val insightsApi: InsightsApi = SupabaseInsightsApi(client)
}
