import Shared
import SwiftUI

struct SettingsScreen: View {
    let model: SettingsModel
    let onOpenIncome: () -> Void
    let onOpenTypes: () -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                DisplayText(localizer.t(.settingsTitle))
                if state.failed {
                    ErrorNote(localizer.t(.errorUnavailable))
                    PillButton(label: localizer.t(.commonRetry), action: { model.refresh() })
                }
                Eyebrow(localizer.t(.settingsGeneral))
                ListRow(label: localizer.t(.settingsLanguage), value: state.language, onClick: { model.openLanguage() })
                ListRow(label: localizer.t(.settingsMonthlyIncome), value: state.income, onClick: onOpenIncome)
                ListRow(label: localizer.t(.settingsMonthStart), value: state.monthStart, onClick: { model.openMonthStart() })
                ListRow(label: localizer.t(.settingsTypes), value: state.typeCount, onClick: onOpenTypes)
                Eyebrow(localizer.t(.settingsSecurity))
                ListRow(label: localizer.t(.settingsChangePassword), onClick: { model.openChangePassword() })
                Eyebrow(localizer.t(.settingsData))
                ListRow(label: localizer.t(.settingsImportCsv), onClick: { model.openImport() })
                ListRow(label: localizer.t(.settingsExportCsv), value: state.export, onClick: { model.export() })
                ListRow(label: localizer.t(.settingsSyncNow), value: state.sync, onClick: { model.syncNow() })
                ListRow(label: localizer.t(.settingsSignOut), hasRule: false, onClick: { model.signOut() })
            }
            .fileSharer(
                file: state.exportFile,
                onShown: { model.exportShown() },
                onFailed: { model.exportFailed() },
                onLeft: { model.settingsLeft() }
            )
        }
    }
}
