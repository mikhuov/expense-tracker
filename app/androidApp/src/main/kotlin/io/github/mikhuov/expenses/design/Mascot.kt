package io.github.mikhuov.expenses.design

import android.graphics.BlurMaskFilter
import android.os.Build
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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
// Android's blur filter takes a radius and turns it into sigma = radius * 0.57735 + 0.5.
private const val SIGMA_PER_RADIUS = 0.57735f
private const val SIGMA_OFFSET = 0.5f

private fun List<PathSegment>.toPath(fillType: PathFillType = PathFillType.NonZero): Path {
    val path = Path()
    path.fillType = fillType
    forEach { segment ->
        when (segment.kind) {
            SegmentKind.Move -> path.moveTo(segment.x, segment.y)
            SegmentKind.Line -> path.lineTo(segment.x, segment.y)
            SegmentKind.Cubic -> path.cubicTo(segment.x1, segment.y1, segment.x2, segment.y2, segment.x, segment.y)
            SegmentKind.Close -> path.close()
        }
    }
    return path
}

private val fogPath = MascotArt.fog.toPath()
private val markerPath = MascotArt.marker.toPath()
private val streakPath = MascotArt.streaks.toPath()

private fun blurRadius(sigma: Float) = (sigma - SIGMA_OFFSET) / SIGMA_PER_RADIUS

private fun blurredPaint(color: Color, opacity: Float, sigma: Float) = android.graphics.Paint().apply {
    isAntiAlias = true
    this.color = color.copy(alpha = opacity).toArgb()
    maskFilter = BlurMaskFilter(blurRadius(sigma), BlurMaskFilter.Blur.NORMAL)
}

private val fogPaint by lazy { blurredPaint(Tokens.Colors.MascotFog, MascotArt.FOG_OPACITY, MascotArt.FOG_BLUR) }
private val fogTrailPaint by lazy {
    blurredPaint(Tokens.Colors.MascotFogTrail, MascotArt.FOG_TRAIL_OPACITY, MascotArt.FOG_TRAIL_BLUR).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = MascotArt.FOG_TRAIL_WIDTH
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
    }
}
private val viewBounds = Rect(
    left = MascotArt.VIEW_LEFT,
    top = MascotArt.VIEW_TOP,
    right = MascotArt.VIEW_LEFT + MascotArt.VIEW_WIDTH,
    bottom = MascotArt.VIEW_TOP + MascotArt.VIEW_HEIGHT,
)
private val markerLayerPaint = Paint()

private fun DrawScope.inMarkerSpace(draw: DrawScope.() -> Unit) = withTransform({
    translate(top = MascotArt.MARKER_OFFSET_Y)
    scale(scaleX = 1f, scaleY = MascotArt.MARKER_SCALE_Y, pivot = Offset.Zero)
}, draw)

// The blur filter needs hardware support from API 28; older phones get the face without fog.
private fun DrawScope.drawFog() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
    drawIntoCanvas { canvas -> canvas.nativeCanvas.drawPath(fogPath.asAndroidPath(), fogPaint) }
    inMarkerSpace { drawIntoCanvas { canvas -> canvas.nativeCanvas.drawPath(markerPath.asAndroidPath(), fogTrailPaint) } }
}

// The marker gets its own layer so the pupils can be cut out of it, leaving the fog behind them.
private fun DrawScope.drawMarker(pupils: Path) {
    drawIntoCanvas { canvas -> canvas.saveLayer(viewBounds, markerLayerPaint) }
    inMarkerSpace {
        drawPath(markerPath, Tokens.Colors.Ink, style = Stroke(MascotArt.MARKER_WIDTH, cap = StrokeCap.Butt, join = StrokeJoin.Bevel))
        drawPath(streakPath, Tokens.Colors.Paper, alpha = MascotArt.STREAK_OPACITY, style = Stroke(MascotArt.STREAK_WIDTH))
    }
    drawPath(pupils, Tokens.Colors.Ink, blendMode = BlendMode.Clear)
    drawIntoCanvas { canvas -> canvas.restore() }
}

