import Shared
import SwiftUI

struct FlowView<Flow: AsyncSequence, Content: View>: View {
    private let flow: Flow
    private let content: (Flow.Element) -> Content
    @State private var value: Flow.Element

    init(_ flow: Flow, initial: Flow.Element, @ViewBuilder content: @escaping (Flow.Element) -> Content) {
        self.flow = flow
        self.content = content
        _value = State(initialValue: initial)
    }

    var body: some View {
        content(value).task {
            do {
                for try await next in flow {
                    value = next
                }
            } catch {}
        }
    }
}

@Observable
final class Localizer {
    var strings: Strings

    init(strings: Strings) {
        self.strings = strings
    }

    func t(_ key: TranslationKey) -> String {
        strings.text(key: key)
    }

    func t(_ key: TranslationKey, _ params: [String: String]) -> String {
        strings.text(key: key, params: params)
    }
}
