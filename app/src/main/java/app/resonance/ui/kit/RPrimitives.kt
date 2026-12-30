package app.resonance.ui.kit

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.resonance.ui.theme.Lexend
import app.resonance.ui.theme.LocalRContentColor
import app.resonance.ui.theme.LocalRTextStyle
import app.resonance.ui.theme.RTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// -----------------------------------------------------------------------------
// Core Typography & Icon Primitives (zero Material 3)
// -----------------------------------------------------------------------------

@Composable
fun RText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalRTextStyle.current,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null
) {
    val resolvedColor = if (color != Color.Unspecified) color else LocalRContentColor.current
    val resolvedStyle = style.copy(
        color = resolvedColor,
        fontFamily = Lexend,
        fontWeight = fontWeight ?: style.fontWeight,
        textAlign = textAlign ?: style.textAlign
    )
    BasicText(
        text = text,
        modifier = modifier,
        style = resolvedStyle,
        maxLines = maxLines,
        overflow = overflow,
        onTextLayout = onTextLayout
    )
}

@Composable
fun RText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalRTextStyle.current,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    val resolvedColor = if (color != Color.Unspecified) color else LocalRContentColor.current
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(
            color = resolvedColor,
            fontFamily = Lexend,
            textAlign = textAlign ?: style.textAlign
        ),
        maxLines = maxLines,
        overflow = overflow
    )
}

@Composable
fun RIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalRContentColor.current
) {
    Image(
        painter = rememberVectorPainter(imageVector),
        contentDescription = contentDescription,
        modifier = modifier.size(20.dp),
        colorFilter = if (tint != Color.Unspecified) ColorFilter.tint(tint) else null
    )
}

@Composable
fun RIcon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalRContentColor.current
) {
    Image(
        painter = painter,
        contentDescription = contentDescription,
        modifier = modifier.size(20.dp),
        colorFilter = if (tint != Color.Unspecified) ColorFilter.tint(tint) else null
    )
}

// -----------------------------------------------------------------------------
// Surface & Hairline Containers (Pure borderless tonal minimalism)
// -----------------------------------------------------------------------------

@Composable
fun RSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    color: Color = RTheme.colors.surface,
    contentColor: Color = RTheme.colors.ink,
    @Suppress("UNUSED_PARAMETER") border: BorderStroke? = null,
    shadowElevation: Dp = 0.dp,
    @Suppress("UNUSED_PARAMETER") lipColor: Color? = null,
    @Suppress("UNUSED_PARAMETER") lipHeight: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .then(
                if (shadowElevation > 0.dp) Modifier.shadow(shadowElevation, shape, clip = false)
                else Modifier
            )
            .clip(shape)
            .background(color),
        content = {
            CompositionLocalProvider(LocalRContentColor provides contentColor) {
                content()
            }
        }
    )
}

@Composable
fun RHairline(
    modifier: Modifier = Modifier,
    color: Color = RTheme.colors.hairline,
    thickness: Dp = 0.75.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness)
            .background(color)
    )
}

// -----------------------------------------------------------------------------
// Tactile Press Modifier (Silky spring scale + soft dim + optional haptic)
// -----------------------------------------------------------------------------

@Composable
fun Modifier.rPressable(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    onClick: () -> Unit,
    role: Role? = Role.Button
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 820f),
        label = "r-press-scale"
    )
    val dimAlpha by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.76f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "r-press-alpha"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            alpha = dimAlpha
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick
        )
}

@Composable
private fun rememberHapticOnPress(
    interactionSource: MutableInteractionSource,
    enabled: Boolean
) {
    val pressed by interactionSource.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(pressed, enabled) {
        if (pressed && enabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
}

// -----------------------------------------------------------------------------
// Buttons (Borderless Minimalist Editorial Pills — Solid, Tonal, Ghost, Icon)
// -----------------------------------------------------------------------------

@Composable
fun RButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    shape: Shape = CircleShape,
    containerColor: Color = RTheme.colors.ink,
    contentColor: Color = RTheme.colors.canvas,
    @Suppress("UNUSED_PARAMETER") lipColor: Color = Color.Transparent,
    @Suppress("UNUSED_PARAMETER") lipHeight: Dp = 0.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val active = enabled && !loading
    rememberHapticOnPress(interaction, active)

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .rPressable(interaction, enabled = active, pressedScale = 0.95f, onClick = onClick)
            .clip(shape)
            .background(containerColor)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(
            LocalRContentColor provides contentColor,
            LocalRTextStyle provides RTheme.type.labelLarge
        ) {
            if (loading) {
                RLoadingDots(color = contentColor)
            } else {
                content()
            }
        }
    }
}

