package io.github.mikhuov.expenses.design

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = TextStyles.Eyebrow.color) {
    BasicText(text = text.uppercase(), modifier = modifier, style = TextStyles.Eyebrow.copy(color = color))
}

@Composable
fun DisplayText(text: String, modifier: Modifier = Modifier, color: Color = TextStyles.Display.color) {
    BasicText(text = text, modifier = modifier, style = TextStyles.Display.copy(color = color))
}

@Composable
fun TitleText(text: String, modifier: Modifier = Modifier) {
    BasicText(text = text, modifier = modifier, style = TextStyles.Title)
}

@Composable
fun BodyText(text: String, modifier: Modifier = Modifier) {
    BasicText(text = text, modifier = modifier, style = TextStyles.Body)
}

@Composable
fun NoteText(text: String, modifier: Modifier = Modifier) {
    BasicText(text = text, modifier = modifier, style = TextStyles.Small)
}
