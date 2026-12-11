import Shared
import SwiftUI

struct TypesScreen: View {
    let model: TypesModel
    let onBack: () -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                BackButton(label: localizer.t(.commonBack), action: onBack)
                DisplayText(localizer.t(.typesTitle))
                if !state.rows.isEmpty {
                    ForEach(state.rows, id: \.typeId) { row in
                        ListRow(
                            label: row.name,
                            value: row.count,
                            colour: row.colour,
                            tag: row.isBuiltin ? localizer.t(.typesBuiltIn) : nil,
                            onClick: row.isBuiltin ? nil : { model.open(typeId: row.typeId) }
                        )
                    }
                    PillButton(label: localizer.t(.typesAdd), action: { model.openNew() })
                } else if state.failed {
                    ErrorNote(localizer.t(.errorUnavailable))
                    PillButton(label: localizer.t(.commonRetry), action: { model.refresh() })
                } else {
                    Eyebrow(localizer.t(.commonLoading))
                }
            }
        }
    }
}
