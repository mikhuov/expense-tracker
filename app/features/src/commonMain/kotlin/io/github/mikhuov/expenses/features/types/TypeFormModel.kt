package io.github.mikhuov.expenses.features.types

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.core.types.ExpenseType
import io.github.mikhuov.expenses.core.types.TypeColour
import io.github.mikhuov.expenses.core.types.TypeInput
import io.github.mikhuov.expenses.core.types.TypesApi
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptic
import io.github.mikhuov.expenses.features.app.Haptics
import io.github.mikhuov.expenses.features.forms.Submission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val NAME_FIELD = "name"
private const val COLOUR_FIELD = "colour"
private val FORM_FIELDS = setOf(NAME_FIELD, COLOUR_FIELD)

data class ColourSwatch(val colour: TypeColour, val isSelected: Boolean)

data class TypeFormState(
    val title: String = "",
    val name: String = "",
    val nameError: String? = null,
    val swatches: List<ColourSwatch> = emptyList(),
    val colourError: String? = null,
    val isIndulgence: Boolean = false,
    val deleteTitle: String = "",
    val deleteBody: String = "",
    val error: String? = null,
    val canSave: Boolean = false,
    val canDelete: Boolean = false,
)

private data class TypeDraft(
    val name: String,
    val colour: TypeColour,
    val isIndulgence: Boolean,
    val submission: Submission = Submission(),
)

class TypeFormModel internal constructor(
    val formId: String,
    private val type: ExpenseType?,
    usedColours: List<TypeColour>,
    private val typesApi: TypesApi,
    private val navigator: Navigator,
    private val changes: Changes,
    private val haptics: Haptics,
    strings: StateFlow<Strings>,
    private val onCreated: (String) -> Unit,
    private val scope: CoroutineScope,
) {
    internal val route = Route.TypeForm(formId)
    private val draft = MutableStateFlow(
        TypeDraft(
            name = type?.name.orEmpty(),
            colour = type?.let { TypeColour.fromName(it.colour) }
                ?: TypeColour.entries.firstOrNull { it !in usedColours } ?: TypeColour.entries.first(),
            isIndulgence = type?.isIndulgence ?: false,
        ),
    )
    val state: StateFlow<TypeFormState> = combine(draft, strings, ::formState)
        .stateIn(scope, SharingStarted.WhileSubscribed(), formState(draft.value, strings.value))

    fun onNameChange(text: String) {
        draft.update { it.copy(name = text, submission = it.submission.edited(NAME_FIELD)) }
    }

    fun pickColour(colour: TypeColour) {
        draft.update { it.copy(colour = colour, submission = it.submission.edited(COLOUR_FIELD)) }
    }

    fun toggleIndulgence() {
        draft.update { it.copy(isIndulgence = !it.isIndulgence) }
    }

    fun save() {
        val current = draft.value
        if (current.submission.isSaving || current.name.isBlank()) return
        val input = TypeInput(name = current.name.trim(), colour = current.colour.wireName(), isIndulgence = current.isIndulgence)
        send(Haptic.Success) {
            if (type != null) return@send typesApi.update(type.typeId, input)
            typesApi.create(input).also { created -> if (created is ApiResult.Success) onCreated(created.value) }
        }
    }

    fun askToDelete() {
        if (type == null) return
        navigator.showDialog(Route.DeleteType(formId))
    }

    fun cancelDelete() {
        navigator.dismissDialog()
    }

    fun confirmDelete() {
        navigator.dismissDialog()
        val id = type?.typeId ?: return
        if (draft.value.submission.isSaving) return
        send(Haptic.Impact) { typesApi.delete(id) }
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

    private fun formState(draft: TypeDraft, strings: Strings): TypeFormState {
        val submission = draft.submission
        val other = mapOf("other" to strings.text(TranslationKey.TypeOther))
        val count = type?.expenseCount ?: 0
        return TypeFormState(
            title = strings.text(if (type == null) TranslationKey.TypeFormNewTitle else TranslationKey.TypeFormEditTitle),
            name = draft.name,
            nameError = submission.errorFor(NAME_FIELD, strings),
            swatches = TypeColour.entries.map { ColourSwatch(it, it == draft.colour) },
            colourError = submission.errorFor(COLOUR_FIELD, strings),
            isIndulgence = draft.isIndulgence,
            deleteTitle = strings.text(TranslationKey.DeleteTypeTitle, mapOf("name" to type?.name.orEmpty())),
            deleteBody = when (count) {
                0 -> strings.text(TranslationKey.DeleteTypeBodyNone, other)
                1 -> strings.text(TranslationKey.DeleteTypeBodyOne, other)
                else -> strings.text(TranslationKey.DeleteTypeBodyMany, other + ("count" to count.toString()))
            },
            error = submission.otherError(FORM_FIELDS, strings),
            canSave = !submission.isSaving && draft.name.isNotBlank(),
            canDelete = type != null && !submission.isSaving,
        )
    }
}

private fun TypeColour.wireName(): String = name.lowercase()
