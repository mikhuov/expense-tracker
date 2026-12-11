import Shared
import SwiftUI

struct RecurringDaySheet: View {
    let model: RecurringFormModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                Eyebrow(localizer.t(.recurringFormDay))
                DayGrid(days: state.days, onSelect: { model.pickDay(day: Int32($0)) })
            }
        }
    }
}
