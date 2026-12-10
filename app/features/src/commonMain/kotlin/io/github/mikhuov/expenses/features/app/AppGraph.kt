package io.github.mikhuov.expenses.features.app

import io.github.mikhuov.expenses.core.config.BackendConfig
import io.github.mikhuov.expenses.core.config.SupabaseBackend
import io.github.mikhuov.expenses.core.config.configuredBackend
import io.github.mikhuov.expenses.core.expenses.ExpensesApi
import io.github.mikhuov.expenses.core.expenses.FakeExpensesApi
import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.i18n.Translator
import io.github.mikhuov.expenses.core.income.FakeIncomeApi
import io.github.mikhuov.expenses.core.income.IncomeApi
import io.github.mikhuov.expenses.core.insights.FakeInsightsApi
import io.github.mikhuov.expenses.core.insights.InsightsApi
import io.github.mikhuov.expenses.core.month.FakeMonthApi
import io.github.mikhuov.expenses.core.month.MonthApi
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.core.session.AuthProvider
import io.github.mikhuov.expenses.core.session.FakeAuthProvider
import io.github.mikhuov.expenses.core.session.SessionManager
import io.github.mikhuov.expenses.core.session.SessionState
import io.github.mikhuov.expenses.core.session.SessionStore
import io.github.mikhuov.expenses.core.settings.FakeSettingsApi
import io.github.mikhuov.expenses.core.settings.SettingsApi
import io.github.mikhuov.expenses.core.types.FakeTypesApi
import io.github.mikhuov.expenses.core.types.TypesApi
import io.github.mikhuov.expenses.features.expense.ExpenseForms
import io.github.mikhuov.expenses.features.home.HomeModel
import io.github.mikhuov.expenses.features.mascot.MascotModel
import io.github.mikhuov.expenses.features.month.MonthModel
import io.github.mikhuov.expenses.features.settings.SettingsModel
import io.github.mikhuov.expenses.features.signin.SignInModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FakeOptions(val signedInEmail: String? = null, val forceFake: Boolean = false) {
    internal val usesFake: Boolean get() = forceFake || signedInEmail != null
}

internal class Services(
    val authProvider: AuthProvider,
    val monthApi: MonthApi,
    val expensesApi: ExpensesApi,
    val typesApi: TypesApi,
    val incomeApi: IncomeApi,
    val settingsApi: SettingsApi,
    val insightsApi: InsightsApi,
)

internal fun servicesFor(backend: BackendConfig?, fakeOptions: FakeOptions, sessionStore: SessionStore): Services {
    if (backend == null || fakeOptions.usesFake) {
        return Services(
            authProvider = FakeAuthProvider(rememberedEmail = fakeOptions.signedInEmail),
            monthApi = FakeMonthApi(),
            expensesApi = FakeExpensesApi(),
            typesApi = FakeTypesApi(),
            incomeApi = FakeIncomeApi(),
            settingsApi = FakeSettingsApi(),
            insightsApi = FakeInsightsApi(),
        )
    }
    val supabase = SupabaseBackend(backend, sessionStore)
    return Services(
        authProvider = supabase.authProvider,
        monthApi = supabase.monthApi,
        expensesApi = supabase.expensesApi,
        typesApi = supabase.typesApi,
        incomeApi = supabase.incomeApi,
        settingsApi = supabase.settingsApi,
        insightsApi = supabase.insightsApi,
    )
}

sealed interface RootState {
    data object Booting : RootState
    data class SignedOut(val signIn: SignInModel) : RootState
    data class SignedIn(val graph: SessionGraph, val locked: Boolean) : RootState
}

class SessionGraph internal constructor(
    val userId: String,
    services: Services,
    session: SessionManager,
    translator: Translator,
    appScope: CoroutineScope,
    isForeground: Flow<Boolean>,
) {
    private val scope = MainScope()
    val navigator = Navigator()
    val changes = Changes()
    val home = HomeModel(services.monthApi, changes, translator.strings, scope)
    val expenseForms = ExpenseForms(
        expensesApi = services.expensesApi,
        typesApi = services.typesApi,
        navigator = navigator,
        changes = changes,
        strings = translator.strings,
        today = ::deviceToday,
        scope = scope,
    )
    val month = MonthModel(
        monthApi = services.monthApi,
        incomeApi = services.incomeApi,
        navigator = navigator,
        changes = changes,
        strings = translator.strings,
        clock = ::deviceToday,
        scope = scope,
    )
    val settings = SettingsModel(session, translator, appScope)
    val mascot = MascotModel(
        api = services.insightsApi,
        isOnHome = navigator.state.combine(isForeground) { navigation, foreground ->
            foreground && navigation.current == Route.Home && navigation.sheet == null && navigation.dialog == null
        },
        locale = { translator.strings.value.locale },
        scope = scope,
    )

    init {
        scope.launch { keepCurrent(services.settingsApi, changes, isForeground, ::deviceTimeZone) }
    }

    internal fun close() {
        scope.cancel()
    }
}

class AppGraph(languageCode: String, fakeOptions: FakeOptions, sessionStore: SessionStore) {
    private val scope = MainScope()
    private val services = servicesFor(configuredBackend(), fakeOptions, sessionStore)
    private val session = SessionManager(services.authProvider, scope)
    private var sessionGraph: SessionGraph? = null
    private val foreground = MutableStateFlow(true)

    val translator = Translator(AppLocale.fromCode(languageCode))

    val root: StateFlow<RootState> = session.state
        .map(::rootFor)
        .stateIn(scope, SharingStarted.Eagerly, RootState.Booting)

    fun onForegroundChanged(isForeground: Boolean) {
        foreground.value = isForeground
    }

    private fun rootFor(state: SessionState): RootState = when (state) {
        SessionState.Booting -> RootState.Booting
        SessionState.SignedOut -> {
            closeSessionGraph()
            RootState.SignedOut(SignInModel(session, scope))
        }
        is SessionState.SignedIn -> RootState.SignedIn(graphFor(state.userId), state.locked)
    }

    private fun graphFor(userId: String): SessionGraph {
        val existing = sessionGraph
        if (existing != null && existing.userId == userId) return existing
        closeSessionGraph()
        return SessionGraph(userId, services, session, translator, scope, foreground).also { sessionGraph = it }
    }

    private fun closeSessionGraph() {
        sessionGraph?.close()
        sessionGraph = null
    }
}
