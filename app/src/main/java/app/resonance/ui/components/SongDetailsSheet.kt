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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import app.resonance.ui.kit.RGhostButton
import app.resonance.ui.kit.RIcon
import app.resonance.ui.kit.RModalSheet
import app.resonance.ui.kit.RSurface
import app.resonance.ui.kit.RText
import app.resonance.ui.kit.rPressable
import app.resonance.ui.theme.RTheme

private val SheetEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun SongDetailsSheet(
    seed: SongSeed,
    store: SecureStore,
    onDismiss: () -> Unit,
    onOpenArtist: (String) -> Unit = {}
) {
    val context = LocalContext.current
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

    RModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkImage(
                    model = details.coverUrl,
                    contentDescription = "Cover art for ${details.title}",
                    modifier = Modifier.size(88.dp),
                    cornerRadius = 14.dp
                )
                Spacer(Modifier.width(16.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RText(
                        text = details.title,
                        style = RTheme.type.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    RText(
                        text = details.artist,
                        style = RTheme.type.bodyMedium,
                        color = RTheme.colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaLine = listOfNotNull(
                        details.album?.takeIf { it.isNotBlank() },
                        seed.matchScore?.let { "${formatScore(it)} match" }
                    ).joinToString(" · ")
                    if (metaLine.isNotBlank()) {
                        RText(
                            text = metaLine,
                            style = RTheme.type.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = RTheme.colors.inkMuted,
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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

            ArtistInfoCard(
                artistNames = ArtistCredits.names(details.artist),
                summary = details.artistSummary,
                loading = details.loadState == SongDetailsLoadState.LOADING && details.artistSummary.isNullOrBlank(),
                expanded = artistExpanded,
                onToggleExpand = { artistExpanded = !artistExpanded },
                onOpenArtist = { name -> onOpenArtist(name) }
            )

            if (links.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RText(
                            text = "Listen",
                            style = RTheme.type.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        RText(
                            text = if (details.exactLinks.isNotEmpty()) "Opens in app or web" else "Search links",
                            style = RTheme.type.bodySmall,
                            color = RTheme.colors.inkMuted
                        )
                    }
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
    RSurface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = RTheme.colors.surfaceRaised,
        border = BorderStroke(1.dp, RTheme.colors.hairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            RText(label, style = RTheme.type.labelSmall, color = RTheme.colors.inkMuted)
            if (loading) {
                SkeletonLine(widthFraction = 0.65f, height = 16.dp)
            } else {
                RText(
                    text = value?.takeIf { it.isNotBlank() } ?: "Unavailable",
                    style = RTheme.type.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (value.isNullOrBlank()) RTheme.colors.inkMuted else RTheme.colors.ink,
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

    RSurface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(durationMillis = 220, easing = SheetEaseOut)),
        shape = RoundedCornerShape(20.dp),
        color = RTheme.colors.surfaceRaised,
        border = BorderStroke(1.dp, RTheme.colors.hairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    RText(
                        text = if (artistNames.size > 1) "Artists" else "Artist",
                        style = RTheme.type.labelSmall,
                        color = RTheme.colors.inkMuted
                    )
                    if (artistNames.isEmpty()) {
                        RText(
                            text = "Unknown artist",
                            style = RTheme.type.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (hasOverflow || expanded) {
                    RGhostButton(
                        onClick = onToggleExpand,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        RText(if (expanded) "Less" else "More", style = RTheme.type.labelMedium)
                        Spacer(Modifier.width(4.dp))
                        RIcon(
                            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = RTheme.colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                artistNames.forEach { name ->
                    ArtistCreditRow(name = name, onClick = { onOpenArtist(name) })
                }
            }
            when {
                loading -> {
                    SkeletonLine(widthFraction = 0.92f, height = 13.dp)
                    SkeletonLine(widthFraction = 0.68f, height = 13.dp)
                }
                summary.isNullOrBlank() -> {
                    RText(
                        text = "No artist notes available for this recording.",
                        style = RTheme.type.bodySmall,
                        color = RTheme.colors.inkMuted
                    )
                }
                else -> {
                    RText(
                        text = summary,
                        style = RTheme.type.bodyMedium,
                        color = RTheme.colors.inkMuted,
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
            .rPressable(interaction, pressedScale = 0.985f, onClick = onClick)
            .clip(RoundedCornerShape(8.dp))
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RText(
            text = name,
            style = RTheme.type.titleSmall,
            color = RTheme.colors.accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        RIcon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = "Open $name artist page",
            tint = RTheme.colors.accent,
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
            .size(48.dp)
            .rPressable(interaction, pressedScale = 0.90f, onClick = onClick)
            .clip(CircleShape),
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
