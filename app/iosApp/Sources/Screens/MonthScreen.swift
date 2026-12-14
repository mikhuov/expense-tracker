import Shared
import SwiftUI

struct MonthScreen: View {
    let model: MonthModel
    let onAddExpense: () -> Void
    let onOpenExpense: (String) -> Void
    let onSetIncome: () -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ZStack(alignment: .bottomTrailing) {
                ScreenColumn {
                    if let title = state.title {
                        MonthHeader(
                            title: title,
                            caption: state.content?.range,
                            onPrevious: { model.showPreviousMonth() },
                            onNext: { model.showNextMonth() }
                        )
                    }
                    if let content = state.content {
                        MonthBody(content: content, model: model, onOpenExpense: onOpenExpense, onSetIncome: onSetIncome)
                    } else if state.failed {
                        ErrorNote(localizer.t(.errorUnavailable))
                        PillButton(label: localizer.t(.commonRetry), action: { model.refresh() })
                    } else {
                        Eyebrow(localizer.t(.commonLoading))
                    }
                    Spacer().frame(height: Tokens.Size.control)
                }
                Fab(label: localizer.t(.monthAddExpense), action: onAddExpense)
            }
        }
    }
}

private struct MonthBody: View {
    let content: MonthContent
    let model: MonthModel
    let onOpenExpense: (String) -> Void
    let onSetIncome: () -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        if content.isEmpty {
            AppCard {
                TitleText(localizer.t(.monthEmptyTitle))
                Spacer().frame(height: Tokens.Space.xs)
                BodyText(localizer.t(.monthEmptyBody))
                Spacer().frame(height: Tokens.Space.m)
                PillButton(label: localizer.t(.monthSetIncome), variant: .solid, action: onSetIncome)
            }
            .padding(.trailing, Tokens.Shadow.regular)
        } else {
            SummaryCard(summary: content.summary, isCompact: content.layout == .calendar, model: model)
            if let notCounted = content.summary.notCounted {
                NoteText(notCounted)
            }
            SegmentedControl(
                options: [localizer.t(.monthList), localizer.t(.monthCalendar)],
                selectedIndex: content.layout == .list ? 0 : 1,
                onSelect: { index in
                    if index == 0 { model.showList() } else { model.showCalendar() }
                }
            )
            switch content.layout {
            case .list:
                if !content.filters.isEmpty {
                    FilterChips(chips: content.filters, onSelect: { model.filter(typeId: $0) })
                }
                ForEach(content.groups, id: \.title) { group in
                    DayEntries(group: group, onOpenExpense: onOpenExpense)
                }
            case .calendar:
                CalendarGrid(weekdays: content.weekdays, weeks: content.weeks, onSelect: { model.selectDay(date: $0) })
                if let group = content.selectedDay {
                    DayEntries(group: group, onOpenExpense: onOpenExpense)
                }
            }
        }
    }
}

private struct SummaryCard: View {
    let summary: MonthSummary
    let isCompact: Bool
    let model: MonthModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        let leftLabel = localizer.t(summary.isOverspent ? .monthOverspent : .monthLeft)
        AppCard(background: summary.isOverspent ? Tokens.Colors.dangerLight : Tokens.Colors.orangeLight) {
            if isCompact {
                TotalRow(label: leftLabel, amount: summary.left, isNegative: summary.isOverspent, hasRule: false)
            } else {
                ExpandableLedgerRow(
                    label: localizer.t(.monthIncome),
                    amount: summary.income,
                    isOpen: summary.isIncomeOpen,
                    onToggle: { model.toggleIncome() }
                )
                if summary.isIncomeOpen {
                    ForEach(summary.incomeLines, id: \.sourceId) { line in
                        BreakdownRow(label: line.name, amount: line.amount, onClick: { model.openIncome(sourceId: line.sourceId) })
                    }
                }
                ExpandableLedgerRow(
                    label: localizer.t(.monthRecurring),
                    amount: summary.recurring,
                    isOpen: summary.isRecurringOpen,
                    onToggle: { model.toggleRecurring() }
                )
                if summary.isRecurringOpen {
                    ForEach(Array(summary.recurringLines.enumerated()), id: \.offset) { _, line in
                        BreakdownRow(label: line.name, amount: line.amount, detail: line.detail, isDue: line.isDue)
                    }
                }
                LedgerRow(label: localizer.t(.monthOther), amount: summary.other)
                TotalRow(label: leftLabel, amount: summary.left, isNegative: summary.isOverspent)
            }
        }
        .padding(.trailing, Tokens.Shadow.regular)
    }
}

private struct DayEntries: View {
    let group: DayGroup
    let onOpenExpense: (String) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Eyebrow(group.title)
            ForEach(group.entries, id: \.id) { entry in
                DotLedgerRow(
                    label: entry.name,
                    amount: entry.amount,
                    colour: entry.colour,
                    tag: entry.tag,
                    onClick: entry.isExpense ? { onOpenExpense(entry.id) } : nil
                )
            }
        }
    }
}
