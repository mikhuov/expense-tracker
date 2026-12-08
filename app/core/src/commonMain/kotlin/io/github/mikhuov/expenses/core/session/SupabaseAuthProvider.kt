package io.github.mikhuov.expenses.core.session

import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.config.BackendConfig
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.withTimeoutOrNull

private const val RESTORE_TIMEOUT_MS = 5_000L

class SupabaseAuthProvider(config: BackendConfig) : AuthProvider {
    private val client = createSupabaseClient(config.url, config.publishableKey) {
        install(Auth)
    }

    override suspend fun restore(): AuthUser? {
        withTimeoutOrNull(RESTORE_TIMEOUT_MS) { client.auth.awaitInitialization() }
        return client.auth.currentUserOrNull()?.toAuthUser()
    }

    override suspend fun signIn(email: String, password: String): ApiResult<AuthUser> =
        try {
            client.auth.signInWith(Email) {
                this.email = email.trim()
                this.password = password
            }
            val user = client.auth.currentUserOrNull()?.toAuthUser()
            if (user == null) ApiResult.Unavailable else ApiResult.Success(user)
        } catch (refusal: RestException) {
            ApiResult.Refused(refusal.error)
        } catch (_: HttpRequestTimeoutException) {
            ApiResult.Unavailable
        } catch (_: HttpRequestException) {
            ApiResult.Unavailable
        }

    override suspend fun signOut() {
        try {
            client.auth.signOut()
        } catch (_: RestException) {
        } catch (_: HttpRequestTimeoutException) {
        } catch (_: HttpRequestException) {
        }
        client.auth.clearSession()
    }
}

private fun UserInfo.toAuthUser() = AuthUser(id = id, email = email.orEmpty())
