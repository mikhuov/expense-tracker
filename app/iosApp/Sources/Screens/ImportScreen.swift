import Shared
import SwiftUI

struct ImportScreen: View {
    let model: ImportModel
    let onBack: () -> Void
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                BackButton(label: localizer.t(.commonBack), action: onBack)
                DisplayText(state.title)
                if state.isExplaining {
                    BodyText(localizer.t(.importIntro))
                    CodeBlock(localizer.t(.importSample))
                    NoteText(localizer.t(.importRules))
                }
                if let summary = state.summary {
                    AppCard(isRaised: false) {
                        LedgerRow(label: localizer.t(.importReady), amount: summary.ready)
                        LedgerRow(label: localizer.t(.importDuplicates), amount: summary.duplicates)
                        LedgerRow(label: localizer.t(.importUnreadable), amount: summary.unreadable)
                    }
                    if !summary.problems.isEmpty {
                        Eyebrow(localizer.t(.importProblems))
                        VStack(spacing: 0) {
                            ForEach(Array(summary.problems.enumerated()), id: \.offset) { _, problem in
                                ProblemRow(title: problem.title, message: problem.message)
                            }
                        }
                    }
                    if let more = summary.moreProblems {
                        NoteText(more)
                    }
                }
                if let done = state.done {
                    BodyText(done)
                }
                if let busy = state.busy {
                    Eyebrow(busy)
                }
                if let error = state.error {
                    ErrorNote(error)
                }
                if state.canRetry {
                    PillButton(label: localizer.t(.commonRetry), action: { model.retry() })
                }
                if let summary = state.summary {
                    PillButton(
                        label: summary.addLabel,
                        variant: .accent,
                        enabled: summary.canAdd,
                        fullWidth: true,
                        action: { model.add() }
                    )
                    .padding(.trailing, Tokens.Shadow.small)
                }
                if state.canChoose {
                    PillButton(
                        label: state.chooseLabel,
                        variant: state.isChooseMain ? .accent : .outline,
                        fullWidth: true,
                        action: { model.chooseFile() }
                    )
                    .padding(.trailing, Tokens.Shadow.small)
                }
            }
            .filePicker(isOpen: state.isPickingFile, onChosen: { model.fileChosen(text: $0) }, onClosed: { model.pickerClosed() })
        }
    }
}
