package app.resonance.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import app.resonance.ui.kit.RDialog
import app.resonance.ui.kit.RGhostButton
import app.resonance.ui.kit.RHairline
import app.resonance.ui.kit.RIcon
import app.resonance.ui.kit.RSurface
import app.resonance.ui.kit.RText
import app.resonance.ui.theme.RTheme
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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
import app.resonance.ui.components.ArtistFactsSkeleton
import app.resonance.ui.components.ArtistPageSkeleton
import app.resonance.ui.components.SkeletonLine
import app.resonance.ui.theme.cardRimColor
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

    RSurface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(0.dp),
        border = null,
        color = RTheme.colors.canvas
    ) {
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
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
                    onShowSources = { showSourcesDialog = true },
                    scrollOffsetProvider = {
                        if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset
                        else Int.MAX_VALUE
                    }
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
                    ArtistPageSkeleton()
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
                                        RGhostButton(
                                            onClick = { showAllPopular = !showAllPopular },
                                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
                                        ) {
                                            RText(
                                                text = if (showAllPopular) {
                                                    "Show top 5"
                                                } else {
                                                    "See all ${profile.topTracks.size}"
                                                },
                                                style = RTheme.type.labelLarge.copy(
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = RTheme.colors.accent
                                            )
                                        }
                                        RText(
                                            text = "Tap a track for links",
                                            style = RTheme.type.bodySmall,
                                            color = RTheme.colors.inkMuted
                                        )
                                    }
                                }
                            }
                        }

                        if (localStats.isNotEmpty()) {
                            item(key = "local-header") {
                                RText(
                                    text = "From your scrobbles",
                                    style = RTheme.type.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = RTheme.colors.ink,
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
        RDialog(
            onDismissRequest = { showSourcesDialog = false },
            title = "Data sources",
            text = "Artist photos, tracks, releases and similar artists come from Deezer and iTunes. " +
                "Biographical details, birth dates, hometowns and genres come from MusicBrainz, Wikidata and Wikipedia.",
            confirmLabel = "Close",
            onConfirm = { showSourcesDialog = false }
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
    onShowSources: () -> Unit,
    scrollOffsetProvider: () -> Int = { 0 }
) {
    val bgColor = RTheme.colors.canvas

    Column(modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            // Complete 1:1 square banner on phones; capped gracefully on tablets.
            val totalBannerHeight = maxWidth.coerceAtMost(520.dp)
            // Clipped square banner frame with scroll-driven parallax + 3D fold hinge.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalBannerHeight)
                    .clipToBounds()
                    .background(bgColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val h = size.height.coerceAtLeast(1f)
                            val raw = scrollOffsetProvider().toFloat().coerceIn(0f, h * 1.2f)
                            val progress = (raw / h).coerceIn(0f, 1f)
                            translationY = raw * 0.42f
                            rotationX = -progress * 26f
                            val scale = 1f - progress * 0.08f
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0.5f, 1f)
                            cameraDistance = 12f * density
                        }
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
                                            RTheme.colors.accentContainer.copy(alpha = 0.65f),
                                            RTheme.colors.surfaceHigh
                                        )
                                    )
                                )
                        )
                    }
                }

                // Dynamic dimming curtain as the banner folds back into the canvas.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val h = size.height.coerceAtLeast(1f)
                            val progress = (scrollOffsetProvider().toFloat() / h).coerceIn(0f, 1f)
                            alpha = progress * 0.72f
                        }
                        .background(bgColor)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(124.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.54f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Silky vignette + subtle fluted-glass dissolve (zero dots).
                HalftoneVeil(
                    color = bgColor,
                    modifier = Modifier.fillMaxSize(),
                    startFraction = 0.44f,
                    maxAlpha = 1f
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
                        .background(RTheme.colors.surfaceHigh),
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
                        RText(
                            text = (displayName.trim().firstOrNull()?.uppercaseChar() ?: '?').toString(),
                            style = RTheme.type.headlineMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = RTheme.colors.ink
                        )
                    }
                }

                if (userPlays > 0) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .clip(CircleShape)
                            .background(RTheme.colors.accentContainer)
                            .padding(horizontal = 13.dp, vertical = 6.dp)
                    ) {
                        RText(
                            text = if (userPlays == 1) "You: 1 play" else "You: $userPlays plays",
                            style = RTheme.type.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = RTheme.colors.accent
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
            RText(
                text = displayName,
                style = RTheme.type.headlineMedium.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = RTheme.colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (genres.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    genres.forEach { genre ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(RTheme.colors.surfaceHigh)
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            RText(
                                text = genre,
                                style = RTheme.type.labelSmall,
                                color = RTheme.colors.inkSecondary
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
        targetValue = if (hovered) Color.Black.copy(alpha = 0.62f) else Color.Black.copy(alpha = 0.44f),
        label = "artist-overlay-btn"
    )
    Box(
        modifier = Modifier
            .size(48.dp)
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
        RIcon(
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

    RSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp)
            .animateContentSize(),
        shape = RoundedCornerShape(24.dp),
        color = RTheme.colors.surface
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            when {
                factsLoading -> ArtistFactsSkeleton()
                else -> {
                    gridCells.chunked(2).forEachIndexed { rowIndex, row ->
                        if (rowIndex > 0) Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            row.forEach { (label, value) ->
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    RText(
                                        text = label.uppercase(),
                                        style = RTheme.type.labelSmall.copy(
                                            fontSize = 10.sp,
                                            letterSpacing = 0.8.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = RTheme.colors.inkMuted
                                    )
                                    RText(
                                        text = value,
                                        style = RTheme.type.titleSmall.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = RTheme.colors.ink,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }

                    if (bio != null) {
                        if (gridCells.isNotEmpty()) {
                            Spacer(Modifier.height(16.dp))
                            RHairline(color = RTheme.colors.hairline)
                            Spacer(Modifier.height(14.dp))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            RText(
                                text = bio,
                                style = RTheme.type.bodySmall.copy(
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp
                                ),
                                color = RTheme.colors.ink.copy(alpha = 0.88f),
                                maxLines = if (bioExpanded) 14 else 3,
                                overflow = TextOverflow.Ellipsis,
                                onTextLayout = { result ->
                                    if (!bioExpanded) bioOverflow = result.hasVisualOverflow
                                }
                            )
                            if (bioOverflow || bioExpanded) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(RTheme.colors.surfaceHigh)
                                        .clickable { bioExpanded = !bioExpanded }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    RText(
                                        text = if (bioExpanded) "Show less" else "Read more",
                                        style = RTheme.type.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = RTheme.colors.ink
                                    )
                                }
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
                        .pressTint(interaction, RTheme.colors.accent, maxAlpha = 0.10f)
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
                        RText(
                            text = tab.label,
                            style = RTheme.type.titleSmall.copy(
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isSelected) RTheme.colors.accent
                            else RTheme.colors.inkMuted
                        )
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(3.dp)
                                .background(
                                    if (isSelected) RTheme.colors.accent
                                    else Color.Transparent,
                                    RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)
                                )
                        )
                    }
                }
            }
        }
        RHairline(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = RTheme.colors.hairline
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
        RText(
            text = position.toString(),
            style = RTheme.type.bodySmall.copy(
                fontSize = 12.sp,
                fontFeatureSettings = "tnum"
            ),
            color = RTheme.colors.inkMuted,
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
            RText(
                text = track.title,
                style = RTheme.type.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = RTheme.colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = listOfNotNull(
                track.album?.takeIf { it.isNotBlank() },
                track.year?.toString()
            ).joinToString(" · ")
            if (subtitle.isNotBlank()) {
                RText(
                    text = subtitle,
                    style = RTheme.type.bodySmall.copy(
                        fontSize = 13.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = RTheme.colors.inkMuted,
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
            RText(
                text = stat.title,
                style = RTheme.type.titleSmall.copy(fontSize = 14.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            stat.album?.takeIf { it.isNotBlank() }?.let { album ->
                RText(
                    text = album,
                    style = RTheme.type.bodySmall,
                    color = RTheme.colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        RText(
            text = if (stat.plays == 1) "1 play" else "${stat.plays} plays",
            style = RTheme.type.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = RTheme.colors.accent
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
            RText(
                text = release.title,
                style = RTheme.type.titleSmall.copy(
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
            RText(
                text = meta,
                style = RTheme.type.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = RTheme.colors.inkMuted
            )
        }
        RIcon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = RTheme.colors.inkMuted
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
        RText(
            text = artist.name,
            style = RTheme.type.titleSmall.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        RIcon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = RTheme.colors.inkMuted
        )
    }
}

@Composable
private fun EmptyTabMessage(text: String) {
    RText(
        text = text,
        style = RTheme.type.bodyMedium,
        color = RTheme.colors.inkMuted,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
    )
}

@Composable
private fun SkeletonCell(modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SkeletonLine(0.45f, height = 10.dp)
        SkeletonLine(0.75f, height = 14.dp)
    }
}

@Composable
private fun SkeletonBarLine(widthFraction: Float, height: Dp = 12.dp) {
    SkeletonLine(widthFraction = widthFraction, height = height)
}

private fun countLabel(count: Int): String = if (count == 1) "1 release" else "$count releases"
