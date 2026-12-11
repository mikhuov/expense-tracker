import Shared
import SwiftUI

struct ChangePasswordScreen: View {
    let model: ChangePasswordModel
    let onBack: () -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                BackButton(label: localizer.t(.commonBack), action: onBack)
                DisplayText(localizer.t(.changePasswordTitle))
                if state.isDone {
                    BodyText(localizer.t(.changePasswordDone))
                } else {
                    AppTextField(
                        label: localizer.t(.changePasswordCurrent),
                        value: state.currentPassword,
                        error: state.currentPasswordError,
                        isSecret: true,
                        onValueChange: { model.onCurrentPasswordChange(text: $0) }
                    )
                    AppTextField(
                        label: localizer.t(.changePasswordNew),
                        value: state.newPassword,
                        error: state.newPasswordError,
                        isSecret: true,
                        onSubmit: { model.save() },
                        onValueChange: { model.onNewPasswordChange(text: $0) }
                    )
                    if let error = state.error {
                        ErrorNote(error)
                    }
                    PillButton(
                        label: localizer.t(.changePasswordSave),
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
