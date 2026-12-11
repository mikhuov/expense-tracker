import Shared
import SwiftUI

struct SignOutUnsyncedDialog: View {
    let model: SettingsModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ConfirmDialog(
                title: localizer.t(.signOutUnsyncedTitle),
                message: state.signOutWarning,
                confirmLabel: localizer.t(.settingsSignOut),
                cancelLabel: localizer.t(.commonCancel),
                onConfirm: { model.confirmSignOut() },
                onCancel: { model.cancelSignOut() }
            )
        }
    }
}
