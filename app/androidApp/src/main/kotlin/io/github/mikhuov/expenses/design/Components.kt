package io.github.mikhuov.expenses.design

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.mikhuov.expenses.core.types.TypeColour
import io.github.mikhuov.expenses.features.calendar.CalendarCell
import io.github.mikhuov.expenses.features.calendar.CalendarDay
import io.github.mikhuov.expenses.features.expense.TypeChip
import io.github.mikhuov.expenses.features.forms.DayOption
import io.github.mikhuov.expenses.features.month.FilterChip
import io.github.mikhuov.expenses.features.recurring.MonthOption
import io.github.mikhuov.expenses.features.types.ColourSwatch

private val PillShape = RoundedCornerShape(Tokens.Radius.Pill)
private val CardShape = RoundedCornerShape(Tokens.Radius.Card)
private val InnerShape = RoundedCornerShape(Tokens.Radius.Inner)
private const val CURRENCY_SIGN = "€"
private const val OPEN_MARK = "▾"
private const val NEXT_MARK = "›"
private const val CLOSED_MARK = "▸"
private const val DETAIL_SEPARATOR = "·"
private const val CHOSEN_MARK = "✓"
private const val DAYS_IN_WEEK = 7
private const val MONTHS_IN_ROW = 4
private const val CALENDAR_AMOUNT_MIN_SCALE = 0.6f
private const val CHEVRON_TIP = 0.25f
private const val CHEVRON_TAIL = 0.75f

fun Modifier.hardShadow(offset: Dp, radius: Dp, color: Color = Tokens.Colors.Ink): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        topLeft = Offset(offset.toPx(), offset.toPx()),
        size = size,
        cornerRadius = CornerRadius(radius.toPx().coerceAtMost(size.minDimension / 2)),
    )
}

internal class PressState(
    val interactionSource: MutableInteractionSource,
    val scale: Float,
    private val view: View,
    private val haptic: Boolean,
) {
    // A quick tap inside a scrolling column is pressed and released in one frame, so the haptic goes with the click instead.
    fun clicked(onClick: () -> Unit): () -> Unit = {
        if (haptic) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        onClick()
    }
}

@Composable
internal fun rememberPressState(haptic: Boolean): PressState {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val view = LocalView.current
    val target = if (pressed) Tokens.Motion.PressScale.toFloat() else 1f
    val scale by animateFloatAsState(targetValue = target, animationSpec = tween(Tokens.Motion.PressMs), label = "press")
    return PressState(interactionSource, scale, view, haptic)
}

internal fun Modifier.pressScale(state: PressState): Modifier = graphicsLayer {
    scaleX = state.scale
    scaleY = state.scale
}

fun TypeColour.toColor(): Color = when (this) {
    TypeColour.Orange -> Tokens.Colors.Orange
    TypeColour.Violet -> Tokens.Colors.Violet
    TypeColour.Green -> Tokens.Colors.TypeGreen
    TypeColour.Blue -> Tokens.Colors.TypeBlue
    TypeColour.Yellow -> Tokens.Colors.TypeYellow
    TypeColour.Pink -> Tokens.Colors.TypePink
    TypeColour.Neutral -> Tokens.Colors.Leader
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    background: Color = Tokens.Colors.Paper,
    isRaised: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .hardShadow(if (isRaised) Tokens.Shadow.Regular else 0.dp, Tokens.Radius.Card)
            .background(background, CardShape)
            .border(Tokens.Border.Regular, Tokens.Colors.Ink, CardShape)
            .padding(Tokens.Space.L),
        content = content,
    )
}

@Composable
fun RowGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Tokens.Colors.Paper, CardShape)
            .border(Tokens.Border.Regular, Tokens.Colors.Ink, CardShape)
            .padding(horizontal = Tokens.Space.L, vertical = Tokens.Space.Xxs),
        content = content,
    )
}

enum class PillVariant { Outline, Solid, Accent }

@Composable
fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: PillVariant = PillVariant.Outline,
    enabled: Boolean = true,
) {
    Pill(label, onClick, modifier, variant, enabled, hasHaptic = enabled && variant == PillVariant.Accent)
}

