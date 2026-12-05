package io.github.mikhuov.expenses.design

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em

object TextStyles {
    private val Base = TextStyle(color = Tokens.Colors.Ink, fontFamily = FontFamily.SansSerif)

    val Display = Base.copy(
        fontSize = Tokens.FontSize.Display,
        fontWeight = FontWeight.Black,
        letterSpacing = (-0.04).em,
        lineHeight = 1.05.em,
    )
    val Title = Base.copy(fontSize = Tokens.FontSize.Title, fontWeight = FontWeight.Black, letterSpacing = (-0.03).em)
    val Body = Base.copy(fontSize = Tokens.FontSize.Body)
    val BodyStrong = Body.copy(fontWeight = FontWeight.Bold)
    val Small = Base.copy(fontSize = Tokens.FontSize.Small, color = Tokens.Colors.Muted)
    val Amount = Base.copy(fontSize = Tokens.FontSize.Small, fontFamily = FontFamily.Monospace)
    val Eyebrow = Base.copy(
        fontSize = Tokens.FontSize.Eyebrow,
        fontFamily = FontFamily.Monospace,
        letterSpacing = 0.1.em,
        color = Tokens.Colors.Muted,
    )
}

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = Tokens.Colors.Muted) {
    BasicText(text = text.uppercase(), modifier = modifier, style = TextStyles.Eyebrow.copy(color = color))
}

@Composable
fun DisplayText(text: String, modifier: Modifier = Modifier, color: Color = Tokens.Colors.Ink) {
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
