package app.resonance.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.resonance.R
import app.resonance.ui.kit.RButton
import app.resonance.ui.kit.RHairline
import app.resonance.ui.kit.RIcon
import app.resonance.ui.kit.RLoadingDots
import app.resonance.ui.kit.RSegmentedControl
import app.resonance.ui.kit.RSurface
import app.resonance.ui.kit.RText
import app.resonance.ui.kit.rPressable
import app.resonance.ui.theme.RTheme
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
    tint: Color = RTheme.colors.ink
) {
    RIcon(
        painter = painterResource(R.drawable.ic_resonance_logo),
        contentDescription = "Resonance",
        modifier = modifier.size(size),
        tint = tint
    )
}

@Composable
fun Wordmark(
    modifier: Modifier = Modifier,
    tint: Color = RTheme.colors.ink
) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        BrandMark(size = 24.dp, tint = tint)
        RText(
            text = "resonance",
            style = RTheme.type.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.7).sp
            ),
            color = tint
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            RText(
                text = title,
                style = RTheme.type.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = RTheme.colors.ink
            )
            if (!supporting.isNullOrBlank()) {
                RText(
                    text = supporting,
                    style = RTheme.type.bodySmall,
                    color = RTheme.colors.inkMuted,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        action?.invoke()
    }
}

@Composable
fun Eyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = RTheme.colors.accent
) {
    RText(
        text = text.uppercase(Locale.getDefault()),
        style = RTheme.type.labelSmall.copy(
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.0.sp
        ),
        color = color,
        modifier = modifier
    )
}

@Composable
fun ResonanceCard(
    modifier: Modifier = Modifier,
    color: Color = RTheme.colors.surface,
    @Suppress("UNUSED_PARAMETER") borderColor: Color = Color.Transparent,
    @Suppress("UNUSED_PARAMETER") lipColor: Color = Color.Transparent,
    @Suppress("UNUSED_PARAMETER") lipHeight: Dp = 0.dp,
    shape: Shape = RoundedCornerShape(22.dp),
    contentPadding: PaddingValues = PaddingValues(18.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    RSurface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = color,
        contentColor = RTheme.colors.ink,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = verticalArrangement,
            content = content
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = RTheme.colors.accent,
    container: Color = tint.copy(alpha = if (RTheme.dark) 0.14f else 0.11f)
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(container)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) RIcon(icon, null, tint = tint, modifier = Modifier.size(13.dp))
        RText(
            text = text,
            style = RTheme.type.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
fun ArtworkImage(
    model: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    fallbackIcon: ImageVector = Icons.Rounded.MusicNote
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier
            .clip(shape)
            .background(RTheme.colors.surfaceHigh),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = rememberDataUrlBitmap(model)
        val imageModel = remember(model) { model?.toCoilModel() }
        when {
            bitmap != null -> Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            imageModel != null -> {
                SubcomposeAsyncImage(
                    model = localArtworkRequest(imageModel),
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    loading = { SkeletonBox(modifier = Modifier.fillMaxSize(), shape = shape) },
                    error = { ArtworkFallback(fallbackIcon) }
                )
            }
            else -> ArtworkFallback(fallbackIcon)
        }
    }
}

@Composable
private fun localArtworkRequest(model: Any): ImageRequest {
    val context = LocalContext.current
    return remember(model) {
        ImageRequest.Builder(context)
            .data(model)
            .crossfade(180)
            .build()
    }
}

@Composable
fun ArtworkFallback(icon: ImageVector = Icons.Rounded.MusicNote) {
    Box(
        Modifier
            .fillMaxSize()
            .background(RTheme.colors.surfaceHigh),
        contentAlignment = Alignment.Center
    ) {
        RIcon(
            icon,
            null,
            tint = RTheme.colors.inkMuted.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxSize(0.36f)
        )
    }
}

@Composable
fun Avatar(
    image: String?,
    name: String?,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    bordered: Boolean = true
) {
    val shape = CircleShape
    val rim = RTheme.colors.imageRim
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(RTheme.colors.accentContainer),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = rememberDataUrlBitmap(image)
        val imageModel = remember(image) { image?.toCoilModel() }
        when {
            bitmap != null -> Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = name?.let { "$it profile picture" },
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            imageModel != null -> SubcomposeAsyncImage(
                model = localArtworkRequest(imageModel),
                contentDescription = name?.let { "$it profile picture" },
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                loading = { SkeletonCircle(size = size) },
                error = {
                    RText(
                        text = (name?.trim()?.firstOrNull()?.uppercaseChar() ?: '?').toString(),
                        style = RTheme.type.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = RTheme.colors.onAccentContainer
                    )
                }
            )
            else -> RText(
                text = (name?.trim()?.firstOrNull()?.uppercaseChar() ?: '?').toString(),
                style = RTheme.type.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = RTheme.colors.onAccentContainer
            )
        }
        if (bordered && RTheme.colors.imageRim != Color.Transparent) {
            Box(
                Modifier
                    .fillMaxSize()
                    .border(1.dp, rim, shape)
            )
        }
    }
}