/** Soft borderless tonal pill button (replaces outlined buttons for pure minimalism). */
@Composable
fun ROutlineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    @Suppress("UNUSED_PARAMETER") borderColor: Color = Color.Transparent,
    contentColor: Color = RTheme.colors.ink,
    @Suppress("UNUSED_PARAMETER") lipColor: Color = Color.Transparent,
    @Suppress("UNUSED_PARAMETER") lipHeight: Dp = 0.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    rememberHapticOnPress(interaction, enabled)

    Row(
        modifier = modifier
            .heightIn(min = 46.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .rPressable(interaction, enabled = enabled, pressedScale = 0.95f, onClick = onClick)
            .clip(shape)
            .background(RTheme.colors.surfaceHigh)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(
            LocalRContentColor provides contentColor,
            LocalRTextStyle provides RTheme.type.labelLarge
        ) {
            content()
        }
    }
}

@Composable
fun RGhostButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = RTheme.colors.inkMuted,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val tintBg by animateColorAsState(
        targetValue = if (pressed && enabled) RTheme.colors.surfaceHigh else Color.Transparent,
        animationSpec = tween(100),
        label = "r-ghost-bg"
    )
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .rPressable(interaction, enabled = enabled, pressedScale = 0.94f, onClick = onClick)
            .clip(CircleShape)
            .background(tintBg)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(
            LocalRContentColor provides contentColor,
            LocalRTextStyle provides RTheme.type.labelLarge.copy(fontWeight = FontWeight.Medium)
        ) {
            content()
        }
    }
}

@Composable
fun RIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = Color.Transparent,
    @Suppress("UNUSED_PARAMETER") borderColor: Color = Color.Transparent,
    shape: Shape = CircleShape,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    rememberHapticOnPress(interaction, enabled)

    Box(
        modifier = modifier
            .size(48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .rPressable(interaction, enabled = enabled, pressedScale = 0.88f, onClick = onClick)
            .padding(4.dp)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalRContentColor provides RTheme.colors.ink) {
            content()
        }
    }
}

// -----------------------------------------------------------------------------
// Chips, Segmented Control & Minimal Progress Bar (zero borders)
// -----------------------------------------------------------------------------

@Composable
fun RChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    rememberHapticOnPress(interaction, true)

    val bg by animateColorAsState(
        targetValue = if (selected) RTheme.colors.ink else RTheme.colors.surfaceHigh,
        animationSpec = tween(160),
        label = "r-chip-bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) RTheme.colors.canvas else RTheme.colors.inkSecondary,
        animationSpec = tween(160),
        label = "r-chip-fg"
    )

    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .rPressable(interaction, pressedScale = 0.94f, onClick = onClick)
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        RText(
            text = label,
            style = RTheme.type.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun RSegmentedControl(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val inset = 4.dp
    val haptics = LocalHapticFeedback.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
            .clip(CircleShape)
            .background(RTheme.colors.surfaceHigh)
            .padding(inset)
    ) {
        val count = options.size.coerceAtLeast(1)
        val segWidth = maxWidth / count
        val thumbOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex,
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 560f),
            label = "r-seg-thumb"
        )
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(segWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(if (RTheme.dark) RTheme.colors.surfaceHighest else RTheme.colors.surface)
        )
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            options.forEach { (value, label) ->
                val active = value == selected
                val textColor by animateColorAsState(
                    targetValue = if (active) RTheme.colors.ink else RTheme.colors.inkMuted,
                    animationSpec = tween(140),
                    label = "r-seg-text-$value"
                )
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            enabled = enabled,
                            onClick = {
                                if (!active) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(value)
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    RText(
                        text = label,
                        style = RTheme.type.labelMedium.copy(
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun RProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 3.5.dp,
    trackColor: Color = RTheme.colors.surfaceHigh,
    fillColor: Color = RTheme.colors.accent
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f),
        label = "r-progress"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor)
    ) {
        if (animatedProgress > 0.005f) {
            Box(
                Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(fillColor)
            )
        }
    }
}