private fun DrawScope.drawInsideMouth(frame: MascotFrame, mouth: Path) {
    drawPath(mouth, Tokens.Colors.MascotLining)
    clipPath(mouth) {
        val uvula = frame.uvula.toPath()
        drawPath(frame.throat.toPath(), Tokens.Colors.MascotThroat)
        drawPath(uvula, Tokens.Colors.MascotUvula)
        drawPath(uvula, Tokens.Colors.MascotUvulaEdge, style = Stroke(MascotArt.UVULA_EDGE_WIDTH))
        drawPath(frame.toothWhites.toPath(), Tokens.Colors.Paper)
    }
}

// The eye and cheek lines get a thin white halo all round and the mouth rim only outside the mouth,
// so the lines stay readable on the black marker.
private fun DrawScope.drawInk(frame: MascotFrame, mouth: Path) {
    val halo = Stroke(MascotArt.HALO_WIDTH)
    val eyeInk = frame.eyeInk.toPath(PathFillType.EvenOdd)
    val mouthInk = frame.mouthInk.toPath(PathFillType.EvenOdd)
    val cheekInk = frame.cheekInk.toPath(PathFillType.EvenOdd)
    drawPath(eyeInk, Tokens.Colors.Paper, style = halo)
    drawPath(eyeInk, Tokens.Colors.Ink)
    clipPath(mouth, clipOp = ClipOp.Difference) {
        drawPath(mouthInk, Tokens.Colors.Paper)
        drawPath(mouthInk, Tokens.Colors.Paper, style = halo)
    }
    drawPath(mouthInk, Tokens.Colors.Ink)
    drawPath(frame.pupilInk.toPath(PathFillType.EvenOdd), Tokens.Colors.Ink)
    drawPath(frame.teethInk.toPath(PathFillType.EvenOdd), Tokens.Colors.Ink)
    drawPath(cheekInk, Tokens.Colors.Paper, style = Stroke(MascotArt.CHEEK_HALO_WIDTH))
    drawPath(cheekInk, Tokens.Colors.Ink)
}

@Composable
fun Mascot(frame: MascotFrame, modifier: Modifier = Modifier) {
    val width = Tokens.Size.Mascot * (MascotArt.VIEW_WIDTH / MascotArt.BODY_WIDTH)
    val height = width * (MascotArt.VIEW_HEIGHT / MascotArt.VIEW_WIDTH)
    Canvas(modifier = modifier.size(width = width, height = height)) {
        val scale = size.width / MascotArt.VIEW_WIDTH
        withTransform({
            scale(scale, scale, pivot = Offset.Zero)
            translate(-MascotArt.VIEW_LEFT, -MascotArt.VIEW_TOP)
        }) {
            val mouth = frame.mouth.toPath()
            drawFog()
            drawMarker(frame.pupils.toPath())
            drawPath(frame.eyeWhites.toPath(PathFillType.EvenOdd), Tokens.Colors.Paper)
            drawInsideMouth(frame, mouth)
            drawInk(frame, mouth)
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
            .fillMaxWidth()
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
    val press = rememberPressState(haptic = false)
    AnimatedVisibility(
        visible = faceVisible,
        enter = slideInVertically(tween(Tokens.Motion.SlideMs)) { it } + fadeIn(fade),
        exit = slideOutVertically(tween(Tokens.Motion.SlideMs)) { it } + fadeOut(fade),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = Modifier
                .pressScale(press)
                .clickable(interactionSource = press.interactionSource, indication = null, onClick = onTap),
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
    val faceHeight = Tokens.Size.Mascot * (MascotArt.VIEW_HEIGHT / MascotArt.BODY_WIDTH)
    Spacer(modifier = Modifier.height(faceHeight))
}
