package io.github.mikhuov.expenses.features.app

import io.github.mikhuov.expenses.core.home.FakeHomeApi
import io.github.mikhuov.expenses.core.home.HomeApi
import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.i18n.Translator
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.session.AuthProvider
import io.github.mikhuov.expenses.core.session.FakeAuthProvider
import io.github.mikhuov.expenses.core.session.SessionManager
import io.github.mikhuov.expenses.core.session.SessionState
import io.github.mikhuov.expenses.features.home.HomeModel
import io.github.mikhuov.expenses.features.settings.SettingsModel
import io.github.mikhuov.expenses.features.signin.SignInModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class AppEnvironment { Fake }

class FakeOptions(val signedInEmail: String? = null)

internal class Services(val authProvider: AuthProvider, val homeApi: HomeApi)

internal fun servicesFor(environment: AppEnvironment, fakeOptions: FakeOptions): Services = when (environment) {
    AppEnvironment.Fake -> Services(
        authProvider = FakeAuthProvider(rememberedEmail = fakeOptions.signedInEmail),
        homeApi = FakeHomeApi(),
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
) {
    private val scope = MainScope()
    val navigator = Navigator()
    val home = HomeModel(services.homeApi, scope)
    val settings = SettingsModel(session, translator, appScope)

    internal fun close() {
        scope.cancel()
    }
}

class AppGraph(languageCode: String, environment: AppEnvironment, fakeOptions: FakeOptions) {
    constructor(languageCode: String, fakeOptions: FakeOptions) : this(languageCode, AppEnvironment.Fake, fakeOptions)

    private val scope = MainScope()
    private val services = servicesFor(environment, fakeOptions)
    private val session = SessionManager(services.authProvider, scope)
    private var sessionGraph: SessionGraph? = null

    val translator = Translator(AppLocale.fromCode(languageCode))

    val root: StateFlow<RootState> = session.state
        .map(::rootFor)
        .stateIn(scope, SharingStarted.Eagerly, RootState.Booting)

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
        return SessionGraph(userId, services, session, translator, scope).also { sessionGraph = it }
    }

    private fun closeSessionGraph() {
        sessionGraph?.close()
        sessionGraph = null
    }
}
