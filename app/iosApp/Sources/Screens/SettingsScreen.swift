import Shared
import SwiftUI

struct SettingsScreen: View {
    let model: SettingsModel
    let types: TypesModel
    let onOpenIncome: () -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                DisplayText(localizer.t(.settingsTitle))
                if state.failed {
                    ErrorNote(localizer.t(.errorUnavailable))
                    PillButton(label: localizer.t(.commonRetry), action: { model.refresh() })
                }
                FlowView(types.state, initial: types.state.value) { typesState in
                    AppCard(background: Tokens.Colors.orangeLight) {
                        TitleText(localizer.t(.settingsTypes))
                        Spacer().frame(height: Tokens.Space.xs)
                        NoteText(localizer.t(.settingsTypesNote))
                        Spacer().frame(height: Tokens.Space.m)
                        TypeChips(
                            label: nil,
                            chips: typesState.chips,
                            addLabel: localizer.t(.typesAdd),
                            onAdd: { types.openNew() },
                            isChoice: false,
                            onSelect: { types.pick(typeId: $0) }
                        )
                        Spacer().frame(height: Tokens.Space.m)
                        PillButton(label: localizer.t(.settingsManageTypes), variant: .solid, fullWidth: true, action: { types.show() })
                    }
                    .padding(.trailing, Tokens.Shadow.regular)
                }
                Eyebrow(localizer.t(.settingsYourMonth))
                RowGroup {
                    ListRow(label: localizer.t(.settingsMonthlyIncome), value: state.income, onClick: onOpenIncome)
                    ListRow(label: localizer.t(.settingsMonthStart), value: state.monthStart, hasRule: false, onClick: { model.openMonthStart() })
                }
                Eyebrow(localizer.t(.settingsAccount))
                RowGroup {
                    ListRow(label: localizer.t(.settingsLanguage), value: state.language, onClick: { model.openLanguage() })
                    ListRow(label: localizer.t(.settingsChangePassword), hasRule: false, onClick: { model.openChangePassword() })
                }
                Eyebrow(localizer.t(.settingsData))
                RowGroup {
                    ListRow(label: localizer.t(.settingsImportCsv), onClick: { model.openImport() })
                    ListRow(label: localizer.t(.settingsExportCsv), value: state.export, onClick: { model.export() })
                    ListRow(label: localizer.t(.settingsSyncNow), value: state.sync, hasRule: false, onClick: { model.syncNow() })
                }
                PillButton(label: localizer.t(.settingsSignOut), fullWidth: true, action: { model.signOut() })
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
