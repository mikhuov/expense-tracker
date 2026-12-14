import Shared
import SwiftUI

struct RecurringLastMonthSheet: View {
    let model: RecurringFormModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                Eyebrow(localizer.t(.recurringFormLastMonth))
                MonthHeader(
                    title: state.lastMonthPicker.title,
                    previousLabel: localizer.t(.commonPrevious),
                    nextLabel: localizer.t(.commonNext),
                    onPrevious: { model.showPreviousYear() },
                    onNext: { model.showNextYear() }
                )
                MonthGrid(months: state.lastMonthPicker.months, onSelect: { model.pickLastMonth(month: $0) })
                PillButton(label: localizer.t(.recurringFormNoEnd), fullWidth: true, action: { model.clearLastMonth() })
            }
        }
    }
}
