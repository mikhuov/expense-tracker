import Shared
import SwiftUI

struct ExpenseDateSheet: View {
    let model: ExpenseFormModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            if let calendar = state.calendar {
                ScreenColumn {
                    Eyebrow(localizer.t(.expenseDateTitle))
                    MonthHeader(
                        title: calendar.title,
                        previousLabel: localizer.t(.commonPrevious),
                        nextLabel: localizer.t(.commonNext),
                        onPrevious: { model.showPreviousMonth() },
                        onNext: { model.showNextMonth() }
                    )
                    CalendarGrid(
                        weekdays: calendar.weekdays,
                        weeks: calendar.weeks,
                        onSelect: { model.pickDate(date: $0) }
                    )
                }
            }
        }
    }
}
