import Shared
import SwiftUI

struct BootScreen: View {
    @Environment(Localizer.self) private var localizer

    var body: some View {
        Eyebrow(localizer.t(.commonLoading))
    }
}

struct SignInScreen: View {
    let model: SignInModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                Spacer().frame(height: Tokens.Space.xxl)
                Eyebrow(localizer.t(.signInEyebrow), color: Tokens.Colors.orange)
                DisplayText(localizer.t(.signInTitle))
                Spacer().frame(height: Tokens.Space.s)
                AppTextField(
                    label: localizer.t(.signInEmail),
                    value: state.email,
                    keyboardType: .emailAddress,
                    contentType: .username,
                    onValueChange: { model.onEmailChange(email: $0) }
                )
                AppTextField(
                    label: localizer.t(.signInPassword),
                    value: state.password,
                    isSecret: true,
                    contentType: .password,
                    onSubmit: { model.submit() },
                    onValueChange: { model.onPasswordChange(password: $0) }
                )
                if let error = state.error {
                    ErrorNote(localizer.t(error))
                }
                PillButton(
                    label: localizer.t(.signInSubmit),
                    variant: .accent,
                    enabled: state.canSubmit,
                    fullWidth: true,
                    action: { model.submit() }
                )
                .padding(.trailing, Tokens.Shadow.small)
            }
        }
    }
}
