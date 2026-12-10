package io.github.mikhuov.expenses.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput

private const val SCRIM_ALPHA = 0.4f
private const val SHEET_HEIGHT_FRACTION = 0.85f
private val SheetShape = RoundedCornerShape(topStart = Tokens.Radius.Card, topEnd = Tokens.Radius.Card)

@Composable
fun ScreenColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Tokens.Colors.Paper)
            .verticalScroll(rememberScrollState())
            .padding(Tokens.Space.L),
        verticalArrangement = Arrangement.spacedBy(Tokens.Space.M),
    ) {
        content()
        DockClearance()
    }
}

@Composable
private fun DockClearance() {
    Spacer(modifier = Modifier.height(Tokens.Size.Control + Tokens.Space.Xxl))
}

@Composable
fun <T : Any> BoxScope.SheetHost(sheet: T?, onDismiss: () -> Unit, content: @Composable (T) -> Unit) {
    var lastSheet by remember { mutableStateOf(sheet) }
    if (sheet != null) lastSheet = sheet
    val isOpen = sheet != null
    val fade = tween<Float>(Tokens.Motion.DurationMs)

    AnimatedVisibility(visible = isOpen, enter = fadeIn(fade), exit = fadeOut(fade)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Tokens.Colors.Ink.copy(alpha = SCRIM_ALPHA))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        )
    }
    AnimatedVisibility(
        visible = isOpen,
        enter = slideInVertically(tween(Tokens.Motion.SlideMs)) { it },
        exit = slideOutVertically(tween(Tokens.Motion.SlideMs)) { it },
        modifier = Modifier.align(Alignment.BottomCenter),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(SHEET_HEIGHT_FRACTION)
                .offset(y = Tokens.Border.Regular)
                .clip(SheetShape)
                .background(Tokens.Colors.Paper)
                .border(Tokens.Border.Regular, Tokens.Colors.Ink, SheetShape)
                .pointerInput(Unit) { detectTapGestures { } }
                .navigationBarsPadding(),
        ) {
            lastSheet?.let { content(it) }
        }
    }
}

@Composable
fun <T : Any> BoxScope.DialogHost(dialog: T?, onDismiss: () -> Unit, content: @Composable (T) -> Unit) {
    var lastDialog by remember { mutableStateOf(dialog) }
    if (dialog != null) lastDialog = dialog
    val fade = tween<Float>(Tokens.Motion.DurationMs)

    AnimatedVisibility(visible = dialog != null, enter = fadeIn(fade), exit = fadeOut(fade)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Tokens.Colors.Ink.copy(alpha = SCRIM_ALPHA))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .padding(horizontal = Tokens.Space.Xl),
            contentAlignment = Alignment.Center,
        ) {
            Box(modifier = Modifier.pointerInput(Unit) { detectTapGestures { } }) {
                lastDialog?.let { content(it) }
            }
        }
    }
}
