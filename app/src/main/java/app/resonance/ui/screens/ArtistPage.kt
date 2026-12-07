package app.resonance.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.resonance.data.SecureStore
import app.resonance.data.songdetails.ArtistFactsSupport
import app.resonance.data.songdetails.ArtistListenRecord
import app.resonance.data.songdetails.ArtistListenStat
import app.resonance.data.songdetails.ArtistListening
import app.resonance.data.songdetails.ArtistLoadState
import app.resonance.data.songdetails.ArtistProfile
import app.resonance.data.songdetails.ArtistRelease
import app.resonance.data.songdetails.ArtistRepository
import app.resonance.data.songdetails.ArtistTrack
import app.resonance.data.songdetails.RelatedArtist
import app.resonance.data.songdetails.SongSeed
import app.resonance.ui.components.ArtworkImage
import app.resonance.ui.components.HalftoneVeil
import app.resonance.ui.components.InlineMessage
import app.resonance.ui.components.PageLoading
import app.resonance.ui.components.SongDetailsSheet
import app.resonance.ui.components.pressFeedback
import app.resonance.ui.components.pressTint

private enum class ArtistSectionTab(val label: String) {
    POPULAR("Popular"),
    RELEASES("Releases"),
    SIMILAR("Similar")
}

private val BannerHeight = 104.dp
private val AvatarSize = 76.dp

/**
 * Full-screen artist page aligned with the Friend/Artist redesign: short cover banner with
 * overlapping circular avatar, "You: N plays" pill, 2x2 bio/facts card, and Popular / Releases /
 * Similar tabs.
 */
