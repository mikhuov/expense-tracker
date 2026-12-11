package io.github.mikhuov.expenses.core.session

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.ErrorCodes
import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.api.PasswordFields
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

class FakeAuthProvider(
    private val delayMs: Long = DEFAULT_DELAY_MS,
    rememberedEmail: String? = null,
) : AuthProvider {
    private var user: AuthUser? = rememberedEmail?.let(::userFor)

    override val sessionEnded: Flow<Unit> = emptyFlow()

    override suspend fun restore(): AuthUser? {
        delay(delayMs)
        return user
    }

    override suspend fun signIn(email: String, password: String): ApiResult<AuthUser> {
        delay(delayMs)
        if (password == REFUSED_PASSWORD) return ApiResult.Refused(ErrorCodes.INVALID_CREDENTIALS)
        val signedIn = userFor(email)
        user = signedIn
        return ApiResult.Success(signedIn)
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): ApiResult<Unit> {
        delay(delayMs)
        if (currentPassword == REFUSED_PASSWORD) return WRONG_CURRENT_PASSWORD
        return ApiResult.Success(Unit)
    }

    override suspend fun signOut() {
        user = null
    }

    private fun userFor(email: String) = AuthUser(id = "fake-" + email.trim().lowercase(), email = email.trim())

    companion object {
        const val REFUSED_PASSWORD = "wrongpassword"
        const val DEFAULT_DELAY_MS = 400L

        private val WRONG_CURRENT_PASSWORD =
            ApiResult.Refused(ErrorCodes.INVALID, listOf(FieldError(PasswordFields.CURRENT, PasswordFields.WRONG)))
    }
}