@Composable
fun RLoadingDots(
    modifier: Modifier = Modifier,
    color: Color = RTheme.colors.accent,
    dotSize: Dp = 6.dp
) {
    val transition = rememberInfiniteTransition(label = "r-loading-dots")
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { i ->
            val scale by transition.animateFloat(
                initialValue = 0.55f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(520, delayMillis = i * 140, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot-$i"
            )
            Box(
                Modifier
                    .size(dotSize)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        alpha = 0.35f + scale * 0.65f
                    }
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Form Controls (Pure borderless tonal minimalism)
// -----------------------------------------------------------------------------

@Composable
fun RTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    label: String? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    var focused by remember { mutableStateOf(false) }
    val bgColor by animateColorAsState(
        targetValue = if (focused) RTheme.colors.surfaceHighest else RTheme.colors.surfaceHigh,
        animationSpec = tween(150),
        label = "r-field-bg"
    )
    val shape = RoundedCornerShape(16.dp)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!label.isNullOrBlank()) {
            RText(
                text = label,
                style = RTheme.type.labelMedium,
                color = if (focused) RTheme.colors.ink else RTheme.colors.inkMuted
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .clip(shape)
                .background(bgColor)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            leadingIcon?.invoke()
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    RText(
                        text = placeholder,
                        style = RTheme.type.bodyMedium,
                        color = RTheme.colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused },
                    enabled = enabled,
                    singleLine = singleLine,
                    textStyle = RTheme.type.bodyMedium.copy(
                        color = RTheme.colors.ink,
                        fontFamily = Lexend
                    ),
                    cursorBrush = SolidColor(RTheme.colors.accent),
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions
                )
            }
            trailingIcon?.invoke()
        }
    }
}

@Composable
fun RSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val haptics = LocalHapticFeedback.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) RTheme.colors.accent else RTheme.colors.surfaceHighest,
        animationSpec = tween(160),
        label = "r-switch-track"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 620f),
        label = "r-switch-thumb"
    )
    Box(
        modifier = modifier
            .size(width = 52.dp, height = 48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.40f }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 28.dp)
                .clip(CircleShape)
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset, y = 3.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

