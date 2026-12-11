package io.github.mikhuov.expenses.core.offline

import io.github.mikhuov.expenses.core.api.FieldError
import io.github.mikhuov.expenses.core.api.wireJson
import io.github.mikhuov.expenses.core.expenses.Expense
import io.github.mikhuov.expenses.core.expenses.ExpenseInput
import io.github.mikhuov.expenses.core.types.ExpenseType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

private const val QUEUE = "queue"
private const val UNREADABLE_QUEUE = "queue-unreadable"

enum class ChangeKind { Add, Update, Delete }

@Serializable
data class Refusal(val code: String, val errors: List<FieldError> = emptyList())

@Serializable
data class PendingType(val name: String, val colour: String, val isBuiltin: Boolean)

@Serializable
data class PendingChange(
    val expenseId: String,
    val kind: ChangeKind,
    val input: ExpenseInput? = null,
    val type: PendingType? = null,
    val refusal: Refusal? = null,
    val sentAt: Long? = null,
) {
    val isWaiting: Boolean get() = refusal == null && sentAt == null

    fun asExpense(isRecurring: Boolean = false): Expense? = input?.let {
        Expense(id = it.id, typeId = it.typeId, spentOn = it.spentOn, amountCents = it.amountCents, note = it.note, isRecurring = isRecurring)
    }
}

internal fun ExpenseType.forPending() = PendingType(name = name, colour = colour, isBuiltin = isBuiltin)

class ExpenseQueue internal constructor(private val files: UserFiles) {
    private val mutex = Mutex()
    private var isLoaded = false
    private val mutablePending = MutableStateFlow<List<PendingChange>>(emptyList())
    val pending: StateFlow<List<PendingChange>> = mutablePending.asStateFlow()

    suspend fun entry(expenseId: String): PendingChange? = current().firstOrNull { it.expenseId == expenseId }

    internal suspend fun all(): List<PendingChange> = current()

    internal suspend fun put(change: PendingChange): Boolean = changed { it.merged(change) }

    internal suspend fun restore(previous: PendingChange) {
        changed { list -> list.map { if (it.expenseId == previous.expenseId) previous else it } }
    }

    internal suspend fun forget(expenseId: String) {
        changed { list -> list.filterNot { it.expenseId == expenseId } }
    }

    internal suspend fun remove(change: PendingChange) {
        changed { list -> list.filterNot { it == change } }
    }

    internal suspend fun refuse(change: PendingChange, refusal: Refusal) {
        changed { list -> list.map { if (it == change) it.copy(refusal = refusal) else it } }
    }

    internal suspend fun markSent(change: PendingChange, at: Long) {
        changed { list -> list.map { if (it == change) it.copy(sentAt = at) else it } }
    }

    internal suspend fun forgetSentBefore(asked: Long, days: ClosedRange<String>) {
        changed { list ->
            list.filterNot { change ->
                change.sentAt != null && change.sentAt < asked && (change.input == null || change.input.spentOn in days)
            }
        }
    }

    private suspend fun current(): List<PendingChange> = mutex.withLock {
        loadOnce()
        mutablePending.value
    }

    private suspend fun changed(change: (List<PendingChange>) -> List<PendingChange>): Boolean = mutex.withLock {
        loadOnce()
        val after = change(mutablePending.value)
        if (after == mutablePending.value) return@withLock true
        if (!files.write(QUEUE, wireJson.encodeToString(ListSerializer(PendingChange.serializer()), after))) return@withLock false
        mutablePending.value = after
        true
    }

    private suspend fun loadOnce() {
        if (isLoaded) return
        val text = files.read(QUEUE)
        val loaded = text?.let(::decoded)
        if (text != null && loaded == null) files.write(UNREADABLE_QUEUE, text)
        mutablePending.value = loaded.orEmpty()
        isLoaded = true
    }

    private fun decoded(text: String): List<PendingChange>? = try {
        wireJson.decodeFromString(ListSerializer(PendingChange.serializer()), text)
    } catch (_: IllegalArgumentException) {
        null
    }
}

// A delete is always sent, even for an add that never got an answer: that add may have reached the database.
internal fun List<PendingChange>.merged(change: PendingChange): List<PendingChange> {
    val existing = firstOrNull { it.expenseId == change.expenseId } ?: return this + change
    val kind = when {
        existing.kind == ChangeKind.Delete || change.kind == ChangeKind.Delete -> ChangeKind.Delete
        existing.kind == ChangeKind.Add && existing.sentAt == null -> ChangeKind.Add
        else -> ChangeKind.Update
    }
    val combined = if (kind == ChangeKind.Delete) PendingChange(change.expenseId, kind) else change.copy(kind = kind, refusal = null, sentAt = null)
    return map { if (it.expenseId == change.expenseId) combined else it }
}
