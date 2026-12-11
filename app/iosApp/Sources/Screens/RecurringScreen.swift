import Shared
import SwiftUI

struct RecurringScreen: View {
    let model: RecurringModel
    let onOpenIncome: () -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                DisplayText(localizer.t(.recurringHeading))
                if let content = state.content {
                    RecurringBody(content: content, model: model, onOpenIncome: onOpenIncome)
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

private struct RecurringBody: View {
    let content: RecurringContent
    let model: RecurringModel
    let onOpenIncome: () -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        AppCard(background: content.isOverspent ? Tokens.Colors.dangerLight : Tokens.Colors.orangeLight) {
            TotalRow(label: localizer.t(.recurringFree), amount: content.free, isNegative: content.isOverspent, hasRule: false)
        }
        .padding(.trailing, Tokens.Shadow.regular)
        Eyebrow(localizer.t(.recurringUsualIncome))
        LedgerRow(label: localizer.t(.recurringMonthlyIncome), amount: content.income, onClick: onOpenIncome)
        Eyebrow(localizer.t(.recurringMonthlyExpenses))
        if content.items.isEmpty {
            NoteText(localizer.t(.recurringEmpty))
        }
        ForEach(content.items, id: \.id) { item in
            DotLedgerRow(
                label: item.name,
                amount: item.amount,
                colour: item.colour,
                detail: item.day,
                onClick: { model.open(recurringId: item.id) }
            )
        }
        PillButton(label: localizer.t(.recurringAdd), action: { model.openNew() })
    }
}
