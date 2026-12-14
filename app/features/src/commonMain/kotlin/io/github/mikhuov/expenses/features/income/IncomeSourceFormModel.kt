package io.github.mikhuov.expenses.features.income

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.format.AmountInput
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.income.IncomeApi
import io.github.mikhuov.expenses.core.income.IncomeSource
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptic
import io.github.mikhuov.expenses.features.app.Haptics
import io.github.mikhuov.expenses.features.forms.Submission
import io.github.mikhuov.expenses.features.forms.amountError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val NAME_FIELD = "name"
private const val AMOUNT_FIELD = "usual_cents"
private val FORM_FIELDS = setOf(NAME_FIELD, AMOUNT_FIELD)

data class IncomeSourceFormState(
    val title: String = "",
    val name: String = "",
    val nameError: String? = null,
    val amount: String = "",
    val amountError: String? = null,
    val deleteTitle: String = "",
    val error: String? = null,
    val canSave: Boolean = false,
    val canDelete: Boolean = false,
)

private data class SourceDraft(val name: String, val amountText: String, val submission: Submission = Submission())

class IncomeSourceFormModel internal constructor(
    val formId: String,
    private val source: IncomeSource?,
    private val incomeApi: IncomeApi,
    private val navigator: Navigator,
    private val changes: Changes,
    private val haptics: Haptics,
    strings: StateFlow<Strings>,
    private val scope: CoroutineScope,
) {
    internal val route = Route.IncomeSourceForm(formId)
    private val draft = MutableStateFlow(
        SourceDraft(name = source?.name.orEmpty(), amountText = source?.usualCents?.let(AmountInput::toText).orEmpty()),
    )
    val state: StateFlow<IncomeSourceFormState> = combine(draft, strings, ::formState)
        .stateIn(scope, SharingStarted.WhileSubscribed(), formState(draft.value, strings.value))

    fun onNameChange(text: String) {
        draft.update { it.copy(name = text, submission = it.submission.edited(NAME_FIELD)) }
    }

    fun onAmountChange(text: String) {
        draft.update { it.copy(amountText = text, submission = it.submission.edited(AMOUNT_FIELD)) }
    }

    fun save() {
        val current = draft.value
        val cents = AmountInput.toCents(current.amountText) ?: return
        if (current.submission.isSaving || current.name.isBlank()) return
        val name = current.name.trim()
        send(Haptic.Success) { if (source == null) incomeApi.create(name, cents) else incomeApi.update(source.sourceId, name, cents) }
    }

    fun askToDelete() {
        if (source == null) return
        navigator.showDialog(Route.DeleteIncomeSource(formId))
    }

    fun cancelDelete() {
        navigator.dismissDialog()
    }

    fun confirmDelete() {
        navigator.dismissDialog()
        val id = source?.sourceId ?: return
        if (draft.value.submission.isSaving) return
        send(Haptic.Impact) { incomeApi.delete(id) }
    }

    private fun send(haptic: Haptic, call: suspend () -> ApiResult<*>) {
        draft.update { it.copy(submission = it.submission.started()) }
        scope.launch {
            val result = call()
            draft.update { it.copy(submission = it.submission.after(result)) }
            if (result !is ApiResult.Success) return@launch
            haptics.play(haptic)
            changes.announce()
            navigator.dismissSheet(route)
        }
    }

    private fun formState(draft: SourceDraft, strings: Strings): IncomeSourceFormState {
        val submission = draft.submission
        return IncomeSourceFormState(
            title = strings.text(if (source == null) TranslationKey.IncomeSourceNewTitle else TranslationKey.IncomeSourceEditTitle),
            name = draft.name,
            nameError = submission.errorFor(NAME_FIELD, strings),
            amount = draft.amountText,
            amountError = strings.amountError(draft.amountText, submission, AMOUNT_FIELD),
            deleteTitle = strings.text(TranslationKey.DeleteIncomeSourceTitle, mapOf("name" to source?.name.orEmpty())),
            error = submission.otherError(FORM_FIELDS, strings),
            canSave = !submission.isSaving && draft.name.isNotBlank() && AmountInput.toCents(draft.amountText) != null,
            canDelete = source != null && !submission.isSaving,
        )
    }
}