@Composable
private fun Pill(label: String, onClick: () -> Unit, modifier: Modifier, variant: PillVariant, enabled: Boolean, hasHaptic: Boolean) {
    val background = when {
        !enabled -> Tokens.Colors.Disabled
        variant == PillVariant.Solid -> Tokens.Colors.Ink
        variant == PillVariant.Accent -> Tokens.Colors.Orange
        else -> Tokens.Colors.Paper
    }
    val contentColor = when {
        !enabled -> Tokens.Colors.Leader
        variant == PillVariant.Solid -> Tokens.Colors.Paper
        else -> Tokens.Colors.Ink
    }
    val borderColor = if (enabled) Tokens.Colors.Ink else Tokens.Colors.Line
    val isRaised = enabled && variant == PillVariant.Accent
    val shadow = if (isRaised) Tokens.Shadow.Small else 0.dp
    val press = rememberPressState(haptic = hasHaptic)

    Box(
        modifier = modifier
            .pressScale(press)
            .hardShadow(shadow, Tokens.Radius.Pill)
            .background(background, PillShape)
            .border(Tokens.Border.Regular, borderColor, PillShape)
            .clip(PillShape)
            .clickable(
                interactionSource = press.interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = press.clicked(onClick),
            )
            .heightIn(min = Tokens.Size.Control)
            .padding(horizontal = Tokens.Space.L),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text = label, style = TextStyles.BodyStrong.copy(color = contentColor))
    }
}

@Composable
fun BackButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Pill(label, onClick, modifier, PillVariant.Outline, enabled = true, hasHaptic = true)
}

private class FieldText(initial: String) {
    var text by mutableStateOf(initial)
    var isFocused by mutableStateOf(false)
}

// The model's state arrives after the keystroke, so a field showing it directly loses fast typing.
@Composable
private fun rememberFieldText(value: String): FieldText {
    val field = remember { FieldText(value) }
    LaunchedEffect(value) {
        if (!field.isFocused && value != field.text) field.text = value
    }
    return field
}

@Composable
fun AppTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    isSecret: Boolean = false,
    isFreeText: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
) {
    val transformation = if (isSecret) PasswordVisualTransformation() else VisualTransformation.None
    val keyboardOptions = KeyboardOptions(
        capitalization = if (isFreeText) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
        autoCorrectEnabled = isFreeText,
        keyboardType = keyboardType,
        imeAction = imeAction,
    )
    val isBad = error != null
    val field = rememberFieldText(value)
    Column(modifier = modifier.fillMaxWidth()) {
        Eyebrow(text = label)
        Spacer(modifier = Modifier.height(Tokens.Space.Xs))
        BasicTextField(
            value = field.text,
            onValueChange = { field.text = it; onValueChange(it) },
            singleLine = true,
            textStyle = TextStyles.Body,
            cursorBrush = SolidColor(Tokens.Colors.Ink),
            visualTransformation = transformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = KeyboardActions(onDone = {
                onDone()
                defaultKeyboardAction(ImeAction.Done)
            }),
            decorationBox = { innerField ->
                Box {
                    if (field.text.isEmpty() && placeholder != null) {
                        BasicText(text = placeholder, style = TextStyles.Body.copy(color = Tokens.Colors.Leader))
                    }
                    innerField()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { field.isFocused = it.isFocused }
                .background(if (isBad) Tokens.Colors.DangerLight else Tokens.Colors.Paper, InnerShape)
                .border(Tokens.Border.Regular, if (isBad) Tokens.Colors.Danger else Tokens.Colors.Ink, InnerShape)
                .padding(Tokens.Space.M),
        )
        if (error != null) FieldErrorText(text = error)
    }
}

@Composable
private fun FieldErrorText(text: String) {
    BasicText(text = text, style = TextStyles.FieldError, modifier = Modifier.padding(top = Tokens.Space.Xs))
}

@Composable
fun AmountField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    focusOnOpen: Boolean = false,
) {
    val color = if (error != null) Tokens.Colors.Danger else Tokens.Colors.Ink
    val field = rememberFieldText(value)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (focusOnOpen) focus.requestFocus() }
    Column(modifier = modifier.fillMaxWidth()) {
        Eyebrow(text = label)
        Spacer(modifier = Modifier.height(Tokens.Space.Xs))
        Row(modifier = Modifier.fillMaxWidth()) {
            BasicText(
                text = CURRENCY_SIGN,
                style = TextStyles.AmountCurrency.copy(color = color),
                modifier = Modifier.alignByBaseline().padding(end = Tokens.Space.Xxs),
            )
            BasicTextField(
                value = field.text,
                onValueChange = { field.text = it; onValueChange(it) },
                singleLine = true,
                textStyle = TextStyles.AmountLarge.copy(color = color),
                cursorBrush = SolidColor(Tokens.Colors.Ink),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                decorationBox = { innerField ->
                    Box {
                        if (field.text.isEmpty()) {
                            BasicText(text = placeholder, style = TextStyles.AmountLarge.copy(color = Tokens.Colors.Leader))
                        }
                        innerField()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .alignByBaseline()
                    .focusRequester(focus)
                    .onFocusChanged { field.isFocused = it.isFocused },
            )
        }
        if (error != null) FieldErrorText(text = error)
    }
}

@Composable
fun TypeChips(
    label: String?,
    chips: List<TypeChip>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    addLabel: String? = null,
    onAdd: (() -> Unit)? = null,
    isChoice: Boolean = true,
) {
    val role = if (isChoice) Role.RadioButton else Role.Button
    Column(modifier = modifier.fillMaxWidth()) {
        if (label != null) {
            Eyebrow(text = label)
            Spacer(modifier = Modifier.height(Tokens.Space.Xs))
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Tokens.Space.Xs),
            verticalArrangement = Arrangement.spacedBy(Tokens.Space.Xs),
        ) {
            chips.forEach { chip ->
                ChipButton(name = chip.name, colour = chip.colour, isSelected = chip.isSelected, onClick = { onSelect(chip.id) }, role = role)
            }
            if (addLabel != null && onAdd != null) {
                ChipButton(name = addLabel, colour = null, isSelected = false, onClick = onAdd, role = Role.Button)
            }
        }
        if (error != null) FieldErrorText(text = error)
    }
}

@Composable
fun FilterChips(chips: List<FilterChip>, onSelect: (String?) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Tokens.Space.Xs),
    ) {
        chips.forEach { chip ->
            ChipButton(name = chip.name, colour = chip.colour, isSelected = chip.isSelected, onClick = { onSelect(chip.typeId) })
        }
    }
}

