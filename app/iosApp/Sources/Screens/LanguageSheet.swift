import Shared
import SwiftUI

struct LanguageSheet: View {
    let model: SettingsModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                Eyebrow(localizer.t(.settingsLanguage))
                ForEach(state.languages, id: \.locale) { language in
                    ListRow(label: language.label, isSelected: language.isSelected, onClick: { model.setLocale(locale: language.locale) })
                }
            }
        }
    }
}
