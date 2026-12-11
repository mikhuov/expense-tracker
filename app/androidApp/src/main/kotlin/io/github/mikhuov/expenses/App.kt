package io.github.mikhuov.expenses

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.routing.MainTab
import io.github.mikhuov.expenses.core.routing.NavigationDirection
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.design.DialogHost
import io.github.mikhuov.expenses.design.DockItem
import io.github.mikhuov.expenses.design.MascotOverlay
import io.github.mikhuov.expenses.design.OfflineBanner
import io.github.mikhuov.expenses.design.SheetHost
import io.github.mikhuov.expenses.design.TabDock
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.features.app.AppGraph
import io.github.mikhuov.expenses.features.app.RootState
import io.github.mikhuov.expenses.features.app.SessionGraph
import io.github.mikhuov.expenses.screens.BootScreen
import io.github.mikhuov.expenses.screens.ChangePasswordScreen
import io.github.mikhuov.expenses.screens.DeleteExpenseDialog
import io.github.mikhuov.expenses.screens.DeleteIncomeSourceDialog
import io.github.mikhuov.expenses.screens.DeleteRecurringDialog
import io.github.mikhuov.expenses.screens.DeleteTypeDialog
import io.github.mikhuov.expenses.screens.ExpenseDateSheet
import io.github.mikhuov.expenses.screens.ExpenseFormScreen
import io.github.mikhuov.expenses.screens.HomeScreen
import io.github.mikhuov.expenses.screens.ImportScreen
import io.github.mikhuov.expenses.screens.IncomeSourceFormSheet
import io.github.mikhuov.expenses.screens.IncomeSourcesScreen
import io.github.mikhuov.expenses.screens.LanguageSheet
import io.github.mikhuov.expenses.screens.MonthIncomeSheet
import io.github.mikhuov.expenses.screens.MonthScreen
import io.github.mikhuov.expenses.screens.MonthStartDaySheet
import io.github.mikhuov.expenses.screens.RecurringAlreadyDueDialog
import io.github.mikhuov.expenses.screens.RecurringDaySheet
import io.github.mikhuov.expenses.screens.RecurringFormScreen
import io.github.mikhuov.expenses.screens.RecurringLastMonthSheet
import io.github.mikhuov.expenses.screens.RecurringScreen
import io.github.mikhuov.expenses.screens.SettingsScreen
import io.github.mikhuov.expenses.screens.SignInScreen
import io.github.mikhuov.expenses.screens.SignOutUnsyncedDialog
import io.github.mikhuov.expenses.screens.TypeFormSheet
import io.github.mikhuov.expenses.screens.TypesScreen
import io.github.mikhuov.expenses.support.HapticsPlayer

private const val BACKGROUND_SLIDE_DIVISOR = 4

val LocalStrings = staticCompositionLocalOf<Strings> { error("Strings are provided by ExpensesRoot") }

@Composable
fun t(key: TranslationKey): String = LocalStrings.current.text(key)

@Composable
fun t(key: TranslationKey, vararg params: Pair<String, String>): String = LocalStrings.current.text(key, params.toMap())

@Composable
fun ExpensesRoot(appGraph: AppGraph) {
    val strings by appGraph.translator.strings.collectAsState()
    val root by appGraph.root.collectAsState()
    val fade = tween<Float>(Tokens.Motion.DurationMs)

    HapticsPlayer(appGraph.haptics)
    CompositionLocalProvider(LocalStrings provides strings) {
        Box(modifier = Modifier.fillMaxSize().background(Tokens.Colors.Paper)) {
            AnimatedContent(
                targetState = root,
                contentKey = ::rootKey,
                transitionSpec = { fadeIn(fade) togetherWith fadeOut(fade) },
                label = "root",
            ) { state ->
                when (state) {
                    RootState.Booting -> SafeArea { BootScreen() }
                    is RootState.SignedOut -> SafeArea { SignInScreen(state.signIn) }
                    is RootState.SignedIn -> MainShell(state.graph)
                }
            }
        }
    }
}

private fun rootKey(state: RootState): Any = when (state) {
    RootState.Booting -> "booting"
    is RootState.SignedOut -> "signed-out"
    is RootState.SignedIn -> state.graph.userId
}

@Composable
private fun MainShell(graph: SessionGraph) {
    val navigator = graph.navigator
    val navigation by navigator.state.collectAsState()
    val offlineNotice by graph.offlineNotice.collectAsState()
    BackHandler(enabled = navigation.canGoBack) { navigator.back() }

    Box(modifier = Modifier.fillMaxSize()) {
        SafeArea {
            Column(modifier = Modifier.fillMaxSize()) {
                offlineNotice?.let { OfflineBanner(text = it) }
                AnimatedContent(
                    targetState = navigation.current,
                    transitionSpec = { transitionFor(navigation.direction) },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    label = "route",
                ) { route ->
                    RouteContent(route, graph)
                }
            }
            if (navigation.isAtTabRoot) {
                TabDock(
                    items = MainTab.entries.map { tab ->
                        DockItem(label = t(tab.labelKey()), selected = tab == navigation.tab, onClick = { navigator.selectTab(tab) })
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = Tokens.Space.L, vertical = Tokens.Space.M),
                )
            }
        }
        SafeArea {
            MascotHost(
                graph = graph,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(start = Tokens.Space.L, end = Tokens.Space.L, bottom = Tokens.Size.Control + Tokens.Space.Xl),
            )
        }
        SheetHost(sheet = navigation.sheet, onDismiss = navigator::dismissSheet) { route ->
            RouteContent(route, graph)
        }
        DialogHost(dialog = navigation.dialog, onDismiss = navigator::dismissDialog) { route ->
            RouteContent(route, graph)
        }
    }
}

