import Shared
import SwiftUI

struct RouteBox: Hashable, Identifiable {
    let route: any Route

    private var object: NSObject { route as! NSObject }

    var id: Int { object.hash }

    static func == (left: RouteBox, right: RouteBox) -> Bool {
        left.object.isEqual(right.object)
    }

    func hash(into hasher: inout Hasher) {
        hasher.combine(object.hash)
    }
}

struct MainShell: View {
    let graph: SessionGraph
    @Environment(Localizer.self) private var localizer

    var body: some View {
        let navigator = graph.navigator
        FlowView(navigator.state, initial: navigator.state.value) { navigation in
            FlowView(graph.offlineNotice, initial: graph.offlineNotice.value) { notice in
                VStack(spacing: 0) {
                    if let notice {
                        OfflineBanner(notice)
                    }
                    NavigationStack(path: pathBinding(navigation)) {
                        RouteView(route: navigation.stack[0], graph: graph)
                            .navigationDestination(for: RouteBox.self) { box in
                                RouteView(route: box.route, graph: graph)
                            }
                    }
                    .id(navigation.tab)
                    .transition(.opacity)
                    .animation(.easeOut(duration: Tokens.Motion.durationMs / 1000), value: navigation.tab)
                    .tint(Tokens.Colors.ink)
                }
            }
            .overlay(alignment: .bottom) {
                if navigation.isAtTabRoot {
                    TabDock(items: dockItems(navigation))
                        .padding(.horizontal, Tokens.Space.l)
                        .padding(.bottom, Tokens.Space.m)
                }
            }
            .overlay(alignment: .bottomTrailing) {
                MascotHost(model: graph.mascot)
                    .padding(.horizontal, Tokens.Space.l)
                    .padding(.bottom, Tokens.Size.control + Tokens.Space.xl)
            }
            .dialogHost(dialogBox(navigation, inSheet: false), onDismiss: { graph.navigator.dismissDialog() }) { box in
                RouteView(route: box.route, graph: graph)
            }
            .sheet(item: sheetBinding(navigation)) { box in
                RouteView(route: box.route, graph: graph)
                    .dialogHost(dialogBox(navigation, inSheet: true), onDismiss: { graph.navigator.dismissDialog() }) { dialog in
                        RouteView(route: dialog.route, graph: graph)
                    }
                    .sheetSurface()
            }
        }
    }

    private func pathBinding(_ navigation: NavigationState) -> Binding<[RouteBox]> {
        Binding(
            get: { navigation.stack.dropFirst().map { RouteBox(route: $0) } },
            set: { newPath in graph.navigator.setDepth(depth: Int32(newPath.count + 1)) }
        )
    }

    private func sheetBinding(_ navigation: NavigationState) -> Binding<RouteBox?> {
        Binding(
            get: { navigation.sheet.map { RouteBox(route: $0) } },
            set: { newSheet in
                if newSheet == nil { graph.navigator.dismissSheet() }
            }
        )
    }

    private func dialogBox(_ navigation: NavigationState, inSheet: Bool) -> RouteBox? {
        guard (navigation.sheet != nil) == inSheet else { return nil }
        return navigation.dialog.map { RouteBox(route: $0) }
    }

    private func dockItems(_ navigation: NavigationState) -> [DockItem] {
        MainTab.allCases.map { tab in
            DockItem(
                id: tab.name,
                label: localizer.t(labelKey(tab)),
                selected: tab == navigation.tab,
                action: { graph.navigator.selectTab(tab: tab) }
            )
        }
    }

    private func labelKey(_ tab: MainTab) -> TranslationKey {
        switch tab {
        case .home: .tabHome
        case .month: .tabMonth
        case .recurring: .tabRecurring
        case .settings: .tabSettings
        }
    }
}

private struct MascotHost: View {
    let model: MascotModel

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            MascotOverlay(
                faceVisible: state.faceVisible,
                bubbleVisible: state.bubbleVisible,
                text: state.text,
                shownCharacters: Int(state.shownCharacters),
                art: state.frame,
                onTap: { model.onTap() }
            )
        }
    }
}