@Composable
fun RCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val haptics = LocalHapticFeedback.current
    val bg by animateColorAsState(
        targetValue = if (checked) RTheme.colors.accent else RTheme.colors.surfaceHigh,
        animationSpec = tween(140),
        label = "r-check-bg"
    )
    val checkColor = RTheme.colors.onAccent

    Box(
        modifier = modifier
            .size(48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Checkbox,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Canvas(modifier = Modifier.size(12.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.14f, size.height * 0.52f)
                        lineTo(size.width * 0.42f, size.height * 0.80f)
                        lineTo(size.width * 0.88f, size.height * 0.22f)
                    }
                    drawPath(
                        path = path,
                        color = checkColor,
                        style = Stroke(
                            width = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun RSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.40f }
            .then(
                if (enabled) {
                    Modifier
                        .pointerInput(valueRange) {
                            detectTapGestures { offset ->
                                val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                onValueChange(valueRange.start + f * span)
                                onValueChangeFinished?.invoke()
                            }
                        }
                        .pointerInput(valueRange) {
                            detectHorizontalDragGestures(
                                onDragEnd = { onValueChangeFinished?.invoke() },
                                onDragCancel = { onValueChangeFinished?.invoke() }
                            ) { change, _ ->
                                change.consume()
                                val f = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                onValueChange(valueRange.start + f * span)
                            }
                        }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        val thumbSize = 18.dp
        val trackMaxOffset = (maxWidth - thumbSize).coerceAtLeast(0.dp)
        RProgressBar(
            progress = fraction,
            height = 4.dp,
            trackColor = RTheme.colors.surfaceHigh,
            fillColor = RTheme.colors.ink
        )
        Box(
            Modifier
                .offset(x = trackMaxOffset * fraction)
                .size(thumbSize)
                .clip(CircleShape)
                .background(RTheme.colors.ink)
        )
    }
}

// -----------------------------------------------------------------------------
// Modal Sheet & Dialog (Borderless smooth elevated tonal planes)
// -----------------------------------------------------------------------------

@Composable
fun RModalSheet(
    onDismissRequest: () -> Unit,
    dismissEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val slideOffset = remember { Animatable(1f) }
    val dragPx = remember { Animatable(0f) }
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 120.dp.toPx() }

    LaunchedEffect(Unit) {
        slideOffset.animateTo(
            targetValue = 0f,
            animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
        )
    }

    fun dismiss() {
        if (!dismissEnabled) return
        scope.launch {
            slideOffset.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
            onDismissRequest()
        }
    }

    Dialog(
        onDismissRequest = { dismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(enabled = dismissEnabled) { dismiss() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            val scrimAlpha = (1f - slideOffset.value).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(RTheme.colors.scrim.copy(alpha = RTheme.colors.scrim.alpha * scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = dismissEnabled,
                        onClick = { dismiss() }
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .graphicsLayer {
                        translationY = slideOffset.value * size.height + dragPx.value.coerceAtLeast(0f)
                    }
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(RTheme.colors.surface)
                    .navigationBarsPadding()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(dismissEnabled) {
                            if (!dismissEnabled) return@pointerInput
                            detectDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        if (dragPx.value > dismissThresholdPx) {
                                            dismiss()
                                        } else {
                                            dragPx.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 500f))
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { dragPx.animateTo(0f) }
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                scope.launch {
                                    dragPx.snapTo((dragPx.value + dragAmount.y).coerceAtLeast(0f))
                                }
                            }
                        }
                        .padding(top = 12.dp, bottom = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(RTheme.colors.surfaceHighest)
                    )
                }
                CompositionLocalProvider(LocalRContentColor provides RTheme.colors.ink) {
                    content()
                }
            }
        }
    }
}

@Composable
fun RDialog(
    onDismissRequest: () -> Unit,
    title: String,
    text: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
    confirmLabel: String,
    onConfirm: () -> Unit,
    confirmContainerColor: Color = RTheme.colors.ink,
    confirmContentColor: Color = RTheme.colors.canvas,
    dismissLabel: String? = null,
    onDismiss: (() -> Unit)? = null
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 520f))
    }
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(RTheme.colors.scrim.copy(alpha = RTheme.colors.scrim.alpha * progress.value))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest
                )
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            RSurface(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val s = 0.94f + 0.06f * progress.value
                        scaleX = s
                        scaleY = s
                        alpha = progress.value
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(28.dp),
                color = RTheme.colors.surface,
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RText(title, style = RTheme.type.headlineSmall)
                    if (!text.isNullOrBlank()) {
                        RText(text, style = RTheme.type.bodyMedium, color = RTheme.colors.inkMuted)
                    }
                    content?.invoke(this)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (dismissLabel != null && onDismiss != null) {
                            RGhostButton(onClick = onDismiss, contentColor = RTheme.colors.inkMuted) {
                                RText(dismissLabel)
                            }
                        }
                        RButton(
                            onClick = onConfirm,
                            containerColor = confirmContainerColor,
                            contentColor = confirmContentColor,
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            RText(confirmLabel)
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Custom Pull-to-Refresh (pure nestedScroll, zero borders)
// -----------------------------------------------------------------------------

@Composable
fun RPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val thresholdPx = with(density) { 72.dp.toPx() }
    val maxPullPx = with(density) { 112.dp.toPx() }
    var pullPx by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(isRefreshing) {
        if (!isRefreshing && pullPx > 0f) {
            val anim = Animatable(pullPx)
            anim.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 480f)) {
                pullPx = value
            }
        }
    }

    val nestedScrollConnection = remember(isRefreshing, thresholdPx, maxPullPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0f && pullPx > 0f) {
                    val consumed = available.y.coerceAtLeast(-pullPx)
                    pullPx += consumed
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && !isRefreshing) {
                    val resisted = available.y * 0.45f
                    pullPx = (pullPx + resisted).coerceAtMost(maxPullPx)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullPx >= thresholdPx && !isRefreshing) {
                    onRefresh()
                    val anim = Animatable(pullPx)
                    anim.animateTo(with(density) { 48.dp.toPx() }, spring()) { pullPx = value }
                    return Velocity.Zero
                }
                if (pullPx > 0f) {
                    scope.launch {
                        val anim = Animatable(pullPx)
                        anim.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 480f)) {
                            pullPx = value
                        }
                    }
                }
                return Velocity.Zero
            }
        }
    }

    Box(
        modifier = modifier.nestedScroll(nestedScrollConnection)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, pullPx.roundToInt()) }
        ) {
            content()
        }
        val showIndicator = isRefreshing || pullPx > 8f
        if (showIndicator) {
            val indicatorY = if (isRefreshing) {
                with(density) { 12.dp.toPx() }
            } else {
                (pullPx * 0.5f - with(density) { 14.dp.toPx() }).coerceAtLeast(with(density) { 6.dp.toPx() })
            }
            RSurface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, indicatorY.roundToInt()) }
                    .alpha((pullPx / thresholdPx).coerceIn(if (isRefreshing) 1f else 0f, 1f)),
                shape = CircleShape,
                color = RTheme.colors.surfaceHigh
            ) {
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    if (isRefreshing) {
                        RLoadingDots(color = RTheme.colors.ink, dotSize = 5.dp)
                    } else {
                        val ready = pullPx >= thresholdPx
                        RText(
                            text = if (ready) "Release to refresh" else "Pull to refresh",
                            style = RTheme.type.labelSmall,
                            color = if (ready) RTheme.colors.ink else RTheme.colors.inkMuted
                        )
                    }
                }
            }
        }
    }
}
