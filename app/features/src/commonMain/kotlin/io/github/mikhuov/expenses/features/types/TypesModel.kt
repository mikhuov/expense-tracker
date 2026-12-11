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
    val count: String,
    val isBuiltin: Boolean,
)

data class TypesState(
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    val rows: List<ExpenseTypeRow> = emptyList(),
)

private data class Loaded(val isLoading: Boolean = true, val failed: Boolean = false, val types: List<ExpenseType>? = null)

class TypesModel internal constructor(
    private val typesApi: TypesApi,
    private val navigator: Navigator,
    private val changes: Changes,
    private val strings: StateFlow<Strings>,
    private val scope: CoroutineScope,
) {
    private val loaded = MutableStateFlow(Loaded())
    private var loading: Job? = null
    private var form: TypeFormModel? = null

    val state: StateFlow<TypesState> = combine(loaded, strings, ::typesState)
        .stateIn(scope, SharingStarted.Eagerly, TypesState())

    init {
        scope.launch { changes.happened.collect { if (loaded.value.types != null) refresh() } }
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
        open(null)
    }

    fun open(typeId: String) {
        val type = loaded.value.types?.firstOrNull { it.typeId == typeId && !it.isBuiltin } ?: return
        open(type)
    }

    fun form(formId: String): TypeFormModel? = form?.takeIf { it.formId == formId }

    private fun open(type: ExpenseType?) {
        val types = loaded.value.types ?: return
        if (navigator.state.value.sheet != null) return
        val model = TypeFormModel(
            formId = newFormId(),
            type = type,
            usedColours = types.map { TypeColour.fromName(it.colour) },
            typesApi = typesApi,
            navigator = navigator,
            changes = changes,
            strings = strings,
            scope = scope,
        )
        form = model
        navigator.present(model.route)
    }
}

private fun typesState(loaded: Loaded, strings: Strings) = TypesState(
    isLoading = loaded.isLoading,
    failed = loaded.failed,
    rows = loaded.types.orEmpty().map { type ->
        ExpenseTypeRow(
            typeId = type.typeId,
            name = if (type.isBuiltin) strings.text(TranslationKey.TypeOther) else type.name,
            colour = TypeColour.fromName(type.colour),
            count = type.expenseCount.toString(),
            isBuiltin = type.isBuiltin,
        )
    },
)