@Composable
private fun ChipButton(name: String, colour: TypeColour?, isSelected: Boolean, onClick: () -> Unit, role: Role = Role.RadioButton) {
    val background = if (isSelected) Tokens.Colors.Ink else Tokens.Colors.Paper
    val contentColor = if (isSelected) Tokens.Colors.Paper else Tokens.Colors.Ink
    val press = rememberPressState(haptic = false)
    Row(
        modifier = Modifier
            .pressScale(press)
            .clip(PillShape)
            .background(background)
            .border(Tokens.Border.Thin, Tokens.Colors.Ink, PillShape)
            .clickable(
                interactionSource = press.interactionSource,
                indication = null,
                role = role,
                onClick = onClick,
            )
            .padding(horizontal = Tokens.Space.M, vertical = Tokens.Space.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (colour != null) {
            TypeDot(colour = colour, edge = contentColor)
            Spacer(modifier = Modifier.width(Tokens.Space.Xs))
        }
        BasicText(text = name, style = TextStyles.Label.copy(color = contentColor))
    }
}

@Composable
fun FieldButton(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    val isBad = error != null
    val press = rememberPressState(haptic = false)
    Column(modifier = modifier.fillMaxWidth()) {
        Eyebrow(text = label)
        Spacer(modifier = Modifier.height(Tokens.Space.Xs))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressScale(press)
                .heightIn(min = Tokens.Size.Control)
                .background(if (isBad) Tokens.Colors.DangerLight else Tokens.Colors.Paper, InnerShape)
                .border(Tokens.Border.Regular, if (isBad) Tokens.Colors.Danger else Tokens.Colors.Ink, InnerShape)
                .clip(InnerShape)
                .clickable(
                    interactionSource = press.interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(horizontal = Tokens.Space.M),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(text = value, style = TextStyles.Body, modifier = Modifier.weight(1f))
            BasicText(text = OPEN_MARK, style = TextStyles.Amount.copy(color = Tokens.Colors.Muted))
        }
        if (error != null) FieldErrorText(text = error)
    }
}

@Composable
fun CodeBlock(text: String, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        style = TextStyles.Amount,
        modifier = modifier
            .fillMaxWidth()
            .background(Tokens.Colors.Paper, InnerShape)
            .border(Tokens.Border.Regular, Tokens.Colors.Ink, InnerShape)
            .padding(Tokens.Space.M),
    )
}

