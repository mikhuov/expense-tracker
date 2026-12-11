package io.github.mikhuov.expenses.features.types

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.core.types.ExpenseType
import io.github.mikhuov.expenses.core.types.TypeColour
import io.github.mikhuov.expenses.core.types.TypesApi
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptics
import io.github.mikhuov.expenses.features.expense.TypeChip
import io.github.mikhuov.expenses.features.expense.toChip
import io.github.mikhuov.expenses.features.forms.newFormId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExpenseTypeRow(
    val typeId: String,
    val name: String,
    val colour: TypeColour,
    val detail: String,
    val isBuiltin: Boolean,
)

data class TypesState(
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    val rows: List<ExpenseTypeRow> = emptyList(),
    val chips: List<TypeChip> = emptyList(),
)

private data class Loaded(val isLoading: Boolean = true, val failed: Boolean = false, val types: List<ExpenseType>? = null)

class TypesModel internal constructor(
    private val typesApi: TypesApi,
    private val navigator: Navigator,
    private val changes: Changes,
    private val haptics: Haptics,
    private val strings: StateFlow<Strings>,
    private val scope: CoroutineScope,
) {
    private val loaded = MutableStateFlow(Loaded())
    private var loading: Job? = null
    private var form: TypeFormModel? = null

    val state: StateFlow<TypesState> = combine(loaded, strings, ::typesState)
        .stateIn(scope, SharingStarted.Eagerly, TypesState())

    init {
        refresh()
        scope.launch { changes.happened.collect { refresh() } }
    }

    fun show() {
        if (navigator.state.value.current == Route.Types) return
        refresh()
        navigator.push(Route.Types)
    }

    fun refresh() {
        loading?.cancel()
        loaded.update { it.copy(isLoading = true, failed = false) }
        loading = scope.launch {
            val result = typesApi.types()
            loaded.update { current ->
                when (result) {
                    is ApiResult.Success -> Loaded(isLoading = false, types = result.value)
                    is ApiResult.Refused, ApiResult.Unavailable -> current.copy(isLoading = false, failed = true)
                }
            }
        }
    }

    fun openNew() {
        open(type = null, known = loaded.value.types.orEmpty())
    }

    fun open(typeId: String) {
        val types = loaded.value.types ?: return
        val type = types.firstOrNull { it.typeId == typeId && !it.isBuiltin } ?: return
        open(type, types)
    }

    fun pick(typeId: String) {
        val type = loaded.value.types?.firstOrNull { it.typeId == typeId } ?: return
        if (type.isBuiltin) show() else open(typeId)
    }

    internal fun openNewFor(known: List<ExpenseType>, onCreated: (String) -> Unit) {
        open(type = null, known = known, onCreated = onCreated)
    }

    fun form(formId: String): TypeFormModel? = form?.takeIf { it.formId == formId }

    private fun open(type: ExpenseType?, known: List<ExpenseType>, onCreated: (String) -> Unit = {}) {
        if (navigator.state.value.sheet != null) return
        val model = TypeFormModel(
            formId = newFormId(),
            type = type,
            usedColours = known.map { TypeColour.fromName(it.colour) },
            typesApi = typesApi,
            navigator = navigator,
            changes = changes,
            haptics = haptics,
            strings = strings,
            onCreated = onCreated,
            scope = scope,
        )
        form = model
        navigator.present(model.route)
    }
}

private fun typesState(loaded: Loaded, strings: Strings): TypesState {
    val types = loaded.types.orEmpty()
    return TypesState(
        isLoading = loaded.isLoading,
        failed = loaded.failed,
        rows = types.map { type ->
            ExpenseTypeRow(
                typeId = type.typeId,
                name = type.displayName(strings),
                colour = TypeColour.fromName(type.colour),
                detail = type.detail(strings),
                isBuiltin = type.isBuiltin,
            )
        },
        chips = types.map { it.toChip(strings, selectedId = null) },
    )
}

private fun ExpenseType.displayName(strings: Strings): String =
    if (isBuiltin) strings.text(TranslationKey.TypeOther) else name

private fun ExpenseType.detail(strings: Strings): String {
    val count = when (expenseCount) {
        0 -> strings.text(TranslationKey.TypesCountNone)
        1 -> strings.text(TranslationKey.TypesCountOne)
        else -> strings.text(TranslationKey.TypesCountMany, mapOf("count" to expenseCount.toString()))
    }
    val kind = when {
        isBuiltin -> strings.text(TranslationKey.TypesBuiltIn)
        isIndulgence -> strings.text(TranslationKey.TypeFormIndulgence)
        else -> null
    }
    return listOfNotNull(count, kind).joinToString(" · ")
}
