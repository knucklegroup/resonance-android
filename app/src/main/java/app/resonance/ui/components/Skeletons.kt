package app.resonance.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.resonance.ui.kit.RHairline
import app.resonance.ui.kit.RSurface
import app.resonance.ui.theme.RTheme

/**
 * Shared directional shimmer brush tuned for matte dark and warm cotton light
 * surfaces with zero Material 3 dependencies.
 */
@Composable
fun rememberSkeletonBrush(): Brush {
    val base = RTheme.colors.skeletonBase
    val highlight = RTheme.colors.skeletonHighlight

    val transition = rememberInfiniteTransition(label = "resonance-shimmer")
    val progress by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "resonance-shimmer-x"
    )
    val startX = progress * 900f
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(startX - 280f, 0f),
        end = Offset(startX + 280f, 180f)
    )
}

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    brush: Brush = rememberSkeletonBrush()
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}

@Composable
fun SkeletonLine(
    widthFraction: Float = 1f,
    height: Dp = 12.dp,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(6.dp),
    brush: Brush = rememberSkeletonBrush()
) {
    SkeletonBox(
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .height(height),
        shape = shape,
        brush = brush
    )
}

@Composable
fun SkeletonCircle(
    size: Dp,
    modifier: Modifier = Modifier,
    brush: Brush = rememberSkeletonBrush()
) {
    SkeletonBox(
        modifier = modifier.size(size),
        shape = CircleShape,
        brush = brush
    )
}

@Composable
fun ShimmerRefreshBar(modifier: Modifier = Modifier) {
    // Pulsing audio-waveform buffer pill instead of a horizontal line bar.
    val transition = rememberInfiniteTransition(label = "resonance-wave-buffer")
    val heights = listOf(6f, 12f, 16f, 12f, 6f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(RTheme.colors.surfaceHigh)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            heights.forEachIndexed { index, peak ->
                val pulse by transition.animateFloat(
                    initialValue = 0.28f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = 520,
                            delayMillis = index * 85,
                            easing = FastOutSlowInEasing
                        ),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "wave-bar-$index"
                )
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height((4f + (peak - 4f) * pulse).dp)
                        .clip(CircleShape)
                        .background(RTheme.colors.accent.copy(alpha = 0.45f + 0.55f * pulse))
                )
            }
        }
    }
}

@Composable
fun TrackRowSkeleton(
    modifier: Modifier = Modifier,
    showDivider: Boolean = false,
    titleWidth: Float = 0.58f,
    subtitleWidth: Float = 0.42f,
    brush: Brush = rememberSkeletonBrush()
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SkeletonBox(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(10.dp),
                brush = brush
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                SkeletonLine(widthFraction = titleWidth, height = 13.dp, brush = brush)
                SkeletonLine(widthFraction = subtitleWidth, height = 10.dp, brush = brush)
            }
            Spacer(Modifier.width(12.dp))
            SkeletonBox(
                modifier = Modifier
                    .width(34.dp)
                    .height(11.dp),
                shape = RoundedCornerShape(5.dp),
                brush = brush
            )
        }
        if (showDivider) {
            RHairline(modifier = Modifier.padding(start = 60.dp))
        }
    }
}

@Composable
fun HomeStatsSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(102.dp),
            shape = RoundedCornerShape(24.dp),
            brush = brush
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SkeletonBox(
                modifier = Modifier
                    .weight(1f)
                    .height(84.dp),
                shape = RoundedCornerShape(22.dp),
                brush = brush
            )
            SkeletonBox(
                modifier = Modifier
                    .weight(1f)
                    .height(84.dp),
                shape = RoundedCornerShape(22.dp),
                brush = brush
            )
        }
    }
}

@Composable
fun HomeRecentSkeleton(
    count: Int = 5,
    modifier: Modifier = Modifier
) {
    val brush = rememberSkeletonBrush()
    val widths = listOf(0.64f to 0.44f, 0.52f to 0.38f, 0.71f to 0.48f, 0.46f to 0.34f, 0.60f to 0.42f)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Top
    ) {
        repeat(count) { index ->
            val (t, s) = widths[index % widths.size]
            TrackRowSkeleton(
                showDivider = index < count - 1,
                titleWidth = t,
                subtitleWidth = s,
                brush = brush
            )
        }
    }
}

@Composable
fun HomeRecommendationsSkeleton(
    count: Int = 3,
    modifier: Modifier = Modifier
) {
    val brush = rememberSkeletonBrush()
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
        userScrollEnabled = false
    ) {
        items(count) {
            Column(
                modifier = Modifier.width(192.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    shape = RoundedCornerShape(22.dp),
                    brush = brush
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SkeletonLine(widthFraction = 0.76f, height = 13.dp, brush = brush)
                    SkeletonLine(widthFraction = 0.50f, height = 10.dp, brush = brush)
                    Spacer(Modifier.height(2.dp))
                    SkeletonLine(widthFraction = 1f, height = 3.dp, brush = brush)
                }
            }
        }
    }
}

