package app.resonance.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.BottomSheetDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.resonance.data.SecureStore
import app.resonance.data.songdetails.ArtistCredits
import app.resonance.data.songdetails.SongDetails
import app.resonance.data.songdetails.SongDetailsKeys
import app.resonance.data.songdetails.SongDetailsLoadState
import app.resonance.data.songdetails.SongDetailsRepository
import app.resonance.data.songdetails.SongSeed
import app.resonance.data.songdetails.StreamingLink
import app.resonance.data.songdetails.StreamingLinkBuilder
import app.resonance.data.songdetails.StreamingService
import app.resonance.data.songdetails.toSongSeed

private val SheetEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongDetailsSheet(
    seed: SongSeed,
    store: SecureStore,
    onDismiss: () -> Unit,
    onOpenArtist: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val enrichedSeed = remember(seed.cacheKey) { enrichSeedFromRecommendations(seed, store) }
    val repository = remember(context) {
        SongDetailsRepository.shared(context) { store.fetchSongDetailsOnline() }
    }
    var details by remember(enrichedSeed.cacheKey) {
        mutableStateOf(SongDetails.fromSeed(enrichedSeed, SongDetailsLoadState.LOADING))
    }
    var launchError by remember(enrichedSeed.cacheKey) { mutableStateOf<String?>(null) }
    var artistExpanded by rememberSaveable(enrichedSeed.cacheKey) { mutableStateOf(false) }

    val installedServices = remember(context) {
        detectInstalledStreamingServices(context.packageManager)
    }
    val preferredService = remember(store.preferredStreamingServiceKey()) {
        StreamingService.fromKey(store.preferredStreamingServiceKey())
    }

    LaunchedEffect(enrichedSeed.cacheKey) {
        repository.observeSongDetails(enrichedSeed).collect { updated ->
            details = updated
        }
    }

    val links = remember(
        details.exactLinks,
        details.artist,
        details.title,
        preferredService,
        installedServices
    ) {
        StreamingLinkBuilder.resolveLinks(
            exactLinks = details.exactLinks,
            artist = details.artist,
            track = details.title,
            preferredService = preferredService,
            installedServices = installedServices
        )
    }

    val openStreamingLink: (StreamingLink) -> Unit = { link ->
        launchError = null
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link.url))
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            launchError = "No app or browser is available to open ${link.service.displayName}."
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header: cover art, title, artist, album/match metadata
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkImage(
                    model = details.coverUrl,
                    contentDescription = "Cover art for ${details.title}",
                    modifier = Modifier.size(88.dp),
                    cornerRadius = 12.dp
                )
                Spacer(Modifier.width(16.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = details.title,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = details.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaLine = listOfNotNull(
                        details.album?.takeIf { it.isNotBlank() },
                        seed.matchScore?.let { "${formatScore(it)} match" }
                    ).joinToString(" · ")
                    if (metaLine.isNotBlank()) {
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!details.statusMessage.isNullOrBlank()) {
                InlineMessage(
                    text = details.statusMessage.orEmpty(),
                    error = details.loadState == SongDetailsLoadState.ERROR
                )
            }

            // Info cards: Released & Genre
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                InfoMetricCard(
                    label = "Released",
                    value = details.releaseYear?.toString(),
                    loading = details.loadState == SongDetailsLoadState.LOADING && details.releaseYear == null,
                    modifier = Modifier.weight(1f)
                )
                InfoMetricCard(
                    label = "Genre",
                    value = details.genre,
                    loading = details.loadState == SongDetailsLoadState.LOADING && details.genre.isNullOrBlank(),
                    modifier = Modifier.weight(1.4f)
                )
            }

            // Artist info card with expandable summary
            ArtistInfoCard(
                artistNames = ArtistCredits.names(details.artist),
                summary = details.artistSummary,
                loading = details.loadState == SongDetailsLoadState.LOADING && details.artistSummary.isNullOrBlank(),
                expanded = artistExpanded,
                onToggleExpand = { artistExpanded = !artistExpanded },
                onOpenArtist = { name -> onOpenArtist(name) }
            )

            // Listen row
            if (links.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Listen",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (details.exactLinks.isNotEmpty()) "Opens in app or web" else "Search links",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(links, key = { it.service.key }) { link ->
                            StreamingServiceChip(
                                link = link,
                                onClick = { openStreamingLink(link) }
                            )
                        }
                    }
                }
            }

            if (!launchError.isNullOrBlank()) {
                InlineMessage(text = launchError.orEmpty(), error = true)
            }
        }
    }
}

