import Shared
import SwiftUI

struct DeleteExpenseDialog: View {
    let model: ExpenseFormModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        ConfirmDialog(
            title: localizer.t(.deleteExpenseTitle),
            message: localizer.t(.deleteExpenseBody),
            confirmLabel: localizer.t(.deleteExpenseConfirm),
            cancelLabel: localizer.t(.commonCancel),
            onConfirm: { model.confirmDelete() },
            onCancel: { model.cancelDelete() }
        )
    }
}
