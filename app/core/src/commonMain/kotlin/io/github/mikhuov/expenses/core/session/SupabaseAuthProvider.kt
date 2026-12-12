package io.github.mikhuov.expenses.core.session

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.mikhuov.expenses.core.api.ApiResult
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull

private const val RESTORE_TIMEOUT_MS = 5_000L

internal class SupabaseAuthProvider(private val client: SupabaseClient) : AuthProvider {
    override val sessionEnded: Flow<Unit> = sessionEndings(client.auth.sessionStatus)

    override suspend fun restore(): AuthUser? {
        withTimeoutOrNull(RESTORE_TIMEOUT_MS) { client.auth.awaitInitialization() }
        val user = client.auth.currentUserOrNull() ?: storedUser()
        return user?.toAuthUser()
    }

    // Offline, supabase-kt can't refresh an expired session and reports no user. The stored session stands until
    // the backend refuses its refresh, which also deletes it from the store.
    private suspend fun storedUser(): UserInfo? = client.auth.sessionManager.loadSessionOrNull()?.user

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

// Only a cleared session is an ending: a refused refresh and a sign-out both clear it. Offline, supabase-kt
// can also report "not authenticated" while the stored session still stands.
internal fun sessionEndings(statuses: Flow<SessionStatus>): Flow<Unit> =
    statuses.filter { it is SessionStatus.NotAuthenticated && it.isSignOut }.map { }
