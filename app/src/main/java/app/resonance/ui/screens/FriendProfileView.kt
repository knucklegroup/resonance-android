package app.resonance.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.resonance.data.ResonanceApi
import app.resonance.ui.artworkUrlFor
import app.resonance.ui.components.ArtworkImage
import app.resonance.ui.components.Avatar
import app.resonance.ui.components.EmptyState
import app.resonance.ui.components.HalftoneVeil
import app.resonance.ui.components.InlineMessage
import app.resonance.ui.components.TrackRow
import app.resonance.ui.components.formatCount
import app.resonance.ui.components.formatListenTime
import app.resonance.ui.components.memberSince
import app.resonance.ui.components.pressFeedback
import app.resonance.ui.components.pressTint
import app.resonance.ui.kit.RButton
import app.resonance.ui.kit.RHairline
import app.resonance.ui.kit.RIcon
import app.resonance.ui.kit.RLoadingDots
import app.resonance.ui.kit.RModalSheet
import app.resonance.ui.kit.ROutlineButton
import app.resonance.ui.kit.RSurface
import app.resonance.ui.kit.RSwitch
import app.resonance.ui.kit.RText
import app.resonance.ui.theme.LocalResonanceDarkTheme
import app.resonance.ui.theme.RTheme
import org.json.JSONObject
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FriendProfileView(
    profile: ResonanceApi.Profile?,
    topInset: Dp = 0.dp,
    loading: Boolean,
    error: String?,
    currentUsername: String,
    currentAvatar: String?,
    viewedUsername: String,
    following: Boolean,
    followingKnown: Boolean,
    actionLoading: Boolean,
    actionError: String?,
    relationshipError: String?,
    comparison: JSONObject?,
    comparisonError: String?,
    recap: JSONObject?,
    recapError: String?,
    selfRecap: JSONObject?,
    selfRecapLoading: Boolean,
    selfRecapError: String?,
    friendTags: FriendTagProfile?,
    selfTags: FriendTagProfile?,
    tagsLoading: Boolean,
    period: String,
    onPeriodChange: (String) -> Unit,
    periodOptions: List<Pair<String, String>>,
    compareWithMe: Boolean,
    onCompareWithMeChange: (Boolean) -> Unit,
    mainTab: FriendMainTab,
    onMainTabChange: (FriendMainTab) -> Unit,
    statsView: FriendStatsView,
    onStatsViewChange: (FriendStatsView) -> Unit,
    scrobblesView: FriendScrobblesView,
    onScrobblesViewChange: (FriendScrobblesView) -> Unit,
    nowPlaying: JSONObject?,
    nowPlayingArtwork: String?,
    nowPlayingError: String?,
    recentScrobbles: List<JSONObject>,
    recentScrobblesLoading: Boolean,
    recentScrobblesUnavailable: Boolean,
    recentScrobblesError: String?,
    topItems: List<FriendArtworkTarget>,
    sharedArtists: List<String>,
    commonArtistTargets: List<FriendArtworkTarget>,
    profileArtworkUrls: Map<String, String>,
    recentArtworkUrls: Map<String, String>,
    floatingBarBottomPadding: Dp,
    headerTitle: String = "Friends",
    showBack: Boolean = true,
    isProfileActive: Boolean = true,
    onOpenSettings: (() -> Unit)? = null,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onFollowToggle: () -> Unit
) {
    var showNowPlayingSheet by rememberSaveable { mutableStateOf(false) }
    var showOverlapSheet by rememberSaveable { mutableStateOf(false) }
    var selectedTrackTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTrackArtist by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTrackAlbum by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTrackArtwork by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTrackEyebrow by rememberSaveable { mutableStateOf("Track") }

    val isSelf = profile?.username?.equals(currentUsername, ignoreCase = true)
        ?: viewedUsername.equals(currentUsername, ignoreCase = true)
    val friendLabel = profile?.displayName?.takeIf { it.isNotBlank() } ?: viewedUsername
    val nowPlayingTrack = nowPlaying?.optString("track")?.takeIf { it.isNotBlank() && it != "null" }
    val nowPlayingArtist = nowPlaying?.optString("artist")?.takeIf { it.isNotBlank() && it != "null" }
    val nowPlayingAlbum = nowPlaying?.optString("album")?.takeIf { it.isNotBlank() && it != "null" }
    val hasNowPlaying = nowPlayingTrack != null && nowPlayingArtist != null

    val overlapSummary = remember(comparison?.toString()) { parseTasteOverlapSummary(comparison) }
    val friendRadar = remember(recap?.toString(), period) { computeRadarMetrics(recap, period) }
    val selfRadar = remember(selfRecap?.toString(), period) {
        selfRecap?.let { computeRadarMetrics(it, period) }
    }

    // The banner is the track this profile keeps coming back to: the top-ranked
    // track for the selected period, with its artwork resolved like every other cover.
    val obsessionTrack = remember(topItems) {
        topItems.asSequence()
            .filter { it.kind == "tracks" }
            .maxByOrNull { it.plays }
    }
    val obsessionArtwork = remember(obsessionTrack, profileArtworkUrls) {
        obsessionTrack?.let { it.artwork ?: profileArtworkUrls[it.cacheKey] }
    }
    val obsessionDescription = remember(obsessionTrack) {
        obsessionTrack?.let {
            val by = it.artist.takeIf(String::isNotBlank)?.let { artist -> " by $artist" }.orEmpty()
            "Cover art for ${it.name}$by"
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (loading && profile == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = topInset,
                    bottom = 28.dp + floatingBarBottomPadding
                )
            ) {
                item {
                    FriendHeaderTopBarOnly(
                        title = headerTitle,
                        showBack = showBack,
                        onBack = onBack,
                        onRefresh = onRefresh,
                        onOpenSettings = onOpenSettings,
                        loading = true
                    )
                }
                item {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        FriendProfileSkeleton(showTaste = !isSelf)
                    }
                }
            }
            return@Box
        }

        if (profile == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = topInset,
                    bottom = 28.dp + floatingBarBottomPadding
                )
            ) {
                item {
                    FriendHeaderTopBarOnly(
                        title = headerTitle,
                        showBack = showBack,
                        onBack = onBack,
                        onRefresh = onRefresh,
                        onOpenSettings = onOpenSettings,
                        loading = loading
                    )
                }
                if (error != null) {
                    item {
                        Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            InlineMessage(error, error = true)
                        }
                    }
                }
                item {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        EmptyState(
                            icon = Icons.Rounded.Person,
                            title = "Profile unavailable",
                            body = "Check the username and try again.",
                            actionLabel = "Try again",
                            onAction = onRefresh
                        )
                    }
                }
            }
            return@Box
        }

        val listState = rememberLazyListState()
        val hasErrorRow = error != null || actionError != null || relationshipError != null ||
            nowPlayingError != null
        val tabsIndex = 1 + (if (hasErrorRow) 1 else 0) + (if (!isSelf) 1 else 0)
        val tabsPinned by remember(listState, tabsIndex) {
            derivedStateOf {
                listState.firstVisibleItemIndex > tabsIndex ||
                    (listState.firstVisibleItemIndex == tabsIndex &&
                        listState.firstVisibleItemScrollOffset > 0)
            }
        }
        val tabsTopInset by animateDpAsState(
            targetValue = if (tabsPinned) topInset else 0.dp,
            label = "profile-tabs-top-inset"
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp + floatingBarBottomPadding)
        ) {
            item(key = "friend-header") {
                FriendDiscordHeader(
                    profile = profile,
                    topInset = topInset,
                    bannerArtwork = obsessionArtwork,
                    bannerDescription = obsessionDescription,
                    headerTitle = headerTitle,
                    showBack = showBack,
                    isSelf = isSelf,
                    following = following,
                    followingKnown = followingKnown,
                    actionLoading = actionLoading,
                    loading = loading,
                    hasNowPlaying = hasNowPlaying,
                    nowPlayingArtwork = nowPlayingArtwork,
                    nowPlayingTrack = nowPlayingTrack.orEmpty(),
                    nowPlayingArtist = nowPlayingArtist.orEmpty(),
                    isProfileActive = isProfileActive,
                    onNowPlayingClick = { showNowPlayingSheet = true },
                    onBack = onBack,
                    onRefresh = onRefresh,
                    onOpenSettings = onOpenSettings,
                    onFollowToggle = onFollowToggle,
                    scrollOffsetProvider = {
                        if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset
                        else Int.MAX_VALUE
                    }
                )
            }

            if (error != null || actionError != null || relationshipError != null || nowPlayingError != null) {
                item(key = "friend-errors") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        error?.let { InlineMessage(it, error = true) }
                        actionError?.let { InlineMessage(it, error = true) }
                        relationshipError?.let { InlineMessage(it, error = true) }
                        nowPlayingError?.let { InlineMessage(it, error = true) }
                    }
                }
            }

            if (!isSelf) {
                item(key = "taste-overlap-card") {
                    FriendTasteOverlapCard(
                        summary = overlapSummary,
                        loading = loading && comparison == null,
                        error = comparisonError,
                        currentUsername = currentUsername,
                        currentAvatar = currentAvatar,
                        otherUsername = friendLabel,
                        otherAvatar = profile.avatar,
                        onClick = if (overlapSummary != null || sharedArtists.isNotEmpty()) {
                            { showOverlapSheet = true }
                        } else null,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
                    )
                }
            }

            val visibleTabs = if (isSelf) {
                listOf(FriendMainTab.STATS, FriendMainTab.SCROBBLES)
            } else {
                FriendMainTab.entries
            }
            val activeTab = if (isSelf && mainTab == FriendMainTab.COMMON) {
                FriendMainTab.STATS
            } else {
                mainTab
            }

            stickyHeader(key = "friend-main-tabs") {
                FriendMainTabBar(
                    tabs = visibleTabs,
                    selected = activeTab,
                    onSelect = onMainTabChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RTheme.colors.canvas)
                        .padding(top = 8.dp + tabsTopInset)
                )
            }

            when (activeTab) {
                FriendMainTab.STATS -> {
                    item(key = "stats-sub-options") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SubOptionChipRow(
                                options = FriendStatsView.entries,
                                selected = statsView,
                                label = { it.label },
                                onSelect = onStatsViewChange
                            )
                            CompactPeriodRow(
                                options = periodOptions,
                                selected = period,
                                onSelect = onPeriodChange
                            )
                            if (!isSelf) {
                                val periodLabel = periodOptions.firstOrNull { it.first == period }?.second
                                    ?: period.replaceFirstChar { it.uppercase(Locale.ROOT) }
                                CompareWithMeCard(
                                    checked = compareWithMe,
                                    onCheckedChange = onCompareWithMeChange,
                                    friendLabel = friendLabel,
                                    currentUsername = currentUsername,
                                    filterLabel = "${statsView.label} · $periodLabel"
                                )
                            }
                        }
                    }

                    if (recapError != null) {
                        item(key = "recap-error") {
                            Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                InlineMessage(recapError, error = true)
                            }
                        }
                    }
                    if (compareWithMe && selfRecapError != null) {
                        item(key = "self-recap-error") {
                            Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                InlineMessage(selfRecapError, error = true)
                            }
                        }
                    }

                    item(key = "stats-content") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            when {
                                recap == null && loading -> {
                                    app.resonance.ui.components.FriendStatsSkeleton()
                                }
                                recap == null -> {
                                    EmptyState(
                                        icon = Icons.Rounded.BarChart,
                                        title = "No stats available",
                                        body = "No recap data is available for this period."
                                    )
                                }
                                statsView == FriendStatsView.OVERALL -> {
                                    if (compareWithMe && selfRecapLoading && selfRecap == null) {
                                        app.resonance.ui.components.ShimmerRefreshBar()
                                    }
                                    FriendRadarChart(
                                        friendLabel = friendLabel,
                                        friendMetrics = friendRadar,
                                        selfMetrics = selfRadar,
                                        showComparison = compareWithMe && !isSelf
                                    )
                                    FriendFactChips(recap = recap)
                                }
                                else -> {
                                    if (tagsLoading || (compareWithMe && selfRecapLoading && selfRecap == null)) {
                                        app.resonance.ui.components.ShimmerRefreshBar()
                                    }
                                    val friendCategories = when (statsView) {
                                        FriendStatsView.GENRE -> friendTags?.genres.orEmpty()
                                        FriendStatsView.LANGUAGE -> friendTags?.languages.orEmpty()
                                        FriendStatsView.COUNTRY -> friendTags?.countries.orEmpty()
                                        FriendStatsView.OVERALL -> emptyList()
                                    }
                                    val selfCategories = if (compareWithMe && !isSelf) {
                                        when (statsView) {
                                            FriendStatsView.GENRE -> selfTags?.genres
                                            FriendStatsView.LANGUAGE -> selfTags?.languages
                                            FriendStatsView.COUNTRY -> selfTags?.countries
                                            FriendStatsView.OVERALL -> null
                                        }
                                    } else {
                                        null
                                    }
                                    val combinedRows = remember(friendCategories, selfCategories) {
                                        mergeComparisonCategories(friendCategories, selfCategories, limit = 5)
                                    }
                                    if (combinedRows.isEmpty()) {
                                        if (!tagsLoading) {
                                            val unavailableBody = if (statsView == FriendStatsView.LANGUAGE) {
                                                "Language tags aren't provided by the Resonance server yet."
                                            } else {
                                                "No ${statsView.label.lowercase(Locale.ROOT)} tags found for this period's top artists."
                                            }
                                            EmptyState(
                                                icon = Icons.Rounded.BarChart,
                                                title = "No ${statsView.label.lowercase(Locale.ROOT)} breakdown",
                                                body = unavailableBody
                                            )
                                        }
                                    } else {
                                        FriendCategoryBarChart(
                                            friendLabel = friendLabel,
                                            rows = combinedRows,
                                            showComparison = compareWithMe && !isSelf
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                FriendMainTab.SCROBBLES -> {
                    item(key = "scrobbles-sub-options") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SubOptionChipRow(
                                options = FriendScrobblesView.entries,
                                selected = scrobblesView,
                                label = { it.label },
                                onSelect = onScrobblesViewChange
                            )
                            if (scrobblesView != FriendScrobblesView.RECENT) {
                                CompactPeriodRow(
                                    options = periodOptions,
                                    selected = period,
                                    onSelect = onPeriodChange
                                )
                            }
                        }
                    }

                    when (scrobblesView) {
                        FriendScrobblesView.RECENT -> {
                            if (recentScrobbles.isNotEmpty() || hasNowPlaying) {
                                item(key = "scrobbles-recent-header") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            RText(
                                                text = "Recent Scrobbles",
                                                style = RTheme.type.titleSmall.copy(
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = RTheme.colors.ink
                                            )
                                            val subtitle = profile.scrobbleCount?.let {
                                                "${formatCount(it)} total plays by $friendLabel"
                                            } ?: "Latest listens by $friendLabel"
                                            RText(
                                                text = subtitle,
                                                style = RTheme.type.bodySmall.copy(
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = RTheme.colors.inkMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (hasNowPlaying) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(RTheme.colors.accentContainer)
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                RText(
                                                    text = "Live feed",
                                                    style = RTheme.type.labelSmall.copy(
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = RTheme.colors.accent
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (hasNowPlaying) {
                                item(key = "scrobbles-now-playing") {
                                    Box(Modifier.padding(horizontal = 16.dp)) {
                                        NowPlayingListRow(
                                            track = nowPlayingTrack!!,
                                            artist = nowPlayingArtist!!,
                                            album = nowPlayingAlbum,
                                            artwork = nowPlayingArtwork,
                                            showDivider = recentScrobbles.isNotEmpty(),
                                            onClick = { showNowPlayingSheet = true }
                                        )
                                    }
                                }
                            }
                            when {
                                recentScrobblesLoading && recentScrobbles.isEmpty() -> item(key = "recent-loading") {
                                    app.resonance.ui.components.FriendRecentSkeleton(count = 5)
                                }
                                recentScrobblesError != null && recentScrobbles.isEmpty() -> item(key = "recent-error") {
                                    Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                        InlineMessage(recentScrobblesError, error = true)
                                    }
                                }
                                recentScrobblesUnavailable -> item(key = "recent-private") {
                                    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                        EmptyState(
                                            icon = Icons.Rounded.History,
                                            title = "History is private",
                                            body = "Recent scrobbles aren't shared with you."
                                        )
                                    }
                                }
                                recentScrobbles.isEmpty() && !hasNowPlaying -> item(key = "recent-empty") {
                                    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                        EmptyState(
                                            icon = Icons.Rounded.History,
                                            title = "No recent scrobbles",
                                            body = "Recent plays will appear here once $friendLabel scrobbles."
                                        )
                                    }
                                }
                                else -> {
                                    itemsIndexed(
                                        recentScrobbles,
                                        key = { index, item ->
                                            item.optString("id").ifBlank {
                                                "friend-listen-$index-${item.optString("listened_at")}"
                                            }
                                        }
                                    ) { index, item ->
                                        val artist = item.optString("artist").ifBlank { "Unknown artist" }
                                        val track = item.optString("track")
                                            .ifBlank { item.optString("title") }
                                            .ifBlank { "Unknown track" }
                                        val album = item.optString("album")
                                            .takeIf { it.isNotBlank() && it != "null" }
                                        val timestamp = item.optString("listened_at")
                                            .ifBlank { item.optString("created_at") }
                                            .ifBlank { item.optString("timestamp") }
                                        val directArtwork = firstArtworkUrl(item)
                                        val rowArtwork = directArtwork
                                            ?: recentArtworkUrls.artworkUrlFor(artist, track)
                                        Box(
                                            Modifier
                                                .padding(horizontal = 16.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    selectedTrackTitle = track
                                                    selectedTrackArtist = artist
                                                    selectedTrackAlbum = album
                                                    selectedTrackArtwork = rowArtwork
                                                    selectedTrackEyebrow = "Recent listen"
                                                }
                                        ) {
                                            TrackRow(
                                                track = track,
                                                artist = artist,
                                                album = album,
                                                artwork = rowArtwork,
                                                trailing = timestamp.takeIf { it.isNotBlank() && it != "null" }
                                                    ?.let(::formatListenTime),
                                                showDivider = index < recentScrobbles.lastIndex
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        FriendScrobblesView.ARTISTS,
                        FriendScrobblesView.ALBUMS,
                        FriendScrobblesView.TRACKS -> {
                            val kind = when (scrobblesView) {
                                FriendScrobblesView.ARTISTS -> "artists"
                                FriendScrobblesView.ALBUMS -> "albums"
                                FriendScrobblesView.TRACKS -> "tracks"
                                FriendScrobblesView.RECENT -> "artists"
                            }
                            val filtered = topItems.filter { it.kind == kind }
                            if (filtered.isEmpty()) {
                                item(key = "top-empty-$kind") {
                                    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                        EmptyState(
                                            icon = Icons.Rounded.BarChart,
                                            title = "No top $kind",
                                            body = "No $kind recorded for this period yet."
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    filtered,
                                    key = { _, item -> item.cacheKey }
                                ) { index, item ->
                                    val rowArtwork = item.artwork ?: profileArtworkUrls[item.cacheKey]
                                    Box(Modifier.padding(horizontal = 16.dp)) {
                                        FriendRankedRow(
                                            rank = index + 1,
                                            item = item,
                                            artwork = rowArtwork,
                                            isMatched = item.kind == "artists" && sharedArtists.any {
                                                it.equals(item.name.trim(), ignoreCase = true)
                                            },
                                            showDivider = index < filtered.lastIndex,
                                            onClick = if (item.kind == "tracks" && item.artist.isNotBlank()) {
                                                {
                                                    selectedTrackTitle = item.name
                                                    selectedTrackArtist = item.artist
                                                    selectedTrackAlbum = item.album
                                                    selectedTrackArtwork = rowArtwork
                                                    selectedTrackEyebrow = "Top track"
                                                }
                                            } else null
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                FriendMainTab.COMMON -> {
                    if (sharedArtists.isEmpty()) {
                        item(key = "common-empty") {
                            Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                                EmptyState(
                                    icon = Icons.Rounded.Group,
                                    title = "No common artists yet",
                                    body = if (isSelf) {
                                        "Open a friend's profile to compare shared artists"
                                    } else {
                                        "Shared artists with $friendLabel appear here"
                                    }
                                )
                            }
                        }
                    } else {
                        item(key = "common-summary-card") {
                            RSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                shape = RoundedCornerShape(24.dp),
                                color = RTheme.colors.surfaceRaised,
                                border = BorderStroke(1.dp, RTheme.colors.hairline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        val compatHeader = overlapSummary?.compatScore?.let {
                                            "$it COMPATIBILITY"
                                        } ?: "SHARED TASTE"
                                        RText(
                                            text = compatHeader,
                                            style = RTheme.type.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.6.sp
                                            ),
                                            color = RTheme.colors.accent
                                        )
                                        RText(
                                            text = "${formatCount(sharedArtists.size.toLong())} Shared Artists",
                                            style = RTheme.type.titleSmall.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = RTheme.colors.ink
                                        )
                                        RText(
                                            text = "Mutual favorites across your libraries",
                                            style = RTheme.type.bodySmall,
                                            color = RTheme.colors.inkMuted
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(RTheme.colors.accentContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        RText(
                                            text = formatCount(sharedArtists.size.toLong()),
                                            style = RTheme.type.titleSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = RTheme.colors.accent
                                        )
                                    }
                                }
                            }
                        }
                        val targetsByName = commonArtistTargets.associateBy {
                            it.name.lowercase(Locale.ROOT)
                        }
                        itemsIndexed(
                            sharedArtists,
                            key = { _, artist -> artist.lowercase(Locale.ROOT) }
                        ) { index, artist ->
                            val target = targetsByName[artist.lowercase(Locale.ROOT)]
                            val artwork = target?.artwork ?: target?.let { profileArtworkUrls[it.cacheKey] }
                            Box(Modifier.padding(horizontal = 16.dp)) {
                                CommonArtistRow(
                                    rank = index + 1,
                                    artist = artist,
                                    artwork = artwork,
                                    showDivider = index < sharedArtists.lastIndex
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNowPlayingSheet && hasNowPlaying) {
        FriendNowPlayingSheet(
            friendName = friendLabel,
            friendUsername = profile?.username ?: viewedUsername,
            track = nowPlayingTrack!!,
            artist = nowPlayingArtist!!,
            album = nowPlayingAlbum,
            artwork = nowPlayingArtwork,
            eyebrow = "Now playing",
            isLive = true,
            onDismiss = { showNowPlayingSheet = false }
        )
    } else if (selectedTrackTitle != null && selectedTrackArtist != null) {
        FriendNowPlayingSheet(
            friendName = friendLabel,
            friendUsername = profile?.username ?: viewedUsername,
            track = selectedTrackTitle!!,
            artist = selectedTrackArtist!!,
            album = selectedTrackAlbum,
            artwork = selectedTrackArtwork,
            eyebrow = selectedTrackEyebrow,
            isLive = false,
            onDismiss = {
                selectedTrackTitle = null
                selectedTrackArtist = null
                selectedTrackAlbum = null
                selectedTrackArtwork = null
            }
        )
    }

    if (showOverlapSheet && !isSelf) {
        FriendTasteOverlapSheet(
            currentUsername = currentUsername,
            currentAvatar = currentAvatar,
            friendLabel = friendLabel,
            friendAvatar = profile?.avatar,
            summary = overlapSummary,
            sharedArtists = sharedArtists,
            onViewCommon = {
                showOverlapSheet = false
                onMainTabChange(FriendMainTab.COMMON)
            },
            onDismiss = { showOverlapSheet = false }
        )
    }
}

@Composable
private fun FriendHeaderTopBarOnly(
    title: String,
    showBack: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    loading: Boolean
) {
    val bgColor = RTheme.colors.canvas
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .background(
                Brush.verticalGradient(
                    listOf(
                        RTheme.colors.accent.copy(alpha = 0.14f),
                        bgColor
                    )
                )
            )
    ) {
        HeaderOverlayControls(
            title = title,
            showBack = showBack,
            onBack = onBack,
            onRefresh = onRefresh,
            onOpenSettings = onOpenSettings,
            loading = loading
        )
    }
}

private val ProfileBannerHeight = 176.dp
private val ProfileAvatarSize = 88.dp

@Composable
private fun FriendDiscordHeader(
    profile: ResonanceApi.Profile,
    topInset: Dp,
    bannerArtwork: String?,
    bannerDescription: String?,
    headerTitle: String,
    showBack: Boolean,
    isSelf: Boolean,
    following: Boolean,
    followingKnown: Boolean,
    actionLoading: Boolean,
    loading: Boolean,
    hasNowPlaying: Boolean,
    nowPlayingArtwork: String?,
    nowPlayingTrack: String,
    nowPlayingArtist: String,
    isProfileActive: Boolean,
    onNowPlayingClick: () -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    onFollowToggle: () -> Unit,
    scrollOffsetProvider: () -> Int = { 0 }
) {
    val bgColor = RTheme.colors.canvas
    val primaryColor = RTheme.colors.accent
    val ringHighlight = RTheme.colors.onAccentContainer
    val ringShade = RTheme.colors.accentContainer
    val member = memberSince(profile.createdAt)?.removePrefix("Member since ")
    val displayName = profile.displayName?.takeIf { it.isNotBlank() } ?: profile.username
    val metaLine = buildList {
        profile.scrobbleCount?.let { add("${formatCount(it)} scrobbles") }
        member?.let { add("Member since $it") }
    }.joinToString(" · ").ifBlank { "@${profile.username}" }

    Column(modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            // Complete 1:1 square banner on phones; capped gracefully on tablets.
            val bannerHeight = maxWidth.coerceAtMost(520.dp)
            // Clipped square banner frame with scroll-driven parallax + 3D fold hinge.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bannerHeight)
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
                            contentDescription = bannerDescription,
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
                                            RTheme.colors.surfaceHigh,
                                            RTheme.colors.surfaceRaised
                                        )
                                    )
                                )
                        )
                        RIcon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = RTheme.colors.inkMuted.copy(alpha = 0.12f),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(92.dp)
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

                // A quiet top scrim keeps the navigation controls legible while the
                // cover stays sharp underneath.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(124.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.56f),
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

            HeaderOverlayControls(
                title = headerTitle,
                topInset = topInset,
                showBack = showBack,
                onBack = onBack,
                onRefresh = onRefresh,
                onOpenSettings = onOpenSettings,
                loading = loading
            )

            // The gradient-ring avatar overlaps the banner by half; the follow
            // control sits on the same baseline so the top reads as one unit.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = bannerHeight - ProfileAvatarSize / 2
                    ),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(modifier = Modifier.size(ProfileAvatarSize)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(
                                // Stay inside the active accent family so the
                                // ring never blends through the fixed amber
                                // tertiary into a muddy yellow.
                                Brush.sweepGradient(
                                    listOf(
                                        primaryColor.copy(alpha = 0.95f),
                                        ringHighlight.copy(alpha = 0.90f),
                                        primaryColor.copy(alpha = 0.95f),
                                        ringShade.copy(alpha = 0.90f),
                                        primaryColor.copy(alpha = 0.95f)
                                    )
                                )
                            )
                            .padding(2.5.dp)
                            .clip(CircleShape)
                            .background(bgColor)
                            .padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Avatar(
                            image = profile.avatar,
                            name = displayName,
                            size = ProfileAvatarSize - 9.dp
                        )
                    }
                }

                if (!isSelf && followingKnown) {
                    FollowButton(
                        following = following,
                        loading = actionLoading,
                        onClick = onFollowToggle
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RText(
                    text = displayName,
                    style = RTheme.type.headlineSmall.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = RTheme.colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (profile.isAdmin) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(RTheme.colors.accentContainer)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RIcon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = RTheme.colors.accent,
                            modifier = Modifier.size(12.dp)
                        )
                        RText(
                            text = "Admin",
                            style = RTheme.type.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = RTheme.colors.accent
                        )
                    }
                }
            }
        }

        RText(
            text = metaLine,
            style = RTheme.type.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = RTheme.colors.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)
        )

        AnimatedVisibility(
            visible = hasNowPlaying,
            enter = fadeIn(tween(180)) +
                scaleIn(initialScale = 0.96f, animationSpec = tween(240)) +
                expandVertically(animationSpec = tween(240), expandFrom = Alignment.Top),
            exit = fadeOut(tween(140)) +
                scaleOut(targetScale = 0.96f, animationSpec = tween(160)) +
                shrinkVertically(animationSpec = tween(180), shrinkTowards = Alignment.Top)
        ) {
            InlineNowPlayingBlock(
                artwork = nowPlayingArtwork,
                track = nowPlayingTrack,
                artist = nowPlayingArtist,
                isActive = isProfileActive,
                onClick = onNowPlayingClick,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
        }
    }
}

@Composable
private fun FollowButton(
    following: Boolean,
    loading: Boolean,
    onClick: () -> Unit
) {
    val colors = RTheme.colors
    val modifier = Modifier
        .height(48.dp)
        .animateContentSize()

    if (following) {
        ROutlineButton(
            onClick = onClick,
            enabled = !loading,
            shape = CircleShape,
            modifier = modifier,
            borderColor = colors.hairlineStrong,
            contentColor = colors.ink,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
        ) {
            if (loading) {
                RLoadingDots(color = colors.ink, dotSize = 5.dp)
                Spacer(Modifier.width(8.dp))
            } else {
                RIcon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            RText(
                "Following",
                style = RTheme.type.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    } else {
        RButton(
            onClick = onClick,
            enabled = !loading,
            loading = loading,
            shape = CircleShape,
            modifier = modifier,
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
        ) {
            RIcon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            RText(
                "Follow",
                style = RTheme.type.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

@Composable
private fun HeaderOverlayControls(
    title: String,
    topInset: Dp = 0.dp,
    showBack: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    loading: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = topInset + 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBack) {
            HeaderIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                label = "Back to Friends",
                onClick = onBack
            )
            Spacer(Modifier.width(12.dp))
        }
        RText(
            text = title,
            style = RTheme.type.titleLarge.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium
            ),
            color = Color.White,
            modifier = Modifier.weight(1f)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeaderIconButton(
                label = if (loading) "Refreshing profile" else "Refresh profile",
                onClick = onRefresh,
                enabled = !loading
            ) {
                if (loading) {
                    RLoadingDots(color = Color.White, dotSize = 4.dp)
                } else {
                    RIcon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (onOpenSettings != null) {
                HeaderIconButton(
                    icon = Icons.Rounded.Settings,
                    label = "Settings",
                    onClick = onOpenSettings
                )
            }
        }
    }
}

@Composable
private fun HeaderIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    HeaderIconButton(label = label, onClick = onClick, enabled = enabled) {
        RIcon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun HeaderIconButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val background by animateColorAsState(
        targetValue = if (hovered) Color.Black.copy(alpha = 0.62f) else Color.Black.copy(alpha = 0.44f),
        label = "header-icon-background"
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
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * Semantic colour ramp for taste compatibility: cool green for a strong match,
 * amber for a partial one, and red for little shared ground.
 */
private fun compatibilityTint(rating: String, dark: Boolean): Color {
    val normalized = rating.trim().lowercase(Locale.ROOT)
    return when {
        normalized.contains("super") ->
            if (dark) Color(0xFF67E8F9) else Color(0xFF0E7490)
        normalized.contains("very high") ->
            if (dark) Color(0xFF34D399) else Color(0xFF047857)
        normalized.contains("high") ->
            if (dark) Color(0xFFA3E635) else Color(0xFF4D7C0F)
        normalized.contains("moderate") || normalized.contains("medium") ->
            if (dark) Color(0xFFFBBF24) else Color(0xFFB45309)
        normalized.contains("low") ->
            if (dark) Color(0xFFF87171) else Color(0xFFB91C1C)
        else ->
            if (dark) Color(0xFF34D399) else Color(0xFF047857)
    }
}

@Composable
private fun FriendTasteOverlapCard(
    summary: TasteOverlapSummary?,
    loading: Boolean,
    error: String?,
    currentUsername: String,
    currentAvatar: String?,
    otherUsername: String,
    otherAvatar: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val cardColor = RTheme.colors.surface
    val dark = LocalResonanceDarkTheme.current
    val ratingColor = summary?.let { compatibilityTint(it.rating, dark) } ?: RTheme.colors.accent
    val scoreFraction = remember(summary?.compatScore) {
        summary?.compatScore
            ?.filter { it.isDigit() || it == '.' }
            ?.toFloatOrNull()
            ?.let { raw -> if (raw > 1f) (raw / 100f).coerceIn(0f, 1f) else raw.coerceIn(0f, 1f) }
    }
    val interaction = remember { MutableInteractionSource() }

    RSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .pressFeedback(interaction, pressedScale = 0.98f, hoverScale = 1.0f)
                        .clip(RoundedCornerShape(26.dp))
                        .clickable(
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = onClick
                        )
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(26.dp),
        color = cardColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            ratingColor.copy(alpha = if (summary != null) (if (dark) 0.14f else 0.08f) else 0f),
                            Color.Transparent
                        ),
                        radius = 520f
                    )
                )
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OverlappingAvatarPair(
                    firstImage = currentAvatar,
                    firstName = currentUsername,
                    secondImage = otherAvatar,
                    secondName = otherUsername,
                    borderColor = cardColor,
                    avatarSize = 40.dp
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    RText(
                        text = "TASTE OVERLAP",
                        style = RTheme.type.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.9.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = RTheme.colors.inkMuted
                    )
                    RText(
                        text = when {
                            summary != null -> summary.rating
                            loading -> "Comparing libraries…"
                            error != null -> "Overlap unavailable"
                            else -> "No shared history yet"
                        },
                        style = RTheme.type.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = RTheme.colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (summary?.compatScore != null) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ratingColor.copy(alpha = if (dark) 0.18f else 0.12f))
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        RText(
                            text = summary.compatScore,
                            style = RTheme.type.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = ratingColor
                        )
                    }
                } else if (onClick != null) {
                    RIcon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = RTheme.colors.inkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (scoreFraction != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(RTheme.colors.surfaceHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(scoreFraction.coerceAtLeast(0.04f))
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(ratingColor)
                    )
                }
            }

            if (summary != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    RText(
                        text = summary.sharedCount?.let {
                            "${formatCount(it.toLong())} shared ${if (it == 1) "artist" else "artists"}"
                        } ?: "Based on your listening history",
                        style = RTheme.type.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = RTheme.colors.inkMuted
                    )
                    if (onClick != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            RText(
                                text = "Details",
                                style = RTheme.type.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ratingColor
                            )
                            RIcon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = ratingColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendMainTabBar(
    tabs: List<FriendMainTab>,
    selected: FriendMainTab,
    onSelect: (FriendMainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            tabs.forEach { tab ->
                val isSelected = tab == selected
                val interaction = remember(tab) { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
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
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.height(44.dp)
                    ) {
                        Spacer(Modifier.height(4.dp))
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
                                .width(28.dp)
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
private fun <T> SubOptionChipRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(options) { option ->
            val isSelected = option == selected
            val interaction = remember(option) { MutableInteractionSource() }
            val pressColor = if (isSelected) Color.White else RTheme.colors.ink
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .pressFeedback(interaction, pressedScale = 0.95f, hoverScale = 1.02f)
                    .clip(RoundedCornerShape(24.dp))
                    .selectable(
                        selected = isSelected,
                        interactionSource = interaction,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isSelected) RTheme.colors.accent
                            else RTheme.colors.surfaceHigh
                        )
                        .pressTint(
                            interactionSource = interaction,
                            color = pressColor,
                            maxAlpha = if (isSelected) 0.12f else 0.08f
                        )
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    RText(
                        text = label(option),
                        style = RTheme.type.labelMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isSelected) RTheme.colors.onAccent
                        else RTheme.colors.inkMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactPeriodRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(RTheme.colors.surfaceRaised)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (key, label) ->
            val isSelected = key == selected
            val interaction = remember(key) { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .pressFeedback(interaction, pressedScale = 0.96f, hoverScale = 1.01f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isSelected) RTheme.colors.surfaceHighest
                        else Color.Transparent
                    )
                    .pressTint(
                        interactionSource = interaction,
                        color = RTheme.colors.ink,
                        maxAlpha = 0.08f
                    )
                    .selectable(
                        selected = isSelected,
                        interactionSource = interaction,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = { onSelect(key) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                RText(
                    text = label,
                    style = RTheme.type.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) RTheme.colors.ink
                    else RTheme.colors.inkMuted
                )
            }
        }
    }
}

@Composable
private fun CompareWithMeCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    friendLabel: String,
    currentUsername: String,
    filterLabel: String
) {
    val friendColor = RTheme.colors.accent
    val selfColor = RTheme.colors.amber
    val switchInteraction = remember { MutableInteractionSource() }
    val switchHovered by switchInteraction.collectIsHoveredAsState()
    val switchBackground by animateColorAsState(
        targetValue = if (switchHovered) {
            RTheme.colors.surfaceHigh.copy(alpha = 0.6f)
        } else {
            Color.Transparent
        },
        label = "compare-switch-background"
    )
    RSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = RTheme.colors.surfaceRaised,
        border = BorderStroke(1.dp, RTheme.colors.hairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .pressFeedback(switchInteraction, pressedScale = 0.985f, hoverScale = 1.0f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(switchBackground)
                    .pressTint(
                        interactionSource = switchInteraction,
                        color = RTheme.colors.ink,
                        maxAlpha = 0.06f
                    )
                    .clickable(
                        interactionSource = switchInteraction,
                        indication = null,
                        role = Role.Switch
                    ) { onCheckedChange(!checked) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    RText(
                        text = "Compare with me",
                        style = RTheme.type.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = RTheme.colors.ink
                    )
                    RText(
                        text = if (checked) {
                            "Overlaying $currentUsername's listening fingerprint"
                        } else {
                            "Showing $friendLabel's stats only"
                        },
                        style = RTheme.type.labelSmall,
                        color = RTheme.colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                RSwitch(
                    checked = checked,
                    onCheckedChange = onCheckedChange
                )
            }

            RHairline(color = RTheme.colors.hairline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(friendColor)
                        )
                        RText(
                            text = friendLabel,
                            style = RTheme.type.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = friendColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.alpha(if (checked) 1f else 0.4f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Canvas(modifier = Modifier.width(14.dp).height(2.dp)) {
                            drawLine(
                                color = selfColor,
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width, size.height / 2f),
                                strokeWidth = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(
                                    floatArrayOf(4.dp.toPx(), 3.dp.toPx()),
                                    0f
                                )
                            )
                        }
                        RText(
                            text = "You ($currentUsername)",
                            style = RTheme.type.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = selfColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                RText(
                    text = filterLabel,
                    style = RTheme.type.labelSmall,
                    color = RTheme.colors.inkMuted
                )
            }
        }
    }
}

@Composable
private fun OverlappingAvatarPair(
    firstImage: String?,
    firstName: String,
    secondImage: String?,
    secondName: String,
    borderColor: Color,
    avatarSize: Dp
) {
    val pairWidth = avatarSize + (avatarSize * 0.65f)
    Box(modifier = Modifier.width(pairWidth).height(avatarSize)) {
        Box(
            modifier = Modifier
                .size(avatarSize)
                .align(Alignment.CenterStart)
                .clip(CircleShape)
                .border(2.dp, borderColor, CircleShape)
        ) {
            Avatar(
                image = firstImage,
                name = firstName,
                size = avatarSize
            )
        }
        Box(
            modifier = Modifier
                .size(avatarSize)
                .align(Alignment.CenterEnd)
                .clip(CircleShape)
                .border(2.dp, borderColor, CircleShape)
        ) {
            Avatar(
                image = secondImage,
                name = secondName,
                size = avatarSize
            )
        }
    }
}

@Composable
private fun FriendTasteOverlapSheet(
    currentUsername: String,
    currentAvatar: String?,
    friendLabel: String,
    friendAvatar: String?,
    summary: TasteOverlapSummary?,
    sharedArtists: List<String>,
    onViewCommon: () -> Unit,
    onDismiss: () -> Unit
) {
    val dark = LocalResonanceDarkTheme.current
    val ratingColor = summary?.let { compatibilityTint(it.rating, dark) }
    RModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OverlappingAvatarPair(
                    firstImage = currentAvatar,
                    firstName = currentUsername,
                    secondImage = friendAvatar,
                    secondName = friendLabel,
                    borderColor = RTheme.colors.surface,
                    avatarSize = 40.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    RText(
                        text = "Taste overlap",
                        style = RTheme.type.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = RTheme.colors.ink
                    )
                    RText(
                        text = "$currentUsername × $friendLabel",
                        style = RTheme.type.bodySmall,
                        color = RTheme.colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                summary?.compatScore?.let { score ->
                    Column(horizontalAlignment = Alignment.End) {
                        RText(
                            text = score,
                            style = RTheme.type.headlineSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = ratingColor ?: RTheme.colors.accent
                        )
                        RText(
                            text = summary.rating,
                            style = RTheme.type.labelSmall,
                            color = ratingColor ?: RTheme.colors.inkMuted
                        )
                    }
                }
            }

            if (sharedArtists.isNotEmpty()) {
                RSurface(
                    shape = RoundedCornerShape(16.dp),
                    color = RTheme.colors.surfaceHigh,
                    border = BorderStroke(1.dp, RTheme.colors.hairline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RText(
                            text = "Top shared artists (${formatCount(sharedArtists.size.toLong())})",
                            style = RTheme.type.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = RTheme.colors.inkMuted
                        )
                        sharedArtists.take(5).forEachIndexed { idx, artist ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                RText(
                                    text = "${idx + 1}",
                                    style = RTheme.type.labelMedium.copy(
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = RTheme.colors.accent
                                )
                                RText(
                                    text = artist,
                                    style = RTheme.type.bodyMedium,
                                    color = RTheme.colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                RButton(
                    onClick = onViewCommon,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    RText("View all shared artists")
                }
            }
        }
    }
}

@Composable
private fun NowPlayingListRow(
    track: String,
    artist: String,
    album: String?,
    artwork: String?,
    showDivider: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val rowBackground by animateColorAsState(
        targetValue = if (hovered) RTheme.colors.surface.copy(alpha = 0.72f)
        else Color.Transparent,
        label = "now-playing-row-background"
    )
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .pressFeedback(interaction, pressedScale = 0.985f, hoverScale = 1.0f)
                .clip(RoundedCornerShape(8.dp))
                .background(rowBackground)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkImage(
                model = artwork,
                contentDescription = "Artwork for $track by $artist",
                modifier = Modifier.size(44.dp),
                cornerRadius = 8.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                RText(
                    text = track,
                    style = RTheme.type.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                RText(
                    text = listOfNotNull(artist.takeIf { it.isNotBlank() }, album?.takeIf { it.isNotBlank() })
                        .joinToString(" · "),
                    style = RTheme.type.bodySmall,
                    color = RTheme.colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            RText(
                text = "Now",
                style = RTheme.type.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = RTheme.colors.accent
            )
        }
        if (showDivider) {
            RHairline(color = app.resonance.ui.theme.dividerHairlineColor())
        }
    }
}

@Composable
private fun FriendRankedRow(
    rank: Int,
    item: FriendArtworkTarget,
    artwork: String?,
    isMatched: Boolean,
    showDivider: Boolean,
    onClick: (() -> Unit)? = null
) {
    val isArtist = item.kind == "artists"
    val supporting = if (isArtist) {
        if (isMatched) "Shared artist" else ""
    } else {
        listOfNotNull(
            item.artist.takeIf { it.isNotBlank() },
            item.album?.takeIf { it.isNotBlank() }
        ).joinToString(" · ")
    }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val rowBackground by animateColorAsState(
        targetValue = if (onClick != null && hovered) {
            RTheme.colors.surface.copy(alpha = 0.72f)
        } else {
            Color.Transparent
        },
        label = "ranked-row-background"
    )

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .pressFeedback(interaction, pressedScale = 0.985f, hoverScale = 1.0f)
                .clip(RoundedCornerShape(8.dp))
                .background(rowBackground)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = onClick
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RText(
                text = rank.toString(),
                style = RTheme.type.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = if (rank <= 3) RTheme.colors.accent
                else RTheme.colors.inkMuted,
                modifier = Modifier.width(24.dp)
            )
            ArtworkImage(
                model = artwork,
                contentDescription = "Artwork for ${item.name}",
                modifier = Modifier.size(44.dp),
                cornerRadius = if (isArtist) 22.dp else 8.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                RText(
                    text = item.name,
                    style = RTheme.type.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (supporting.isNotBlank()) {
                    RText(
                        text = supporting,
                        style = RTheme.type.bodySmall,
                        color = RTheme.colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isMatched) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(RTheme.colors.accentContainer)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    RText(
                        text = "Match",
                        style = RTheme.type.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = RTheme.colors.accent
                    )
                }
            } else if (item.plays > 0L) {
                RText(
                    text = "${formatCount(item.plays)} plays",
                    style = RTheme.type.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = RTheme.colors.inkMuted
                )
            }
        }
        if (showDivider) {
            RHairline(color = app.resonance.ui.theme.dividerHairlineColor())
        }
    }
}

@Composable
private fun CommonArtistRow(
    rank: Int,
    artist: String,
    artwork: String?,
    showDivider: Boolean
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RText(
                text = rank.toString(),
                style = RTheme.type.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = if (rank <= 3) RTheme.colors.accent
                else RTheme.colors.inkMuted,
                modifier = Modifier.width(24.dp)
            )
            if (!artwork.isNullOrBlank()) {
                ArtworkImage(
                    model = artwork,
                    contentDescription = "Artwork for $artist",
                    modifier = Modifier.size(44.dp),
                    cornerRadius = 22.dp
                )
            } else {
                Avatar(image = null, name = artist, size = 44.dp)
            }
            Column(modifier = Modifier.weight(1f)) {
                RText(
                    text = artist,
                    style = RTheme.type.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                RText(
                    text = "Both of you listen",
                    style = RTheme.type.bodySmall,
                    color = RTheme.colors.inkMuted
                )
            }
        }
        if (showDivider) {
            RHairline(color = app.resonance.ui.theme.dividerHairlineColor())
        }
    }
}

data class FriendArtworkTarget(
    val kind: String,
    val cacheKey: String,
    val name: String,
    val artist: String,
    val track: String?,
    val album: String?,
    val plays: Long,
    val artwork: String?
)

private fun firstArtworkUrl(item: JSONObject): String? {
    val event = item.optJSONObject("track_metadata")
        ?: item.optJSONObject("metadata")
        ?: item.optJSONObject("listen")
        ?: item
    return sequenceOf("artwork", "artwork_url", "cover", "cover_url", "image")
        .map { event.optString(it).trim() }
        .firstOrNull {
            it.startsWith("http", ignoreCase = true) ||
                it.startsWith("data:image/", ignoreCase = true)
        }
}
