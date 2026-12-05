package io.github.mikhuov.expenses.features

import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.session.FakeAuthProvider
import io.github.mikhuov.expenses.core.session.SessionManager
import io.github.mikhuov.expenses.core.session.SessionState
import io.github.mikhuov.expenses.features.signin.SignInModel
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

private const val SETTLE_MS = 5_000L

class SignInModelTest {
    @Test
    fun submitIsOffUntilTheEmailAndPasswordLookComplete() = runTest {
        val model = SignInModel(SessionManager(FakeAuthProvider(), backgroundScope), backgroundScope)
        assertFalse(model.state.value.canSubmit)
        model.onEmailChange("person@example.com")
        model.onPasswordChange("short")
        assertFalse(model.state.value.canSubmit)
        model.onPasswordChange("secret1")
        assertTrue(model.state.value.canSubmit)
    }

    @Test
    fun aRefusalShowsTheTranslatedReasonAndTypingClearsIt() = runTest {
        val session = SessionManager(FakeAuthProvider(), backgroundScope)
        val model = SignInModel(session, backgroundScope)
        model.onEmailChange("person@example.com")
        model.onPasswordChange(FakeAuthProvider.REFUSED_PASSWORD)
        model.submit()
        advanceTimeBy(SETTLE_MS)

        assertEquals(TranslationKey.ErrorInvalidCredentials, model.state.value.error)
        assertFalse(model.state.value.isSubmitting)
        model.onPasswordChange("secret1")
        assertEquals(null, model.state.value.error)
    }

    @Test
    fun aGoodSubmitSignsTheUserIn() = runTest {
        val session = SessionManager(FakeAuthProvider(), backgroundScope)
        val model = SignInModel(session, backgroundScope)
        model.onEmailChange("person@example.com")
        model.onPasswordChange("secret1")
        model.submit()
        advanceTimeBy(SETTLE_MS)

        assertIs<SessionState.SignedIn>(session.state.value)
    }
}
