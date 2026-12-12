package io.github.mikhuov.expenses.core

import io.github.mikhuov.expenses.core.config.SupabaseBackend
import io.github.mikhuov.expenses.core.expenses.ExpenseInput
import io.github.mikhuov.expenses.core.recurring.RecurringInput
import io.github.mikhuov.expenses.core.types.TypeInput
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val RPC_PATH = "/rest/v1/rpc/"

private data class Call(val function: String, val parameters: JsonObject)

private fun call(function: String, parameters: String = "{}") = Call(function, Json.parseToJsonElement(parameters).jsonObject)

private fun recordingInto(calls: MutableList<Call>): MockRequestHandler = { request ->
    val path = request.url.encodedPath
    if (path.startsWith(RPC_PATH)) {
        val parameters = Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
        calls += Call(path.removePrefix(RPC_PATH), parameters)
    }
    respond("null", HttpStatusCode.OK, jsonHeaders)
}

// Each call must name the database function's own parameters, or PostgREST cannot find the function.
@OptIn(ExperimentalCoroutinesApi::class)
class SupabaseApisTest {
    @AfterTest
    fun restoreMainDispatcher() = Dispatchers.resetMain()

    private fun callsMadeBy(use: suspend (SupabaseBackend) -> Unit): List<Call> {
        val calls = mutableListOf<Call>()
        runTest {
            parkMainDispatcher()
            withContext(Dispatchers.Default) { use(signedInBackend(recordingInto(calls))) }
        }
        return calls
    }

    @Test
    fun monthCallsNameTheirParameters() {
        val calls = callsMadeBy { backend ->
            backend.monthApi.month()
            backend.monthApi.month("2026-11-01")
        }

        assertEquals(listOf(call("get_month", """{"month":null}"""), call("get_month", """{"month":"2026-11-01"}""")), calls)
    }

    @Test
    fun expenseCallsNameTheirParameters() {
        val calls = callsMadeBy { backend ->
            backend.expensesApi.expense("e1")
            backend.expensesApi.add(ExpenseInput("e1", 846, "t1", "2026-12-03", "Lunch"))
            backend.expensesApi.update(ExpenseInput("e1", 846, "t1", "2026-12-03", null))
            backend.expensesApi.delete("e1")
        }

        val expected = listOf(
            call("get_expense", """{"expense_id":"e1"}"""),
            call("add_expense", """{"expense_id":"e1","amount_cents":846,"type_id":"t1","spent_on":"2026-12-03","note":"Lunch"}"""),
            call("update_expense", """{"expense_id":"e1","amount_cents":846,"type_id":"t1","spent_on":"2026-12-03","note":null}"""),
            call("delete_expense", """{"expense_id":"e1"}"""),
        )
        assertEquals(expected, calls)
    }

    @Test
    fun typeCallsNameTheirParameters() {
        val calls = callsMadeBy { backend ->
            backend.typesApi.types()
            backend.typesApi.create(TypeInput("Beer", "yellow", isIndulgence = true))
            backend.typesApi.update("t1", TypeInput("Food", "orange", isIndulgence = false))
            backend.typesApi.delete("t1")
        }

        val expected = listOf(
            call("get_types"),
            call("create_type", """{"name":"Beer","colour":"yellow","is_indulgence":true}"""),
            call("update_type", """{"type_id":"t1","name":"Food","colour":"orange","is_indulgence":false}"""),
            call("delete_type", """{"type_id":"t1"}"""),
        )
        assertEquals(expected, calls)
    }

    @Test
    fun incomeCallsNameTheirParameters() {
        val calls = callsMadeBy { backend ->
            backend.incomeApi.sources()
            backend.incomeApi.create("Salary", 290_000)
            backend.incomeApi.update("s1", "Salary", 300_000)
            backend.incomeApi.delete("s1")
            backend.incomeApi.setMonthAmount("s1", "2026-12-01", 45_000)
            backend.incomeApi.clearMonthAmount("s1", "2026-12-01")
        }

        val expected = listOf(
            call("get_income_sources"),
            call("create_income_source", """{"name":"Salary","usual_cents":290000}"""),
            call("update_income_source", """{"source_id":"s1","name":"Salary","usual_cents":300000}"""),
            call("delete_income_source", """{"source_id":"s1"}"""),
            call("set_month_income", """{"source_id":"s1","month":"2026-12-01","amount_cents":45000}"""),
            call("clear_month_income", """{"source_id":"s1","month":"2026-12-01"}"""),
        )
        assertEquals(expected, calls)
    }

    @Test
    fun recurringCallsNameTheirParameters() {
        val calls = callsMadeBy { backend ->
            backend.recurringApi.recurring()
            backend.recurringApi.create(RecurringInput("Rent", 95_000, "t1", 1, null, includeThisMonth = null))
            backend.recurringApi.update("r1", RecurringInput("Rent", 95_000, "t1", 2, "2027-06-01", includeThisMonth = true))
            backend.recurringApi.delete("r1")
        }

        val expected = listOf(
            call("get_recurring"),
            call(
                "create_recurring",
                """{"name":"Rent","amount_cents":95000,"type_id":"t1","day":1,"last_month":null,"include_this_month":null}""",
            ),
            call(
                "update_recurring",
                """{"recurring_id":"r1","name":"Rent","amount_cents":95000,"type_id":"t1","day":2,"last_month":"2027-06-01","include_this_month":true}""",
            ),
            call("delete_recurring", """{"recurring_id":"r1"}"""),
        )
        assertEquals(expected, calls)
    }

    @Test
    fun settingsCallsNameTheirParameters() {
        val calls = callsMadeBy { backend ->
            backend.settingsApi.settings()
            backend.settingsApi.setMonthStartDay(25)
            backend.settingsApi.setTimeZone("Europe/Helsinki")
        }

        val expected = listOf(
            call("get_settings"),
            call("set_month_start_day", """{"day":25}"""),
            call("set_time_zone", """{"time_zone":"Europe/Helsinki"}"""),
        )
        assertEquals(expected, calls)
    }
}
