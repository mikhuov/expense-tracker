import Shared
import SwiftUI

struct DeleteIncomeSourceDialog: View {
    let model: IncomeSourceFormModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ConfirmDialog(
                title: state.deleteTitle,
                message: localizer.t(.deleteIncomeSourceBody),
                confirmLabel: localizer.t(.commonDelete),
                cancelLabel: localizer.t(.commonCancel),
                onConfirm: { model.confirmDelete() },
                onCancel: { model.cancelDelete() }
            )
        }
    }
}