@Composable
fun ProblemRow(title: String, message: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().bottomLine().padding(vertical = Tokens.Space.M)) {
        BasicText(text = title, style = TextStyles.BodyStrong)
        BasicText(text = message, style = TextStyles.FieldError)
    }
}

@Composable
fun ErrorNote(text: String, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        style = TextStyles.Body.copy(color = Tokens.Colors.Danger),
        modifier = modifier
            .fillMaxWidth()
            .background(Tokens.Colors.DangerLight, InnerShape)
            .border(Tokens.Border.Regular, Tokens.Colors.Danger, InnerShape)
            .padding(Tokens.Space.M),
    )
}

@Composable
fun LedgerRow(
    label: String,
    amount: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    tag: String? = null,
    onClick: (() -> Unit)? = null,
) {
    LeaderLine(
        label = { RowLabel(text = label, style = TextStyles.Body) },
        amount = { BasicText(text = amount, style = TextStyles.Amount) },
        trail = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (detail != null) {
                    BasicText(text = detail, style = TextStyles.Small, modifier = Modifier.padding(start = Tokens.Space.Xs))
                }
                if (tag != null) TagPill(text = tag)
            }
        },
        modifier = modifier.fillMaxWidth().tappable(onClick).padding(vertical = Tokens.Space.Xs),
    )
}

@Composable
private fun RowLabel(text: String, style: TextStyle) {
    BasicText(text = text, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun LeaderLine(
    label: @Composable () -> Unit,
    amount: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    lead: @Composable () -> Unit = {},
    trail: @Composable () -> Unit = {},
) {
    Layout(contents = listOf(lead, label, trail, { DottedLeader() }, amount), modifier = modifier) { parts, constraints ->
        val gap = Tokens.Space.Xs.roundToPx()
        val shortestLeader = Tokens.Space.L.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val (leadParts, labelParts, trailParts, leaderParts, amountParts) = parts
        val leads = leadParts.map { it.measure(loose) }
        val trails = trailParts.map { it.measure(loose) }
        val amounts = amountParts.map { it.measure(loose) }
        val fixedWidth = (leads + trails + amounts).sumOf { it.width } + gap * 2
        val labelWidth = (constraints.maxWidth - fixedWidth - shortestLeader).coerceAtLeast(0)
        val labels = labelParts.map { it.measure(loose.copy(maxWidth = labelWidth)) }
        val leaderWidth = (constraints.maxWidth - fixedWidth - labels.sumOf { it.width }).coerceAtLeast(0)
        val leaders = leaderParts.map { it.measure(Constraints.fixedWidth(leaderWidth)) }
        val placed = leads + labels + trails + leaders + amounts
        val height = placed.maxOf { it.height }
        layout(constraints.maxWidth, height) {
            var x = 0
            fun place(placeable: Placeable) {
                placeable.placeRelative(x, (height - placeable.height) / 2)
                x += placeable.width
            }
            (leads + labels + trails).forEach(::place)
            x += gap
            leaders.forEach(::place)
            x += gap
            amounts.forEach(::place)
        }
    }
}

@Composable
private fun DottedLeader(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.height(Tokens.Border.Regular).drawBehind {
            val dot = size.height
            drawLine(
                color = Tokens.Colors.Leader,
                start = Offset(0f, dot / 2),
                end = Offset(size.width, dot / 2),
                strokeWidth = dot,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(dot, dot * 2)),
            )
        },
    )
}

@Composable
private fun TypeDot(colour: TypeColour, edge: Color = Tokens.Colors.Ink) {
    Box(
        modifier = Modifier
            .size(Tokens.Size.Dot)
            .background(colour.toColor(), CircleShape)
            .border(Tokens.Border.Thin, edge, CircleShape),
    )
}

@Composable
private fun Modifier.tappable(onClick: (() -> Unit)?): Modifier {
    if (onClick == null) return this
    val press = rememberPressState(haptic = false)
    return pressScale(press).clickable(interactionSource = press.interactionSource, indication = null, role = Role.Button, onClick = onClick)
}

@Composable
fun ExpandableLedgerRow(label: String, amount: String, isOpen: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    LeaderLine(
        label = { RowLabel(text = label, style = TextStyles.Body) },
        amount = { BasicText(text = amount, style = TextStyles.Amount) },
        trail = {
            BasicText(
                text = if (isOpen) OPEN_MARK else CLOSED_MARK,
                style = TextStyles.Tag,
                modifier = Modifier.padding(start = Tokens.Space.Xxs),
            )
        },
        modifier = modifier.fillMaxWidth().tappable(onToggle).padding(vertical = Tokens.Space.Xs),
    )
}

