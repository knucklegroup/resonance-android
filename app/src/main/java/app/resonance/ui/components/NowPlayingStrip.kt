package app.resonance.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.resonance.ui.NowPlaying
import app.resonance.ui.kit.RHairline
import app.resonance.ui.kit.RIcon
import app.resonance.ui.kit.RProgressBar
import app.resonance.ui.kit.RText
import app.resonance.ui.kit.rPressable
import app.resonance.ui.theme.RTheme

@Composable
fun NowPlayingStrip(
    nowPlaying: NowPlaying,
    artwork: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    floating: Boolean = false
) {
    val model = artwork ?: nowPlaying.artwork
    val interaction = remember { MutableInteractionSource() }
    val bg = if (floating) Color.Transparent else RTheme.colors.surface
    val rawProgress = if (nowPlaying.durationMs != null && nowPlaying.durationMs > 0L) {
        (nowPlaying.positionMs.toFloat() / nowPlaying.durationMs).coerceIn(0f, 1f)
    } else null
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress ?: 0f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "strip-progress"
    )

    Column(
        modifier
            .fillMaxWidth()
            .background(bg)
            .rPressable(interaction, pressedScale = 0.985f, onClick = onClick)
    ) {
        if (!floating && rawProgress != null) {
            RProgressBar(progress = animatedProgress, height = 2.5.dp, trackColor = RTheme.colors.surfaceHigh)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkImage(
                model = model,
                contentDescription = "Now playing artwork",
                modifier = Modifier.size(44.dp),
                cornerRadius = 11.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                RText(
                    text = nowPlaying.track,
                    style = RTheme.type.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = RTheme.colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                RText(
                    text = nowPlaying.artist,
                    style = RTheme.type.bodySmall,
                    color = RTheme.colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(12.dp))
            if (nowPlaying.isPlaying) {
                EqualizerBars()
            } else {
                RIcon(
                    Icons.Rounded.Pause,
                    contentDescription = "Paused",
                    tint = RTheme.colors.inkMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (floating && rawProgress != null) {
            RProgressBar(
                progress = animatedProgress,
                height = 3.dp,
                trackColor = RTheme.colors.surfaceHigh.copy(alpha = 0.6f),
                modifier = Modifier.padding(horizontal = 14.dp)
            )
            Spacer(Modifier.height(4.dp))
        }
        if (!floating) {
            RHairline()
        }
    }
}

@Composable
fun EqualizerBars(color: Color = RTheme.colors.accent) {
    val transition = rememberInfiniteTransition(label = "now-playing-eq")
    Row(
        Modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        repeat(3) { index ->
            val height by transition.animateFloat(
                initialValue = 4.5f,
                targetValue = 15.5f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 360 + index * 110,
                        delayMillis = index * 90,
                        easing = if (index == 1) LinearEasing else FastOutSlowInEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar-$index"
            )
            Box(
                Modifier
                    .width(3.dp)
                    .height(height.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}
