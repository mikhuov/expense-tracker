package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.expenses.Expense
import io.github.mikhuov.expenses.core.expenses.ExpenseInput
import io.github.mikhuov.expenses.core.expenses.ExpensesApi
import io.github.mikhuov.expenses.core.month.FakeMonthApi
import io.github.mikhuov.expenses.core.month.MonthApi
import io.github.mikhuov.expenses.core.month.MonthView
import io.github.mikhuov.expenses.core.offline.ChangeKind
import io.github.mikhuov.expenses.core.offline.LocalStore
import io.github.mikhuov.expenses.core.offline.Offline
import io.github.mikhuov.expenses.core.income.FakeIncomeApi
import io.github.mikhuov.expenses.core.recurring.FakeRecurringApi
import io.github.mikhuov.expenses.core.settings.FakeSettingsApi
import io.github.mikhuov.expenses.core.types.FakeTypesApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant

private class MemoryLocalStore : LocalStore {
    val files = mutableMapOf<String, String>()

    override suspend fun read(path: String): String? = files[path]

    override suspend fun write(path: String, text: String): Boolean {
        files[path] = text
        return true
    }

    override suspend fun list(folder: String): List<String> =
        files.keys.filter { it.startsWith("$folder/") }.map { it.removePrefix("$folder/") }

    override suspend fun delete(folder: String) {
        files.keys.removeAll { it.startsWith("$folder/") }
    }
}

private class ScriptedExpenses : ExpensesApi {
    var answer: (String, ExpenseInput?) -> ApiResult<Unit> = { _, _ -> ApiResult.Unavailable }
    var answerLater: CompletableDeferred<ApiResult<Unit>>? = null
    val sent = mutableListOf<Pair<String, ExpenseInput?>>()

    override suspend fun expense(id: String): ApiResult<Expense> = ApiResult.Unavailable

    override suspend fun add(expense: ExpenseInput) = send("add", expense)

    override suspend fun update(expense: ExpenseInput) = send("update", expense)

    override suspend fun delete(id: String) = send("delete", ExpenseInput(id, 0, "", "", null))

    private suspend fun send(function: String, input: ExpenseInput): ApiResult<Unit> {
        sent += function to input
        return answerLater?.await() ?: answer(function, input)
    }
}

private class SwitchableMonth : MonthApi {
    var isReachable = true

    override suspend fun month(month: String?): ApiResult<MonthView> =
        if (isReachable) FakeMonthApi(delayMs = 0).month(month) else ApiResult.Unavailable
}

private fun input(id: String, amountCents: Long, spentOn: String = "2026-12-10") =
    ExpenseInput(id = id, amountCents = amountCents, typeId = "type-1", spentOn = spentOn, note = null)

private fun offline(expenses: ExpensesApi, month: MonthApi = SwitchableMonth(), now: () -> Instant = { Instant.fromEpochMilliseconds(0) }) =
    Offline(
        store = MemoryLocalStore(),
        userId = "user-1",
        month = month,
        expenses = expenses,
        types = FakeTypesApi(delayMs = 0),
        income = FakeIncomeApi(),
        recurring = FakeRecurringApi(delayMs = 0),
        settings = FakeSettingsApi(),
        clock = now,
    )

class OfflineTest {
    @Test
    fun anEditToAWaitingAddIsSentAsAnAddWithTheNewValues() = runTest {
        val expenses = ScriptedExpenses()
        val offline = offline(expenses)
        offline.expensesApi.add(input("a", 700))
        offline.expensesApi.update(input("a", 900))

        expenses.answer = { _, _ -> ApiResult.Success(Unit) }
        offline.sync.syncAll()

        assertEquals("add" to input("a", 900), expenses.sent.last())
        assertTrue(offline.queue.pending.value.none { it.isWaiting })
    }

    @Test
    fun aDeleteAfterAnAddThatGotNoAnswerIsStillSent() = runTest {
        val expenses = ScriptedExpenses()
        val offline = offline(expenses)
        offline.expensesApi.add(input("a", 700))
        offline.expensesApi.delete("a")

        assertEquals(ChangeKind.Delete, offline.queue.pending.value.single().kind)
        expenses.answer = { _, _ -> ApiResult.Success(Unit) }
        offline.sync.syncAll()

        assertEquals("delete", expenses.sent.last().first)
        assertTrue(offline.queue.pending.value.none { it.isWaiting })
    }

    @Test
    fun syncKeepsARefusedChangeAndStopsWhenTheServerCannotBeReached() = runTest {
        val expenses = ScriptedExpenses()
        val offline = offline(expenses)
        offline.expensesApi.add(input("refused", 700, spentOn = "2026-12-10"))
        offline.expensesApi.add(input("sent", 800, spentOn = "2026-12-09"))
        offline.expensesApi.add(input("unreached", 900))
        offline.expensesApi.add(input("never-tried", 1000))
        expenses.sent.clear()

        expenses.answer = { _, sent ->
            when (sent?.id) {
                "refused" -> ApiResult.Refused("invalid", listOf(FieldError("type_id", "not_found")))
                "sent" -> ApiResult.Success(Unit)
                else -> ApiResult.Unavailable
            }
        }
        offline.sync.syncAll()

        assertEquals(listOf("refused", "sent", "unreached"), expenses.sent.map { it.second?.id })
        assertEquals("2026-12-09", expenses.sent[1].second?.spentOn)
        val waiting = offline.queue.pending.value.filter { it.sentAt == null }
        assertEquals(listOf("refused", "unreached", "never-tried"), waiting.map { it.expenseId })
        assertEquals("not_found", waiting.first().refusal?.errors?.single()?.code)
    }

    @Test
    fun anEditMadeWhileTheOldValuesAreBeingSentIsStillSent() = runTest {
        val expenses = ScriptedExpenses()
        val offline = offline(expenses)
        offline.expensesApi.add(input("a", 700))
        val answer = CompletableDeferred<ApiResult<Unit>>()
        expenses.answerLater = answer

        val sync = launch { offline.sync.syncAll() }
        runCurrent()
        val edit = launch { offline.expensesApi.update(input("a", 900)) }
        runCurrent()
        answer.complete(ApiResult.Success(Unit))
        expenses.answerLater = null
        expenses.answer = { _, _ -> ApiResult.Success(Unit) }
        sync.join()
        edit.join()

        assertEquals(listOf(700L, 700L, 900L), expenses.sent.map { it.second?.amountCents })
    }

    @Test
    fun anUnreachableServerShowsTheLastAnswerAndItsTime() = runTest {
        val month = SwitchableMonth()
        var now = Instant.fromEpochMilliseconds(1_000)
        val offline = offline(ScriptedExpenses(), month) { now }
        val online = offline.monthApi.month(null) as ApiResult.Success

        month.isReachable = false
        now = Instant.fromEpochMilliseconds(9_000)
        val shown = offline.monthApi.month(null)

        assertEquals(online, shown)
        val connection = offline.connection.state.value
        assertTrue(connection.isOffline)
        assertEquals(Instant.fromEpochMilliseconds(1_000), assertNotNull(connection.dataFrom))
    }
}