@Composable
fun StatCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueColor: Color = RTheme.colors.ink
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        RText(
            text = value,
            style = RTheme.type.headlineSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        RText(
            text = label,
            style = RTheme.type.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = RTheme.colors.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatStrip(
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
    valueColor: Color = RTheme.colors.ink
) {
    ResonanceCard(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            items.forEachIndexed { index, (value, label) ->
                StatCell(value, label, Modifier.weight(1f), valueColor)
                if (index < items.lastIndex) {
                    Box(
                        Modifier
                            .padding(horizontal = 14.dp)
                            .width(0.75.dp)
                            .height(34.dp)
                            .background(RTheme.colors.hairline)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(RTheme.colors.surfaceHigh),
            contentAlignment = Alignment.Center
        ) {
            RIcon(icon, null, tint = RTheme.colors.ink, modifier = Modifier.size(24.dp))
        }
        RText(title, style = RTheme.type.headlineSmall, textAlign = TextAlign.Center)
        RText(
            body,
            style = RTheme.type.bodyMedium,
            color = RTheme.colors.inkMuted,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            RButton(onClick = onAction) {
                RText(actionLabel)
            }
        }
    }
}

@Composable
fun InlineMessage(
    text: String,
    modifier: Modifier = Modifier,
    error: Boolean = false
) {
    val container = if (error) RTheme.colors.dangerContainer else RTheme.colors.surfaceHigh
    val content = if (error) RTheme.colors.onDangerContainer else RTheme.colors.inkSecondary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(container)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        RIcon(
            Icons.Rounded.Info,
            null,
            tint = if (error) RTheme.colors.danger else RTheme.colors.inkMuted,
            modifier = Modifier.size(17.dp)
        )
        RText(text, style = RTheme.type.bodySmall, color = content)
    }
}

@Composable
fun TrackRow(
    track: String,
    artist: String,
    album: String?,
    artwork: String?,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    leading: (@Composable () -> Unit)? = null,
    showDivider: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier
                            .rPressable(interaction, pressedScale = 0.985f, onClick = onClick)
                            .clip(RoundedCornerShape(12.dp))
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leading?.invoke()
            ArtworkImage(
                model = artwork,
                contentDescription = "Artwork for $track by $artist",
                modifier = Modifier.size(52.dp),
                cornerRadius = 12.dp
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                RText(
                    text = track,
                    style = RTheme.type.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = RTheme.colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                RText(
                    text = listOfNotNull(
                        artist.takeIf { it.isNotBlank() },
                        album?.takeIf { it.isNotBlank() }
                    ).joinToString(" · "),
                    style = RTheme.type.bodySmall,
                    color = RTheme.colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!trailing.isNullOrBlank()) {
                Spacer(Modifier.width(10.dp))
                RText(
                    text = trailing,
                    style = RTheme.type.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        letterSpacing = 0.sp
                    ),
                    color = RTheme.colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showDivider) {
            RHairline(modifier = Modifier.padding(start = 66.dp))
        }
    }
}

@Composable
fun SwipeToDeleteScrobbleRow(
    itemKey: String,
    enabled: Boolean,
    revealed: Boolean,
    deleting: Boolean,
    foregroundColor: Color = RTheme.colors.canvas,
    onRevealChange: (Boolean) -> Unit,
    onDelete: () -> Unit,
    content: @Composable (onRowClickWrapper: (() -> Unit) -> () -> Unit) -> Unit
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val revealWidth = 76.dp
    val commitWidth = 154.dp
    val maxDragWidth = 186.dp
    val minPillSize = 48.dp

    val revealWidthPx = with(density) { revealWidth.toPx() }
    val commitWidthPx = with(density) { commitWidth.toPx() }
    val maxDragPx = with(density) { maxDragWidth.toPx() }
    val minPillPx = with(density) { minPillSize.toPx() }

    val offsetX = remember(itemKey) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var armedForCommit by remember(itemKey) { mutableStateOf(false) }

    val springSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    LaunchedEffect(revealed, revealWidthPx, itemKey, deleting) {
        if (deleting) return@LaunchedEffect
        val target = if (revealed && enabled) -revealWidthPx else 0f
        if (offsetX.targetValue != target) {
            offsetX.animateTo(target, springSpec)
        }
    }

    val wrapClick: (() -> Unit) -> () -> Unit = { originalClick ->
        {
            if (offsetX.value < -8f || revealed) {
                onRevealChange(false)
                scope.launch { offsetX.animateTo(0f, springSpec) }
            } else {
                originalClick()
            }
        }
    }

    // Track pull progress purely for smooth pill morphing.
    val dragDistance = (-offsetX.value).coerceAtLeast(0f)
    val revealProgress = (dragDistance / revealWidthPx).coerceIn(0f, 1f)
    val pillWidthDp = with(density) {
        (minPillPx + (dragDistance - revealWidthPx).coerceAtLeast(0f) * 0.88f)
            .coerceAtMost(maxDragPx - with(density) { 12.dp.toPx() })
            .toDp()
    }
    val dangerColor = RTheme.colors.danger
    val onDangerColor = RTheme.colors.onDanger
    val softDangerBg = dangerColor.copy(alpha = if (RTheme.dark) 0.18f else 0.13f)
    val targetPillColor = when {
        deleting || armedForCommit || revealed -> dangerColor
        else -> lerp(softDangerBg, dangerColor, ((revealProgress - 0.35f) / 0.65f).coerceIn(0f, 1f))
    }
    val animatedPillBg by animateColorAsState(
        targetValue = targetPillColor,
        animationSpec = tween(durationMillis = 150),
        label = "swipe-pill-bg"
    )
    val targetIconTint = when {
        deleting || armedForCommit || revealed || revealProgress > 0.62f -> onDangerColor
        else -> dangerColor
    }
    val animatedIconTint by animateColorAsState(
        targetValue = targetIconTint,
        animationSpec = tween(durationMillis = 150),
        label = "swipe-icon-tint"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clipToBounds()
    ) {
        if (enabled && (dragDistance > 1f || revealed || deleting)) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .width(pillWidthDp)
                    .height(minPillSize)
                    .graphicsLayer {
                        val popScale = when {
                            deleting -> 1f
                            armedForCommit -> 1.06f
                            else -> 0.72f + 0.28f * revealProgress
                        }
                        scaleX = popScale
                        scaleY = popScale
                        alpha = (revealProgress * 1.6f).coerceIn(0f, 1f)
                    }
                    .clip(CircleShape)
                    .background(animatedPillBg)
                    .clickable(enabled = !deleting) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDelete()
                    },
                contentAlignment = Alignment.Center
            ) {
                if (deleting) {
                    RLoadingDots(color = onDangerColor, dotSize = 5.dp)
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = if (armedForCommit) 14.dp else 0.dp)
                    ) {
                        RIcon(
                            imageVector = if (armedForCommit || revealProgress > 0.7f) {
                                Icons.Rounded.Delete
                            } else {
                                Icons.Rounded.DeleteOutline
                            },
                            contentDescription = "Delete scrobble",
                            tint = animatedIconTint,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    val iconScale = if (armedForCommit) 1.15f else 0.85f + 0.15f * revealProgress
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        if (armedForCommit) {
                            RText(
                                text = "Release",
                                style = RTheme.type.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = onDangerColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .background(foregroundColor)
                .then(
                    if (!enabled || deleting) {
                        Modifier
                    } else {
                        Modifier.pointerInput(itemKey, revealWidthPx, commitWidthPx) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var dragging = false
                                var decided = false
                                var totalX = 0f
                                var totalY = 0f
                                var crossedCommit = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    val dx = change.positionChange().x
                                    val dy = change.positionChange().y
                                    if (!decided) {
                                        totalX += dx
                                        totalY += dy
                                        val slop = viewConfiguration.touchSlop
                                        if (abs(totalX) > slop || abs(totalY) > slop) {
                                            decided = true
                                            // Require clear horizontal intent so vertical scrolling stays effortless.
                                            val isHorizontal = abs(totalX) > abs(totalY) * 1.25f
                                            dragging = isHorizontal && (offsetX.value < -2f || totalX < 0f)
                                            if (!dragging) break
                                        }
                                    }
                                    if (dragging) {
                                        change.consume()
                                        val rawNext = offsetX.value + dx
                                        val clamped = if (rawNext < -revealWidthPx) {
                                            // Soft elastic rubber-band past reveal toward full-swipe commit.
                                            val over = (-rawNext) - revealWidthPx
                                            val damped = over * 0.72f
                                            -(revealWidthPx + damped).coerceAtMost(maxDragPx)
                                        } else {
                                            rawNext.coerceIn(-maxDragPx, 0f)
                                        }
                                        val nowArmed = (-clamped) >= commitWidthPx
                                        if (nowArmed != crossedCommit) {
                                            crossedCommit = nowArmed
                                            armedForCommit = nowArmed
                                            haptic.performHapticFeedback(
                                                if (nowArmed) HapticFeedbackType.LongPress
                                                else HapticFeedbackType.TextHandleMove
                                            )
                                        }
                                        scope.launch { offsetX.snapTo(clamped) }
                                    }
                                }
                                if (decided && dragging) {
                                    val currentDrag = -offsetX.value
                                    armedForCommit = false
                                    when {
                                        currentDrag >= commitWidthPx -> {
                                            onRevealChange(false)
                                            scope.launch {
                                                offsetX.animateTo(-maxDragPx, tween(durationMillis = 120))
                                            }
                                            onDelete()
                                        }
                                        currentDrag >= revealWidthPx * 0.38f -> {
                                            onRevealChange(true)
                                            scope.launch { offsetX.animateTo(-revealWidthPx, springSpec) }
                                        }
                                        else -> {
                                            onRevealChange(false)
                                            scope.launch { offsetX.animateTo(0f, springSpec) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                )
        ) {
            content(wrapClick)
        }
    }
}

@Composable
fun DetailRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RText(
            label,
            style = RTheme.type.bodyMedium,
            color = RTheme.colors.inkMuted,
            modifier = Modifier.weight(1f)
        )
        RText(
            value,
            style = RTheme.type.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = RTheme.colors.ink,
            textAlign = TextAlign.End
        )
    }
}

@Composable
fun PeriodSelector(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    RSegmentedControl(
        options = options,
        selected = selected,
        onSelect = onSelect,
        modifier = modifier
    )
}

@Composable
fun PageLoading(label: String, modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ShimmerRefreshBar()
        repeat(4) { index ->
            TrackRowSkeleton(
                showDivider = index < 3,
                titleWidth = if (index % 2 == 0) 0.62f else 0.48f,
                subtitleWidth = 0.38f,
                brush = brush
            )
        }
    }
}

private fun String.toCoilModel(): Any? {
    val value = trim()
    if (value.isBlank() || value == "null" || value.startsWith("data:image/")) return null
    return when {
        value.startsWith("/") -> File(value)
        value.startsWith("file:", ignoreCase = true) -> Uri.parse(value).path?.let(::File) ?: value
        else -> value
    }
}

private fun decodeDataUrl(dataUrl: String): Bitmap? {
    val payload = dataUrl.substringAfter(',', "").trim()
    if (payload.isBlank()) return null
    val bytes = runCatching { Base64.decode(payload, Base64.DEFAULT) }.getOrNull() ?: return null
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}

@Composable
private fun rememberDataUrlBitmap(source: String?): Bitmap? {
    val data = source?.takeIf { it.startsWith("data:image/") }
    return produceState<Bitmap?>(initialValue = null, data) {
        value = if (data == null) null else withContext(Dispatchers.Default) { decodeDataUrl(data) }
    }.value
}

fun formatCount(value: Long): String {
    return when {
        value >= 1_000_000 -> String.format(Locale.US, "%.1fm", value / 1_000_000.0)
        value >= 100_000 -> String.format(Locale.US, "%.0fk", value / 1_000.0)
        value >= 10_000 -> String.format(Locale.US, "%.1fk", value / 1_000.0)
        else -> NumberFormat.getIntegerInstance().format(value)
    }
}

fun formatMinutes(minutes: Long): String {
    if (minutes < 60) return "$minutes min"
    val hours = minutes / 60
    val rest = minutes % 60
    return if (rest == 0L) "${formatCount(hours)}h" else "${hours}h ${rest}m"
}

fun formatScore(score: Double): String = "${(score.coerceIn(0.0, 1.0) * 100).roundToInt()}%"

fun formatListenTime(iso: String): String {
    val parsed = parseListenTime(iso) ?: return iso.take(16).replace("T", " · ")
    return parsed.atZoneSameInstant(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
}

fun dayHeader(iso: String): String {
    val parsed = parseListenTime(iso) ?: return iso.take(10)
    val date = parsed.atZoneSameInstant(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    return when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
    }
}

fun memberSince(epochSeconds: Long?): String? {
    if (epochSeconds == null || epochSeconds <= 0L) return null
    val date = Instant.ofEpochSecond(epochSeconds).atZone(ZoneId.systemDefault()).toLocalDate()
    return "Member since " + date.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()))
}

private fun parseListenTime(iso: String): OffsetDateTime? = runCatching {
    OffsetDateTime.parse(iso)
}.getOrNull()

@Composable
fun DestinationTitle(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            RText(
                title,
                style = RTheme.type.headlineLarge,
                color = RTheme.colors.ink
            )
            RText(
                subtitle,
                style = RTheme.type.bodyMedium,
                color = RTheme.colors.inkMuted
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun BrandHeader(
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Wordmark(Modifier.weight(1f))
        trailing?.invoke()
    }
}
