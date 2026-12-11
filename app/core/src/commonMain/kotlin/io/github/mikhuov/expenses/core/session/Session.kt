package io.github.mikhuov.expenses.core.session

import io.github.mikhuov.expenses.core.api.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface SessionState {
    data object Booting : SessionState
    data object SignedOut : SessionState
    data class SignedIn(val userId: String, val locked: Boolean) : SessionState
}

data class AuthUser(val id: String, val email: String)

interface AuthProvider {
    val sessionEnded: Flow<Unit>
    suspend fun restore(): AuthUser?
    suspend fun signIn(email: String, password: String): ApiResult<AuthUser>
    suspend fun changePassword(currentPassword: String, newPassword: String): ApiResult<Unit>
    suspend fun signOut()
}

class SessionManager(private val authProvider: AuthProvider, scope: CoroutineScope) {
    private val mutableState = MutableStateFlow<SessionState>(SessionState.Booting)
    val state: StateFlow<SessionState> = mutableState.asStateFlow()

    init {
        scope.launch { mutableState.compareAndSet(SessionState.Booting, signedInOrOut(authProvider.restore())) }
        scope.launch { authProvider.sessionEnded.collect { signOutIfSignedIn() } }
    }

    suspend fun signIn(email: String, password: String): ApiResult<Unit> =
        when (val result = authProvider.signIn(email, password)) {
            is ApiResult.Success -> {
                mutableState.value = signedInOrOut(result.value)
                ApiResult.Success(Unit)
            }
            is ApiResult.Refused -> result
            ApiResult.Unavailable -> ApiResult.Unavailable
        }

    suspend fun changePassword(currentPassword: String, newPassword: String): ApiResult<Unit> =
        authProvider.changePassword(currentPassword, newPassword)

    suspend fun signOut(clearLocalData: suspend () -> Unit = {}) {
        mutableState.value = SessionState.SignedOut
        clearLocalData()
        authProvider.signOut()
    }

    private fun signOutIfSignedIn() {
        if (mutableState.value is SessionState.SignedIn) mutableState.value = SessionState.SignedOut
    }

    private fun signedInOrOut(user: AuthUser?): SessionState =
        if (user == null) SessionState.SignedOut else SessionState.SignedIn(user.id, locked = false)
}