@Composable
private fun MascotHost(graph: SessionGraph, modifier: Modifier = Modifier) {
    val mascot by graph.mascot.state.collectAsState()
    MascotOverlay(
        faceVisible = mascot.faceVisible,
        bubbleVisible = mascot.bubbleVisible,
        text = mascot.text,
        shownCharacters = mascot.shownCharacters,
        frame = mascot.frame,
        onTap = graph.mascot::onTap,
        modifier = modifier,
    )
}

@Composable
private fun SafeArea(content: @Composable BoxScope.() -> Unit) {
    Box(modifier = Modifier.fillMaxSize().safeDrawingPadding(), content = content)
}

@Composable
private fun RouteContent(route: Route, graph: SessionGraph) {
    val navigator = graph.navigator
    val forms = graph.expenseForms
    when (route) {
        Route.Home -> HomeScreen(
            graph.home,
            onAddExpense = forms::openNew,
            onOpenExpense = forms::openExisting,
            onOpenType = graph.month::showType,
            onOpenStep = graph::openSetupStep,
        )
        Route.Month -> MonthScreen(
            graph.month,
            onOpenExpense = forms::openExisting,
            onSetIncome = graph.incomeSources::show,
        )
        Route.Recurring -> RecurringScreen(graph.recurring, onOpenIncome = graph.incomeSources::show)
        Route.Settings -> SettingsScreen(graph.settings, graph.types, onOpenIncome = graph.incomeSources::show)
        Route.Types -> TypesScreen(graph.types, onBack = { navigator.back() })
        Route.IncomeSources -> IncomeSourcesScreen(graph.incomeSources, onBack = { navigator.back() })
        Route.ChangePassword -> graph.settings.passwordForm()?.let { ChangePasswordScreen(it, onBack = { navigator.back() }) }
        Route.ImportCsv -> graph.settings.importForm()?.let { ImportScreen(it, onBack = { navigator.back() }) }
        Route.Language -> LanguageSheet(graph.settings)
        Route.MonthStartDay -> MonthStartDaySheet(graph.settings)
        Route.SignOutUnsynced -> SignOutUnsyncedDialog(graph.settings)
        is Route.ExpenseForm -> forms.model(route.expenseId)?.let { ExpenseFormScreen(it, onBack = { navigator.back() }) }
        is Route.ExpenseDate -> forms.model(route.expenseId)?.let { ExpenseDateSheet(it) }
        is Route.DeleteExpense -> forms.model(route.expenseId)?.let { DeleteExpenseDialog(it) }
        is Route.MonthIncome -> graph.month.incomeEditor(route.sourceId)?.let { MonthIncomeSheet(it) }
        is Route.RecurringForm -> graph.recurring.form(route.formId)?.let { RecurringFormScreen(it, onBack = { navigator.back() }) }
        is Route.RecurringDay -> graph.recurring.form(route.formId)?.let { RecurringDaySheet(it) }
        is Route.RecurringLastMonth -> graph.recurring.form(route.formId)?.let { RecurringLastMonthSheet(it) }
        is Route.RecurringAlreadyDue -> graph.recurring.form(route.formId)?.let { RecurringAlreadyDueDialog(it) }
        is Route.DeleteRecurring -> graph.recurring.form(route.formId)?.let { DeleteRecurringDialog(it) }
        is Route.TypeForm -> graph.types.form(route.formId)?.let { TypeFormSheet(it) }
        is Route.DeleteType -> graph.types.form(route.formId)?.let { DeleteTypeDialog(it) }
        is Route.IncomeSourceForm -> graph.incomeSources.form(route.formId)?.let { IncomeSourceFormSheet(it) }
        is Route.DeleteIncomeSource -> graph.incomeSources.form(route.formId)?.let { DeleteIncomeSourceDialog(it) }
    }
}

private fun MainTab.labelKey(): TranslationKey = when (this) {
    MainTab.Home -> TranslationKey.TabHome
    MainTab.Month -> TranslationKey.TabMonth
    MainTab.Recurring -> TranslationKey.TabRecurring
    MainTab.Settings -> TranslationKey.TabSettings
}

private fun transitionFor(direction: NavigationDirection): ContentTransform {
    val slide = tween<IntOffset>(Tokens.Motion.SlideMs)
    val fade = tween<Float>(Tokens.Motion.DurationMs)
    return when (direction) {
        NavigationDirection.Forward ->
            (slideInHorizontally(slide) { it } + fadeIn(fade)) togetherWith
                (slideOutHorizontally(slide) { -it / BACKGROUND_SLIDE_DIVISOR } + fadeOut(fade))
        NavigationDirection.Back ->
            (slideInHorizontally(slide) { -it / BACKGROUND_SLIDE_DIVISOR } + fadeIn(fade)) togetherWith
                (slideOutHorizontally(slide) { it } + fadeOut(fade))
        NavigationDirection.Tab, NavigationDirection.Sheet, NavigationDirection.Root ->
            fadeIn(fade) togetherWith fadeOut(fade)
    }
}