@Composable
fun BreakdownRow(
    label: String,
    amount: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    isDue: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val color = if (isDue) Tokens.Colors.Muted else Tokens.Colors.Ink
    LeaderLine(
        label = { RowLabel(text = label, style = TextStyles.Small.copy(color = color)) },
        amount = { BasicText(text = amount, style = TextStyles.Amount.copy(color = color)) },
        trail = {
            if (detail != null) {
                BasicText(
                    text = "$DETAIL_SEPARATOR $detail",
                    style = TextStyles.Small,
                    modifier = Modifier.padding(start = Tokens.Space.Xxs),
                )
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .tappable(onClick)
            .padding(start = Tokens.Space.M, top = Tokens.Space.Xxs, bottom = Tokens.Space.Xxs),
    )
}

@Composable
fun TotalRow(label: String, amount: String, modifier: Modifier = Modifier, isNegative: Boolean = false, hasRule: Boolean = true) {
    val color = if (isNegative) Tokens.Colors.Danger else Tokens.Colors.Ink
    Column(modifier = modifier.fillMaxWidth()) {
        if (hasRule) {
            Spacer(modifier = Modifier.height(Tokens.Space.Xs))
            Box(modifier = Modifier.fillMaxWidth().height(Tokens.Border.Regular).background(Tokens.Colors.Ink))
            Spacer(modifier = Modifier.height(Tokens.Space.S))
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicText(text = label, style = TextStyles.TotalLabel.copy(color = color))
            Spacer(modifier = Modifier.weight(1f))
            BasicText(text = amount, style = TextStyles.AmountTotal.copy(color = color))
        }
    }
}

@Composable
fun DotLedgerRow(
    label: String,
    amount: String,
    colour: TypeColour,
    modifier: Modifier = Modifier,
    detail: String? = null,
    tag: String? = null,
    onClick: (() -> Unit)? = null,
) {
    LeaderLine(
        lead = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TypeDot(colour = colour)
                Spacer(modifier = Modifier.width(Tokens.Space.Xs))
            }
        },
        label = { RowLabel(text = label, style = TextStyles.Body) },
        amount = { BasicText(text = amount, style = TextStyles.Amount) },
        trail = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (detail != null) {
                    BasicText(
                        text = "$DETAIL_SEPARATOR $detail",
                        style = TextStyles.Small,
                        modifier = Modifier.padding(start = Tokens.Space.Xs),
                    )
                }
                if (tag != null) TagPill(text = tag)
            }
        },
        modifier = modifier.fillMaxWidth().tappable(onClick).padding(vertical = Tokens.Space.Xs),
    )
}

@Composable
private fun TagPill(text: String) {
    BasicText(
        text = text.uppercase(),
        style = TextStyles.Tag,
        modifier = Modifier
            .padding(start = Tokens.Space.Xs)
            .border(Tokens.Border.Thin, Tokens.Colors.Ink, PillShape)
            .padding(horizontal = Tokens.Space.Xxs, vertical = Tokens.Border.Thin),
    )
}

@Composable
fun ListRow(
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    isSelected: Boolean = false,
    hasRule: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val mark = when {
        isSelected -> CHOSEN_MARK
        onClick != null -> NEXT_MARK
        else -> null
    }
    val trailing = listOfNotNull(value, mark).joinToString(" ")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tappable(onClick)
            .then(if (hasRule) Modifier.bottomLine() else Modifier)
            .padding(vertical = Tokens.Space.M),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = label,
            style = TextStyles.Body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing.isNotEmpty()) {
            BasicText(text = trailing, style = TextStyles.Small, modifier = Modifier.padding(start = Tokens.Space.S))
        }
    }
}

@Composable
fun TypeRow(name: String, detail: String, colour: TypeColour, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tappable(onClick)
            .bottomLine()
            .padding(vertical = Tokens.Space.M),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(Tokens.Size.Swatch)
                .background(colour.toColor(), CircleShape)
                .border(Tokens.Border.Regular, Tokens.Colors.Ink, CircleShape),
        )
        Spacer(modifier = Modifier.width(Tokens.Space.M))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(text = name, style = TextStyles.BodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(text = detail, style = TextStyles.Small.copy(color = Tokens.Colors.Muted))
        }
        if (onClick != null) {
            BasicText(text = NEXT_MARK, style = TextStyles.Small, modifier = Modifier.padding(start = Tokens.Space.S))
        }
    }
}

