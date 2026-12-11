package io.github.mikhuov.expenses.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.AppTextField
import io.github.mikhuov.expenses.design.ColourSwatches
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.NoteText
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.PillVariant
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.design.TitleText
import io.github.mikhuov.expenses.design.ToggleRow
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.features.types.TypeFormModel
import io.github.mikhuov.expenses.t

@Composable
fun TypeFormSheet(model: TypeFormModel) {
    val state by model.state.collectAsState()

    ScreenColumn(modifier = Modifier.imePadding()) {
        TitleText(text = state.title)
        AppTextField(
            label = t(TranslationKey.TypeFormName),
            value = state.name,
            onValueChange = model::onNameChange,
            placeholder = t(TranslationKey.TypeFormNamePlaceholder),
            error = state.nameError,
            isFreeText = true,
            imeAction = ImeAction.Done,
        )
        ColourSwatches(
            label = t(TranslationKey.TypeFormColour),
            swatches = state.swatches,
            onSelect = model::pickColour,
            error = state.colourError,
        )
        ToggleRow(
            label = t(TranslationKey.TypeFormIndulgence),
            isOn = state.isIndulgence,
            onLabel = t(TranslationKey.TypeFormOn),
            offLabel = t(TranslationKey.TypeFormOff),
            onToggle = model::toggleIndulgence,
        )
        NoteText(text = t(TranslationKey.TypeFormIndulgenceNote))
        val error = state.error
        if (error != null) ErrorNote(text = error)
        PillButton(
            label = t(TranslationKey.CommonSave),
            onClick = model::save,
            variant = PillVariant.Accent,
            enabled = state.canSave,
            modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Small),
        )
        if (state.canDelete) {
            PillButton(label = t(TranslationKey.TypeFormDelete), onClick = model::askToDelete, modifier = Modifier.fillMaxWidth())
        }
    }
}
