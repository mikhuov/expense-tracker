package io.github.mikhuov.expenses.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import io.github.mikhuov.expenses.core.mascot.MascotArt
import io.github.mikhuov.expenses.core.mascot.MascotFrame
import io.github.mikhuov.expenses.core.mascot.PathSegment
import io.github.mikhuov.expenses.core.mascot.SegmentKind

private const val TAIL_TIP_FRACTION = 0.7f
private const val BUBBLE_START_SCALE = 0.85f

private fun List<PathSegment>.toPath(scale: Float): Path {
    val path = Path()
    fun x(value: Float) = (value - MascotArt.VIEW_LEFT) * scale
    fun y(value: Float) = (value - MascotArt.VIEW_TOP) * scale
    forEach { segment ->
        when (segment.kind) {
            SegmentKind.Move -> path.moveTo(x(segment.x), y(segment.y))
            SegmentKind.Line -> path.lineTo(x(segment.x), y(segment.y))
            SegmentKind.Cubic -> path.cubicTo(
                x(segment.x1), y(segment.y1),
                x(segment.x2), y(segment.y2),
                x(segment.x), y(segment.y),
            )
            SegmentKind.Close -> path.close()
        }
    }
    return path
}

@Composable
fun Mascot(frame: MascotFrame, modifier: Modifier = Modifier) {
    val width = Tokens.Size.Mascot
    val height = width * (MascotArt.VIEW_HEIGHT / MascotArt.VIEW_WIDTH)
    Canvas(modifier = modifier.size(width = width, height = height)) {
        val scale = size.width / MascotArt.VIEW_WIDTH
        val eyeWhites = frame.eyeWhites.toPath(scale).apply { fillType = PathFillType.EvenOdd }
        drawPath(eyeWhites, Tokens.Colors.Paper)
        clipPath(frame.mouth.toPath(scale)) {
            drawPath(frame.toothWhites.toPath(scale), Tokens.Colors.Paper)
        }
        frame.strokes.forEach { stroke ->
            drawPath(
                path = stroke.path.toPath(scale),
                color = Tokens.Colors.Ink,
                style = Stroke(width = stroke.width * scale, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

private object BubbleShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val tail = with(density) { Tokens.Size.BubbleTail.toPx() }
        val radius = with(density) { Tokens.Radius.Card.toPx() }
        val bodyRight = size.width - tail
        val tailTop = (size.height - tail) / 2
        val body = Path().apply {
            addRoundRect(RoundRect(0f, 0f, bodyRight, size.height, CornerRadius(radius)))
        }
        val pointer = Path().apply {
            moveTo(bodyRight - radius, tailTop)
            lineTo(bodyRight, tailTop)
            lineTo(size.width, tailTop + tail * TAIL_TIP_FRACTION)
            lineTo(bodyRight, tailTop + tail)
            lineTo(bodyRight - radius, tailTop + tail)
            close()
        }
        return Outline.Generic(Path.combine(PathOperation.Union, body, pointer))
    }
}

private fun Modifier.hardShadow(shape: Shape, offset: Dp): Modifier = drawBehind {
    translate(left = offset.toPx(), top = offset.toPx()) {
        drawOutline(shape.createOutline(size, layoutDirection, this), Tokens.Colors.Ink)
    }
}

@Composable
fun SpeechBubble(text: String, shownCharacters: Int, modifier: Modifier = Modifier) {
    val shown = shownCharacters.coerceIn(0, text.length)
    val typed = buildAnnotatedString {
        append(text.take(shown))
        withStyle(SpanStyle(color = Color.Transparent)) { append(text.drop(shown)) }
    }
    BasicText(
        text = typed,
        style = TextStyles.Body,
        modifier = modifier
            .widthIn(max = Tokens.Size.Bubble + Tokens.Size.BubbleTail)
            .hardShadow(BubbleShape, Tokens.Shadow.Small)
            .background(Tokens.Colors.Paper, BubbleShape)
            .border(Tokens.Border.Regular, Tokens.Colors.Ink, BubbleShape)
            .padding(Tokens.Space.M)
            .padding(end = Tokens.Size.BubbleTail),
    )
}

@Composable
fun MascotOverlay(
    faceVisible: Boolean,
    bubbleVisible: Boolean,
    text: String,
    shownCharacters: Int,
    frame: MascotFrame,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fade = tween<Float>(Tokens.Motion.DurationMs)
    val bubbleOrigin = TransformOrigin(pivotFractionX = 1f, pivotFractionY = 0.5f)
    AnimatedVisibility(
        visible = faceVisible,
        enter = slideInVertically(tween(Tokens.Motion.SlideMs)) { it } + fadeIn(fade),
        exit = slideOutVertically(tween(Tokens.Motion.SlideMs)) { it } + fadeOut(fade),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap,
            ),
        ) {
            AnimatedVisibility(
                visible = bubbleVisible,
                enter = fadeIn(fade) + scaleIn(fade, initialScale = BUBBLE_START_SCALE, transformOrigin = bubbleOrigin),
                exit = fadeOut(fade) + scaleOut(fade, targetScale = BUBBLE_START_SCALE, transformOrigin = bubbleOrigin),
                modifier = Modifier.weight(1f, fill = false),
            ) {
                SpeechBubble(text = text, shownCharacters = shownCharacters)
            }
            Mascot(frame = frame)
        }
    }
}

@Composable
fun MascotClearance() {
    Spacer(modifier = Modifier.height(Tokens.Size.Mascot))
}