@Composable
fun ToggleRow(
    label: String,
    isOn: Boolean,
    onLabel: String,
    offLabel: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().bottomLine().padding(vertical = Tokens.Space.S),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(text = label, style = TextStyles.Body, modifier = Modifier.weight(1f))
        ChipButton(name = if (isOn) onLabel else offLabel, colour = null, isSelected = isOn, onClick = onToggle)
    }
}

@Composable
fun StepRow(number: String, label: String, isDone: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val labelStyle = if (isDone) {
        TextStyles.Body.copy(color = Tokens.Colors.Muted, textDecoration = TextDecoration.LineThrough)
    } else {
        TextStyles.Body
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tappable(onClick.takeUnless { isDone })
            .bottomLine()
            .padding(vertical = Tokens.Space.M),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(Tokens.Size.StepMark)
                .background(if (isDone) Tokens.Colors.Ink else Tokens.Colors.Paper, CircleShape)
                .border(Tokens.Border.Thin, Tokens.Colors.Ink, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = if (isDone) CHOSEN_MARK else number,
                style = TextStyles.Label.copy(color = if (isDone) Tokens.Colors.Paper else Tokens.Colors.Ink),
            )
        }
        Spacer(modifier = Modifier.width(Tokens.Space.S))
        BasicText(text = label, style = labelStyle, modifier = Modifier.weight(1f))
        if (!isDone) BasicText(text = NEXT_MARK, style = TextStyles.Small)
    }
}

@Composable
fun ColourSwatches(
    label: String,
    swatches: List<ColourSwatch>,
    onSelect: (TypeColour) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Eyebrow(text = label)
        Spacer(modifier = Modifier.height(Tokens.Space.S))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S),
            verticalArrangement = Arrangement.spacedBy(Tokens.Space.S),
        ) {
            swatches.forEach { swatch ->
                SwatchButton(colour = swatch.colour, isSelected = swatch.isSelected, onClick = { onSelect(swatch.colour) })
            }
        }
        if (error != null) FieldErrorText(text = error)
    }
}

@Composable
private fun SwatchButton(colour: TypeColour, isSelected: Boolean, onClick: () -> Unit) {
    val press = rememberPressState(haptic = false)
    Box(
        modifier = Modifier
            .padding(Tokens.Border.Regular + Tokens.Border.Thin)
            .pressScale(press)
            .size(Tokens.Size.Swatch)
            .selectionRing(isSelected)
            .background(colour.toColor(), CircleShape)
            .border(Tokens.Border.Thin, Tokens.Colors.Ink, CircleShape)
            .clip(CircleShape)
            .clickable(interactionSource = press.interactionSource, indication = null, role = Role.RadioButton, onClick = onClick),
    )
}

@Composable
fun DayGrid(days: List<DayOption>, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Tokens.Space.Xs)) {
        days.chunked(DAYS_IN_WEEK).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        DayButton(label = day.label, isSelected = day.isSelected, onClick = { onSelect(day.day) })
                    }
                }
                repeat(DAYS_IN_WEEK - week.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DayButton(label: String, isSelected: Boolean, onClick: () -> Unit) {
    val press = rememberPressState(haptic = false)
    Box(
        modifier = Modifier
            .pressScale(press)
            .size(Tokens.Size.IconButton)
            .background(if (isSelected) Tokens.Colors.Ink else Color.Transparent, CircleShape)
            .clip(CircleShape)
            .clickable(interactionSource = press.interactionSource, indication = null, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text = label, style = TextStyles.Label.copy(color = if (isSelected) Tokens.Colors.Paper else Tokens.Colors.Ink))
    }
}

@Composable
fun MonthGrid(months: List<MonthOption>, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S)) {
        months.chunked(MONTHS_IN_ROW).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                row.forEach { month ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        ChipButton(name = month.label, colour = null, isSelected = month.isSelected, onClick = { onSelect(month.month) })
                    }
                }
            }
        }
    }
}

private fun Modifier.bottomLine(color: Color = Tokens.Colors.Line): Modifier = drawBehind {
    drawLine(
        color = color,
        start = Offset(0f, size.height),
        end = Offset(size.width, size.height),
        strokeWidth = Tokens.Border.Thin.toPx(),
    )
}

