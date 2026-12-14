package io.github.mikhuov.expenses.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.AppCard
import io.github.mikhuov.expenses.design.DisplayText
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.LedgerRow
import io.github.mikhuov.expenses.design.MascotClearance
import io.github.mikhuov.expenses.design.NoteText
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.PillVariant
import io.github.mikhuov.expenses.design.ProgressBar
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.design.StepRow
import io.github.mikhuov.expenses.design.TitleText
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.design.TypeBarRow
import io.github.mikhuov.expenses.features.home.EntryRow
import io.github.mikhuov.expenses.features.home.HomeContent
import io.github.mikhuov.expenses.features.home.HomeModel
import io.github.mikhuov.expenses.features.home.SetupStep
import io.github.mikhuov.expenses.features.home.SetupStepKind
import io.github.mikhuov.expenses.t

@Composable
fun HomeScreen(
    model: HomeModel,
    onAddExpense: () -> Unit,
    onOpenExpense: (String) -> Unit,
    onOpenType: (String) -> Unit,
    onOpenStep: (SetupStepKind) -> Unit,
) {
    val state by model.state.collectAsState()
    val content = state.content

    ScreenColumn {
        when {
            content != null && content.setup.isNotEmpty() -> SetupBody(content.setup, onOpenStep)
            content != null -> HomeBody(content, onAddExpense, onOpenExpense, onOpenType)
            state.failed -> {
                ErrorNote(text = t(TranslationKey.ErrorUnavailable))
                PillButton(label = t(TranslationKey.CommonRetry), onClick = model::refresh)
            }
            else -> Eyebrow(text = t(TranslationKey.CommonLoading))
        }
    }
}

@Composable
private fun SetupBody(steps: List<SetupStep>, onOpenStep: (SetupStepKind) -> Unit) {
    DisplayText(text = t(TranslationKey.HomeWelcome))
    AppCard(modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Regular), background = Tokens.Colors.OrangeLight) {
        TitleText(text = t(TranslationKey.HomeSetupTitle))
        Spacer(modifier = Modifier.height(Tokens.Space.Xxs))
        NoteText(text = t(TranslationKey.HomeSetupBody))
    }
    Column {
        steps.forEach { step ->
            StepRow(number = step.number, label = step.label, isDone = step.isDone, onClick = { onOpenStep(step.kind) })
        }
    }
}

@Composable
private fun HomeBody(
    content: HomeContent,
    onAddExpense: () -> Unit,
    onOpenExpense: (String) -> Unit,
    onOpenType: (String) -> Unit,
) {
    val eyebrowKey = if (content.overspent) TranslationKey.HomeOverspentEyebrow else TranslationKey.HomeEyebrow
    val leftColor = if (content.overspent) Tokens.Colors.Danger else Tokens.Colors.Ink

    Eyebrow(text = t(eyebrowKey))
    DisplayText(text = content.left, color = leftColor)
    AppCard(modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Regular), background = Tokens.Colors.OrangeLight) {
        ProgressBar(share = content.spentShare)
        Spacer(modifier = Modifier.height(Tokens.Space.S))
        LedgerRow(label = t(TranslationKey.HomeSpent), amount = content.spent)
        LedgerRow(label = t(TranslationKey.HomeIncome), amount = content.income)
        Spacer(modifier = Modifier.height(Tokens.Space.S))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Eyebrow(text = t(TranslationKey.HomeDaysLeft, "count" to content.daysLeft.toString()))
            Eyebrow(text = t(TranslationKey.HomeDaily, "amount" to content.daily))
        }
    }
    content.notCounted?.let { NoteText(text = it) }
    Spacer(modifier = Modifier.height(Tokens.Space.Xxs))
    PillButton(
        label = t(TranslationKey.HomeAddExpense),
        onClick = onAddExpense,
        variant = PillVariant.Accent,
        modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Small),
    )

    Section(title = t(TranslationKey.HomeByType)) {
        content.types.forEach { type ->
            TypeBarRow(
                name = type.name,
                share = type.share,
                amount = type.amount,
                colour = type.colour,
                onClick = { onOpenType(type.typeId) },
            )
        }
        if (content.moreTypes > 0) {
            Eyebrow(
                text = t(TranslationKey.HomeMoreTypes, "count" to content.moreTypes.toString()),
                modifier = Modifier.padding(top = Tokens.Space.Xs),
            )
        }
    }
    EntrySection(title = t(TranslationKey.HomeComingUp), entries = content.upcoming)
    EntrySection(title = t(TranslationKey.HomeLatest), entries = content.latest, onOpen = onOpenExpense)
    MascotClearance()
}

@Composable
private fun EntrySection(title: String, entries: List<EntryRow>, onOpen: ((String) -> Unit)? = null) {
    if (entries.isEmpty()) return
    Section(title = title) {
        entries.forEach { entry ->
            val open = onOpen?.let { { it(entry.id) } }
            LedgerRow(label = entry.name, amount = entry.amount, detail = entry.date, tag = entry.tag, onClick = open)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = Tokens.Space.M)) {
        TitleText(text = title)
        Spacer(modifier = Modifier.height(Tokens.Space.Xs))
        content()
    }
}
