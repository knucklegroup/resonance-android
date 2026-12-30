package app.resonance.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import app.resonance.ui.kit.RButton
import app.resonance.ui.kit.RGhostButton
import app.resonance.ui.kit.RHairline
import app.resonance.ui.kit.RIcon
import app.resonance.ui.kit.RIconButton
import app.resonance.ui.kit.RProgressBar
import app.resonance.ui.kit.RPullToRefresh
import app.resonance.ui.kit.RSurface
import app.resonance.ui.kit.RText
import app.resonance.ui.kit.rPressable
import app.resonance.ui.theme.RTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.resonance.data.ResonanceApi
import app.resonance.data.ResonanceServer
import app.resonance.data.SecureStore
import app.resonance.data.songdetails.toSongSeed
import app.resonance.widget.ResonanceWidgetProvider
import app.resonance.ui.NowPlaying
import app.resonance.ui.artworkUrlFor
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.Brush
import app.resonance.ui.components.ArtworkImage
import app.resonance.ui.components.Avatar
import app.resonance.ui.components.BrandHeader
import app.resonance.ui.components.BrandMark
import app.resonance.ui.components.EmptyState
import app.resonance.ui.components.EqualizerBars
import app.resonance.ui.components.Eyebrow
import app.resonance.ui.components.HomeRecentSkeleton
import app.resonance.ui.components.HomeRecommendationsSkeleton
import app.resonance.ui.components.HomeStatsSkeleton
import app.resonance.ui.components.InlineMessage
import app.resonance.ui.components.ResonanceCard
import app.resonance.ui.components.SectionHeader
import app.resonance.ui.components.ShimmerRefreshBar
import app.resonance.ui.components.SongDetailsSheet
import app.resonance.ui.components.StatStrip
import app.resonance.ui.components.SwipeToDeleteScrobbleRow
import app.resonance.ui.components.TrackRow
import app.resonance.ui.components.formatCount
import app.resonance.ui.components.formatListenTime
import app.resonance.ui.components.formatMinutes
import app.resonance.ui.components.formatScore
import app.resonance.ui.components.pressFeedback
import app.resonance.ui.theme.Amber
import app.resonance.ui.theme.LocalResonanceDarkTheme
import app.resonance.ui.theme.cardRimColor
import app.resonance.ui.theme.dividerHairlineColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private data class ArtworkTarget(val artist: String, val track: String, val album: String?) {
    val key: String get() = "$artist|||$track"
}

