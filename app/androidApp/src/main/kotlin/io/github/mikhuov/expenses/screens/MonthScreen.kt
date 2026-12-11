package io.github.mikhuov.expenses.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.AppCard
import io.github.mikhuov.expenses.design.BodyText
import io.github.mikhuov.expenses.design.BreakdownRow
import io.github.mikhuov.expenses.design.CalendarGrid
import io.github.mikhuov.expenses.design.DotLedgerRow
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.ExpandableLedgerRow
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.Fab
import io.github.mikhuov.expenses.design.FilterChips
import io.github.mikhuov.expenses.design.LedgerRow
import io.github.mikhuov.expenses.design.MonthHeader
import io.github.mikhuov.expenses.design.NoteText
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.PillVariant
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.design.SegmentedControl
import io.github.mikhuov.expenses.design.TitleText
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.design.TotalRow
import io.github.mikhuov.expenses.features.month.DayGroup
import io.github.mikhuov.expenses.features.month.MonthContent
import io.github.mikhuov.expenses.features.month.MonthLayout
import io.github.mikhuov.expenses.features.month.MonthModel
import io.github.mikhuov.expenses.features.month.MonthSummary
import io.github.mikhuov.expenses.t

@Composable
fun MonthScreen(model: MonthModel, onAddExpense: () -> Unit, onOpenExpense: (String) -> Unit, onSetIncome: () -> Unit) {
    val state by model.state.collectAsState()

    Box(modifier = Modifier.fillMaxSize()) {
        ScreenColumn {
            val title = state.title
            if (title != null) {
                MonthHeader(
                    title = title,
                    caption = state.content?.range,
                    onPrevious = model::showPreviousMonth,
                    onNext = model::showNextMonth,
                )
            }
            val content = state.content
            when {
                content != null -> MonthBody(content, model, onOpenExpense, onSetIncome)
                state.failed -> {
                    ErrorNote(text = t(TranslationKey.ErrorUnavailable))
                    PillButton(label = t(TranslationKey.CommonRetry), onClick = model::refresh)
                }
                else -> Eyebrow(text = t(TranslationKey.CommonLoading))
            }
            Spacer(modifier = Modifier.height(Tokens.Size.Control))
        }
        Fab(label = t(TranslationKey.MonthAddExpense), onClick = onAddExpense, modifier = Modifier.align(Alignment.BottomEnd))
    }
}

@Composable
private fun MonthBody(content: MonthContent, model: MonthModel, onOpenExpense: (String) -> Unit, onSetIncome: () -> Unit) {
    if (content.isEmpty) {
        AppCard(modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Regular)) {
            TitleText(text = t(TranslationKey.MonthEmptyTitle))
            Spacer(modifier = Modifier.height(Tokens.Space.Xs))
            BodyText(text = t(TranslationKey.MonthEmptyBody))
            Spacer(modifier = Modifier.height(Tokens.Space.M))
            PillButton(label = t(TranslationKey.MonthSetIncome), onClick = onSetIncome, variant = PillVariant.Solid)
        }
        return
    }
    SummaryCard(content.summary, isCompact = content.layout == MonthLayout.Calendar, model = model)
    content.summary.notCounted?.let { NoteText(text = it) }
    SegmentedControl(
        options = listOf(t(TranslationKey.MonthList), t(TranslationKey.MonthCalendar)),
        selectedIndex = if (content.layout == MonthLayout.List) 0 else 1,
        onSelect = { index -> if (index == 0) model.showList() else model.showCalendar() },
    )
    when (content.layout) {
        MonthLayout.List -> {
            if (content.filters.isNotEmpty()) FilterChips(chips = content.filters, onSelect = model::filter)
            content.groups.forEach { group -> DayEntries(group, onOpenExpense) }
        }
        MonthLayout.Calendar -> {
            CalendarGrid(weekdays = content.weekdays, weeks = content.weeks, onSelect = model::selectDay)
            content.selectedDay?.let { group -> DayEntries(group, onOpenExpense) }
        }
    }
}

@Composable
private fun SummaryCard(summary: MonthSummary, isCompact: Boolean, model: MonthModel) {
    val background = if (summary.isOverspent) Tokens.Colors.DangerLight else Tokens.Colors.OrangeLight
    val leftLabel = t(if (summary.isOverspent) TranslationKey.MonthOverspent else TranslationKey.MonthLeft)
    AppCard(modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Regular), background = background) {
        if (isCompact) {
            TotalRow(label = leftLabel, amount = summary.left, isNegative = summary.isOverspent, hasRule = false)
            return@AppCard
        }
        ExpandableLedgerRow(
            label = t(TranslationKey.MonthIncome),
            amount = summary.income,
            isOpen = summary.isIncomeOpen,
            onToggle = model::toggleIncome,
        )
        if (summary.isIncomeOpen) {
            summary.incomeLines.forEach { line ->
                BreakdownRow(label = line.name, amount = line.amount, onClick = { model.openIncome(line.sourceId) })
            }
        }
        ExpandableLedgerRow(
            label = t(TranslationKey.MonthRecurring),
            amount = summary.recurring,
            isOpen = summary.isRecurringOpen,
            onToggle = model::toggleRecurring,
        )
        if (summary.isRecurringOpen) {
            summary.recurringLines.forEach { line ->
                BreakdownRow(label = line.name, amount = line.amount, detail = line.detail, isDue = line.isDue)
            }
        }
        LedgerRow(label = t(TranslationKey.MonthOther), amount = summary.other)
        TotalRow(label = leftLabel, amount = summary.left, isNegative = summary.isOverspent)
    }
}

@Composable
private fun DayEntries(group: DayGroup, onOpenExpense: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Eyebrow(text = group.title)
        group.entries.forEach { entry ->
            DotLedgerRow(
                label = entry.name,
                amount = entry.amount,
                colour = entry.colour,
                tag = entry.tag,
                onClick = if (entry.isExpense) { { onOpenExpense(entry.id) } } else null,
            )
        }
    }
}
