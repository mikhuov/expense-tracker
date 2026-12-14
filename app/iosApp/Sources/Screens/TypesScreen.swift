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
                NoteText(localizer.t(.typesNote))
                if !state.rows.isEmpty {
                    PillButton(label: localizer.t(.typesAdd), variant: .accent, fullWidth: true, action: { model.openNew() })
                        .padding(.trailing, Tokens.Shadow.small)
                    VStack(spacing: 0) {
                        ForEach(state.rows, id: \.typeId) { row in
                            TypeRow(
                                name: row.name,
                                detail: row.detail,
                                colour: row.colour,
                                onClick: row.isBuiltin ? nil : { model.open(typeId: row.typeId) }
                            )
                        }
                    }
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