@Composable
private fun InfoMetricCard(
    label: String,
    value: String?,
    loading: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (loading) {
                SkeletonBar(widthFraction = 0.65f, heightDp = 18)
            } else {
                Text(
                    text = value?.takeIf { it.isNotBlank() } ?: "Unavailable",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (value.isNullOrBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ArtistInfoCard(
    artistNames: List<String>,
    summary: String?,
    loading: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenArtist: (String) -> Unit = {}
) {
    var hasOverflow by remember(summary) { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(durationMillis = 220, easing = SheetEaseOut)),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (artistNames.size > 1) "Artists" else "Artist",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (artistNames.isEmpty()) {
                        Text(
                            text = "Unknown artist",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (hasOverflow || expanded) {
                    TextButton(
                        onClick = onToggleExpand,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(if (expanded) "Less" else "More")
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            // One row per credited artist so a duet or multi-artist record never forces a guess.
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                artistNames.forEach { name ->
                    ArtistCreditRow(name = name, onClick = { onOpenArtist(name) })
                }
            }
            when {
                loading -> {
                    SkeletonBar(widthFraction = 0.92f, heightDp = 14)
                    SkeletonBar(widthFraction = 0.68f, heightDp = 14)
                }
                summary.isNullOrBlank() -> {
                    Text(
                        text = "No artist notes available for this recording.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (expanded) 10 else 2,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { result ->
                            if (!expanded) hasOverflow = result.hasVisualOverflow
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistCreditRow(name: String, onClick: () -> Unit) {
    val interaction = remember(name) { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = "Open $name artist page",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun StreamingServiceChip(
    link: StreamingLink,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(44.dp)
            .pressFeedback(interaction, pressedScale = 0.90f, hoverScale = 1.04f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        StreamingServiceIcon(
            service = link.service,
            contentDescription = if (link.isExact) {
                "Open in ${link.service.displayName}"
            } else {
                "Search ${link.service.displayName}"
            },
            modifier = Modifier.size(36.dp)
        )
    }
}

@Composable
private fun SkeletonBar(widthFraction: Float, heightDp: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(heightDp.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    )
}

fun detectInstalledStreamingServices(packageManager: PackageManager): Set<StreamingService> {
    return StreamingService.entries.filterTo(linkedSetOf()) { service ->
        runCatching {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(service.packageName, 0)
            true
        }.getOrDefault(false)
    }
}

fun Context.installedStreamingServices(): Set<StreamingService> =
    detectInstalledStreamingServices(packageManager)

private fun enrichSeedFromRecommendations(seed: SongSeed, store: SecureStore): SongSeed {
    if (!seed.genre.isNullOrBlank() && seed.releaseYear != null && !seed.isrc.isNullOrBlank()) {
        return seed
    }
    val username = store.username()?.takeIf { it.isNotBlank() } ?: return seed
    val items = store.cachedRecommendations(username)?.optJSONArray("items") ?: return seed
    val targetArtist = SongDetailsKeys.normalize(seed.artist)
    val targetTitle = SongDetailsKeys.normalize(seed.title)
    val targetIsrc = seed.isrc?.trim()?.uppercase()

    for (i in 0 until items.length()) {
        val candidate = items.optJSONObject(i)?.toSongSeed() ?: continue
        val isrcMatch = !targetIsrc.isNullOrBlank() &&
            candidate.isrc?.trim()?.uppercase() == targetIsrc
        val nameMatch = SongDetailsKeys.normalize(candidate.title) == targetTitle &&
            SongDetailsKeys.normalize(candidate.artist) == targetArtist
        if (isrcMatch || nameMatch) {
            return seed.copy(
                album = seed.album ?: candidate.album,
                isrc = seed.isrc ?: candidate.isrc,
                coverUrl = seed.coverUrl ?: candidate.coverUrl,
                releaseYear = seed.releaseYear ?: candidate.releaseYear,
                genre = seed.genre ?: candidate.genre,
                links = candidate.links + seed.links,
                matchScore = seed.matchScore ?: candidate.matchScore
            )
        }
    }
    return seed
}
