import Shared
import SwiftUI

struct TypeFormSheet: View {
    let model: TypeFormModel
    @Environment(Localizer.self) private var localizer

    var body: some View {
        FlowView(model.state, initial: model.state.value) { state in
            ScreenColumn {
                TitleText(state.title)
                AppTextField(
                    label: localizer.t(.typeFormName),
                    value: state.name,
                    placeholder: localizer.t(.typeFormNamePlaceholder),
                    error: state.nameError,
                    isFreeText: true,
                    onValueChange: { model.onNameChange(text: $0) }
                )
                ColourSwatches(
                    label: localizer.t(.typeFormColour),
                    swatches: state.swatches,
                    error: state.colourError,
                    onSelect: { model.pickColour(colour: $0) }
                )
                ToggleRow(
                    label: localizer.t(.typeFormIndulgence),
                    isOn: state.isIndulgence,
                    onLabel: localizer.t(.typeFormOn),
                    offLabel: localizer.t(.typeFormOff),
                    onToggle: { model.toggleIndulgence() }
                )
                NoteText(localizer.t(.typeFormIndulgenceNote))
                if let error = state.error {
                    ErrorNote(error)
                }
                PillButton(
                    label: localizer.t(.commonSave),
                    variant: .accent,
                    enabled: state.canSave,
                    fullWidth: true,
                    action: { model.save() }
                )
                .padding(.trailing, Tokens.Shadow.small)
                if state.canDelete {
                    PillButton(label: localizer.t(.typeFormDelete), fullWidth: true, action: { model.askToDelete() })
                }
            }
        }
    }
}
