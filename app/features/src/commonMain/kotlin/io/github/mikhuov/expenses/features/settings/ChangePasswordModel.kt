package io.github.mikhuov.expenses.features.settings

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.PasswordFields
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.session.SessionManager
import io.github.mikhuov.expenses.features.app.Haptic
import io.github.mikhuov.expenses.features.app.Haptics
import io.github.mikhuov.expenses.features.forms.Submission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val FORM_FIELDS = setOf(PasswordFields.CURRENT, PasswordFields.NEW)

data class ChangePasswordState(
    val currentPassword: String = "",
    val currentPasswordError: String? = null,
    val newPassword: String = "",
    val newPasswordError: String? = null,
    val error: String? = null,
    val canSave: Boolean = false,
    val isDone: Boolean = false,
)

private data class PasswordDraft(
    val currentPassword: String = "",
    val newPassword: String = "",
    val isDone: Boolean = false,
    val submission: Submission = Submission(),
)

class ChangePasswordModel internal constructor(
    private val session: SessionManager,
    private val haptics: Haptics,
    strings: StateFlow<Strings>,
    private val scope: CoroutineScope,
) {
    private val draft = MutableStateFlow(PasswordDraft())
    val state: StateFlow<ChangePasswordState> = combine(draft, strings, ::passwordState)
        .stateIn(scope, SharingStarted.WhileSubscribed(), passwordState(draft.value, strings.value))

    fun onCurrentPasswordChange(text: String) {
        draft.update { it.copy(currentPassword = text, submission = it.submission.edited(PasswordFields.CURRENT)) }
    }

    fun onNewPasswordChange(text: String) {
        draft.update { it.copy(newPassword = text, submission = it.submission.edited(PasswordFields.NEW)) }
    }

    fun save() {
        val current = draft.value
        if (current.submission.isSaving || current.currentPassword.isEmpty() || current.newPassword.isEmpty()) return
        draft.update { it.copy(submission = it.submission.started()) }
        scope.launch {
            val result = session.changePassword(current.currentPassword, current.newPassword)
            if (result is ApiResult.Success) haptics.play(Haptic.Success)
            draft.update {
                if (result is ApiResult.Success) PasswordDraft(isDone = true) else it.copy(submission = it.submission.after(result))
            }
        }
    }
}

private fun passwordState(draft: PasswordDraft, strings: Strings): ChangePasswordState {
    val submission = draft.submission
    return ChangePasswordState(
        currentPassword = draft.currentPassword,
        currentPasswordError = submission.errorFor(PasswordFields.CURRENT, strings),
        newPassword = draft.newPassword,
        newPasswordError = submission.errorFor(PasswordFields.NEW, strings),
        error = submission.otherError(FORM_FIELDS, strings),
        canSave = !submission.isSaving && draft.currentPassword.isNotEmpty() && draft.newPassword.isNotEmpty(),
        isDone = draft.isDone,
    )
}
