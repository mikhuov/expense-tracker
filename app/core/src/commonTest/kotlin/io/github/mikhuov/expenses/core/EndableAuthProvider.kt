package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.session.AuthProvider
import io.github.mikhuov.expenses.core.session.AuthUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

class EndableAuthProvider : AuthProvider {
    private val ended = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val sessionEnded: Flow<Unit> = ended

    override suspend fun restore(): AuthUser? = null

    override suspend fun signIn(email: String, password: String): ApiResult<AuthUser> =
        ApiResult.Success(AuthUser(id = "user-1", email = email))

    override suspend fun changePassword(currentPassword: String, newPassword: String): ApiResult<Unit> =
        ApiResult.Success(Unit)

    override suspend fun signOut() {}

    fun endSession() {
        ended.tryEmit(Unit)
    }
}
