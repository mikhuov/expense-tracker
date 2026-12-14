package io.github.mikhuov.expenses.features

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.i18n.Translator
import io.github.mikhuov.expenses.core.recurring.FakeRecurringApi
import io.github.mikhuov.expenses.core.recurring.RecurringApi
import io.github.mikhuov.expenses.core.recurring.RecurringInput
import io.github.mikhuov.expenses.core.recurring.RecurringOverview
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.core.types.FakeTypesApi
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptics
import io.github.mikhuov.expenses.features.recurring.RecurringModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

private class AsksAboutPassedDays : RecurringApi {
    val sent = mutableListOf<RecurringInput>()

    override suspend fun recurring(): ApiResult<RecurringOverview> = ApiResult.Success(FakeRecurringApi.SEEDED_RECURRING)

    override suspend fun create(item: RecurringInput): ApiResult<String> {
        sent += item
        if (item.includeThisMonth != null) return ApiResult.Success("new-id")
        return ApiResult.Refused(
            "invalid",
            listOf(FieldError("day", "already_due", mapOf("due_on" to "2026-12-01", "month" to "2026-12-01"))),
        )
    }

    override suspend fun update(id: String, item: RecurringInput): ApiResult<Unit> = ApiResult.Success(Unit)

    override suspend fun delete(id: String): ApiResult<Unit> = ApiResult.Success(Unit)
}

class RecurringFormModelTest {
    @Test
    fun aDayThatHasPassedIsAskedAboutAndTheAnswerIsSentBack() = runTest {
        val api = AsksAboutPassedDays()
        val navigator = Navigator()
        val recurring = RecurringModel(
            api, FakeTypesApi(delayMs = 0), navigator, Changes(), Haptics(), Translator(AppLocale.En).strings, { LocalDate(2026, 12, 3) }, backgroundScope,
        )
        recurring.openNew()
        val route = navigator.state.value.current as Route.RecurringForm
        val form = checkNotNull(recurring.form(route.formId))
        backgroundScope.launch { form.state.collect {} }
        runCurrent()
        form.onNameChange("Gym")
        form.onAmountChange("90")
        form.onTypeSelect(FakeTypesApi.SEEDED_TYPES.first().typeId)
        form.pickDay(1)

        form.save()
        runCurrent()

        val question = checkNotNull(form.state.value.question)
        assertEquals(Route.RecurringAlreadyDue(route.formId), navigator.state.value.dialog)
        assertContains(question.title, "December")
        assertContains(question.body, "1st")

        form.includeThisMonth()
        runCurrent()

        assertEquals(listOf(null, true), api.sent.map { it.includeThisMonth })
    }
}