@Composable
fun HomeScreen(
    store: SecureStore,
    username: String?,
    displayName: String?,
    avatar: String?,
    nowPlaying: NowPlaying?,
    nowPlayingArtwork: String?,
    floatingBarBottomPadding: Dp,
    detectionEnabled: Boolean,
    listenerConnected: Boolean,
    onEnableDetection: () -> Unit,
    onReconnectListener: () -> Unit,
    onRequestLogin: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenArtist: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var recent by remember { mutableStateOf<JSONArray?>(null) }
    var today by remember { mutableStateOf<JSONObject?>(null) }
    var recommendations by remember { mutableStateOf<List<JSONObject>?>(null) }
    var recommendationMeta by remember { mutableStateOf("Personalized picks") }
    var recommendationError by remember { mutableStateOf<String?>(null) }
    var artworkUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var loading by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var selectedSongJson by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSongArtwork by rememberSaveable { mutableStateOf<String?>(null) }
    var revealedKey by remember { mutableStateOf<String?>(null) }
    var deletingKey by remember { mutableStateOf<String?>(null) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    // Each app launch walks to the next slice of Audra's ranked catalog, so
    // opening the app never lands on the same first recommendation set.
    var recommendationOffset by remember(username) {
        mutableIntStateOf(
            username?.let { account ->
                val saved = store.recommendationOffset(account)
                val next = if (saved < 0) 0
                else (saved + RecommendationPageSize) % RecommendationWindow
                store.setRecommendationOffset(account, next)
                next
            } ?: 0
        )
    }

    val retry: () -> Unit = {
        refreshing = true
        username?.let { account ->
            val next = (recommendationOffset + RecommendationPageSize) % RecommendationWindow
            store.setRecommendationOffset(account, next)
            recommendationOffset = next
        }
        refreshKey++
    }

    fun deleteListen(listen: JSONObject, key: String) {
        val account = username ?: return
        if (deletingKey != null) return
        val listenId = listen.optString("id").takeIf { it.isNotBlank() } ?: return
        val token = store.token() ?: return
        deletingKey = key
        deleteError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { ResonanceApi().deleteListen(token, account, listenId) }
            }
            result.onSuccess {
                recent = recent?.withoutListenId(listenId)
                store.cachedHistory(account)?.let { cached ->
                    store.saveHistory(
                        account,
                        cached.withoutListenId(listenId),
                        store.cachedHistoryNextCursor(account)
                    )
                }
                if (revealedKey == key) revealedKey = null
            }.onFailure {
                deleteError = it.message ?: "Unable to delete this scrobble"
            }
            deletingKey = null
        }
    }

    LaunchedEffect(username, refreshKey) {
        val token = store.token()
        if (username == null || token == null) {
            recent = null
            today = null
            recommendations = null
            recommendationError = null
            error = null
            loading = false
            refreshing = false
            return@LaunchedEffect
        }
        if (recent == null) {
            store.cachedHistory(username)?.let { cached ->
                recent = JSONArray().apply {
                    for (index in 0 until minOf(8, cached.length())) {
                        cached.optJSONObject(index)?.let(::put)
                    }
                }
            }
        }
        store.cachedWrapped(username, "day")?.let { today = it }
        store.cachedRecommendations(username)?.let { cached ->
            recommendations = cached.optJSONArray("items")?.objects() ?: emptyList()
            recommendationMeta = recommendationLabel(cached)
        }

        loading = true
        deleteError = null
        revealedKey = null
        val api = ResonanceApi()
        val (recentResult, wrappedResult, recommendationResult) = withContext(Dispatchers.IO) {
            coroutineScope {
                val recentCall = async { runCatching { api.recentListens(token, username, 12) } }
                val wrappedCall = async { runCatching { api.wrapped(token, username, "day") } }
                val recommendationCall = async {
                    runCatching {
                        api.recommendations(
                            token = token,
                            username = username,
                            limit = RecommendationPageSize,
                            offset = recommendationOffset,
                            // Bypass the short-lived server cache so a new
                            // slice is computed even after a quick relaunch.
                            refresh = true
                        )
                    }
                }
                Triple(recentCall.await(), wrappedCall.await(), recommendationCall.await())
            }
        }

        var firstFailure: String? = null
        recentResult.onSuccess { page ->
            recent = page.optJSONArray("items") ?: JSONArray()
        }.onFailure {
            if (firstFailure == null) firstFailure = it.message ?: "Unable to load recent listens"
        }
        wrappedResult.onSuccess {
            today = it
            store.saveWrapped(username, "day", it)
            ResonanceWidgetProvider.requestUpdate(context)
        }.onFailure {
            if (firstFailure == null) firstFailure = it.message ?: "Unable to load today's stats"
        }
        recommendationResult.onSuccess {
            store.saveRecommendations(username, it)
            recommendations = it.optJSONArray("items")?.objects() ?: emptyList()
            recommendationMeta = recommendationLabel(it)
            recommendationError = null
        }.onFailure {
            recommendationError = it.message ?: "Unable to refresh recommendations"
        }
        error = firstFailure
        loading = false
        refreshing = false
    }

    val targets = remember(recent?.toString(), recommendations) {
        buildList {
            recent?.objects(8)?.forEach { item ->
                val artist = item.optString("artist")
                val track = item.optString("track")
                if (artist.isNotBlank() && track.isNotBlank()) {
                    add(ArtworkTarget(artist, track, item.optString("album").takeIf { it.isNotBlank() }))
                }
            }
            recommendations?.forEach { item ->
                val artist = item.optString("artist")
                val track = item.optString("track")
                if (artist.isNotBlank() && track.isNotBlank()) {
                    add(ArtworkTarget(artist, track, item.optString("album").takeIf { it.isNotBlank() }))
                }
            }
        }.distinctBy { it.key }
    }

    LaunchedEffect(username, targets) {
        val account = username
        val token = store.token()
        if (account == null || token == null || targets.isEmpty()) {
            artworkUrls = emptyMap()
            return@LaunchedEffect
        }
        val cached = store.cachedArtworkUrls(account)
        artworkUrls = cached
        val missing = targets.filterNot { cached.containsKey(it.key) }.take(20)
        if (missing.isEmpty()) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            val semaphore = Semaphore(4)
            coroutineScope {
                missing.map { target ->
                    async {
                        semaphore.withPermit {
                            runCatching {
                                ResonanceApi().artwork(token, target.artist, target.track, target.album)
                            }.getOrNull()?.takeIf { it.startsWith("http", true) }?.let { target.key to it }
                        }
                    }
                }.awaitAll().filterNotNull().toMap()
            }
        }
        if (loaded.isNotEmpty()) {
            store.saveArtworkUrls(account, loaded)
            artworkUrls = artworkUrls + loaded
        }
    }

    val recentItems = recent?.objects(6).orEmpty()
    val todayPlays = today?.optLong("total_plays", 0L)
    val todayArtists = today?.optLong("total_artists", 0L)
    val todayMinutes = today?.optLong("minutes", 0L)

    RPullToRefresh(
        isRefreshing = refreshing,
        onRefresh = retry,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 4.dp,
                bottom = 28.dp + floatingBarBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                HomeHeader(
                    username = username,
                    displayName = displayName,
                    avatar = avatar,
                    onOpenProfile = onOpenProfile,
                    onRequestLogin = onRequestLogin
                )
            }


            if (username == null) {
                item { WelcomePanel(onRequestLogin) }
                item { WelcomeFeatures() }
                item { FooterNote() }
            } else {
                if (nowPlaying != null) {
                    item {
                        NowPlayingHero(
                            nowPlaying = nowPlaying,
                            artwork = nowPlayingArtwork,
                            onClick = {
                                val resolvedArtwork = nowPlayingArtwork ?: nowPlaying.artwork
                                selectedSongJson = JSONObject()
                                    .put("track", nowPlaying.track)
                                    .put("artist", nowPlaying.artist)
                                    .apply {
                                        if (!nowPlaying.album.isNullOrBlank()) {
                                            put("album", nowPlaying.album)
                                        }
                                    }
                                    .toString()
                                selectedSongArtwork = resolvedArtwork
                            }
                        )
                    }
                }
                if (!detectionEnabled) {
                    item { DetectionPrompt(onEnableDetection) }
                } else if (!listenerConnected) {
                    item {
                        ListenerDisconnectedPrompt(
                            onReconnect = onReconnectListener,
                            onOpenSettings = onEnableDetection
                        )
                    }
                }
                if (error != null && recent != null) {
                    item { InlineMessage("Couldn't refresh. Showing your saved listening activity.", error = true) }
                }
                if (deleteError != null) {
                    item { InlineMessage(deleteError ?: "", error = true) }
                }

                item {
                    SectionHeader(
                        title = "Today",
                        supporting = "Your listening since midnight",
                        action = {
                            RGhostButton(onClick = onOpenStats) { RText("Details") }
                        }
                    )
                }
                item {
                    if (today == null && loading) {
                        HomeStatsSkeleton()
                    } else {
                        TodayBentoSection(
                            plays = todayPlays?.let(::formatCount) ?: "—",
                            artists = todayArtists?.let(::formatCount) ?: "—",
                            listening = todayMinutes?.let(::formatMinutes) ?: "—",
                            onClick = onOpenStats
                        )
                    }
                }
                if (loading && (recent != null || today != null)) {
                    item { ShimmerRefreshBar() }
                }

                item {
                    SectionHeader(
                        title = "Recently played",
                        action = {
                            RGhostButton(onClick = onOpenHistory) { RText("See all") }
                        }
                    )
                }
                item {
                    when {
                        recent == null && loading -> HomeRecentSkeleton(count = 5)
                        recent == null -> EmptyState(
                            icon = Icons.Rounded.CloudOff,
                            title = "Couldn't load your history",
                            body = error ?: "Check your connection and try again.",
                            actionLabel = "Try again",
                            onAction = retry
                        )
                        recentItems.isEmpty() -> EmptyState(
                            icon = Icons.Rounded.MusicNote,
                            title = "No scrobbles yet",
                            body = "Start playing music in another app with detection enabled, and your listens will appear here."
                        )
                        else -> RecentList(
                            items = recentItems,
                            artworkUrls = artworkUrls,
                            onSelectSong = { item, artwork ->
                                selectedSongJson = item.toString()
                                selectedSongArtwork = artwork
                            },
                            revealedKey = revealedKey,
                            deletingKey = deletingKey,
                            onRevealChange = { key -> revealedKey = key },
                            onDelete = { item, key -> deleteListen(item, key) }
                        )
                    }
                }

                item {
                    SectionHeader(
                        title = "Made for you",
                        supporting = recommendationMeta,
                        action = {
                            RIconButton(onClick = retry, enabled = !refreshing) {
                                RIcon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = "Refresh recommendations",
                                    tint = RTheme.colors.inkMuted
                                )
                            }
                        }
                    )
                }
                if (recommendationError != null && recommendations != null) {
                    item {
                        InlineMessage(
                            "Recommendations couldn't refresh. Showing saved picks.",
                            error = false
                        )
                    }
                }
                item {
                    when {
                        recommendations == null && loading -> HomeRecommendationsSkeleton(count = 3)
                        recommendations == null -> EmptyState(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Recommendations are warming up",
                            body = recommendationError
                                ?: "Resonance needs a little listening history before it can suggest tracks."
                        )
                        recommendations?.isEmpty() == true -> EmptyState(
                            icon = Icons.Rounded.GraphicEq,
                            title = "No picks yet",
                            body = "Keep listening; Audra will suggest tracks as your history grows."
                        )
                        else -> RecommendationRow(
                            items = recommendations.orEmpty(),
                            artworkUrls = artworkUrls,
                            onSelectSong = { item, artwork ->
                                selectedSongJson = item.toString()
                                selectedSongArtwork = artwork
                            }
                        )
                    }
                }
                item { FooterNote() }
            }
        }
    }

    val activeSeed = remember(selectedSongJson, selectedSongArtwork) {
        selectedSongJson?.let { raw ->
            runCatching { JSONObject(raw) }.getOrNull()?.toSongSeed(selectedSongArtwork)
        }
    }
    if (activeSeed != null) {
        SongDetailsSheet(
            seed = activeSeed,
            store = store,
            onDismiss = {
                selectedSongJson = null
                selectedSongArtwork = null
            },
            onOpenArtist = { artistName ->
                selectedSongJson = null
                selectedSongArtwork = null
                onOpenArtist(artistName)
            }
        )
    }
}

