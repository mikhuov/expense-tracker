import Shared
import SwiftUI

struct SettingsScreen: View {
    let model: SettingsModel
    let onOpenTypes: () -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        ScreenColumn {
            DisplayText(localizer.t(.settingsTitle))
            Eyebrow(localizer.t(.settingsLanguage))
            HStack(spacing: Tokens.Space.s) {
                ForEach(AppLocale.allCases, id: \.self) { locale in
                    PillButton(
                        label: localizer.t(labelKey(locale)),
                        variant: locale == localizer.strings.locale ? .solid : .outline,
                        action: { model.setLocale(locale: locale) }
                    )
                }
            }
            .padding(.bottom, Tokens.Space.s)
            PillButton(label: localizer.t(.settingsTypes), fullWidth: true, action: onOpenTypes)
            PillButton(label: localizer.t(.settingsSignOut), fullWidth: true, action: { model.signOut() })
        }
    }

    private func labelKey(_ locale: AppLocale) -> TranslationKey {
        switch locale {
        case .en: .settingsLanguageEnglish
        case .fi: .settingsLanguageFinnish
        }
    }
}

struct PlaceholderScreen: View {
    let titleKey: TranslationKey
    var onBack: (() -> Void)?
    var onClose: (() -> Void)?
    @Environment(Localizer.self) private var localizer

    var body: some View {
        ScreenColumn {
            if let onBack {
                BackButton(label: localizer.t(.commonBack), action: onBack)
            }
            DisplayText(localizer.t(titleKey))
            Eyebrow(localizer.t(.commonNotBuiltYet))
            if let onClose {
                PillButton(label: localizer.t(.commonClose), action: onClose)
            }
        }
    }
}
