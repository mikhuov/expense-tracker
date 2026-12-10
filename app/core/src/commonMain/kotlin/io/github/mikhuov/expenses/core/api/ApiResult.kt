package io.github.mikhuov.expenses.core.api

import io.github.mikhuov.expenses.core.format.MoneyFormatter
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
    else -> TranslationKey.ErrorGeneric
}

/** The values a field error's text shows; a limit in cents is shown as money. */
fun fieldErrorParams(error: FieldError): Map<String, String> {
    val maxCents = error.params["max_cents"]?.toLongOrNull() ?: return error.params
    return error.params - "max_cents" + ("amount" to MoneyFormatter.format(maxCents))
}
