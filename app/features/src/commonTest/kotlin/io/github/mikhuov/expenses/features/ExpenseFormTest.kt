package io.github.mikhuov.expenses.features

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.expenses.Expense
import io.github.mikhuov.expenses.core.expenses.ExpenseInput
import io.github.mikhuov.expenses.core.expenses.ExpensesApi
import io.github.mikhuov.expenses.core.format.MoneyFormatter
import io.github.mikhuov.expenses.core.i18n.AppLocale
import io.github.mikhuov.expenses.core.i18n.Translator
import io.github.mikhuov.expenses.core.income.FakeIncomeApi
import io.github.mikhuov.expenses.core.month.FakeMonthApi
import io.github.mikhuov.expenses.core.routing.Navigator
import io.github.mikhuov.expenses.core.routing.Route
import io.github.mikhuov.expenses.core.types.ExpenseType
import io.github.mikhuov.expenses.core.types.TypeInput
import io.github.mikhuov.expenses.core.types.TypesApi
import io.github.mikhuov.expenses.features.app.Changes
import io.github.mikhuov.expenses.features.app.Haptics
import io.github.mikhuov.expenses.features.expense.ExpenseFormModel
import io.github.mikhuov.expenses.features.expense.ExpenseForms
import io.github.mikhuov.expenses.features.month.MonthModel
import io.github.mikhuov.expenses.features.types.TypesModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

private const val FOOD_ID = "00000000-0000-0000-0000-0000000000f0"
private const val MOST_CENTS = 10_000_000L

private class OneType : TypesApi {
    override suspend fun types(): ApiResult<List<ExpenseType>> = ApiResult.Success(
        listOf(ExpenseType(FOOD_ID, "Food", "orange", isBuiltin = false, isIndulgence = false, expenseCount = 0)),
    )

    override suspend fun create(type: TypeInput): ApiResult<String> = error("not called")

    override suspend fun update(id: String, type: TypeInput): ApiResult<Unit> = error("not called")

    override suspend fun delete(id: String): ApiResult<Unit> = error("not called")
}

private class AnsweringExpenses(vararg answers: ApiResult<Unit>) : ExpensesApi {
    private val answers = answers.toMutableList()
    val added = mutableListOf<ExpenseInput>()

    override suspend fun expense(id: String): ApiResult<Expense> = error("not called")

    override suspend fun add(expense: ExpenseInput): ApiResult<Unit> {
        added += expense
        return answers.removeFirst()
    }

    override suspend fun update(expense: ExpenseInput): ApiResult<Unit> = error("not called")

    override suspend fun delete(id: String): ApiResult<Unit> = error("not called")
}

private class HeldExpenses : ExpensesApi {
    val answer = CompletableDeferred<ApiResult<Unit>>()

    override suspend fun expense(id: String): ApiResult<Expense> = error("not called")

    override suspend fun add(expense: ExpenseInput): ApiResult<Unit> = answer.await()

    override suspend fun update(expense: ExpenseInput): ApiResult<Unit> = error("not called")

    override suspend fun delete(id: String): ApiResult<Unit> = error("not called")
}

private class OpenForms(private val test: TestScope, expenses: ExpensesApi, today: () -> LocalDate = { LocalDate(2026, 12, 3) }) {
    val navigator = Navigator()
    val changes = Changes()
    val strings = Translator(AppLocale.En).strings
    private val types = TypesModel(OneType(), navigator, changes, Haptics(), strings, test.backgroundScope)
    val forms = ExpenseForms(expenses, OneType(), navigator, changes, Haptics(), types, strings, today, { null }, test.backgroundScope)

    fun openNew(): ExpenseFormModel {
        forms.openNew()
        return shown()
    }

    fun shown(): ExpenseFormModel {
        test.runCurrent()
        val route = navigator.state.value.current as Route.ExpenseForm
        val form = checkNotNull(forms.model(route.expenseId))
        test.backgroundScope.launch { form.state.collect {} }
        test.runCurrent()
        return form
    }
}

private fun TestScope.newForm(expenses: ExpensesApi, today: () -> LocalDate = { LocalDate(2026, 12, 3) }): ExpenseFormModel =
    OpenForms(this, expenses, today).openNew()

private fun ExpenseFormModel.fillIn(amount: String) {
    onAmountChange(amount)
    onTypeSelect(FOOD_ID)
}

class ExpenseFormTest {
    @Test
    fun anExpenseKeepsTheDateItsFormOpenedOnWhenSavedAfterMidnight() = runTest {
        var today = LocalDate(2026, 12, 3)
        val expenses = AnsweringExpenses(ApiResult.Success(Unit))
        val form = newForm(expenses, today = { today })

        today = LocalDate(2026, 12, 4)
        form.fillIn("12,50")
        form.save()
        runCurrent()

        assertEquals("2026-12-03", expenses.added.single().spentOn)
    }

    @Test
    fun anExpenseAddedFromTheCalendarIsSavedOnTheDayPickedThere() = runTest {
        val expenses = AnsweringExpenses(ApiResult.Success(Unit))
        val open = OpenForms(this, expenses)
        val month = MonthModel(
            FakeMonthApi(delayMs = 0), FakeIncomeApi(), open.navigator, open.changes, Haptics(), open.strings,
            MutableStateFlow(emptyList()), { LocalDate(2026, 12, 3) }, open.forms::openNew, backgroundScope,
        )
        runCurrent()

        month.showCalendar()
        month.selectDay("2026-11-30")
        month.addExpense()
        val form = open.shown()
        form.fillIn("12,50")
        form.save()
        runCurrent()

        assertEquals("2026-11-30", expenses.added.single().spentOn)
    }

    @Test
    fun theBackendsFieldErrorsAppearUnderTheirOwnFields() = runTest {
        val refusal = ApiResult.Refused(
            "invalid",
            listOf(
                FieldError("amount_cents", "too_large", mapOf("max_cents" to MOST_CENTS.toString())),
                FieldError("spent_on", "in_future"),
            ),
        )
        val form = newForm(AnsweringExpenses(refusal))

        form.fillIn("250000")
        form.save()
        runCurrent()

        val state = form.state.value
        assertTrue(state.amountError.orEmpty().contains(MoneyFormatter.format(MOST_CENTS)))
        assertTrue(!state.dateError.isNullOrEmpty())
        assertNull(state.typeError)
        assertNull(state.error)
    }

    @Test
    fun tryingAgainAfterALostAnswerSendsTheSameExpense() = runTest {
        val expenses = AnsweringExpenses(ApiResult.Unavailable, ApiResult.Success(Unit))
        val form = newForm(expenses)

        form.fillIn("8,46 + 1,35")
        form.save()
        runCurrent()
        form.save()
        runCurrent()

        assertEquals(2, expenses.added.size)
        assertEquals(expenses.added[0].id, expenses.added[1].id)
    }

    @Test
    fun leavingAFormWhileItSavesStillFinishesTheSave() = runTest {
        val expenses = HeldExpenses()
        val opened = OpenForms(this, expenses)
        var announced = 0
        backgroundScope.launch { opened.changes.happened.collect { announced++ } }
        val form = opened.openNew()

        form.fillIn("12,50")
        form.save()
        runCurrent()
        opened.navigator.back()
        opened.openNew()
        expenses.answer.complete(ApiResult.Success(Unit))
        runCurrent()

        assertEquals(1, announced)
    }
}