@Composable
fun OfflineBanner(text: String, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        style = TextStyles.Small.copy(color = Tokens.Colors.Ink),
        modifier = modifier
            .fillMaxWidth()
            .background(Tokens.Colors.VioletLight)
            .bottomLine(Tokens.Colors.Ink)
            .padding(horizontal = Tokens.Space.L, vertical = Tokens.Space.Xs),
    )
}

@Composable
fun SegmentedControl(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .border(Tokens.Border.Thin, Tokens.Colors.Ink, PillShape)
            .padding(Tokens.Space.Xxs),
    ) {
        options.forEachIndexed { index, option ->
            val isOn = index == selectedIndex
            val press = rememberPressState(haptic = false)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .pressScale(press)
                    .clip(PillShape)
                    .background(if (isOn) Tokens.Colors.Ink else Tokens.Colors.Paper)
                    .clickable(interactionSource = press.interactionSource, indication = null, role = Role.Tab, onClick = { onSelect(index) })
                    .padding(vertical = Tokens.Space.Xs),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(text = option, style = TextStyles.Label.copy(color = if (isOn) Tokens.Colors.Paper else Tokens.Colors.Ink))
            }
        }
    }
}

@Composable
fun Fab(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PillButton(
        label = label,
        onClick = onClick,
        variant = PillVariant.Accent,
        modifier = modifier.padding(end = Tokens.Space.L, bottom = Tokens.Size.Control + Tokens.Space.Xl),
    )
}

@Composable
fun ProgressBar(share: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(Tokens.Size.Bar)
            .background(Tokens.Colors.Paper, PillShape)
            .border(Tokens.Border.Thin, Tokens.Colors.Ink, PillShape)
            .clip(PillShape),
    ) {
        Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(share.coerceIn(0f, 1f)).background(Tokens.Colors.Ink))
    }
}

@Composable
fun TypeBarRow(
    name: String,
    share: Float,
    amount: String,
    colour: TypeColour,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().tappable(onClick).padding(vertical = Tokens.Space.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(text = name, style = TextStyles.Body, modifier = Modifier.width(Tokens.Size.TypeName))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(Tokens.Size.Bar)
                .background(Tokens.Colors.Track, PillShape)
                .clip(PillShape),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(share.coerceIn(0f, 1f))
                    .background(colour.toColor(), PillShape),
            )
        }
        BasicText(
            text = amount,
            style = TextStyles.Amount.copy(textAlign = TextAlign.End),
            modifier = Modifier.width(Tokens.Size.TypeAmount),
        )
    }
}

data class DockItem(val label: String, val selected: Boolean, val onClick: () -> Unit)

@Composable
fun TabDock(items: List<DockItem>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .hardShadow(Tokens.Shadow.Small, Tokens.Radius.Pill)
            .background(Tokens.Colors.Paper, PillShape)
            .border(Tokens.Border.Regular, Tokens.Colors.Ink, PillShape)
            .padding(Tokens.Space.Xxs),
    ) {
        items.forEach { item ->
            val background = if (item.selected) Tokens.Colors.Ink else Tokens.Colors.Paper
            val contentColor = if (item.selected) Tokens.Colors.Paper else Tokens.Colors.Ink
            val press = rememberPressState(haptic = true)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .pressScale(press)
                    .clip(PillShape)
                    .background(background)
                    .clickable(
                        interactionSource = press.interactionSource,
                        indication = null,
                        role = Role.Tab,
                        onClick = press.clicked(item.onClick),
                    )
                    .padding(vertical = Tokens.Space.S),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(text = item.label, style = TextStyles.Small.copy(color = contentColor), maxLines = 1)
            }
        }
    }
}

private enum class StepDirection { Previous, Next }

