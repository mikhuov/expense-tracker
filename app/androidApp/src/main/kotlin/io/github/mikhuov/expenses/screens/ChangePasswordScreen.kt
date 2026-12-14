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
import io.github.mikhuov.expenses.design.BackButton
import io.github.mikhuov.expenses.design.BodyText
import io.github.mikhuov.expenses.design.DisplayText
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.PillVariant
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.features.settings.ChangePasswordModel
import io.github.mikhuov.expenses.t

@Composable
fun ChangePasswordScreen(model: ChangePasswordModel, onBack: () -> Unit) {
    val state by model.state.collectAsState()

    ScreenColumn(modifier = Modifier.imePadding()) {
        BackButton(label = t(TranslationKey.CommonBack), onClick = onBack)
        DisplayText(text = t(TranslationKey.ChangePasswordTitle))
        if (state.isDone) {
            BodyText(text = t(TranslationKey.ChangePasswordDone))
            return@ScreenColumn
        }
        AppTextField(
            label = t(TranslationKey.ChangePasswordCurrent),
            value = state.currentPassword,
            onValueChange = model::onCurrentPasswordChange,
            error = state.currentPasswordError,
            isSecret = true,
        )
        AppTextField(
            label = t(TranslationKey.ChangePasswordNew),
            value = state.newPassword,
            onValueChange = model::onNewPasswordChange,
            error = state.newPasswordError,
            isSecret = true,
            imeAction = ImeAction.Done,
            onDone = model::save,
        )
        val error = state.error
        if (error != null) ErrorNote(text = error)
        PillButton(
            label = t(TranslationKey.ChangePasswordSave),
            onClick = model::save,
            variant = PillVariant.Accent,
            enabled = state.canSave,
            modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Small),
        )
    }
}
