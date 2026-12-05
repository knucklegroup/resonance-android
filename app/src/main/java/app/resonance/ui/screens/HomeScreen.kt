package app.resonance.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.resonance.data.ResonanceApi
import app.resonance.data.ResonanceServer
import app.resonance.data.SecureStore
import app.resonance.data.songdetails.toSongSeed
import app.resonance.widget.ResonanceWidgetProvider
import app.resonance.ui.NowPlaying
import app.resonance.ui.components.ArtworkImage
import app.resonance.ui.components.Avatar
import app.resonance.ui.components.BrandMark
import app.resonance.ui.components.EmptyState
import app.resonance.ui.components.EqualizerBars
import app.resonance.ui.components.InlineMessage
import app.resonance.ui.components.PageLoading
import app.resonance.ui.components.ResonanceCard
import app.resonance.ui.components.SongDetailsSheet
import app.resonance.ui.components.SwipeToDeleteScrobbleRow
import app.resonance.ui.components.TrackRow
import app.resonance.ui.components.formatCount
import app.resonance.ui.components.formatListenTime
import app.resonance.ui.components.formatMinutes
import app.resonance.ui.components.formatScore
import app.resonance.ui.theme.Amber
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

private enum class HomeSectionTab {
    OVERVIEW,
    HISTORY,
    ENGINE
}

private data class ArtworkTarget(val artist: String, val track: String, val album: String?) {
    val key: String get() = "$artist|||$track"
}

