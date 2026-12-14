import Network
import Shared
import SwiftUI

@main
struct ExpensesApp: App {
    private let appGraph = AppGraph(
        languageCode: Locale.preferredLanguages.first ?? "en",
        fakeOptions: LaunchArguments.fakeOptions,
        sessionStore: KeychainSessionStore(),
        localStore: FileLocalStore()
    )
    private let network = NWPathMonitor()

    init() {
        let graph = appGraph
        network.pathUpdateHandler = { path in
            let isAvailable = path.status == .satisfied
            DispatchQueue.main.async { graph.onNetworkChanged(isAvailable: isAvailable) }
        }
        network.start(queue: DispatchQueue(label: "network"))
    }

    var body: some Scene {
        WindowGroup {
            RootView(appGraph: appGraph)
                .playsHaptics(appGraph.haptics)
        }
    }
}

enum LaunchArguments {
    static var fakeOptions: FakeOptions {
        #if DEBUG
        let defaults = UserDefaults.standard
        return FakeOptions(
            signedInEmail: defaults.string(forKey: "fakeSignedInEmail"),
            forceFake: defaults.bool(forKey: "fakeBackend"),
            offline: defaults.bool(forKey: "fakeOffline")
        )
        #else
        return FakeOptions(signedInEmail: nil, forceFake: false, offline: false)
        #endif
    }
}

struct RootView: View {
    private let appGraph: AppGraph
    @State private var localizer: Localizer
    @Environment(\.scenePhase) private var scenePhase

    init(appGraph: AppGraph) {
        self.appGraph = appGraph
        _localizer = State(initialValue: Localizer(strings: appGraph.translator.strings.value))
    }

    var body: some View {
        FlowView(appGraph.root, initial: appGraph.root.value) { root in
            ZStack {
                Tokens.Colors.paper.ignoresSafeArea()
                switch onEnum(of: root) {
                case .booting:
                    BootScreen()
                case .signedOut(let state):
                    SignInScreen(model: state.signIn)
                case .signedIn(let state):
                    MainShell(graph: state.graph)
                }
            }
            .animation(.easeOut(duration: Tokens.Motion.durationMs / 1000), value: rootKey(root))
        }
        .environment(localizer)
        .preferredColorScheme(.light)
        .onChange(of: scenePhase) { _, phase in
            appGraph.onForegroundChanged(isForeground: phase == .active)
        }
        .task {
            for await strings in appGraph.translator.strings {
                localizer.strings = strings
            }
        }
    }

    private func rootKey(_ root: RootState) -> String {
        switch onEnum(of: root) {
        case .booting: "booting"
        case .signedOut: "signed-out"
        case .signedIn(let state): state.graph.userId
        }
    }
}
