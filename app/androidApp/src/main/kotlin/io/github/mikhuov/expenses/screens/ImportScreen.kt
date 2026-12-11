package io.github.mikhuov.expenses.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.AppCard
import io.github.mikhuov.expenses.design.BackButton
import io.github.mikhuov.expenses.design.BodyText
import io.github.mikhuov.expenses.design.CodeBlock
import io.github.mikhuov.expenses.design.DisplayText
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.LedgerRow
import io.github.mikhuov.expenses.design.NoteText
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.PillVariant
import io.github.mikhuov.expenses.design.ProblemRow
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.features.importing.ImportModel
import io.github.mikhuov.expenses.support.FilePicker
import io.github.mikhuov.expenses.t

@Composable
fun ImportScreen(model: ImportModel, onBack: () -> Unit) {
    val state by model.state.collectAsState()
    FilePicker(isOpen = state.isPickingFile, onChosen = model::fileChosen, onClosed = model::pickerClosed)

    ScreenColumn {
        BackButton(label = t(TranslationKey.CommonBack), onClick = onBack)
        DisplayText(text = state.title)
        if (state.isExplaining) {
            BodyText(text = t(TranslationKey.ImportIntro))
            CodeBlock(text = t(TranslationKey.ImportSample))
            NoteText(text = t(TranslationKey.ImportRules))
        }
        val summary = state.summary
        if (summary != null) {
            AppCard(isRaised = false) {
                LedgerRow(label = t(TranslationKey.ImportReady), amount = summary.ready)
                LedgerRow(label = t(TranslationKey.ImportDuplicates), amount = summary.duplicates)
                LedgerRow(label = t(TranslationKey.ImportUnreadable), amount = summary.unreadable)
            }
            if (summary.problems.isNotEmpty()) {
                Eyebrow(text = t(TranslationKey.ImportProblems))
                Column {
                    summary.problems.forEach { ProblemRow(title = it.title, message = it.message) }
                }
            }
            summary.moreProblems?.let { NoteText(text = it) }
        }
        state.done?.let { BodyText(text = it) }
        state.busy?.let { Eyebrow(text = it) }
        state.error?.let { ErrorNote(text = it) }
        if (state.canRetry) PillButton(label = t(TranslationKey.CommonRetry), onClick = model::retry)
        if (summary != null) {
            PillButton(
                label = summary.addLabel,
                onClick = model::add,
                variant = PillVariant.Accent,
                enabled = summary.canAdd,
                modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Small),
            )
        }
        if (state.canChoose) {
            PillButton(
                label = state.chooseLabel,
                onClick = model::chooseFile,
                variant = if (state.isChooseMain) PillVariant.Accent else PillVariant.Outline,
                modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Small),
            )
        }
    }
}