@Composable
private fun HomeHeader(
    username: String?,
    displayName: String?,
    avatar: String?,
    onOpenProfile: () -> Unit,
    onRequestLogin: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BrandHeader(
            trailing = {
                if (username != null) {
                    Avatar(
                        image = avatar,
                        name = displayName ?: username,
                        size = 42.dp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onOpenProfile)
                    )
                } else {
                    RGhostButton(onClick = onRequestLogin) { RText("Sign in") }
                }
            }
        )
        Spacer(Modifier.height(14.dp))
        if (username != null) {
            RText(
                text = "Listening",
                style = RTheme.type.bodyMedium,
                color = RTheme.colors.inkMuted
            )
            RText(
                text = displayName ?: username,
                style = RTheme.type.displayMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            RText(
                text = "Your listening archive",
                style = RTheme.type.bodyMedium,
                color = RTheme.colors.inkMuted
            )
            RText(
                text = "Every listen, kept",
                style = RTheme.type.displayMedium
            )
        }
    }
}

@Composable
private fun TodayBentoSection(
    plays: String,
    artists: String,
    listening: String,
    onClick: () -> Unit
) {
    val accent = RTheme.colors.accent
    val dark = LocalResonanceDarkTheme.current
    val baseColor = RTheme.colors.surface
    val heroInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Clean flat hero tile with subtle fluted ribs — no gradient, no visualizer icon.
        RSurface(
            modifier = Modifier
                .fillMaxWidth()
                .rPressable(heroInteraction, pressedScale = 0.98f, onClick = onClick),
            shape = RoundedCornerShape(24.dp),
            color = baseColor
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                FlutedSurfaceOverlay(dark = dark, modifier = Modifier.matchParentSize())
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    RText(
                        text = "SCROBBLES TODAY",
                        style = RTheme.type.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.0.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent
                    )
                    RText(
                        text = plays,
                        style = RTheme.type.displayLarge.copy(
                            fontSize = 46.sp,
                            lineHeight = 50.sp,
                            letterSpacing = (-2.0).sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = RTheme.colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Compact split metric tiles for Artists & Listening time.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TodaySubTile(
                value = artists,
                label = "ARTISTS",
                dark = dark,
                modifier = Modifier.weight(1f),
                onClick = onClick
            )
            TodaySubTile(
                value = listening,
                label = "LISTENING",
                dark = dark,
                modifier = Modifier.weight(1f),
                onClick = onClick
            )
        }
    }
}

@Composable
private fun TodaySubTile(
    value: String,
    label: String,
    dark: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    RSurface(
        modifier = modifier.rPressable(interaction, pressedScale = 0.97f, onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = RTheme.colors.surface
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            FlutedSurfaceOverlay(dark = dark, modifier = Modifier.matchParentSize())
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                RText(
                    text = value,
                    style = RTheme.type.displayMedium.copy(
                        fontSize = 28.sp,
                        lineHeight = 32.sp,
                        letterSpacing = (-1.1).sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = RTheme.colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                RText(
                    text = label,
                    style = RTheme.type.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 0.9.sp,
                        fontWeight = FontWeight.Bold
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
private fun FlutedSurfaceOverlay(
    dark: Boolean,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val ribWidth = 10.dp.toPx().coerceAtLeast(12f)
        val highlightAlpha = if (dark) 0.055f else 0.36f
        val shadeAlpha = if (dark) 0.18f else 0.045f
        var x = 0f
        while (x < size.width) {
            val sliceW = ribWidth.coerceAtMost(size.width - x)
            drawRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to androidx.compose.ui.graphics.Color.White.copy(alpha = highlightAlpha),
                        0.35f to androidx.compose.ui.graphics.Color.White.copy(alpha = highlightAlpha * 0.15f),
                        0.65f to androidx.compose.ui.graphics.Color.Black.copy(alpha = shadeAlpha * 0.25f),
                        1.0f to androidx.compose.ui.graphics.Color.Black.copy(alpha = shadeAlpha)
                    ),
                    startX = x,
                    endX = x + sliceW
                ),
                topLeft = androidx.compose.ui.geometry.Offset(x, 0f),
                size = androidx.compose.ui.geometry.Size(sliceW, size.height)
            )
            x += ribWidth
        }
    }
}

@Composable
private fun NowPlayingHero(
    nowPlaying: NowPlaying,
    artwork: String?,
    onClick: () -> Unit
) {
    val dark = LocalResonanceDarkTheme.current
    val accent = RTheme.colors.accent
    val outerShape = RoundedCornerShape(28.dp)
    val artShape = RoundedCornerShape(20.dp)
    val interaction = remember { MutableInteractionSource() }

    // Clean, flat architectural stage — Now Playing label + visualizer only, zero dot, gradient, badge, or slider.
    RSurface(
        modifier = Modifier
            .fillMaxWidth()
            .rPressable(interaction, pressedScale = 0.985f, onClick = onClick),
        shape = outerShape,
        color = RTheme.colors.surface,
        contentColor = RTheme.colors.ink
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .shadow(
                        elevation = if (dark) 16.dp else 10.dp,
                        shape = artShape,
                        ambientColor = accent.copy(alpha = 0.35f),
                        spotColor = Color.Black.copy(alpha = if (dark) 0.6f else 0.22f)
                    )
            ) {
                ArtworkImage(
                    model = artwork ?: nowPlaying.artwork,
                    contentDescription = "Now playing artwork",
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 20.dp
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RText(
                        text = "Now Playing",
                        style = RTheme.type.labelSmall.copy(
                            fontSize = 11.5.sp,
                            letterSpacing = 0.3.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent,
                        maxLines = 1
                    )
                    if (nowPlaying.isPlaying) {
                        EqualizerBars(color = accent)
                    }
                }

                Spacer(Modifier.height(2.dp))

                RText(
                    text = nowPlaying.track,
                    style = RTheme.type.titleLarge.copy(
                        fontSize = 21.sp,
                        lineHeight = 25.sp,
                        letterSpacing = (-0.55).sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = RTheme.colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                RText(
                    text = nowPlaying.artist,
                    style = RTheme.type.bodyMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = RTheme.colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!nowPlaying.album.isNullOrBlank()) {
                    RText(
                        text = nowPlaying.album,
                        style = RTheme.type.bodySmall.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = RTheme.colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DetectionPrompt(onEnableDetection: () -> Unit) {
    ResonanceCard(
        color = RTheme.colors.surface,
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(RTheme.colors.amber.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                RIcon(Icons.Rounded.GraphicEq, null, tint = RTheme.colors.amber, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                RText("Detection is off", style = RTheme.type.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                RText(
                    "Grant notification access so Resonance can see what's playing in other apps.",
                    style = RTheme.type.bodySmall,
                    color = RTheme.colors.inkMuted
                )
            }
        }
        RButton(onClick = onEnableDetection, modifier = Modifier.fillMaxWidth()) {
            RText("Enable detection")
        }
    }
}

@Composable
private fun ListenerDisconnectedPrompt(
    onReconnect: () -> Unit,
    onOpenSettings: () -> Unit
) {
    ResonanceCard(
        color = RTheme.colors.surface,
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(RTheme.colors.amber.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                RIcon(Icons.Rounded.GraphicEq, null, tint = RTheme.colors.amber, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                RText("Listener disconnected", style = RTheme.type.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                RText(
                    "Notification access is granted, but the detection service is not connected right now.",
                    style = RTheme.type.bodySmall,
                    color = RTheme.colors.inkMuted
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RButton(onClick = onReconnect, modifier = Modifier.weight(1f)) {
                RText("Reconnect")
            }
            RGhostButton(onClick = onOpenSettings) {
                RText("Settings")
            }
        }
    }
}

@Composable
private fun WelcomePanel(onRequestLogin: () -> Unit) {
    val primary = RTheme.colors.accent
    RSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = RTheme.colors.surface
    ) {
        Column(
            Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(RTheme.colors.surfaceHigh),
                contentAlignment = Alignment.Center
            ) {
                BrandMark(size = 26.dp, tint = primary)
            }
            RText("Every listen, kept", style = RTheme.type.headlineMedium)
            RText(
                "Resonance is a private home for your listening history. Connect your account and this app will scrobble what you play, automatically.",
                style = RTheme.type.bodyMedium,
                color = RTheme.colors.inkMuted
            )
            RButton(
                onClick = onRequestLogin,
                modifier = Modifier.fillMaxWidth()
            ) {
                RText("Connect your account")
            }
            RText(
                "Already scrobbling elsewhere? Your history and imports live on the Resonance website.",
                style = RTheme.type.bodySmall,
                color = RTheme.colors.inkMuted
            )
        }
    }
}

@Composable
private fun WelcomeFeatures() {
    ResonanceCard(
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.Top
    ) {
        FeatureRow(
            icon = Icons.Rounded.GraphicEq,
            title = "Automatic scrobbling",
            body = "Detects playback from compatible music apps and submits listens in the background."
        )
        RHairline(color = dividerHairlineColor())
        FeatureRow(
            icon = Icons.Rounded.BarChart,
            title = "Stats that stay with you",
            body = "Recaps, streaks, listening clocks and top artists for any period."
        )
        RHairline(color = dividerHairlineColor())
        FeatureRow(
            icon = Icons.Rounded.Lock,
            title = "Your data, your server",
            body = "History stays on your Resonance instance and never becomes an ad profile."
        )
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, title: String, body: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(RTheme.colors.accent.copy(alpha = 0.11f)),
            contentAlignment = Alignment.Center
        ) {
            RIcon(icon, null, tint = RTheme.colors.accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            RText(title, style = RTheme.type.titleSmall)
            RText(
                body,
                style = RTheme.type.bodySmall,
                color = RTheme.colors.inkMuted
            )
        }
    }
}

@Composable
private fun RecentList(
    items: List<JSONObject>,
    artworkUrls: Map<String, String>,
    onSelectSong: (JSONObject, String?) -> Unit,
    revealedKey: String?,
    deletingKey: String?,
    onRevealChange: (String?) -> Unit,
    onDelete: (JSONObject, String) -> Unit
) {
    // Borderless, open-canvas track list — no enclosing card container.
    val canvasColor = RTheme.colors.canvas
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Top
    ) {
        items.forEachIndexed { index, item ->
            val artist = item.optString("artist", "Unknown artist")
            val track = item.optString("track", "Unknown track")
            val album = item.optString("album").takeIf { it.isNotBlank() && it != "null" }
            val artwork = artworkUrls.artworkUrlFor(artist, track)
            val rowKey = listenKey(item)
            SwipeToDeleteScrobbleRow(
                itemKey = rowKey,
                enabled = item.optString("id").isNotBlank(),
                revealed = revealedKey == rowKey,
                deleting = deletingKey == rowKey,
                foregroundColor = canvasColor,
                onRevealChange = { open -> onRevealChange(if (open) rowKey else null) },
                onDelete = { onDelete(item, rowKey) }
            ) { _ ->
                TrackRow(
                    track = track,
                    artist = artist,
                    album = album,
                    artwork = artwork,
                    trailing = formatListenTime(item.optString("listened_at")),
                    showDivider = index < items.lastIndex,
                    onClick = { onSelectSong(item, artwork) }
                )
            }
        }
    }
}

private fun listenKey(item: JSONObject): String =
    item.optString("id").ifBlank {
        "${item.optString("artist")}|${item.optString("track")}|${item.optString("listened_at")}"
    }

private fun JSONArray.withoutListenId(listenId: String): JSONArray =
    JSONArray(
        (0 until length())
            .mapNotNull { optJSONObject(it) }
            .filter { it.optString("id") != listenId }
    )

@Composable
private fun RecommendationRow(
    items: List<JSONObject>,
    artworkUrls: Map<String, String>,
    onSelectSong: (JSONObject, String?) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        items(count = items.size) { index ->
            val item = items[index]
            val artist = item.optString("artist", "Unknown artist")
            val track = item.optString("track", "Unknown track")
            val artwork = artworkUrls.artworkUrlFor(artist, track)
            RecommendationCard(
                item = item,
                artwork = artwork,
                onClick = { onSelectSong(item, artwork) }
            )
        }
    }
}

@Composable
private fun RecommendationCard(
    item: JSONObject,
    artwork: String?,
    onClick: () -> Unit
) {
    val artist = item.optString("artist", "Unknown artist")
    val track = item.optString("track", "Unknown track")
    val score = item.optDouble("score", 0.0).coerceIn(0.0, 1.0)
    val accent = RTheme.colors.accent
    val interaction = remember { MutableInteractionSource() }

    // Unobstructed square editorial sleeve floating directly on the open canvas.
    Column(
        modifier = Modifier
            .width(192.dp)
            .rPressable(interaction, pressedScale = 0.96f, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ArtworkImage(
            model = artwork,
            contentDescription = "Artwork for $track by $artist",
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            cornerRadius = 22.dp
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            RText(
                text = track,
                style = RTheme.type.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = RTheme.colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            RText(
                text = artist,
                style = RTheme.type.bodySmall,
                color = RTheme.colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(RTheme.colors.surfaceHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(score.toFloat().coerceIn(0.08f, 1f))
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
                RText(
                    text = formatScore(score),
                    style = RTheme.type.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = accent
                )
            }
        }
    }
}

@Composable
private fun FooterNote() {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandMark(size = 14.dp, tint = RTheme.colors.inkMuted)
        Spacer(Modifier.width(8.dp))
        RText(
            "Synced with ${ResonanceServer.hostLabel()}",
            style = RTheme.type.bodySmall.copy(fontSize = 11.sp),
            color = RTheme.colors.inkMuted
        )
    }
}

private fun JSONArray.objects(limit: Int = Int.MAX_VALUE): List<JSONObject> =
    (0 until minOf(length(), limit)).mapNotNull { optJSONObject(it) }

private fun recommendationLabel(json: JSONObject): String {
    val parts = listOf(
        json.optString("engine"),
        json.optString("phase"),
        json.optString("source")
    ).filter { it.isNotBlank() && it != "null" }
    return parts.joinToString(" · ").ifBlank { "Personalized picks" }
}

private const val RecommendationPageSize = 10
private const val RecommendationWindow = 200
