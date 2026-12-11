package io.github.mikhuov.expenses.features.offline

import io.github.mikhuov.expenses.core.expenses.Expense
import io.github.mikhuov.expenses.core.i18n.Strings
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.core.offline.PendingChange

internal data class ShownExpense(val expense: Expense, val change: PendingChange?)

internal fun List<Expense>.withPending(pending: List<PendingChange>, isShown: (day: String) -> Boolean): List<ShownExpense> {
    val byId = pending.associateBy { it.expenseId }
    val known = mapTo(HashSet()) { it.id }
    val waiting = pending
        .filter { it.expenseId !in known }
        .mapNotNull { change -> change.asExpense()?.let { ShownExpense(it, change) } }
    val saved = mapNotNull { expense ->
        val change = byId[expense.id] ?: return@mapNotNull ShownExpense(expense, null)
        change.asExpense(expense.isRecurring)?.let { ShownExpense(it, change) }
    }
    return (waiting + saved)
        .filter { isShown(it.expense.spentOn) }
        .sortedByDescending { it.expense.spentOn }
}

internal fun List<PendingChange>.touching(expenses: List<Expense>, isShown: (day: String) -> Boolean): List<PendingChange> {
    val known = expenses.mapTo(HashSet()) { it.id }
    return filter { change -> change.expenseId in known || change.input?.spentOn?.let(isShown) == true }
}

internal fun pendingTag(change: PendingChange?, strings: Strings): String? = when {
    change == null || change.sentAt != null -> null
    change.refusal != null -> strings.text(TranslationKey.OfflineCouldNotSave)
    else -> strings.text(TranslationKey.OfflineNotSynced)
}

internal fun notCountedNote(pending: List<PendingChange>, strings: Strings): String? = when (pending.size) {
    0 -> null
    1 -> strings.text(TranslationKey.OfflineNotCountedOne)
    else -> strings.text(TranslationKey.OfflineNotCountedMany, mapOf("count" to pending.size.toString()))
}

internal fun PendingChange.typeName(strings: Strings): String? =
    type?.let { if (it.isBuiltin) strings.text(TranslationKey.TypeOther) else it.name }
