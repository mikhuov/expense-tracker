package io.github.mikhuov.expenses.features.forms

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.api.errorMessageKey
import io.github.mikhuov.expenses.core.api.fieldErrorKey
import io.github.mikhuov.expenses.core.api.fieldErrorParams
import io.github.mikhuov.expenses.core.format.AmountInput
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey

internal data class Submission(
    val isSaving: Boolean = false,
    val refusal: List<FieldError> = emptyList(),
    val failure: TranslationKey? = null,
) {
    fun started(): Submission = Submission(isSaving = true)

    fun edited(field: String): Submission = copy(refusal = refusal.filterNot { it.field == field }, failure = null)

    fun after(result: ApiResult<*>): Submission = when (result) {
        is ApiResult.Success -> this
        ApiResult.Unavailable -> Submission(failure = TranslationKey.ErrorUnavailable)
        is ApiResult.Refused -> if (result.errors.isNotEmpty()) {
            Submission(refusal = result.errors)
        } else {
            Submission(failure = errorMessageKey(result.code))
        }
    }

    fun refused(field: String, code: String): FieldError? = refusal.firstOrNull { it.field == field && it.code == code }

    fun errorFor(field: String, strings: Strings): String? =
        refusal.firstOrNull { it.field == field }?.let(strings::describe)

    fun otherError(fields: Set<String>, strings: Strings): String? =
        failure?.let(strings::text) ?: refusal.firstOrNull { it.field !in fields }?.let(strings::describe)
}

internal fun Strings.describe(error: FieldError): String = text(fieldErrorKey(error), fieldErrorParams(error))

internal fun Strings.amountError(text: String, submission: Submission, field: String): String? =
    text(TranslationKey.ErrorFieldNotAnAmount).takeIf { AmountInput.isUnreadable(text) } ?: submission.errorFor(field, this)
