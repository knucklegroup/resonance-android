package app.resonance.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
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
import kotlinx.coroutines.delay
import java.net.URLEncoder

private val DiscEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Floating spinning vinyl disc pinned above the bottom navigation bar while a profile owner
 * is actively scrobbling/playing a track. On profile open, slides the track name out from
 * behind the disc right-to-left and tucks it back in after ~3.5 seconds.
 */
@Composable
fun NowPlayingDisc(
    visible: Boolean,
    artwork: String?,
    track: String,
    artist: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    revealKey: String = ""
) {
    val transition = rememberInfiniteTransition(label = "now-playing-disc-spin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "disc-rotation"
    )
    val bgColor = MaterialTheme.colorScheme.background
    val ringColor = MaterialTheme.colorScheme.outlineVariant

    var showTrackReveal by remember { mutableStateOf(false) }
    var activeVisitToken by remember { mutableIntStateOf(0) }
    var revealedVisitToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(isActive, revealKey) {
        if (isActive) {
            activeVisitToken++
        } else {
            showTrackReveal = false
        }
    }

    LaunchedEffect(activeVisitToken, isActive, visible, track.isNotBlank()) {
        val canReveal = activeVisitToken > 0 && isActive && visible && track.isNotBlank()
        if (!canReveal || revealedVisitToken == activeVisitToken) {
            showTrackReveal = false
            return@LaunchedEffect
        }
        delay(220L)
        revealedVisitToken = activeVisitToken
        try {
            showTrackReveal = true
            delay(3500L)
        } finally {
            showTrackReveal = false
        }
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.CenterEnd
    ) {
        // Track name pill emerging right-to-left from behind the center of the disc
        AnimatedVisibility(
            visible = visible && showTrackReveal && track.isNotBlank(),
            modifier = Modifier
                .padding(end = 30.dp)
                .drawWithContent {
                    clipRect(
                        left = -24.dp.toPx(),
                        top = -24.dp.toPx(),
                        right = size.width,
                        bottom = size.height + 24.dp.toPx()
                    ) {
                        this@drawWithContent.drawContent()
                    }
                },
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(durationMillis = 420, easing = DiscEaseOut)
            ) + fadeIn(animationSpec = tween(durationMillis = 220)),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(durationMillis = 220, delayMillis = 120))
        ) {
            Surface(
                modifier = Modifier
                    .height(44.dp)
                    .widthIn(min = 96.dp, max = 264.dp),
                shape = RoundedCornerShape(
                    topStart = 22.dp,
                    bottomStart = 22.dp,
                    topEnd = 0.dp,
                    bottomEnd = 0.dp
                ),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                ),
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onClick)
                        .padding(start = 14.dp, end = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EqualizerBars(color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = track,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(220, easing = DiscEaseOut)) +
                scaleIn(initialScale = 0.9f, animationSpec = tween(220, easing = DiscEaseOut)),
            exit = fadeOut(tween(180, easing = DiscEaseOut)) +
                scaleOut(targetScale = 0.9f, animationSpec = tween(180, easing = DiscEaseOut))
        ) {
            Surface(
                modifier = Modifier
                    .size(60.dp)
                    .semantics {
                        contentDescription = "Now playing: $track by $artist. Tap for track details."
                    },
                shape = CircleShape,
                color = bgColor,
                shadowElevation = 6.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .border(2.dp, bgColor, CircleShape)
                        .clickable(role = Role.Button, onClick = onClick)
                        .rotate(angle),
                    contentAlignment = Alignment.Center
                ) {
                    if (!artwork.isNullOrBlank()) {
                        ArtworkImage(
                            model = artwork,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 30.dp
                        )
                    } else {
                        // Tonal vinyl fallback without multi-hue gradients
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.sweepGradient(
                                        listOf(
                                            Color(0xFF1A2026),
                                            Color(0xFF283038),
                                            Color(0xFF14191F),
                                            Color(0xFF283038),
                                            Color(0xFF1A2026)
                                        )
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .border(1.dp, ringColor, CircleShape)
                        )
                    }

                    // Subtle groove border and center spindle hole matching screen background
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.42f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(bgColor)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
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
                    Text(
                        text = track,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!album.isNullOrBlank()) {
                        Text(
                            text = album,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Text(
                text = if (isLive) {
                    "Playing now on $friendName (@$friendUsername)"
                } else {
                    "Played by $friendName (@$friendUsername)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = ::openStreamSearch,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Open track")
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Close")
                }
            }
        }
    }
}
