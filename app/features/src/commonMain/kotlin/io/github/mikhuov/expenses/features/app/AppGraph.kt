package io.github.mikhuov.expenses.features.app

import io.github.mikhuov.expenses.core.api.Unreachable
import io.github.mikhuov.expenses.core.config.BackendConfig
import io.github.mikhuov.expenses.core.config.SupabaseBackend
import io.github.mikhuov.expenses.core.config.configuredBackend
import io.github.mikhuov.expenses.core.expenses.ExpensesApi
import io.github.mikhuov.expenses.core.expenses.FakeExpensesApi
import io.github.mikhuov.expenses.core.format.DateText
import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.Translator
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.importing.FakeImportApi
import io.github.mikhuov.expenses.core.importing.ImportApi
import io.github.mikhuov.expenses.core.income.FakeIncomeApi
import io.github.mikhuov.expenses.core.income.IncomeApi
import io.github.mikhuov.expenses.core.insights.FakeInsightsApi
import io.github.mikhuov.expenses.core.insights.InsightsApi
import io.github.mikhuov.expenses.core.month.FakeMonthApi
import io.github.mikhuov.expenses.core.month.MonthApi
import io.github.mikhuov.expenses.core.offline.ConnectionState
import io.github.mikhuov.expenses.core.offline.LocalStore
import io.github.mikhuov.expenses.core.offline.Offline
import io.github.mikhuov.expenses.core.offline.keepOnly
import io.github.mikhuov.expenses.core.recurring.FakeRecurringApi
import io.github.mikhuov.expenses.core.recurring.RecurringApi
import io.github.mikhuov.expenses.core.routing.MainTab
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
import io.github.mikhuov.expenses.features.home.SetupStepKind
import io.github.mikhuov.expenses.features.income.IncomeSourcesModel
import io.github.mikhuov.expenses.features.mascot.MascotModel
import io.github.mikhuov.expenses.features.month.MonthModel
import io.github.mikhuov.expenses.features.recurring.RecurringModel
import io.github.mikhuov.expenses.features.settings.SettingsModel
import io.github.mikhuov.expenses.features.signin.SignInModel
import io.github.mikhuov.expenses.features.types.TypesModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.seconds

private val CATCH_UP_DELAY = 30.seconds

class FakeOptions(val signedInEmail: String? = null, val forceFake: Boolean = false, val offline: Boolean = false) {
    internal val usesFake: Boolean get() = forceFake || offline || signedInEmail != null
}

internal class Services(
    val authProvider: AuthProvider,
    val monthApi: MonthApi,
    val expensesApi: ExpensesApi,
    val typesApi: TypesApi,
    val incomeApi: IncomeApi,
    val recurringApi: RecurringApi,
    val settingsApi: SettingsApi,
    val insightsApi: InsightsApi,
    val importApi: ImportApi,
)

