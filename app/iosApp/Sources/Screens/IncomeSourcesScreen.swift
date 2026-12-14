import Shared
import SwiftUI

struct IncomeSourcesScreen: View {
    let model: IncomeSourcesModel
    let onBack: () -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                BackButton(label: localizer.t(.commonBack), action: onBack)
                DisplayText(localizer.t(.incomeSourcesTitle))
                if let total = state.total {
                    AppCard(background: Tokens.Colors.orangeLight) {
                        TotalRow(label: localizer.t(.incomeSourcesTotal), amount: total, hasRule: false)
                    }
                    .padding(.trailing, Tokens.Shadow.regular)
                    Eyebrow(localizer.t(.incomeSourcesSources))
                    ForEach(state.rows, id: \.sourceId) { row in
                        ListRow(label: row.name, value: row.amount, onClick: { model.open(sourceId: row.sourceId) })
                    }
                    PillButton(label: localizer.t(.incomeSourcesAdd), action: { model.openNew() })
                    NoteText(localizer.t(.incomeSourcesNote))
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
