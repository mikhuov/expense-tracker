package io.github.mikhuov.expenses.core.config

import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.mikhuov.expenses.core.api.Rpc
import io.github.mikhuov.expenses.core.expenses.ExpensesApi
import io.github.mikhuov.expenses.core.expenses.SupabaseExpensesApi
import io.github.mikhuov.expenses.core.importing.ImportApi
import io.github.mikhuov.expenses.core.importing.SupabaseImportApi
import io.github.mikhuov.expenses.core.income.IncomeApi
import io.github.mikhuov.expenses.core.income.SupabaseIncomeApi
import io.github.mikhuov.expenses.core.insights.InsightsApi
import io.github.mikhuov.expenses.core.insights.SupabaseInsightsApi
import io.github.mikhuov.expenses.core.month.MonthApi
import io.github.mikhuov.expenses.core.month.SupabaseMonthApi
import io.github.mikhuov.expenses.core.recurring.RecurringApi
import io.github.mikhuov.expenses.core.recurring.SupabaseRecurringApi
import io.github.mikhuov.expenses.core.session.AuthProvider
import io.github.mikhuov.expenses.core.session.SessionStore
import io.github.mikhuov.expenses.core.session.StoredSessionManager
import io.github.mikhuov.expenses.core.session.SupabaseAuthProvider
import io.github.mikhuov.expenses.core.settings.SettingsApi
import io.github.mikhuov.expenses.core.settings.SupabaseSettingsApi
import io.github.mikhuov.expenses.core.types.SupabaseTypesApi
import io.github.mikhuov.expenses.core.types.TypesApi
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
    val monthApi: MonthApi = SupabaseMonthApi(rpc)
    val expensesApi: ExpensesApi = SupabaseExpensesApi(rpc)
    val typesApi: TypesApi = SupabaseTypesApi(rpc)
    val incomeApi: IncomeApi = SupabaseIncomeApi(rpc)
    val recurringApi: RecurringApi = SupabaseRecurringApi(rpc)
    val settingsApi: SettingsApi = SupabaseSettingsApi(rpc)
    val importApi: ImportApi = SupabaseImportApi(rpc)
}
