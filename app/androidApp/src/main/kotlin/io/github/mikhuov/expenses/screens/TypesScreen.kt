package io.github.mikhuov.expenses.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.BackButton
import io.github.mikhuov.expenses.design.DisplayText
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.NoteText
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.PillVariant
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.design.Tokens
import io.github.mikhuov.expenses.design.TypeRow
import io.github.mikhuov.expenses.features.types.TypesModel
import io.github.mikhuov.expenses.t

@Composable
fun TypesScreen(model: TypesModel, onBack: () -> Unit) {
    val state by model.state.collectAsState()

    ScreenColumn {
        BackButton(label = t(TranslationKey.CommonBack), onClick = onBack)
        DisplayText(text = t(TranslationKey.TypesTitle))
        NoteText(text = t(TranslationKey.TypesNote))
        when {
            state.rows.isNotEmpty() -> {
                PillButton(
                    label = t(TranslationKey.TypesAdd),
                    onClick = model::openNew,
                    variant = PillVariant.Accent,
                    modifier = Modifier.fillMaxWidth().padding(end = Tokens.Shadow.Small),
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    state.rows.forEach { row ->
                        TypeRow(
                            name = row.name,
                            detail = row.detail,
                            colour = row.colour,
                            onClick = if (row.isBuiltin) null else ({ model.open(row.typeId) }),
                        )
                    }
                }
            }
            state.failed -> {
                ErrorNote(text = t(TranslationKey.ErrorUnavailable))
                PillButton(label = t(TranslationKey.CommonRetry), onClick = model::refresh)
            }
            else -> Eyebrow(text = t(TranslationKey.CommonLoading))
        }
    }
}
