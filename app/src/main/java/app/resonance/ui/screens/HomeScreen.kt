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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import app.resonance.ui.components.ArtworkImage
import app.resonance.ui.components.Avatar
import app.resonance.ui.components.BrandHeader
import app.resonance.ui.components.BrandMark
import app.resonance.ui.components.EmptyState
import app.resonance.ui.components.EqualizerBars
import app.resonance.ui.components.Eyebrow
import app.resonance.ui.components.InlineMessage
import app.resonance.ui.components.PageLoading
import app.resonance.ui.components.ResonanceCard
import app.resonance.ui.components.SectionHeader
import app.resonance.ui.components.SongDetailsSheet
import app.resonance.ui.components.StatStrip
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

    PullToRefreshBox(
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
                            artwork = nowPlayingArtwork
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
                            TextButton(onClick = onOpenStats) { Text("Details") }
                        }
                    )
                }
                item {
                    StatStrip(
                        listOf(
                            (todayPlays?.let(::formatCount) ?: "—") to "Scrobbles",
                            (todayArtists?.let(::formatCount) ?: "—") to "Artists",
                            (todayMinutes?.let(::formatMinutes) ?: "—") to "Listening"
                        )
                    )
                }

                item {
                    SectionHeader(
                        title = "Recently played",
                        action = {
                            TextButton(onClick = onOpenHistory) { Text("See all") }
                        }
                    )
                }
                item {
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
                            IconButton(onClick = retry, enabled = !refreshing) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = "Refresh recommendations",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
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
                    TextButton(onClick = onRequestLogin) { Text("Sign in") }
                }
            }
        )
        Spacer(Modifier.height(16.dp))
        if (username != null) {
            Text(
                text = "Listening",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = displayName ?: username,
                style = MaterialTheme.typography.displaySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(
                text = "Your listening archive",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(text = "Every listen, kept", style = MaterialTheme.typography.displaySmall)
        }
    }
}

@Composable
private fun NowPlayingHero(nowPlaying: NowPlaying, artwork: String?) {
    ResonanceCard(
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArtworkImage(
                model = artwork ?: nowPlaying.artwork,
                contentDescription = "Now playing artwork",
                modifier = Modifier.size(84.dp),
                cornerRadius = 12.dp
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("Now playing")
                    Spacer(Modifier.weight(1f))
                    if (nowPlaying.isPlaying) EqualizerBars()
                }
                Text(
                    text = nowPlaying.track,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = nowPlaying.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!nowPlaying.album.isNullOrBlank()) {
                    Text(
                        text = nowPlaying.album,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun RecentList(
    items: List<JSONObject>,
    artworkUrls: Map<String, String>,
    onSelectSong: (JSONObject, String?) -> Unit,
    revealedKey: String?,
    deletingKey: String?,
    onRevealChange: (String?) -> Unit,
    onDelete: (JSONObject, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.Top) {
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
        horizontalArrangement = Arrangement.spacedBy(12.dp),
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
    Surface(
        modifier = Modifier
            .width(168.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ArtworkImage(
                model = artwork,
                contentDescription = "Artwork for $track by $artist",
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                cornerRadius = 8.dp
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = track,
                    style = MaterialTheme.typography.titleSmall,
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Match",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                Text(
                    formatScore(score),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(score.toFloat())
                        .height(4.dp)
                        .background(MaterialTheme.colorScheme.primary)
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
        BrandMark(size = 14.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Text(
            "Synced with ${ResonanceServer.hostLabel()}",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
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
