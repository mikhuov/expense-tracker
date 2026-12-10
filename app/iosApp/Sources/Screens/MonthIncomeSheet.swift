import Shared
import SwiftUI

struct MonthIncomeSheet: View {
    let model: MonthIncomeModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                Eyebrow(state.eyebrow)
                TitleText(state.title)
                AmountField(
                    label: localizer.t(.monthIncomeAmount),
                    value: state.amount,
                    placeholder: localizer.t(.expenseFormAmountPlaceholder),
                    error: state.amountError,
                    onValueChange: { model.onAmountChange(text: $0) }
                )
                if let usual = state.usual {
                    AppCard(background: Tokens.Colors.violetLight, isRaised: false) {
                        LedgerRow(label: localizer.t(.monthIncomeUsual), amount: usual)
                    }
                }
                NoteText(state.note)
                if let error = state.error {
                    ErrorNote(error)
                }
                HStack(spacing: Tokens.Space.xs) {
                    PillButton(
                        label: localizer.t(.monthIncomeUseUsual),
                        enabled: state.canUseUsual,
                        fullWidth: true,
                        action: { model.useUsual() }
                    )
                    PillButton(
                        label: localizer.t(.monthIncomeSave),
                        variant: .accent,
                        enabled: state.canSave,
                        fullWidth: true,
                        action: { model.save() }
                    )
                    .padding(.trailing, Tokens.Shadow.small)
                }
            }
        }
    }
}
