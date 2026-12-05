package io.github.mikhuov.expenses.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.AppTextField
import io.github.mikhuov.expenses.design.DisplayText
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.PillVariant
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.features.signin.SignInModel
import io.github.mikhuov.expenses.t

@Composable
fun BootScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Eyebrow(text = t(TranslationKey.CommonLoading))
    }
}

@Composable
fun SignInScreen(model: SignInModel) {
    val state by model.state.collectAsState()
    val error = state.error

    ScreenColumn(modifier = Modifier.imePadding()) {
        Spacer(modifier = Modifier.height(Tokens.Space.Xxl))
        Eyebrow(text = t(TranslationKey.SignInEyebrow), color = Tokens.Colors.Orange)
        DisplayText(text = t(TranslationKey.SignInTitle))
        Spacer(modifier = Modifier.height(Tokens.Space.S))
        AppTextField(
            label = t(TranslationKey.SignInEmail),
            value = state.email,
            onValueChange = model::onEmailChange,
            keyboardType = KeyboardType.Email,
        )
        AppTextField(
            label = t(TranslationKey.SignInPassword),
            value = state.password,
            onValueChange = model::onPasswordChange,
            isSecret = true,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            onDone = model::submit,
        )
        if (error != null) ErrorNote(text = t(error))
        PillButton(
            label = t(TranslationKey.SignInSubmit),
            onClick = model::submit,
            variant = PillVariant.Accent,
            enabled = state.canSubmit,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
