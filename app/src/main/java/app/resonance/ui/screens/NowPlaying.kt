package app.resonance.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import app.resonance.ui.kit.RButton
import app.resonance.ui.kit.RGhostButton
import app.resonance.ui.kit.RIcon
import app.resonance.ui.kit.RModalSheet
import app.resonance.ui.kit.RSurface
import app.resonance.ui.kit.RText
import app.resonance.ui.theme.RTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.resonance.ui.components.ArtworkImage
import app.resonance.ui.components.EqualizerBars
import app.resonance.ui.components.Eyebrow
import app.resonance.ui.components.pressFeedback
import java.net.URLEncoder

/**
 * A compact now-playing block that belongs to the profile's identity area.
 * The cover is a plain, slowly rotating circle - no vinyl grooves or spindle
 * hole - and the track and artist sit beside it like the taste-overlap card.
 */
@Composable
fun InlineNowPlayingBlock(
    artwork: String?,
    track: String,
    artist: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val colors = RTheme.colors
    val cardColor by animateColorAsState(
        targetValue = if (hovered) colors.surfaceHigh else colors.surfaceRaised,
        label = "now-playing-card"
    )
    val dark = app.resonance.ui.theme.LocalResonanceDarkTheme.current
    val shape = RoundedCornerShape(22.dp)
    val angle = remember { Animatable(0f) }
    LaunchedEffect(isActive) {
        if (isActive) {
            angle.animateTo(
                targetValue = angle.value + 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 9000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                )
            )
        }
    }

    RSurface(
        modifier = modifier
            .fillMaxWidth()
            .pressFeedback(interaction, pressedScale = 0.985f, hoverScale = 1.0f),
        shape = shape,
        color = cardColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .semantics {
                    contentDescription =
                        "Now playing: $track by $artist. Tap for track details."
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceHighest)
            ) {
                ArtworkImage(
                    model = artwork,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .rotate(angle.value),
                    cornerRadius = 999.dp
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RText(
                        text = "Now Playing",
                        style = RTheme.type.labelSmall.copy(
                            fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp),
                            letterSpacing = androidx.compose.ui.unit.TextUnit(0.25f, androidx.compose.ui.unit.TextUnitType.Sp),
                            fontWeight = FontWeight.Bold
                        ),
                        color = colors.accent
                    )
                    EqualizerBars(
                        color = if (dark) colors.accent else colors.accent.copy(alpha = 0.9f)
                    )
                }
                RText(
                    text = track,
                    style = RTheme.type.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                RText(
                    text = artist,
                    style = RTheme.type.bodySmall,
                    color = colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun FriendNowPlayingSheet(
    friendName: String,
    friendUsername: String,
    track: String,
    artist: String,
    album: String?,
    artwork: String?,
    eyebrow: String = "Now playing",
    isLive: Boolean = true,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    fun openStreamSearch() {
        val query = URLEncoder.encode("$track $artist".trim(), Charsets.UTF_8.name())
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://music.youtube.com/search?q=$query")
        )
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            runCatching {
                context.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.youtube.com/results?search_query=$query")
                    )
                )
            }
        }
    }

    RModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkImage(
                    model = artwork,
                    contentDescription = "Artwork for $track by $artist",
                    modifier = Modifier.size(88.dp),
                    cornerRadius = 12.dp
                )
                Spacer(Modifier.width(16.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow(eyebrow)
                        Spacer(Modifier.weight(1f))
                        if (isLive) EqualizerBars()
                    }
                    RText(
                        text = track,
                        style = RTheme.type.titleLarge.copy(fontWeight = FontWeight.Medium),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    RText(
                        text = artist,
                        style = RTheme.type.bodyMedium,
                        color = RTheme.colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!album.isNullOrBlank()) {
                        RText(
                            text = album,
                            style = RTheme.type.bodySmall,
                            color = RTheme.colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            RText(
                text = if (isLive) {
                    "Playing now on $friendName (@$friendUsername)"
                } else {
                    "Played by $friendName (@$friendUsername)"
                },
                style = RTheme.type.bodySmall,
                color = RTheme.colors.inkMuted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RButton(
                    onClick = ::openStreamSearch,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    RIcon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    RText("Open track")
                }
                RGhostButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    RText("Close")
                }
            }
        }
    }
}
