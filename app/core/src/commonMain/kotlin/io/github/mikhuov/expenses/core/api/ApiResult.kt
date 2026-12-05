package io.github.mikhuov.expenses.core.api

import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data class Refused(val code: String, val errors: List<FieldError> = emptyList()) : ApiResult<Nothing>
    data object Unavailable : ApiResult<Nothing>
}

data class FieldError(
    val field: String?,
    val code: String,
    val params: Map<String, String> = emptyMap(),
)

object ErrorCodes {
    const val INVALID_CREDENTIALS = "invalid_credentials"
}

fun errorMessageKey(code: String): TranslationKey = when (code) {
    ErrorCodes.INVALID_CREDENTIALS -> TranslationKey.ErrorInvalidCredentials
    else -> TranslationKey.ErrorGeneric
}
