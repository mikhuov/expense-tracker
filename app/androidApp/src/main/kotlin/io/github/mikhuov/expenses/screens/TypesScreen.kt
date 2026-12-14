package io.github.mikhuov.expenses.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.mikhuov.expenses.core.i18n.generated.TranslationKey
import io.github.mikhuov.expenses.design.BackButton
import io.github.mikhuov.expenses.design.DisplayText
import io.github.mikhuov.expenses.design.ErrorNote
import io.github.mikhuov.expenses.design.Eyebrow
import io.github.mikhuov.expenses.design.ListRow
import io.github.mikhuov.expenses.design.PillButton
import io.github.mikhuov.expenses.design.ScreenColumn
import io.github.mikhuov.expenses.features.types.TypesModel
import io.github.mikhuov.expenses.t

@Composable
fun TypesScreen(model: TypesModel, onBack: () -> Unit) {
    val state by model.state.collectAsState()

    ScreenColumn {
        BackButton(label = t(TranslationKey.CommonBack), onClick = onBack)
        DisplayText(text = t(TranslationKey.TypesTitle))
        when {
            state.rows.isNotEmpty() -> {
                state.rows.forEach { row ->
                    ListRow(
                        label = row.name,
                        value = row.count,
                        colour = row.colour,
                        tag = if (row.isBuiltin) t(TranslationKey.TypesBuiltIn) else null,
                        onClick = if (row.isBuiltin) null else ({ model.open(row.typeId) }),
                    )
                }
                PillButton(label = t(TranslationKey.TypesAdd), onClick = model::openNew)
            }
            state.failed -> {
                ErrorNote(text = t(TranslationKey.ErrorUnavailable))
                PillButton(label = t(TranslationKey.CommonRetry), onClick = model::refresh)
            }
            else -> Eyebrow(text = t(TranslationKey.CommonLoading))
        }
    }
}