@Composable
fun StatsPortraitSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ResonanceCard(
            color = RTheme.colors.surfaceRaised,
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(Modifier.width(92.dp).height(10.dp), RoundedCornerShape(5.dp), brush)
                    SkeletonBox(Modifier.width(126.dp).height(38.dp), RoundedCornerShape(10.dp), brush)
                    SkeletonBox(Modifier.width(84.dp).height(11.dp), RoundedCornerShape(5.dp), brush)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(Modifier.width(62.dp).height(10.dp), RoundedCornerShape(5.dp), brush)
                    SkeletonBox(Modifier.width(86.dp).height(24.dp), RoundedCornerShape(8.dp), brush)
                    SkeletonBox(Modifier.width(74.dp).height(11.dp), RoundedCornerShape(5.dp), brush)
                }
            }
            RHairline()
            Row(Modifier.fillMaxWidth()) {
                repeat(3) { i ->
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkeletonLine(0.55f, 20.dp, brush = brush)
                        SkeletonLine(0.65f, 10.dp, brush = brush)
                    }
                    if (i < 2) {
                        Box(
                            Modifier
                                .padding(horizontal = 12.dp)
                                .width(1.dp)
                                .height(30.dp)
                                .background(RTheme.colors.hairline)
                        )
                    }
                }
            }
            RHairline()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SkeletonBox(Modifier.width(104.dp).height(14.dp), RoundedCornerShape(6.dp), brush)
                SkeletonBox(Modifier.width(132.dp).height(12.dp), RoundedCornerShape(6.dp), brush)
            }
        }
        ResonanceCard(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkeletonBox(Modifier.width(58.dp).height(10.dp), RoundedCornerShape(5.dp), brush)
                    SkeletonBox(Modifier.width(118.dp).height(16.dp), RoundedCornerShape(6.dp), brush)
                }
                SkeletonBox(Modifier.width(88.dp).height(24.dp), CircleShape, brush)
            }
            SkeletonBox(Modifier.fillMaxWidth().height(84.dp), RoundedCornerShape(10.dp), brush)
        }
        ResonanceCard(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBox(Modifier.width(110.dp).height(10.dp), RoundedCornerShape(5.dp), brush)
            SkeletonBox(Modifier.width(142.dp).height(16.dp), RoundedCornerShape(6.dp), brush)
            SkeletonBox(Modifier.fillMaxWidth().height(92.dp), RoundedCornerShape(10.dp), brush)
        }
        ResonanceCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(4) { i ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SkeletonBox(Modifier.size(30.dp), RoundedCornerShape(9.dp), brush)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        SkeletonLine(0.68f - i * 0.08f, 13.dp, brush = brush)
                        SkeletonLine(0.92f - i * 0.14f, 4.dp, shape = CircleShape, brush = brush)
                    }
                    Spacer(Modifier.width(10.dp))
                    SkeletonBox(Modifier.width(28.dp).height(12.dp), RoundedCornerShape(5.dp), brush)
                }
            }
        }
    }
}

@Composable
fun HistoryListSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            brush = brush
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(58.dp, 72.dp, 84.dp, 68.dp).forEach { w ->
                SkeletonBox(Modifier.width(w).height(34.dp), CircleShape, brush)
            }
        }
        Spacer(Modifier.height(6.dp))
        SkeletonBox(Modifier.width(64.dp).height(13.dp), RoundedCornerShape(5.dp), brush)
        repeat(4) { index ->
            TrackRowSkeleton(
                showDivider = index < 3,
                titleWidth = if (index % 2 == 0) 0.62f else 0.48f,
                subtitleWidth = if (index % 2 == 0) 0.42f else 0.35f,
                brush = brush
            )
        }
        Spacer(Modifier.height(6.dp))
        SkeletonBox(Modifier.width(86.dp).height(13.dp), RoundedCornerShape(5.dp), brush)
        repeat(3) { index ->
            TrackRowSkeleton(
                showDivider = index < 2,
                titleWidth = if (index == 1) 0.72f else 0.54f,
                subtitleWidth = 0.40f,
                brush = brush
            )
        }
    }
}

@Composable
fun ArtistPageSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(6) { index ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkeletonBox(Modifier.width(22.dp).height(14.dp), RoundedCornerShape(4.dp), brush)
                Spacer(Modifier.width(10.dp))
                SkeletonBox(Modifier.size(48.dp), RoundedCornerShape(10.dp), brush)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkeletonLine(if (index % 2 == 0) 0.65f else 0.50f, 13.dp, brush = brush)
                    SkeletonLine(if (index % 2 == 0) 0.38f else 0.46f, 10.dp, brush = brush)
                }
                Spacer(Modifier.width(10.dp))
                SkeletonBox(Modifier.width(34.dp).height(12.dp), RoundedCornerShape(5.dp), brush)
            }
        }
    }
}

@Composable
fun ArtistFactsSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                repeat(2) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SkeletonLine(0.45f, height = 10.dp, brush = brush)
                        SkeletonLine(0.75f, height = 14.dp, brush = brush)
                    }
                }
            }
        }
        SkeletonLine(0.95f, height = 12.dp, brush = brush)
        SkeletonLine(0.72f, height = 12.dp, brush = brush)
    }
}

@Composable
fun FriendStatsSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            shape = RoundedCornerShape(20.dp),
            brush = brush
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(3) {
                SkeletonBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    brush = brush
                )
            }
        }
    }
}

@Composable
fun FriendRecentSkeleton(count: Int = 5, modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    Column(modifier = modifier.padding(horizontal = 16.dp)) {
        repeat(count) { index ->
            TrackRowSkeleton(
                showDivider = index < count - 1,
                titleWidth = if (index % 2 == 0) 0.62f else 0.50f,
                subtitleWidth = 0.42f,
                brush = brush
            )
        }
    }
}
