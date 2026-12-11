import Shared
import SwiftUI

struct MonthStartDaySheet: View {
    let model: SettingsModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                Eyebrow(localizer.t(.settingsMonthStart))
                DayGrid(days: state.startDays, onSelect: { model.pickMonthStart(day: Int32($0)) })
                NoteText(localizer.t(.settingsMonthStartNote))
                if let error = state.startDayError {
                    ErrorNote(error)
                }
            }
        }
    }
}
