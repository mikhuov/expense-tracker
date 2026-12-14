package io.github.mikhuov.expenses.core.api

import io.github.mikhuov.expenses.core.format.MoneyFormatter
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import kotlinx.serialization.Serializable

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data class Refused(val code: String, val errors: List<FieldError> = emptyList()) : ApiResult<Nothing>
    data object Unavailable : ApiResult<Nothing>
}

@Serializable
data class FieldError(
    val field: String?,
    val code: String,
    val params: Map<String, String> = emptyMap(),
)

object ErrorCodes {
    const val INVALID_CREDENTIALS = "invalid_credentials"
    const val INVALID = "invalid"
}

object PasswordFields {
    const val CURRENT = "current_password"
    const val NEW = "new_password"
    const val WRONG = "wrong"
    const val WEAK = "weak"
    const val SAME = "same"
}

fun errorMessageKey(code: String): TranslationKey = when (code) {
    ErrorCodes.INVALID_CREDENTIALS -> TranslationKey.ErrorInvalidCredentials
    else -> TranslationKey.ErrorGeneric
}

fun fieldErrorKey(error: FieldError): TranslationKey = when (error.code) {
    "required" -> TranslationKey.ErrorFieldRequired
    "too_long" -> TranslationKey.ErrorFieldTooLong
    "no_letters" -> TranslationKey.ErrorFieldNoLetters
    "taken" -> TranslationKey.ErrorFieldTaken
    "unknown_colour" -> TranslationKey.ErrorFieldUnknownColour
    "builtin_type" -> TranslationKey.ErrorFieldBuiltinType
    "not_positive" -> TranslationKey.ErrorFieldNotPositive
    "too_large" -> TranslationKey.ErrorFieldTooLarge
    "negative" -> TranslationKey.ErrorFieldNegative
    "not_found" -> TranslationKey.ErrorFieldNotFound
    "in_future" -> TranslationKey.ErrorFieldInFuture
    "not_a_date" -> TranslationKey.ErrorFieldNotADate
    "unknown_time_zone" -> TranslationKey.ErrorFieldUnknownTimeZone
    "out_of_range" -> TranslationKey.ErrorFieldOutOfRange
    "before_first" -> TranslationKey.ErrorFieldBeforeFirst
    PasswordFields.WRONG -> TranslationKey.ErrorFieldWrongPassword
    PasswordFields.WEAK -> TranslationKey.ErrorFieldWeakPassword
    PasswordFields.SAME -> TranslationKey.ErrorFieldSamePassword
    else -> TranslationKey.ErrorGeneric
}

fun fieldErrorParams(error: FieldError): Map<String, String> {
    val maxCents = error.params["max_cents"]?.toLongOrNull() ?: return error.params
    return error.params - "max_cents" + ("amount" to MoneyFormatter.format(maxCents))
}
