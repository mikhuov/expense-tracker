import Shared
import SwiftUI

struct RecurringFormScreen: View {
    let model: RecurringFormModel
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
                case .loadFailed, .unavailable:
                    ErrorNote(localizer.t(.errorUnavailable))
                    PillButton(label: localizer.t(.commonRetry), action: { model.load() })
                case .ready:
                    RecurringFields(state: state, model: model)
                }
            }
        }
    }
}

private struct RecurringFields: View {
    let state: RecurringFormState
    let model: RecurringFormModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        AppTextField(
            label: localizer.t(.recurringFormName),
            value: state.name,
            placeholder: localizer.t(.recurringFormNamePlaceholder),
            error: state.nameError,
            isFreeText: true,
            onValueChange: { model.onNameChange(text: $0) }
        )
        AmountField(
            label: localizer.t(.recurringFormAmount),
            value: state.amount,
            placeholder: localizer.t(.expenseFormAmountPlaceholder),
            error: state.amountError,
            onValueChange: { model.onAmountChange(text: $0) }
        )
        FieldButton(
            label: localizer.t(.recurringFormDay),
            value: state.day,
            error: state.dayError,
            action: { model.openDayPicker() }
        )
        TypeChips(
            label: localizer.t(.recurringFormType),
            chips: state.types,
            error: state.typeError,
            onSelect: { model.onTypeSelect(typeId: $0) }
        )
        FieldButton(
            label: localizer.t(.recurringFormLastMonth),
            value: state.lastMonth,
            error: state.lastMonthError,
            action: { model.openLastMonthPicker() }
        )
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
            PillButton(label: localizer.t(.recurringFormDelete), fullWidth: true, action: { model.askToDelete() })
        }
    }
}
