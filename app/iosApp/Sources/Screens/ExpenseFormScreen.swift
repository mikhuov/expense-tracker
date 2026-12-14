import Shared
import SwiftUI

struct ExpenseFormScreen: View {
    let model: ExpenseFormModel
    let onBack: () -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                BackButton(label: localizer.t(.commonBack), action: onBack)
                DisplayText(state.title)
                switch state.phase {
                case .loading:
                    Eyebrow(localizer.t(.commonLoading))
                case .loadFailed:
                    ErrorNote(localizer.t(.errorUnavailable))
                    PillButton(label: localizer.t(.commonRetry), action: { model.load() })
                case .unavailable:
                    UnavailableNotice(
                        text: localizer.t(.expenseFormUnavailable),
                        backLabel: localizer.t(.commonBack),
                        onBack: onBack
                    )
                case .ready:
                    ExpenseFields(state: state, model: model)
                }
            }
        }
    }
}

private struct ExpenseFields: View {
    let state: ExpenseFormState
    let model: ExpenseFormModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        AmountField(
            label: localizer.t(.expenseFormAmount),
            value: state.amount,
            placeholder: localizer.t(.expenseFormAmountPlaceholder),
            error: state.amountError,
            focusOnOpen: state.focusAmount,
            onValueChange: { model.onAmountChange(text: $0) }
        )
        TypeChips(
            label: localizer.t(.expenseFormType),
            chips: state.types,
            error: state.typeError,
            addLabel: localizer.t(.typesAdd),
            onAdd: { model.addType() },
            onSelect: { model.onTypeSelect(typeId: $0) }
        )
        FieldButton(
            label: localizer.t(.expenseFormDate),
            value: state.date,
            error: state.dateError,
            action: { model.openDatePicker() }
        )
        AppTextField(
            label: localizer.t(.expenseFormNote),
            value: state.note,
            placeholder: localizer.t(.expenseFormNotePlaceholder),
            error: state.noteError,
            isFreeText: true,
            onValueChange: { model.onNoteChange(text: $0) }
        )
        if let error = state.error {
            ErrorNote(error)
        }
        PillButton(
            label: localizer.t(.expenseFormSave),
            variant: .accent,
            enabled: state.canSave,
            fullWidth: true,
            action: { model.save() }
        )
        .padding(.trailing, Tokens.Shadow.small)
        if state.canDelete {
            PillButton(label: localizer.t(.expenseFormDelete), fullWidth: true, action: { model.askToDelete() })
        }
    }
}
