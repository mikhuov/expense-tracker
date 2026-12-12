package io.github.mikhuov.expenses.design

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.mikhuov.expenses.core.types.TypeColour
import io.github.mikhuov.expenses.features.expense.CalendarCell
import io.github.mikhuov.expenses.features.expense.CalendarDay
import io.github.mikhuov.expenses.features.expense.TypeChip

private val PillShape = RoundedCornerShape(Tokens.Radius.Pill)
private val CardShape = RoundedCornerShape(Tokens.Radius.Card)
private val InnerShape = RoundedCornerShape(Tokens.Radius.Inner)
private const val CURRENCY_SIGN = "€"
private const val OPEN_MARK = "▾"
private const val PREVIOUS_MARK = "‹"
private const val NEXT_MARK = "›"

fun Modifier.hardShadow(offset: Dp, radius: Dp, color: Color = Tokens.Colors.Ink): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        topLeft = Offset(offset.toPx(), offset.toPx()),
        size = size,
        cornerRadius = CornerRadius(radius.toPx().coerceAtMost(size.minDimension / 2)),
    )
}

internal class PressState(val interactionSource: MutableInteractionSource, val scale: Float)

@Composable
internal fun rememberPressState(haptic: Boolean): PressState {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val view = LocalView.current
    LaunchedEffect(pressed) {
        if (pressed && haptic) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
    val target = if (pressed) Tokens.Motion.PressScale.toFloat() else 1f
    val scale by animateFloatAsState(targetValue = target, animationSpec = tween(Tokens.Motion.PressMs), label = "press")
    return PressState(interactionSource, scale)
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
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .hardShadow(Tokens.Shadow.Regular, Tokens.Radius.Card)
            .background(background, CardShape)
            .border(Tokens.Border.Regular, Tokens.Colors.Ink, CardShape)
            .padding(Tokens.Space.L),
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
    val press = rememberPressState(haptic = isRaised)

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
                onClick = onClick,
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
    PillButton(label = label, onClick = onClick, modifier = modifier)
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
) {
    val color = if (error != null) Tokens.Colors.Danger else Tokens.Colors.Ink
    val field = rememberFieldText(value)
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
                modifier = Modifier.weight(1f).alignByBaseline().onFocusChanged { field.isFocused = it.isFocused },
            )
        }
        if (error != null) FieldErrorText(text = error)
    }
}

@Composable
fun TypeChips(
    label: String,
    chips: List<TypeChip>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Eyebrow(text = label)
        Spacer(modifier = Modifier.height(Tokens.Space.Xs))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Tokens.Space.Xs),
            verticalArrangement = Arrangement.spacedBy(Tokens.Space.Xs),
        ) {
            chips.forEach { chip -> TypeChipButton(chip = chip, onClick = { onSelect(chip.id) }) }
        }
        if (error != null) FieldErrorText(text = error)
    }
}

@Composable
private fun TypeChipButton(chip: TypeChip, onClick: () -> Unit) {
    val background = if (chip.isSelected) Tokens.Colors.Ink else Tokens.Colors.Paper
    val contentColor = if (chip.isSelected) Tokens.Colors.Paper else Tokens.Colors.Ink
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
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = Tokens.Space.M, vertical = Tokens.Space.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(Tokens.Size.Dot)
                .background(chip.colour.toColor(), CircleShape)
                .border(Tokens.Border.Thin, contentColor, CircleShape),
        )
        Spacer(modifier = Modifier.width(Tokens.Space.Xs))
        BasicText(text = chip.name, style = TextStyles.Label.copy(color = contentColor))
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
    onClick: (() -> Unit)? = null,
) {
    val press = rememberPressState(haptic = false)
    val tappable = if (onClick == null) Modifier else Modifier
        .pressScale(press)
        .clickable(interactionSource = press.interactionSource, indication = null, role = Role.Button, onClick = onClick)
    Row(
        modifier = modifier.fillMaxWidth().then(tappable).padding(vertical = Tokens.Space.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(text = label, style = TextStyles.Body)
        if (detail != null) {
            BasicText(text = detail, style = TextStyles.Small, modifier = Modifier.padding(start = Tokens.Space.Xs))
        }
        DottedLeader(modifier = Modifier.weight(1f).padding(horizontal = Tokens.Space.Xs))
        BasicText(text = amount, style = TextStyles.Amount)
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
fun TypeBarRow(name: String, share: Float, amount: String, colour: TypeColour, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = Tokens.Space.Xs),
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
            val press = rememberPressState(haptic = false)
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
                        onClick = item.onClick,
                    )
                    .padding(vertical = Tokens.Space.S),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(text = item.label, style = TextStyles.Small.copy(color = contentColor), maxLines = 1)
            }
        }
    }
}

@Composable
private fun RoundIconButton(mark: String, onClick: () -> Unit) {
    val press = rememberPressState(haptic = false)
    Box(
        modifier = Modifier
            .pressScale(press)
            .size(Tokens.Size.IconButton)
            .clip(CircleShape)
            .border(Tokens.Border.Thin, Tokens.Colors.Ink, CircleShape)
            .clickable(interactionSource = press.interactionSource, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text = mark, style = TextStyles.BodyStrong)
    }
}

@Composable
fun MonthHeader(title: String, onPrevious: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoundIconButton(mark = PREVIOUS_MARK, onClick = onPrevious)
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            TitleText(text = title)
        }
        RoundIconButton(mark = NEXT_MARK, onClick = onNext)
    }
}

@Composable
fun CalendarGrid(
    weekdays: List<String>,
    weeks: List<List<CalendarCell>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = Tokens.Space.Xxs)) {
            weekdays.forEach { weekday ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) { Eyebrow(text = weekday) }
            }
        }
        weeks.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { cell ->
                    val day = cell.day
                    Box(modifier = Modifier.weight(1f).height(Tokens.Size.CalendarCell).topLine()) {
                        if (day != null) CalendarDayButton(day = day, onClick = { onSelect(day.date) })
                    }
                }
            }
        }
    }
}

private fun Modifier.topLine(): Modifier = drawBehind {
    drawLine(
        color = Tokens.Colors.Line,
        start = Offset.Zero,
        end = Offset(size.width, 0f),
        strokeWidth = Tokens.Border.Thin.toPx(),
    )
}

@Composable
private fun CalendarDayButton(day: CalendarDay, onClick: () -> Unit) {
    val press = rememberPressState(haptic = false)
    val ring = if (day.isSelected) Tokens.Colors.Violet else Color.Transparent
    val mark = if (day.isToday) Tokens.Colors.Ink else Color.Transparent
    val textColor = if (day.isToday) Tokens.Colors.Paper else Tokens.Colors.Ink
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pressScale(press)
            .clickable(interactionSource = press.interactionSource, indication = null, role = Role.Button, onClick = onClick)
            .padding(top = Tokens.Space.Xxs),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .border(Tokens.Border.Regular, ring, CircleShape)
                .padding(Tokens.Border.Regular + Tokens.Border.Thin)
                .size(Tokens.Size.CalendarMark)
                .background(mark, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(text = day.label, style = TextStyles.Label.copy(color = textColor))
        }
    }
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