@Composable
fun ArtistPage(
    artistName: String,
    username: String?,
    store: SecureStore,
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit
) {
    val context = LocalContext.current
    val repository = remember(context) {
        ArtistRepository.shared(context) { store.fetchSongDetailsOnline() }
    }
    var profile by remember(artistName) { mutableStateOf(ArtistProfile.pending(artistName)) }
    var selectedTrack by remember(artistName) { mutableStateOf<SongSeed?>(null) }
    var activeTab by rememberSaveable(artistName) { mutableStateOf(ArtistSectionTab.POPULAR) }
    var showAllPopular by rememberSaveable(artistName) { mutableStateOf(false) }
    var showSourcesDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(artistName) {
        repository.observeArtist(artistName).collect { updated -> profile = updated }
    }

    val localStats = remember(username, artistName) {
        val listens = username
            ?.let { store.cachedHistory(it) }
            ?.let { history ->
                buildList {
                    for (i in 0 until history.length()) {
                        val item = history.optJSONObject(i) ?: continue
                        val title = item.optString("track").trim()
                        if (title.isBlank() || title == "null") continue
                        add(
                            ArtistListenRecord(
                                title = title,
                                artist = item.optString("artist").trim(),
                                album = item.optString("album").trim()
                                    .takeIf { it.isNotBlank() && it != "null" },
                                listenedAt = item.optString("listened_at").trim()
                                    .takeIf { it.isNotBlank() && it != "null" }
                            )
                        )
                    }
                }
            }
            .orEmpty()
        ArtistListening.summarize(listens, artistName)
    }

    val totalUserPlays = remember(localStats) { localStats.sumOf { it.plays } }
    val loading = profile.loadState == ArtistLoadState.LOADING && !profile.hasAnyMetadata
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bannerArtwork = remember(profile) {
        profile.latestReleases.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl
            ?: profile.topTracks.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl
            ?: profile.imageUrl
    }
    val displayArtist = profile.name.ifBlank { artistName }

    BackHandler(enabled = selectedTrack == null && !showSourcesDialog, onBack = onBack)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 36.dp)
        ) {
            item(key = "artist-header") {
                ArtistProfileHeader(
                    displayName = displayArtist,
                    imageUrl = profile.imageUrl,
                    bannerArtwork = bannerArtwork,
                    genres = profile.genres,
                    userPlays = totalUserPlays,
                    topInset = topInset,
                    onBack = onBack,
                    onShowSources = { showSourcesDialog = true }
                )
            }

            item(key = "artist-bio-card") {
                ArtistFactsAndBioCard(
                    profile = profile,
                    displayArtist = displayArtist,
                    loading = loading
                )
            }

            if (!profile.statusMessage.isNullOrBlank()) {
                item(key = "artist-status") {
                    Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)) {
                        InlineMessage(
                            text = profile.statusMessage.orEmpty(),
                            error = profile.loadState == ArtistLoadState.ERROR
                        )
                    }
                }
            }

            item(key = "artist-tabs") {
                ArtistTabBar(
                    selected = activeTab,
                    onSelect = { activeTab = it },
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            if (loading) {
                item(key = "artist-loading") {
                    PageLoading("Loading artist…")
                }
            } else {
                when (activeTab) {
                    ArtistSectionTab.POPULAR -> {
                        if (profile.topTracks.isEmpty()) {
                            item(key = "popular-empty") {
                                EmptyTabMessage(
                                    if (profile.loadState == ArtistLoadState.NOT_FOUND) {
                                        "No catalogue entry for this artist yet."
                                    } else {
                                        "No popular tracks published for this artist."
                                    }
                                )
                            }
                        } else {
                            val visibleTracks = if (showAllPopular || profile.topTracks.size <= 5) {
                                profile.topTracks
                            } else {
                                profile.topTracks.take(5)
                            }
                            itemsIndexed(
                                items = visibleTracks,
                                key = { index, track -> "pop-$index-${track.title}" }
                            ) { index, track ->
                                PopularTrackItem(
                                    position = index + 1,
                                    track = track,
                                    onClick = { selectedTrack = track.toSeed(displayArtist) }
                                )
                            }
                            if (profile.topTracks.size > 5) {
                                item(key = "popular-toggle") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        TextButton(
                                            onClick = { showAllPopular = !showAllPopular },
                                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = if (showAllPopular) {
                                                    "Show top 5"
                                                } else {
                                                    "See all ${profile.topTracks.size}"
                                                },
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text(
                                            text = "Tap a track for links",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (localStats.isNotEmpty()) {
                            item(key = "local-header") {
                                Text(
                                    text = "From your scrobbles",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 14.dp,
                                        bottom = 4.dp
                                    )
                                )
                            }
                            itemsIndexed(
                                items = localStats,
                                key = { index, stat -> "local-$index-${stat.title}" }
                            ) { _, stat ->
                                LocalScrobbleItem(stat = stat)
                            }
                        }
                    }

                    ArtistSectionTab.RELEASES -> {
                        if (profile.latestReleases.isEmpty()) {
                            item(key = "releases-empty") {
                                EmptyTabMessage("No releases found for this artist.")
                            }
                        } else {
                            itemsIndexed(
                                items = profile.latestReleases,
                                key = { index, rel -> "rel-$index-${rel.title}" }
                            ) { _, release ->
                                ReleaseListItem(
                                    release = release,
                                    onClick = { selectedTrack = release.toSeed(displayArtist) }
                                )
                            }
                        }
                    }

                    ArtistSectionTab.SIMILAR -> {
                        if (profile.relatedArtists.isEmpty()) {
                            item(key = "similar-empty") {
                                EmptyTabMessage("No similar artists listed yet.")
                            }
                        } else {
                            items(
                                items = profile.relatedArtists,
                                key = { "sim-${it.name}" }
                            ) { related ->
                                RelatedArtistRow(
                                    artist = related,
                                    onClick = { onOpenArtist(related.name) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSourcesDialog) {
        AlertDialog(
            onDismissRequest = { showSourcesDialog = false },
            title = { Text("Data sources") },
            text = {
                Text(
                    "Artist photos, tracks, releases and similar artists come from Deezer and iTunes. " +
                        "Biographical details, birth dates, hometowns and genres come from MusicBrainz, Wikidata and Wikipedia.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { showSourcesDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    selectedTrack?.let { seed ->
        SongDetailsSheet(
            seed = seed,
            store = store,
            onDismiss = { selectedTrack = null },
            onOpenArtist = { name ->
                selectedTrack = null
                onOpenArtist(name)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArtistProfileHeader(
    displayName: String,
    imageUrl: String?,
    bannerArtwork: String?,
    genres: List<String>,
    userPlays: Int,
    topInset: Dp,
    onBack: () -> Unit,
    onShowSources: () -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.background
    val totalBannerHeight = BannerHeight + topInset

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalBannerHeight)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (!bannerArtwork.isNullOrBlank()) {
                    ArtworkImage(
                        model = bannerArtwork,
                        contentDescription = "Cover banner for $displayName",
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 0.dp
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                )
                            )
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(totalBannerHeight)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.45f),
                                    Color.Black.copy(alpha = 0.25f)
                                )
                            )
                        )
                )

                HalftoneVeil(
                    color = bgColor,
                    modifier = Modifier.fillMaxSize(),
                    startFraction = 0.30f,
                    maxAlpha = 0.92f
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(42.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, bgColor)))
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = topInset + 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OverlayCircleButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    label = "Back",
                    onClick = onBack
                )
                OverlayCircleButton(
                    icon = Icons.Outlined.Info,
                    label = "Data sources",
                    onClick = onShowSources
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = totalBannerHeight - AvatarSize / 2
                    ),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(AvatarSize)
                        .clip(CircleShape)
                        .background(bgColor)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    if (!imageUrl.isNullOrBlank()) {
                        ArtworkImage(
                            model = imageUrl,
                            contentDescription = "Photo of $displayName",
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 36.dp,
                            fallbackIcon = Icons.Rounded.Person
                        )
                    } else {
                        Text(
                            text = (displayName.trim().firstOrNull()?.uppercaseChar() ?: '?').toString(),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (userPlays > 0) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (userPlays == 1) "You: 1 play" else "You: $userPlays plays",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = displayName,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (genres.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    genres.forEach { genre ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayCircleButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val background by animateColorAsState(
        targetValue = if (hovered) Color.Black.copy(alpha = 0.62f) else Color.Black.copy(alpha = 0.45f),
        label = "artist-overlay-btn"
    )
    Box(
        modifier = Modifier
            .size(44.dp)
            .pressFeedback(interaction, pressedScale = 0.90f, hoverScale = 1.04f)
            .clip(CircleShape)
            .background(background)
            .pressTint(interaction, Color.White, maxAlpha = 0.14f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ArtistFactsAndBioCard(
    profile: ArtistProfile,
    displayArtist: String,
    loading: Boolean
) {
    val bio = profile.bio?.trim()?.takeIf { it.isNotBlank() }
    var bioExpanded by rememberSaveable(profile.cacheKey) { mutableStateOf(false) }
    var bioOverflow by remember(bio) { mutableStateOf(false) }

    val bornDetail = remember(profile.birthDate, profile.deathDate) {
        ArtistFactsSupport.formatBirthDetail(profile.birthDate, profile.deathDate)
    }
    val diedDetail = remember(profile.birthDate, profile.deathDate) {
        ArtistFactsSupport.formatDeathDetail(profile.birthDate, profile.deathDate)
    }
    val formedValue = remember(profile.facts) {
        profile.facts.firstOrNull { it.startsWith("Formed ") }?.removePrefix("Formed ")
    }
    val bornOrFormed = when {
        bornDetail != null -> "Born" to bornDetail
        formedValue != null -> "Formed" to formedValue
        else -> profile.facts.firstOrNull { it.startsWith("Born ") }
            ?.let { "Born" to it.removePrefix("Born ") }
    }
    val knownAsValue = profile.knownAs?.trim()?.takeIf { it.isNotBlank() }
        ?: profile.albumCount?.let { countLabel(it) }

    val gridCells = buildList<Pair<String, String>> {
        val realNameValue = profile.realName?.trim()?.takeIf { it.isNotBlank() }
            ?: if (profile.loadState != ArtistLoadState.LOADING) displayArtist else null
        realNameValue?.let { add("Real name" to it) }
        bornOrFormed?.let { add(it) }
        diedDetail?.let { add("Died" to it) }
        profile.hometown?.trim()?.takeIf { it.isNotBlank() }?.let { add("Hometown" to it) }
        knownAsValue?.let { add("Known as" to it) }
    }

    val factsLoading = profile.loadState == ArtistLoadState.LOADING &&
        profile.realName == null &&
        profile.birthDate == null &&
        profile.hometown == null &&
        profile.knownAs == null &&
        bio == null

    if (!factsLoading && gridCells.isEmpty() && bio == null && !loading) return

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
            .animateContentSize(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            when {
                factsLoading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            SkeletonCell(Modifier.weight(1f))
                            SkeletonCell(Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            SkeletonCell(Modifier.weight(1f))
                            SkeletonCell(Modifier.weight(1f))
                        }
                        SkeletonBarLine(0.95f)
                        SkeletonBarLine(0.75f)
                    }
                }
                else -> {
                    gridCells.chunked(2).forEachIndexed { rowIndex, row ->
                        if (rowIndex > 0) Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            row.forEach { (label, value) ->
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }

                    if (bio != null) {
                        Column(
                            modifier = Modifier.padding(top = if (gridCells.isNotEmpty()) 12.dp else 0.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = bio,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                                maxLines = if (bioExpanded) 14 else 3,
                                overflow = TextOverflow.Ellipsis,
                                onTextLayout = { result ->
                                    if (!bioExpanded) bioOverflow = result.hasVisualOverflow
                                }
                            )
                            if (bioOverflow || bioExpanded) {
                                Text(
                                    text = if (bioExpanded) "Less" else "More",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { bioExpanded = !bioExpanded }
                                        .padding(vertical = 2.dp, horizontal = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistTabBar(
    selected: ArtistSectionTab,
    onSelect: (ArtistSectionTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ArtistSectionTab.entries.forEach { tab ->
                val isSelected = tab == selected
                val interaction = remember(tab) { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .pressFeedback(interaction, pressedScale = 0.97f, hoverScale = 1.015f)
                        .clip(RoundedCornerShape(8.dp))
                        .pressTint(interaction, MaterialTheme.colorScheme.primary, maxAlpha = 0.10f)
                        .selectable(
                            selected = isSelected,
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(tab) }
                        )
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.height(44.dp)
                    ) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(3.dp)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else Color.Transparent,
                                    RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)
                                )
                        )
                    }
                }
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
private fun PopularTrackItem(
    position: Int,
    track: ArtistTrack,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = position.toString(),
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(18.dp)
        )
        Spacer(Modifier.width(12.dp))
        ArtworkImage(
            model = track.coverUrl,
            contentDescription = "Artwork for ${track.title}",
            modifier = Modifier.size(44.dp),
            cornerRadius = 8.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = listOfNotNull(
                track.album?.takeIf { it.isNotBlank() },
                track.year?.toString()
            ).joinToString(" · ")
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LocalScrobbleItem(stat: ArtistListenStat) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stat.title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            stat.album?.takeIf { it.isNotBlank() }?.let { album ->
                Text(
                    text = album,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (stat.plays == 1) "1 play" else "${stat.plays} plays",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun ReleaseListItem(
    release: ArtistRelease,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkImage(
            model = release.coverUrl,
            contentDescription = "Cover for ${release.title}",
            modifier = Modifier.size(48.dp),
            cornerRadius = 8.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = release.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = listOfNotNull(
                release.year?.toString(),
                if (release.isSingle) "Single" else "Album"
            ).joinToString(" · ")
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RelatedArtistRow(
    artist: RelatedArtist,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkImage(
            model = artist.imageUrl,
            contentDescription = "Photo of ${artist.name}",
            modifier = Modifier.size(44.dp),
            cornerRadius = 22.dp,
            fallbackIcon = Icons.Rounded.Person
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = artist.name,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyTabMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
    )
}

@Composable
private fun SkeletonCell(modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        SkeletonBarLine(0.45f, height = 10.dp)
        SkeletonBarLine(0.75f, height = 14.dp)
    }
}

@Composable
private fun SkeletonBarLine(widthFraction: Float, height: Dp = 12.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    )
}

private fun countLabel(count: Int): String = if (count == 1) "1 release" else "$count releases"
