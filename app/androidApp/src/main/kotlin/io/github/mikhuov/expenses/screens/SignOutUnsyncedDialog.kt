package io.github.mikhuov.expenses.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.ConfirmDialog
import io.github.mikhuov.expenses.features.settings.SettingsModel
import io.github.mikhuov.expenses.t

@Composable
fun SignOutUnsyncedDialog(model: SettingsModel) {
    val state by model.state.collectAsState()

    ConfirmDialog(
        title = t(TranslationKey.SignOutUnsyncedTitle),
        message = state.signOutWarning,
        confirmLabel = t(TranslationKey.SettingsSignOut),
        cancelLabel = t(TranslationKey.CommonCancel),
        onConfirm = model::confirmSignOut,
        onCancel = model::cancelSignOut,
    )
}
