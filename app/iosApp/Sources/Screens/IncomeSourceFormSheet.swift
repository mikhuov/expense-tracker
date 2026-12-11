import Shared
import SwiftUI

struct IncomeSourceFormSheet: View {
    let model: IncomeSourceFormModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                TitleText(state.title)
                AppTextField(
                    label: localizer.t(.incomeSourceName),
                    value: state.name,
                    placeholder: localizer.t(.incomeSourceNamePlaceholder),
                    error: state.nameError,
                    isFreeText: true,
                    onValueChange: { model.onNameChange(text: $0) }
                )
                AmountField(
                    label: localizer.t(.incomeSourceAmount),
                    value: state.amount,
                    placeholder: localizer.t(.expenseFormAmountPlaceholder),
                    error: state.amountError,
                    onValueChange: { model.onAmountChange(text: $0) }
                )
                NoteText(localizer.t(.incomeSourceAmountNote))
                if let error = state.error {
                    ErrorNote(error)
                }
                PillButton(
                    label: localizer.t(.commonSave),
                    variant: .accent,
                    enabled: state.canSave,
                    fullWidth: true,
                    action: { model.save() }
                )
                .padding(.trailing, Tokens.Shadow.small)
                if state.canDelete {
                    PillButton(label: localizer.t(.incomeSourceDelete), fullWidth: true, action: { model.askToDelete() })
                }
            }
        }
    }
}