internal fun servicesFor(backend: BackendConfig?, fakeOptions: FakeOptions, sessionStore: SessionStore): Services {
    if (fakeOptions.offline) {
        val unreachable = Unreachable()
        return Services(
            authProvider = FakeAuthProvider(rememberedEmail = fakeOptions.signedInEmail),
            monthApi = unreachable,
            expensesApi = unreachable,
            typesApi = unreachable,
            incomeApi = unreachable,
            recurringApi = unreachable,
            settingsApi = unreachable,
            insightsApi = unreachable,
            importApi = unreachable,
        )
    }
    if (backend == null || fakeOptions.usesFake) {
        return Services(
            authProvider = FakeAuthProvider(rememberedEmail = fakeOptions.signedInEmail),
            monthApi = FakeMonthApi(),
            expensesApi = FakeExpensesApi(),
            typesApi = FakeTypesApi(),
            incomeApi = FakeIncomeApi(),
            recurringApi = FakeRecurringApi(),
            settingsApi = FakeSettingsApi(),
            insightsApi = FakeInsightsApi(),
            importApi = FakeImportApi(),
        )
    }
    val supabase = SupabaseBackend(backend, sessionStore)
    return Services(
        authProvider = supabase.authProvider,
        monthApi = supabase.monthApi,
        expensesApi = supabase.expensesApi,
        typesApi = supabase.typesApi,
        incomeApi = supabase.incomeApi,
        recurringApi = supabase.recurringApi,
        settingsApi = supabase.settingsApi,
        insightsApi = supabase.insightsApi,
        importApi = supabase.importApi,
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
    localStore: LocalStore,
    session: SessionManager,
    translator: Translator,
    haptics: Haptics,
    appScope: CoroutineScope,
    isForeground: Flow<Boolean>,
    network: Flow<Boolean?>,
) {
    private val scope = MainScope()
    private val offline = Offline(
        store = localStore,
        userId = userId,
        month = services.monthApi,
        expenses = services.expensesApi,
        types = services.typesApi,
        income = services.incomeApi,
        recurring = services.recurringApi,
        settings = services.settingsApi,
    )
    val navigator = Navigator()
    val changes = Changes()
    val offlineNotice: StateFlow<String?> = offline.connection.state
        .combine(translator.strings, ::offlineNotice)
        .stateIn(scope, SharingStarted.Eagerly, null)
    val home = HomeModel(offline.monthApi, changes, translator.strings, offline.queue.pending, scope)
    val types = TypesModel(offline.typesApi, navigator, changes, haptics, translator.strings, scope)
    val expenseForms = ExpenseForms(
        expensesApi = offline.expensesApi,
        typesApi = offline.typesApi,
        navigator = navigator,
        changes = changes,
        haptics = haptics,
        types = types,
        strings = translator.strings,
        today = ::deviceToday,
        refusalOf = { offline.queue.entry(it)?.refusal },
        scope = scope,
    )
    val month = MonthModel(
        monthApi = offline.monthApi,
        incomeApi = offline.incomeApi,
        navigator = navigator,
        changes = changes,
        haptics = haptics,
        strings = translator.strings,
        pending = offline.queue.pending,
        clock = ::deviceToday,
        openNewExpense = expenseForms::openNew,
        scope = scope,
    )
    val incomeSources = IncomeSourcesModel(offline.incomeApi, navigator, changes, haptics, translator.strings, scope)
    val recurring = RecurringModel(
        recurringApi = offline.recurringApi,
        typesApi = offline.typesApi,
        navigator = navigator,
        changes = changes,
        haptics = haptics,
        strings = translator.strings,
        clock = ::deviceToday,
        scope = scope,
    )
    val settings = SettingsModel(
        session = session,
        translator = translator,
        settingsApi = offline.settingsApi,
        importApi = services.importApi,
        offline = offline,
        navigator = navigator,
        changes = changes,
        haptics = haptics,
        scope = scope,
        appScope = appScope,
    )
    val mascot = MascotModel(
        api = services.insightsApi,
        isOnHome = combine(navigator.state, isForeground, offline.connection.state) { navigation, foreground, connection ->
            foreground && !connection.isOffline && navigation.current == Route.Home && navigation.sheet == null && navigation.dialog == null
        },
        locale = { translator.strings.value.locale },
        scope = scope,
    )

    init {
        scope.launch { keepCurrent(services.settingsApi, changes, isForeground, ::deviceTimeZone) }
        scope.launch { offline.saveTypesForLater() }
        scope.launch { if (offline.sync.syncAll()) changes.announce() }
        scope.launch { isForeground.drop(1).filter { it }.collect { if (offline.sync.syncAll()) changes.announce() } }
        scope.launch {
            network.filter { it == true }.collect {
                if (!offline.connection.state.value.isOffline && offline.queue.pending.value.none { it.isWaiting }) return@collect
                offline.sync.syncAll()
                changes.announce()
            }
        }
        scope.launch {
            combine(isForeground, offline.connection.state, offline.queue.pending) { foreground, connection, pending ->
                foreground && (connection.isOffline || pending.any { it.isWaiting })
            }.distinctUntilChanged().collectLatest { isBehind ->
                while (isBehind) {
                    delay(CATCH_UP_DELAY)
                    offline.sync.syncAll()
                    changes.announce()
                }
            }
        }
    }

    fun openSetupStep(kind: SetupStepKind) {
        when (kind) {
            SetupStepKind.Income -> incomeSources.show()
            SetupStepKind.Recurring -> navigator.selectTab(MainTab.Recurring)
            SetupStepKind.Expense -> expenseForms.openNew()
        }
    }

    internal fun close() {
        scope.cancel()
    }
}

private fun offlineNotice(connection: ConnectionState, strings: Strings): String? {
    if (!connection.isOffline) return null
    val dataFrom = connection.dataFrom ?: return strings.text(TranslationKey.OfflineBannerNoData)
    val time = DateText.moment(dataFrom, TimeZone.currentSystemDefault(), deviceToday(), strings)
    return strings.text(TranslationKey.OfflineBanner, mapOf("time" to time))
}

class AppGraph(languageCode: String, fakeOptions: FakeOptions, sessionStore: SessionStore, private val localStore: LocalStore) {
    private val scope = MainScope()
    private val services = servicesFor(configuredBackend(), fakeOptions, sessionStore)
    private val session = SessionManager(services.authProvider, scope)
    private var sessionGraph: SessionGraph? = null
    private val foreground = MutableStateFlow(true)
    private val network = MutableStateFlow<Boolean?>(null)

    val translator = Translator(AppLocale.fromCode(languageCode))
    val haptics = Haptics()

    val root: StateFlow<RootState> = session.state
        .map(::rootFor)
        .stateIn(scope, SharingStarted.Eagerly, RootState.Booting)

    fun onForegroundChanged(isForeground: Boolean) {
        foreground.value = isForeground
    }

    fun onNetworkChanged(isAvailable: Boolean) {
        network.value = isAvailable
    }

    private fun rootFor(state: SessionState): RootState = when (state) {
        SessionState.Booting -> RootState.Booting
        SessionState.SignedOut -> {
            closeSessionGraph()
            RootState.SignedOut(SignInModel(session, haptics, scope))
        }
        is SessionState.SignedIn -> RootState.SignedIn(graphFor(state.userId), state.locked)
    }

    private fun graphFor(userId: String): SessionGraph {
        val existing = sessionGraph
        if (existing != null && existing.userId == userId) return existing
        closeSessionGraph()
        scope.launch { localStore.keepOnly(userId) }
        return SessionGraph(userId, services, localStore, session, translator, haptics, scope, foreground, network).also { sessionGraph = it }
    }

    private fun closeSessionGraph() {
        sessionGraph?.close()
        sessionGraph = null
    }
}
