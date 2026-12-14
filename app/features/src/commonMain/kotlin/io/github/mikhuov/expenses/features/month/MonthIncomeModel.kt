package io.github.mikhuov.expenses.features.month

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.api.errorMessageKey
import io.github.mikhuov.expenses.core.api.fieldErrorKey
import io.github.mikhuov.expenses.core.api.fieldErrorParams
import io.github.mikhuov.expenses.core.format.AmountInput
import io.github.mikhuov.expenses.core.format.MoneyFormatter
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.income.IncomeApi
import io.github.mikhuov.expenses.core.month.IncomeLine
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptic
import io.github.mikhuov.expenses.features.app.Haptics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val AMOUNT_FIELD = "amount_cents"

data class MonthIncomeState(
    val eyebrow: String = "",
    val title: String = "",
    val amount: String = "",
    val amountError: String? = null,
    val usual: String? = null,
    val note: String = "",
    val error: String? = null,
    val canSave: Boolean = false,
    val canUseUsual: Boolean = false,
)

private data class IncomeDraft(
    val amountText: String,
    val isSaving: Boolean = false,
    val refusal: List<FieldError> = emptyList(),
    val failure: TranslationKey? = null,
)

class MonthIncomeModel internal constructor(
    private val line: IncomeLine,
    private val month: String,
    private val monthName: String,
    private val incomeApi: IncomeApi,
    private val navigator: Navigator,
    private val changes: Changes,
    private val haptics: Haptics,
    strings: StateFlow<Strings>,
    private val scope: CoroutineScope,
) {
    val sourceId: String get() = line.sourceId
    private val draft = MutableStateFlow(IncomeDraft(amountText = AmountInput.toText(line.amountCents)))
    val state: StateFlow<MonthIncomeState> = combine(draft, strings, ::incomeState)
        .stateIn(scope, SharingStarted.WhileSubscribed(), incomeState(draft.value, strings.value))

    fun onAmountChange(text: String) {
        draft.update { it.copy(amountText = text, refusal = emptyList(), failure = null) }
    }

    fun save() {
        val current = draft.value
        val cents = AmountInput.toCents(current.amountText) ?: return
        if (current.isSaving) return
        send { incomeApi.setMonthAmount(line.sourceId, month, cents) }
    }

    fun useUsual() {
        if (draft.value.isSaving || !line.isChanged) return
        send { incomeApi.clearMonthAmount(line.sourceId, month) }
    }

    private fun send(call: suspend () -> ApiResult<Unit>) {
        draft.update { it.copy(isSaving = true, refusal = emptyList(), failure = null) }
        scope.launch {
            val result = call()
            draft.update { it.after(result) }
            if (result !is ApiResult.Success) return@launch
            haptics.play(Haptic.Success)
            changes.announce()
            navigator.dismissSheet(Route.MonthIncome(month, line.sourceId))
        }
    }

    private fun incomeState(draft: IncomeDraft, strings: Strings): MonthIncomeState {
        val month = mapOf("month" to monthName)
        val amountRefusal = draft.refusal.firstOrNull { it.field == AMOUNT_FIELD }
        val otherRefusal = draft.refusal.firstOrNull { it.field != AMOUNT_FIELD }
        return MonthIncomeState(
            eyebrow = strings.text(TranslationKey.MonthIncomeEyebrow, month),
            title = line.name,
            amount = draft.amountText,
            amountError = amountRefusal?.let { strings.text(fieldErrorKey(it), fieldErrorParams(it)) }
                ?: strings.text(TranslationKey.ErrorFieldNotAnAmount).takeIf { AmountInput.isUnreadable(draft.amountText) },
            usual = line.usualCents?.let(MoneyFormatter::format),
            note = strings.text(TranslationKey.MonthIncomeNote, month),
            error = draft.failure?.let(strings::text) ?: otherRefusal?.let { strings.text(fieldErrorKey(it), fieldErrorParams(it)) },
            canSave = !draft.isSaving && AmountInput.toCents(draft.amountText) != null,
            canUseUsual = !draft.isSaving && line.isChanged,
        )
    }
}

private fun IncomeDraft.after(result: ApiResult<Unit>): IncomeDraft = when (result) {
    is ApiResult.Success -> this
    ApiResult.Unavailable -> copy(isSaving = false, failure = TranslationKey.ErrorUnavailable)
    is ApiResult.Refused -> if (result.errors.isNotEmpty()) {
        copy(isSaving = false, refusal = result.errors)
    } else {
        copy(isSaving = false, failure = errorMessageKey(result.code))
    }
}
