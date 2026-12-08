package io.github.mikhuov.expenses.core.config

data class BackendConfig(val url: String, val publishableKey: String)

fun configuredBackend(): BackendConfig? {
    val isConfigured = GENERATED_SUPABASE_URL.isNotBlank() && GENERATED_SUPABASE_PUBLISHABLE_KEY.isNotBlank()
    return if (isConfigured) BackendConfig(GENERATED_SUPABASE_URL, GENERATED_SUPABASE_PUBLISHABLE_KEY) else null
}