@Composable
private fun StepButton(direction: StepDirection, label: String, onClick: () -> Unit) {
    val press = rememberPressState(haptic = true)
    Box(
        modifier = Modifier
            .pressScale(press)
            .size(Tokens.Size.StepButton)
            .hardShadow(Tokens.Shadow.Small, Tokens.Radius.Pill)
            .background(Tokens.Colors.Paper, CircleShape)
            .border(Tokens.Border.Regular, Tokens.Colors.Ink, CircleShape)
            .clip(CircleShape)
            .clickable(interactionSource = press.interactionSource, indication = null, role = Role.Button, onClick = press.clicked(onClick))
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(Tokens.Size.Chevron)) {
            val tip = if (direction == StepDirection.Previous) CHEVRON_TIP else CHEVRON_TAIL
            val tail = if (direction == StepDirection.Previous) CHEVRON_TAIL else CHEVRON_TIP
            val chevron = Path().apply {
                moveTo(size.width * tail, 0f)
                lineTo(size.width * tip, size.height / 2)
                lineTo(size.width * tail, size.height)
            }
            drawPath(
                path = chevron,
                color = Tokens.Colors.Ink,
                style = Stroke(width = Tokens.Border.Bold.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
fun MonthHeader(
    title: String,
    previousLabel: String,
    nextLabel: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = null,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        StepButton(direction = StepDirection.Previous, label = previousLabel, onClick = onPrevious)
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            if (caption != null) Eyebrow(text = caption)
            TitleText(text = title)
        }
        StepButton(direction = StepDirection.Next, label = nextLabel, onClick = onNext)
    }
}

@Composable
fun CalendarGrid(
    weekdays: List<String>,
    weeks: List<List<CalendarCell>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gap = Arrangement.spacedBy(Tokens.Space.Xxs)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = gap) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = gap) {
            weekdays.forEach { weekday ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) { Eyebrow(text = weekday) }
            }
        }
        weeks.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = gap) {
                week.forEach { cell ->
                    val day = cell.day
                    Box(modifier = Modifier.weight(1f).height(Tokens.Size.CalendarCell)) {
                        if (day != null) CalendarDayCell(day = day, onClick = { onSelect(day.date) })
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(day: CalendarDay, onClick: () -> Unit) {
    val press = rememberPressState(haptic = false)
    val fill = when {
        day.isOutside -> Color.Transparent
        day.isSelected -> Tokens.Colors.Ink
        else -> Tokens.Colors.Stock
    }
    val edge = if (day.isToday && !day.isSelected) Tokens.Colors.Ink else Color.Transparent
    val labelColor = when {
        day.isOutside -> Tokens.Colors.Line
        day.isSelected -> Tokens.Colors.Paper
        else -> Tokens.Colors.Ink
    }
    val amountColor = when {
        day.isAmountDue -> Tokens.Colors.Leader
        day.isSelected -> Tokens.Colors.Paper
        else -> Tokens.Colors.Ink
    }
    val tappable = if (day.isOutside) Modifier else Modifier
        .pressScale(press)
        .clickable(interactionSource = press.interactionSource, indication = null, role = Role.Button, onClick = onClick)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(tappable)
            .background(fill, InnerShape)
            .border(Tokens.Border.Regular, edge, InnerShape)
            .padding(horizontal = Tokens.Border.Regular, vertical = Tokens.Space.Xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        BasicText(text = day.label, style = TextStyles.BodyStrong.copy(color = labelColor))
        val amount = day.amount
        if (amount != null) {
            val amountStyle = TextStyles.CalendarAmount
            BasicText(
                text = amount,
                style = amountStyle.copy(color = amountColor, textAlign = TextAlign.Center),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = amountStyle.fontSize * CALENDAR_AMOUNT_MIN_SCALE,
                    maxFontSize = amountStyle.fontSize,
                ),
            )
        }
    }
}

private fun Modifier.selectionRing(isSelected: Boolean): Modifier = if (!isSelected) this else drawBehind {
    val width = Tokens.Border.Regular.toPx()
    val gap = Tokens.Border.Thin.toPx()
    drawCircle(color = Tokens.Colors.Violet, radius = size.minDimension / 2 + gap + width / 2, style = Stroke(width))
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    cancelLabel: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier = modifier.fillMaxWidth()) {
        TitleText(text = title)
        Spacer(modifier = Modifier.height(Tokens.Space.Xs))
        BodyText(text = message)
        Spacer(modifier = Modifier.height(Tokens.Space.L))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Tokens.Space.Xs, Alignment.End),
        ) {
            PillButton(label = cancelLabel, onClick = onCancel)
            PillButton(label = confirmLabel, onClick = onConfirm, variant = PillVariant.Solid)
        }
    }
}

@Composable
fun UnavailableNotice(text: String, backLabel: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    AppCard(modifier = modifier.fillMaxWidth()) {
        BodyText(text = text)
        Spacer(modifier = Modifier.height(Tokens.Space.M))
        PillButton(label = backLabel, onClick = onBack)
    }
}
