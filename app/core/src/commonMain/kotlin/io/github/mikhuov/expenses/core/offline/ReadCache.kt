package io.github.mikhuov.expenses.core.offline

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.wireJson
import io.github.mikhuov.expenses.core.expenses.Expense
import io.github.mikhuov.expenses.core.month.MonthView
import io.github.mikhuov.expenses.core.types.ExpenseType
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlin.time.Instant

private const val MONTH_PREFIX = "month-"
private const val TYPES = "types"

@Serializable
internal data class Saved<T>(val savedAt: Long, val value: T)

internal class ReadCache(
    private val files: UserFiles,
    private val connection: Connection,
    private val queue: ExpenseQueue,
    private val clock: () -> Instant,
) {
    suspend fun <T> read(name: String, serializer: KSerializer<T>, fetch: suspend () -> ApiResult<T>): ApiResult<T> {
        val result = fetch()
        when (result) {
            is ApiResult.Success -> {
                connection.reached()
                files.write(name, wireJson.encodeToString(Saved.serializer(serializer), Saved(clock().toEpochMilliseconds(), result.value)))
            }
            is ApiResult.Refused -> connection.reached()
            ApiResult.Unavailable -> {
                connection.lost()
                val saved = load(name, serializer) ?: return result
                connection.showing(Instant.fromEpochMilliseconds(saved.savedAt))
                return ApiResult.Success(saved.value)
            }
        }
        return result
    }

    suspend fun month(month: String?, fetch: suspend () -> ApiResult<MonthView>): ApiResult<MonthView> {
        val asked = clock().toEpochMilliseconds()
        var fresh: MonthView? = null
        val result = read("$MONTH_PREFIX${month ?: "current"}", MonthView.serializer()) {
            fetch().also { if (it is ApiResult.Success) fresh = it.value }
        }
        fresh?.let { view -> queue.forgetSentBefore(asked, view.firstDay..view.lastDay) }
        return result
    }

    suspend fun types(fetch: suspend () -> ApiResult<List<ExpenseType>>): ApiResult<List<ExpenseType>> =
        read(TYPES, ListSerializer(ExpenseType.serializer()), fetch)

    suspend fun savedType(typeId: String): ExpenseType? =
        load(TYPES, ListSerializer(ExpenseType.serializer()))?.value?.firstOrNull { it.typeId == typeId }

    suspend fun savedExpense(id: String): Expense? = files.names()
        .filter { it.startsWith(MONTH_PREFIX) }
        .firstNotNullOfOrNull { name -> load(name, MonthView.serializer())?.value?.expenses?.firstOrNull { it.id == id } }

    private suspend fun <T> load(name: String, serializer: KSerializer<T>): Saved<T>? {
        val text = files.read(name) ?: return null
        return try {
            wireJson.decodeFromString(Saved.serializer(serializer), text)
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
