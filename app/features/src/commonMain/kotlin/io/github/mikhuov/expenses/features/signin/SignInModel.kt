package io.github.mikhuov.expenses.features.signin

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.errorMessageKey
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.session.SessionManager
import io.github.mikhuov.expenses.features.app.Haptic
import io.github.mikhuov.expenses.features.app.Haptics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val PASSWORD_MIN_LENGTH = 6

data class SignInState(
    val email: String = "",
    val password: String = "",
    val isSubmitting: Boolean = false,
    val error: TranslationKey? = null,
) {
    val canSubmit: Boolean
        get() = !isSubmitting && email.contains("@") && password.length >= PASSWORD_MIN_LENGTH
}

class SignInModel internal constructor(
    private val session: SessionManager,
    private val haptics: Haptics,
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow(SignInState())
    val state: StateFlow<SignInState> = mutableState.asStateFlow()

    fun onEmailChange(email: String) {
        mutableState.update { it.copy(email = email, error = null) }
    }

    fun onPasswordChange(password: String) {
        mutableState.update { it.copy(password = password, error = null) }
    }

    fun submit() {
        val current = mutableState.value
        if (!current.canSubmit) return
        mutableState.update { it.copy(isSubmitting = true, error = null) }
        scope.launch {
            val result = session.signIn(current.email, current.password)
            if (result is ApiResult.Success) haptics.play(Haptic.Success)
            mutableState.update { it.copy(isSubmitting = false, error = errorFor(result)) }
        }
    }

    private fun errorFor(result: ApiResult<Unit>): TranslationKey? = when (result) {
        is ApiResult.Success -> null
        is ApiResult.Refused -> errorMessageKey(result.code)
        ApiResult.Unavailable -> TranslationKey.ErrorUnavailable
    }
}