@OptIn(ExperimentalMaterial3Api::class)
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
    onOpenStats: () -> Unit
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
    val allRecentItems = recent?.objects(12).orEmpty()
    val todayPlays = today?.optLong("total_plays", 0L)
    val todayArtists = today?.optLong("total_artists", 0L)
    val todayMinutes = today?.optLong("minutes", 0L)
    val todayStreak = today?.optLong("streak_days", 0L) ?: 0L
    val todayNewArtists = today?.optInt("new_artists", 0) ?: 0
    val engineBadge = remember(recommendationMeta) {
        recommendationMeta
            .substringBefore(" · ")
            .trim()
            .takeIf { it.isNotBlank() && it != "Personalized picks" }
            ?: "Audra"
    }
    var activeTab by rememberSaveable(username) { mutableStateOf(HomeSectionTab.OVERVIEW) }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = retry,
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to MaterialTheme.colorScheme.primary.copy(alpha = 0.11f),
                    0.26f to MaterialTheme.colorScheme.background,
                    1.0f to MaterialTheme.colorScheme.background
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = 28.dp + floatingBarBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "home-header") {
                HomeHeader(
                    username = username,
                    displayName = displayName,
                    avatar = avatar,
                    nowPlaying = nowPlaying,
                    nowPlayingArtwork = nowPlayingArtwork,
                    isLive = nowPlaying != null || (detectionEnabled && listenerConnected),
                    onOpenProfile = onOpenProfile,
                    onRequestLogin = onRequestLogin,
                    onOpenActiveTrack = if (nowPlaying != null) {
                        {
                            val seedJson = JSONObject()
                                .put("track", nowPlaying.track)
                                .put("artist", nowPlaying.artist)
                                .apply {
                                    if (!nowPlaying.album.isNullOrBlank()) put("album", nowPlaying.album)
                                }
                            selectedSongJson = seedJson.toString()
                            selectedSongArtwork = nowPlayingArtwork ?: nowPlaying.artwork
                        }
                    } else null
                )
            }

            if (username == null) {
                item { WelcomePanel(onRequestLogin) }
                item { WelcomeFeatures() }
                item { FooterNote() }
            } else {
                item(key = "home-tab-bar") {
                    HomeViewSwitcher(
                        selected = activeTab,
                        historyCount = allRecentItems.size,
                        engineLabel = engineBadge,
                        onSelect = { activeTab = it }
                    )
                }

                if (!detectionEnabled) {
                    item(key = "detection-prompt") { DetectionPrompt(onEnableDetection) }
                } else if (!listenerConnected) {
                    item(key = "listener-prompt") {
                        ListenerDisconnectedPrompt(
                            onReconnect = onReconnectListener,
                            onOpenSettings = onEnableDetection
                        )
                    }
                }
                if (error != null && recent != null) {
                    item(key = "refresh-error") {
                        InlineMessage("Couldn't refresh. Showing your saved listening activity.", error = true)
                    }
                }
                if (deleteError != null) {
                    item(key = "delete-error") {
                        InlineMessage(deleteError ?: "", error = true)
                    }
                }

                when (activeTab) {
                    HomeSectionTab.OVERVIEW -> {
                        item(key = "today-section") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                HomeSectionHeaderRow(
                                    title = "Today",
                                    subtitle = "Your listening since midnight",
                                    actionLabel = "Details",
                                    onAction = onOpenStats
                                )
                                TodayBentoCard(
                                    scrobbles = todayPlays?.let(::formatCount) ?: "—",
                                    artists = todayArtists?.let(::formatCount) ?: "—",
                                    listening = todayMinutes?.let(::formatMinutes) ?: "—",
                                    streakDays = todayStreak,
                                    newArtists = todayNewArtists,
                                    latestListenTime = recentItems.firstOrNull()
                                        ?.optString("listened_at")
                                        ?.takeIf { it.isNotBlank() && it != "null" }
                                        ?.let(::formatListenTime),
                                    onOpenStats = onOpenStats
                                )
                            }
                        }

                        item(key = "recent-section") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                HomeSectionHeaderRow(
                                    title = "Recently played",
                                    subtitle = null,
                                    actionLabel = "See all",
                                    onAction = onOpenHistory
                                )
                                when {
                                    recent == null && loading -> PageLoading("Loading your scrobbles")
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
                                    else -> RecentTracksCard(
                                        items = recentItems,
                                        nowPlaying = nowPlaying,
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
                        }

                        item(key = "made-for-you-section") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                MadeForYouHeader(
                                    meta = recommendationMeta,
                                    refreshing = refreshing,
                                    onRefresh = retry
                                )
                                if (recommendationError != null && recommendations != null) {
                                    InlineMessage(
                                        "Recommendations couldn't refresh. Showing saved picks.",
                                        error = false
                                    )
                                }
                                when {
                                    recommendations == null && loading -> PageLoading("Finding your next favourites")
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
                                    else -> {
                                        val allPicks = recommendations.orEmpty()
                                        val previewPicks = allPicks.take(4)
                                        RecommendationGrid(
                                            items = previewPicks,
                                            artworkUrls = artworkUrls,
                                            onSelectSong = { item, artwork ->
                                                selectedSongJson = item.toString()
                                                selectedSongArtwork = artwork
                                            }
                                        )
                                        if (allPicks.size > previewPicks.size) {
                                            TextButton(
                                                onClick = { activeTab = HomeSectionTab.ENGINE },
                                                modifier = Modifier.align(Alignment.End)
                                            ) {
                                                Text("Show all ${allPicks.size} in $engineBadge")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HomeSectionTab.HISTORY -> {
                        item(key = "home-history-tab") {
                            when {
                                recent == null && loading -> PageLoading("Loading your scrobbles")
                                allRecentItems.isEmpty() -> EmptyState(
                                    icon = Icons.Rounded.MusicNote,
                                    title = "No scrobbles yet",
                                    body = "Start playing music in another app with detection enabled, and your listens will appear here."
                                )
                                else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = "Recent Scrobble Log",
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${allRecentItems.size} recent captures · Newest first",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            todayPlays?.let { total ->
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                                        .border(
                                                            1.dp,
                                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                                            RoundedCornerShape(50)
                                                        )
                                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        text = "${formatCount(total)} today",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontFeatureSettings = "tnum"
                                                        ),
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    RecentTracksCard(
                                        items = allRecentItems,
                                        nowPlaying = nowPlaying,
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

                                    TextButton(
                                        onClick = onOpenHistory,
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        Text("Open full History tab")
                                    }
                                }
                            }
                        }
                    }

                    HomeSectionTab.ENGINE -> {
                        item(key = "home-engine-tab") {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = "RECOMMENDATION ENGINE",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        letterSpacing = 0.6.sp
                                                    ),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = recommendationMeta,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                                    .border(
                                                        1.dp,
                                                        MaterialTheme.colorScheme.outlineVariant,
                                                        RoundedCornerShape(12.dp)
                                                    )
                                                    .clickable(enabled = !refreshing, role = Role.Button, onClick = retry),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Refresh,
                                                    contentDescription = "Refresh recommendations",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            EngineStatTile(
                                                label = "Artists today",
                                                value = todayArtists?.let(::formatCount) ?: "—",
                                                highlight = false,
                                                modifier = Modifier.weight(1f)
                                            )
                                            EngineStatTile(
                                                label = "Loaded picks",
                                                value = formatCount(recommendations?.size?.toLong() ?: 0L),
                                                highlight = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                val picks = recommendations.orEmpty()
                                when {
                                    recommendations == null && loading -> PageLoading("Finding your next favourites")
                                    picks.isEmpty() -> EmptyState(
                                        icon = Icons.Rounded.GraphicEq,
                                        title = "No picks yet",
                                        body = recommendationError
                                            ?: "Keep listening; Audra will suggest tracks as your history grows."
                                    )
                                    else -> RecommendationGrid(
                                        items = picks,
                                        artworkUrls = artworkUrls,
                                        onSelectSong = { item, artwork ->
                                            selectedSongJson = item.toString()
                                            selectedSongArtwork = artwork
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "footer-note") { FooterNote() }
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
            }
        )
    }
}

@Composable
private fun HomeHeader(
    username: String?,
    displayName: String?,
    avatar: String?,
    nowPlaying: NowPlaying?,
    nowPlayingArtwork: String?,
    isLive: Boolean,
    onOpenProfile: () -> Unit,
    onRequestLogin: () -> Unit,
    onOpenActiveTrack: (() -> Unit)?
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val bgColor = MaterialTheme.colorScheme.background
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BrandMark(size = 26.dp, tint = MaterialTheme.colorScheme.onBackground)
                Text(
                    text = "resonance",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (username != null && isLive) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(
                                1.dp,
                                primaryColor.copy(alpha = 0.35f),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(primaryColor)
                        )
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            ),
                            color = primaryColor
                        )
                    }
                }
            }

            if (username != null) {
                Box(modifier = Modifier.size(42.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .border(1.5.dp, primaryColor.copy(alpha = 0.45f), CircleShape)
                            .clickable(role = Role.Button, onClick = onOpenProfile),
                        contentAlignment = Alignment.Center
                    ) {
                        Avatar(
                            image = avatar,
                            name = displayName ?: username,
                            size = 38.dp
                        )
                    }
                    if (nowPlaying?.isPlaying == true) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(bgColor)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(primaryColor)
                        )
                    }
                }
            } else {
                TextButton(onClick = onRequestLogin) { Text("Sign in") }
            }
        }

        if (username != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (nowPlaying?.isPlaying == true) {
                            EqualizerBars(color = primaryColor)
                        }
                        Text(
                            text = when {
                                nowPlaying?.isPlaying == true -> "Listening"
                                nowPlaying != null -> "Paused"
                                else -> "Ready to scrobble"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = if (nowPlaying?.isPlaying == true) primaryColor
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = displayName ?: username,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.8).sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (nowPlaying != null) {
                    Surface(
                        modifier = Modifier
                            .widthIn(min = 128.dp, max = 216.dp)
                            .then(
                                if (onOpenActiveTrack != null) {
                                    Modifier.clickable(role = Role.Button, onClick = onOpenActiveTrack)
                                } else {
                                    Modifier
                                }
                            ),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ArtworkImage(
                                model = nowPlayingArtwork ?: nowPlaying.artwork,
                                contentDescription = "Active track cover",
                                modifier = Modifier.size(28.dp),
                                cornerRadius = 8.dp
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = if (nowPlaying.isPlaying) "ACTIVE" else "PAUSED",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = primaryColor
                                )
                                Text(
                                    text = nowPlaying.track,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Your listening archive",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Every listen, kept",
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun HomeViewSwitcher(
    selected: HomeSectionTab,
    historyCount: Int,
    engineLabel: String,
    onSelect: (HomeSectionTab) -> Unit
) {
    val tabs = listOf(
        HomeSectionTab.OVERVIEW to "Overview",
        HomeSectionTab.HISTORY to "History ($historyCount)",
        HomeSectionTab.ENGINE to engineLabel
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tabs.forEach { (tab, label) ->
            val isSelected = tab == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else Color.Transparent
                    )
                    .then(
                        if (isSelected) {
                            Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                RoundedCornerShape(12.dp)
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clickable(role = Role.Tab) { onSelect(tab) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HomeSectionHeaderRow(
    title: String,
    subtitle: String?,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Button, onClick = onAction)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun TodayBentoCard(
    scrobbles: String,
    artists: String,
    listening: String,
    streakDays: Long,
    newArtists: Int,
    latestListenTime: String?,
    onOpenStats: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TodayMetricTile(
                    value = scrobbles,
                    label = "Scrobbles",
                    accentColor = primaryColor.copy(alpha = 0.72f),
                    onClick = onOpenStats,
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(
                    modifier = Modifier.height(46.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                TodayMetricTile(
                    value = artists,
                    label = "Artists",
                    accentColor = primaryColor.copy(alpha = 0.72f),
                    onClick = onOpenStats,
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(
                    modifier = Modifier.height(46.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                TodayMetricTile(
                    value = listening,
                    label = "Listening",
                    accentColor = primaryColor.copy(alpha = 0.72f),
                    onClick = onOpenStats,
                    modifier = Modifier.weight(1f)
                )
            }

            if (latestListenTime != null || streakDays > 0L || newArtists > 0) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(primaryColor)
                        )
                        val leftText = buildAnnotatedString {
                            if (latestListenTime != null) {
                                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                    append("Latest listen: ")
                                }
                                withStyle(
                                    SpanStyle(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                ) {
                                    append(latestListenTime)
                                }
                            } else {
                                withStyle(
                                    SpanStyle(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                ) {
                                    append("$streakDays-day streak")
                                }
                            }
                        }
                        Text(
                            text = leftText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                        )
                    }
                    val rightLabel = when {
                        newArtists > 0 -> "+$newArtists new artists"
                        streakDays > 0L && latestListenTime != null -> "$streakDays-day streak"
                        else -> "Updated today"
                    }
                    Text(
                        text = rightLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = primaryColor
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayMetricTile(
    value: String,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .width(24.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
    }
}

@Composable
private fun EngineStatTile(
    label: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (highlight) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun MadeForYouHeader(
    meta: String,
    refreshing: Boolean,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Made for you",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .clickable(enabled = !refreshing, role = Role.Button, onClick = onRefresh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Refresh recommendations",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DetectionPrompt(onEnableDetection: () -> Unit) {
    ResonanceCard(
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Amber.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.GraphicEq, null, tint = Amber, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Detection is off", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Grant notification access so Resonance can see what's playing in other apps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Button(onClick = onEnableDetection, modifier = Modifier.fillMaxWidth()) {
            Text("Enable detection")
        }
    }
}

@Composable
private fun ListenerDisconnectedPrompt(
    onReconnect: () -> Unit,
    onOpenSettings: () -> Unit
) {
    ResonanceCard(
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Amber.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.GraphicEq, null, tint = Amber, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Listener disconnected", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Notification access is granted, but the detection service is not connected right now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = onReconnect, modifier = Modifier.weight(1f)) {
                Text("Reconnect")
            }
            TextButton(onClick = onOpenSettings) {
                Text("Settings")
            }
        }
    }
}

@Composable
private fun WelcomePanel(onRequestLogin: () -> Unit) {
    ResonanceCard(
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            BrandMark(size = 32.dp, tint = MaterialTheme.colorScheme.primary)
        }
        Text("Every listen, kept", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Resonance is a private home for your listening history. Connect your account and this app will scrobble what you play, automatically.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = onRequestLogin, modifier = Modifier.fillMaxWidth()) {
            Text("Connect your account", modifier = Modifier.padding(vertical = 3.dp))
        }
        Text(
            "Already scrobbling elsewhere? Your history and imports live on the Resonance website.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        FeatureRow(
            icon = Icons.Rounded.BarChart,
            title = "Stats that stay with you",
            body = "Recaps, streaks, listening clocks and top artists for any period."
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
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
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.11f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecentTracksCard(
    items: List<JSONObject>,
    nowPlaying: NowPlaying?,
    artworkUrls: Map<String, String>,
    onSelectSong: (JSONObject, String?) -> Unit,
    revealedKey: String?,
    deletingKey: String?,
    onRevealChange: (String?) -> Unit,
    onDelete: (JSONObject, String) -> Unit
) {
    val cardColor = MaterialTheme.colorScheme.surfaceContainer
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = cardColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Top
        ) {
            items.forEachIndexed { index, item ->
                val artist = item.optString("artist", "Unknown artist")
                val track = item.optString("track", "Unknown track")
                val album = item.optString("album").takeIf { it.isNotBlank() && it != "null" }
                val artwork = artworkUrls["$artist|||$track"]
                val rowKey = listenKey(item)
                val isActiveTrack = nowPlaying?.let {
                    it.track.equals(track, ignoreCase = true) && it.artist.equals(artist, ignoreCase = true)
                } == true
                SwipeToDeleteScrobbleRow(
                    itemKey = rowKey,
                    enabled = item.optString("id").isNotBlank(),
                    revealed = revealedKey == rowKey,
                    deleting = deletingKey == rowKey,
                    foregroundColor = cardColor,
                    onRevealChange = { open -> onRevealChange(if (open) rowKey else null) },
                    onDelete = { onDelete(item, rowKey) }
                ) { wrapClick ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (isActiveTrack) {
                                    Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = if (isActiveTrack) 6.dp else 0.dp)
                    ) {
                        TrackRow(
                            track = track,
                            artist = artist,
                            album = album,
                            artwork = artwork,
                            trailing = formatListenTime(item.optString("listened_at")),
                            showDivider = index < items.lastIndex,
                            onClick = wrapClick { onSelectSong(item, artwork) }
                        )
                    }
                }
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
private fun RecommendationGrid(
    items: List<JSONObject>,
    artworkUrls: Map<String, String>,
    onSelectSong: (JSONObject, String?) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { item ->
                    val artist = item.optString("artist", "Unknown artist")
                    val track = item.optString("track", "Unknown track")
                    val artwork = artworkUrls["$artist|||$track"]
                    RecommendationCard(
                        item = item,
                        artwork = artwork,
                        onClick = { onSelectSong(item, artwork) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun RecommendationCard(
    item: JSONObject,
    artwork: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val artist = item.optString("artist", "Unknown artist")
    val track = item.optString("track", "Unknown track")
    val score = item.optDouble("score", 0.0).coerceIn(0.0, 1.0)
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ArtworkImage(
                model = artwork,
                contentDescription = "Artwork for $track by $artist",
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                cornerRadius = 16.dp
            )
            Column(
                modifier = Modifier.padding(horizontal = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = track,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Match",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = formatScore(score),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(score.toFloat().coerceAtLeast(0.06f))
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

@Composable
private fun FooterNote() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BrandMark(size = 14.dp, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Synced with ${ResonanceServer.hostLabel()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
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
