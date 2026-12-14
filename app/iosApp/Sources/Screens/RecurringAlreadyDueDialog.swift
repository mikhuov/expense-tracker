import Shared
import SwiftUI

struct RecurringAlreadyDueDialog: View {
    let model: RecurringFormModel

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            if let question = state.question {
                ConfirmDialog(
                    title: question.title,
                    message: question.body,
                    confirmLabel: question.include,
                    cancelLabel: question.skip,
                    onConfirm: { model.includeThisMonth() },
                    onCancel: { model.startNextMonth() }
                )
            }
        }
    }
}