struct RouteView: View {
    let route: any Route
    let graph: SessionGraph

    var body: some View {
        let navigator = graph.navigator
        let forms = graph.expenseForms
        Group {
            switch onEnum(of: route) {
            case .home:
                HomeScreen(
                    model: graph.home,
                    onAddExpense: { forms.openNew() },
                    onOpenExpense: { forms.openExisting(expenseId: $0) },
                    onOpenType: { graph.month.showType(typeId: $0) },
                    onOpenStep: { graph.openSetupStep(kind: $0) }
                )
            case .month:
                MonthScreen(
                    model: graph.month,
                    onAddExpense: { forms.openNew() },
                    onOpenExpense: { forms.openExisting(expenseId: $0) },
                    onSetIncome: { graph.incomeSources.show() }
                )
            case .recurring:
                RecurringScreen(model: graph.recurring, onOpenIncome: { graph.incomeSources.show() })
            case .settings:
                SettingsScreen(
                    model: graph.settings,
                    onOpenIncome: { graph.incomeSources.show() },
                    onOpenTypes: { graph.types.show() }
                )
            case .types:
                TypesScreen(model: graph.types, onBack: { _ = navigator.back() })
            case .incomeSources:
                IncomeSourcesScreen(model: graph.incomeSources, onBack: { _ = navigator.back() })
            case .changePassword:
                if let model = graph.settings.passwordForm() {
                    ChangePasswordScreen(model: model, onBack: { _ = navigator.back() })
                }
            case .importCsv:
                if let model = graph.settings.importForm() {
                    ImportScreen(model: model, onBack: { _ = navigator.back() })
                }
            case .language:
                LanguageSheet(model: graph.settings)
            case .monthStartDay:
                MonthStartDaySheet(model: graph.settings)
            case .signOutUnsynced:
                SignOutUnsyncedDialog(model: graph.settings)
            case .expenseForm(let form):
                if let model = forms.model(expenseId: form.expenseId) {
                    ExpenseFormScreen(model: model, onBack: { _ = navigator.back() })
                }
            case .expenseDate(let sheet):
                if let model = forms.model(expenseId: sheet.expenseId) {
                    ExpenseDateSheet(model: model)
                }
            case .deleteExpense(let dialog):
                if let model = forms.model(expenseId: dialog.expenseId) {
                    DeleteExpenseDialog(model: model)
                }
            case .monthIncome(let sheet):
                if let model = graph.month.incomeEditor(sourceId: sheet.sourceId) {
                    MonthIncomeSheet(model: model)
                }
            case .recurringForm(let form):
                if let model = graph.recurring.form(formId: form.formId) {
                    RecurringFormScreen(model: model, onBack: { _ = navigator.back() })
                }
            case .recurringDay(let sheet):
                if let model = graph.recurring.form(formId: sheet.formId) {
                    RecurringDaySheet(model: model)
                }
            case .recurringLastMonth(let sheet):
                if let model = graph.recurring.form(formId: sheet.formId) {
                    RecurringLastMonthSheet(model: model)
                }
            case .recurringAlreadyDue(let dialog):
                if let model = graph.recurring.form(formId: dialog.formId) {
                    RecurringAlreadyDueDialog(model: model)
                }
            case .deleteRecurring(let dialog):
                if let model = graph.recurring.form(formId: dialog.formId) {
                    DeleteRecurringDialog(model: model)
                }
            case .typeForm(let sheet):
                if let model = graph.types.form(formId: sheet.formId) {
                    TypeFormSheet(model: model)
                }
            case .deleteType(let dialog):
                if let model = graph.types.form(formId: dialog.formId) {
                    DeleteTypeDialog(model: model)
                }
            case .incomeSourceForm(let sheet):
                if let model = graph.incomeSources.form(formId: sheet.formId) {
                    IncomeSourceFormSheet(model: model)
                }
            case .deleteIncomeSource(let dialog):
                if let model = graph.incomeSources.form(formId: dialog.formId) {
                    DeleteIncomeSourceDialog(model: model)
                }
            }
        }
        .toolbar(.hidden, for: .navigationBar)
    }
}
