package io.github.mikhuov.expenses.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.AppCard
import io.github.mikhuov.expenses.design.DisplayText
import io.github.mikhuov.expenses.design.DotLedgerRow
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.LedgerRow
import io.github.mikhuov.expenses.design.NoteText
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.design.TotalRow
import io.github.mikhuov.expenses.features.recurring.RecurringContent
import io.github.mikhuov.expenses.features.recurring.RecurringModel
import io.github.mikhuov.expenses.t

@Composable
fun RecurringScreen(model: RecurringModel, onOpenIncome: () -> Unit) {
    val state by model.state.collectAsState()

    ScreenColumn {
        DisplayText(text = t(TranslationKey.RecurringHeading))
        val content = state.content
        when {
            content != null -> RecurringBody(content, model, onOpenIncome)
            state.failed -> {
                ErrorNote(text = t(TranslationKey.ErrorUnavailable))
                PillButton(label = t(TranslationKey.CommonRetry), onClick = model::refresh)
            }
            else -> Eyebrow(text = t(TranslationKey.CommonLoading))
        }
    }
}

@Composable
private fun RecurringBody(content: RecurringContent, model: RecurringModel, onOpenIncome: () -> Unit) {
    val background = if (content.isOverspent) Tokens.Colors.DangerLight else Tokens.Colors.OrangeLight
    AppCard(modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Regular), background = background) {
        TotalRow(label = t(TranslationKey.RecurringFree), amount = content.free, isNegative = content.isOverspent, hasRule = false)
    }
    Eyebrow(text = t(TranslationKey.RecurringUsualIncome))
    LedgerRow(label = t(TranslationKey.RecurringMonthlyIncome), amount = content.income, onClick = onOpenIncome)
    Eyebrow(text = t(TranslationKey.RecurringMonthlyExpenses))
    if (content.items.isEmpty()) NoteText(text = t(TranslationKey.RecurringEmpty))
    content.items.forEach { item ->
        DotLedgerRow(
            label = item.name,
            amount = item.amount,
            colour = item.colour,
            detail = item.day,
            onClick = { model.open(item.id) },
        )
    }
    PillButton(label = t(TranslationKey.RecurringAdd), onClick = model::openNew)
}
