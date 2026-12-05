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
            NavigationStack(path: pathBinding(navigation)) {
                RouteView(route: navigation.stack[0], graph: graph, isRoot: true)
                    .navigationDestination(for: RouteBox.self) { box in
                        RouteView(route: box.route, graph: graph, isRoot: false)
                    }
            }
            .id(navigation.tab)
            .transition(.opacity)
            .animation(.easeOut(duration: Tokens.Motion.durationMs / 1000), value: navigation.tab)
            .tint(Tokens.Colors.ink)
            .safeAreaInset(edge: .bottom) {
                TabDock(items: dockItems(navigation))
                    .padding(.horizontal, Tokens.Space.l)
                    .padding(.bottom, Tokens.Space.s)
            }
            .sheet(item: sheetBinding(navigation)) { box in
                RouteView(route: box.route, graph: graph, isRoot: true)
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

struct RouteView: View {
    let route: any Route
    let graph: SessionGraph
    let isRoot: Bool

    var body: some View {
        let navigator = graph.navigator
        Group {
            switch onEnum(of: route) {
            case .home:
                HomeScreen(model: graph.home, onAddExpense: { navigator.present(route: RouteExpenseNew.shared) })
            case .month:
                PlaceholderScreen(titleKey: .monthTitle)
            case .recurring:
                PlaceholderScreen(titleKey: .recurringTitle)
            case .settings:
                SettingsScreen(model: graph.settings, onOpenTypes: { navigator.push(route: RouteTypes.shared) })
            case .types:
                PlaceholderScreen(titleKey: .typesTitle)
            case .expenseNew:
                PlaceholderScreen(titleKey: .expenseNewTitle, onClose: { navigator.dismissSheet() })
            }
        }
        .toolbar(isRoot ? .hidden : .visible, for: .navigationBar)
    }
}
