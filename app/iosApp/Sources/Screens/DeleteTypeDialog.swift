import Shared
import SwiftUI

struct DeleteTypeDialog: View {
    let model: TypeFormModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ConfirmDialog(
                title: state.deleteTitle,
                message: state.deleteBody,
                confirmLabel: localizer.t(.commonDelete),
                cancelLabel: localizer.t(.commonCancel),
                onConfirm: { model.confirmDelete() },
                onCancel: { model.cancelDelete() }
            )
        }
    }
}
