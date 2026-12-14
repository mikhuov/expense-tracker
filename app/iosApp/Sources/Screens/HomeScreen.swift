import Shared
import SwiftUI

struct HomeScreen: View {
    let model: HomeModel
    let onAddExpense: () -> Void
    let onOpenExpense: (String) -> Void
    let onOpenType: (String) -> Void
    let onOpenStep: (SetupStepKind) -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                if let content = state.content, !content.setup.isEmpty {
                    SetupBody(steps: content.setup, onOpenStep: onOpenStep)
                } else if let content = state.content {
                    HomeBody(
                        content: content,
                        onAddExpense: onAddExpense,
                        onOpenExpense: onOpenExpense,
                        onOpenType: onOpenType
                    )
                } else if state.failed {
                    ErrorNote(localizer.t(.errorUnavailable))
                    PillButton(label: localizer.t(.commonRetry), action: { model.refresh() })
                } else {
                    Eyebrow(localizer.t(.commonLoading))
                }
            }
        }
    }
}

private struct SetupBody: View {
    let steps: [SetupStep]
    let onOpenStep: (SetupStepKind) -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        DisplayText(localizer.t(.homeWelcome))
        AppCard(background: Tokens.Colors.orangeLight) {
            TitleText(localizer.t(.homeSetupTitle))
            Spacer().frame(height: Tokens.Space.xxs)
            NoteText(localizer.t(.homeSetupBody))
        }
        .padding(.trailing, Tokens.Shadow.regular)
        VStack(spacing: 0) {
            ForEach(steps, id: \.kind) { step in
                StepRow(number: step.number, label: step.label, isDone: step.isDone, onClick: { onOpenStep(step.kind) })
            }
        }
    }
}

private struct HomeBody: View {
    let content: HomeContent
    let onAddExpense: () -> Void
    let onOpenExpense: (String) -> Void
    let onOpenType: (String) -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        Eyebrow(localizer.t(content.overspent ? .homeOverspentEyebrow : .homeEyebrow))
        DisplayText(content.left, color: content.overspent ? Tokens.Colors.danger : Tokens.Colors.ink)
        AppCard(background: Tokens.Colors.orangeLight) {
            ProgressBar(share: content.spentShare)
            Spacer().frame(height: Tokens.Space.s)
            LedgerRow(label: localizer.t(.homeSpent), amount: content.spent)
            LedgerRow(label: localizer.t(.homeIncome), amount: content.income)
            Spacer().frame(height: Tokens.Space.s)
            HStack {
                Eyebrow(localizer.t(.homeDaysLeft, ["count": String(content.daysLeft)]))
                Spacer()
                Eyebrow(localizer.t(.homeDaily, ["amount": content.daily]))
            }
        }
        .padding(.trailing, Tokens.Shadow.regular)
        if let notCounted = content.notCounted {
            NoteText(notCounted)
        }
        PillButton(label: localizer.t(.homeAddExpense), variant: .accent, fullWidth: true, action: onAddExpense)
            .padding(.top, Tokens.Space.xxs)
            .padding(.trailing, Tokens.Shadow.small)

        HomeSection(title: localizer.t(.homeByType)) {
            ForEach(content.types, id: \.name) { type in
                TypeBarRow(
                    name: type.name,
                    share: type.share,
                    amount: type.amount,
                    colour: type.colour,
                    onClick: { onOpenType(type.typeId) }
                )
            }
            if content.moreTypes > 0 {
                Eyebrow(localizer.t(.homeMoreTypes, ["count": String(content.moreTypes)]))
                    .padding(.top, Tokens.Space.xs)
            }
        }
        EntrySection(title: localizer.t(.homeComingUp), entries: content.upcoming)
        EntrySection(title: localizer.t(.homeLatest), entries: content.latest, onOpen: onOpenExpense)
        MascotClearance()
    }
}

private struct EntrySection: View {
    let title: String
    let entries: [EntryRow]
    var onOpen: ((String) -> Void)?

    var body: some View {
        if !entries.isEmpty {
            HomeSection(title: title) {
                ForEach(entries, id: \.id) { entry in
                    LedgerRow(label: entry.name, amount: entry.amount, detail: entry.date, tag: entry.tag, onClick: onOpen.map { open in { open(entry.id) } })
                }
            }
        }
    }
}

private struct HomeSection<Content: View>: View {
    let title: String
    @ViewBuilder let content: () -> Content

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            TitleText(title).padding(.bottom, Tokens.Space.xs)
            content()
        }
        .padding(.top, Tokens.Space.m)
    }
}
