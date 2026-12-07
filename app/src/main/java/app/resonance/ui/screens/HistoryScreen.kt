package app.resonance.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.resonance.data.ResonanceApi
import app.resonance.data.SecureStore
import app.resonance.data.songdetails.toSongSeed
import app.resonance.ui.ArtworkTarget
import app.resonance.ui.artworkUrlFor
import app.resonance.ui.components.DestinationTitle
import app.resonance.ui.components.EmptyState
import app.resonance.ui.components.InlineMessage
import app.resonance.ui.components.PageLoading
import app.resonance.ui.components.SongDetailsSheet
import app.resonance.ui.components.SwipeToDeleteScrobbleRow
import app.resonance.ui.components.TrackRow
import app.resonance.ui.components.dayHeader
import app.resonance.ui.components.formatListenTime
import app.resonance.ui.resolveArtwork
import app.resonance.ui.toArtworkTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    store: SecureStore,
    username: String?,
    floatingBarBottomPadding: Dp,
    onRequestLogin: () -> Unit,
    onOpenArtist: (String) -> Unit = {}
) {
    var items by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var nextCursor by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var moreError by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var selectedSongJson by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSongArtwork by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var dateFilterKey by rememberSaveable { mutableStateOf(HistoryDateFilter.ALL.key) }
    var artworkUrls by remember(username) {
        mutableStateOf(username?.let(store::cachedArtworkUrls) ?: emptyMap())
    }
    var revealedKey by remember { mutableStateOf<String?>(null) }
    var deletingKey by remember { mutableStateOf<String?>(null) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val dateFilter = remember(dateFilterKey) { HistoryDateFilter.fromKey(dateFilterKey) }
    val hasActiveFilter = searchQuery.isNotBlank() || dateFilter != HistoryDateFilter.ALL

    val retry: () -> Unit = {
        refreshing = true
        refreshKey++
    }

    fun loadMore() {
        val account = username ?: return
        val cursor = nextCursor ?: return
        if (loadingMore) return
        loadingMore = true
        moreError = null
        scope.launch {
            val token = store.token()
            if (token == null) {
                loadingMore = false
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                runCatching { ResonanceApi().recentListens(token, account, 60, cursor) }
            }
            result.onSuccess { page ->
                val pageItems = page.optJSONArray("items")?.objects() ?: emptyList()
                val merged = (items + pageItems).distinctBy(::listenKey)
                items = merged
                nextCursor = page.optString("next_cursor").takeIf { it.isNotBlank() && it != "null" }
                store.saveHistory(account, JSONArray(merged), nextCursor)
            }.onFailure {
                moreError = it.message ?: "Unable to load older listens"
            }
            loadingMore = false
        }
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
                val remaining = items.filterNot { listenKey(it) == key }
                items = remaining
                store.saveHistory(account, JSONArray(remaining), nextCursor)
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
            items = emptyList()
            nextCursor = null
            loading = false
            refreshing = false
            return@LaunchedEffect
        }
        if (items.isEmpty()) {
            val cached = store.cachedHistory(username)
            if (cached != null) {
                items = cached.objects()
                nextCursor = store.cachedHistoryNextCursor(username)
            }
        }
        loading = true
        error = null
        moreError = null
        deleteError = null
        revealedKey = null
        val result = withContext(Dispatchers.IO) {
            runCatching { ResonanceApi().recentListens(token, username, 60) }
        }
        result.onSuccess { page ->
            items = page.optJSONArray("items")?.objects() ?: emptyList()
            nextCursor = page.optString("next_cursor").takeIf { it.isNotBlank() && it != "null" }
            store.saveHistory(username, JSONArray(items), nextCursor)
        }.onFailure {
            error = it.message ?: "Unable to load your listening history"
        }
        loading = false
        refreshing = false
    }

    val filteredItems = remember(items, searchQuery, dateFilter) {
        filterHistoryListens(items = items, query = searchQuery, dateFilter = dateFilter)
    }
    val groups = remember(filteredItems) {
        filteredItems.groupBy { dayHeader(it.optString("listened_at")) }
    }
    val artworkTargets = remember(items) {
        items.mapNotNull { it.toArtworkTarget() }
    }

    LaunchedEffect(username, artworkTargets) {
        val account = username ?: return@LaunchedEffect
        artworkUrls = artworkUrls + store.cachedArtworkUrls(account)
        val loaded = resolveArtwork(store, account, artworkTargets, maxFetches = 24)
        if (loaded.isNotEmpty()) {
            artworkUrls = artworkUrls + loaded
        }
    }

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
                top = 2.dp,
                bottom = 28.dp + floatingBarBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            item {
                DestinationTitle(
                    title = "History",
                    subtitle = "Every listen, in order"
                )
            }
            if (loading && items.isNotEmpty()) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
            if (error != null && items.isNotEmpty()) {
                item { InlineMessage("Couldn't refresh. Showing your saved history.", error = true) }
            }
            if (deleteError != null) {
                item { InlineMessage(deleteError ?: "", error = true) }
            }

            when {
                username == null -> item {
                    EmptyState(
                        icon = Icons.Rounded.History,
                        title = "Your listening history lives here",
                        body = "Connect your Resonance account to see every track, grouped by the day you played it.",
                        actionLabel = "Connect account",
                        onAction = onRequestLogin
                    )
                }
                items.isEmpty() && loading -> item { PageLoading("Loading your listening history") }
                items.isEmpty() -> item {
                    EmptyState(
                        icon = Icons.Rounded.CloudOff,
                        title = if (error == null) "No listens yet" else "Couldn't load history",
                        body = error
                            ?: "Start playing music with detection enabled and your listens will appear here.",
                        actionLabel = if (error == null) null else "Try again",
                        onAction = if (error == null) null else retry
                    )
                }
                else -> {
                    item(key = "history-filters") {
                        HistoryFilterBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            dateFilter = dateFilter,
                            onDateFilterChange = { dateFilterKey = it.key },
                            hasActiveFilter = hasActiveFilter,
                            shownCount = filteredItems.size,
                            totalCount = items.size,
                            onClear = {
                                searchQuery = ""
                                dateFilterKey = HistoryDateFilter.ALL.key
                                focusManager.clearFocus()
                            },
                            onDone = { focusManager.clearFocus() }
                        )
                    }
                    if (filteredItems.isEmpty()) {
                        item(key = "history-filter-empty") {
                            EmptyState(
                                icon = Icons.Rounded.SearchOff,
                                title = "No matching listens",
                                body = "No loaded listens match your current filter.",
                                actionLabel = "Clear filters",
                                onAction = {
                                    searchQuery = ""
                                    dateFilterKey = HistoryDateFilter.ALL.key
                                    focusManager.clearFocus()
                                }
                            )
                        }
                    } else {
                        groups.entries.forEachIndexed { groupIndex, (label, groupItems) ->
                            item(key = "date-$groupIndex-$label") {
                                DateHeader(label)
                            }
                            groupItems.forEachIndexed { index, listen ->
                                val artist = listen.optString("artist", "Unknown artist")
                                val track = listen.optString("track", "Unknown track")
                                val album = listen.optString("album").takeIf { it.isNotBlank() && it != "null" }
                                val artwork = artworkUrls.artworkUrlFor(artist, track)
                                item(key = "listen-$groupIndex-$index-${listen.optString("listened_at")}") {
                                    val rowKey = listenKey(listen)
                                    SwipeToDeleteScrobbleRow(
                                        itemKey = rowKey,
                                        enabled = listen.optString("id").isNotBlank(),
                                        revealed = revealedKey == rowKey,
                                        deleting = deletingKey == rowKey,
                                        onRevealChange = { open ->
                                            revealedKey = if (open) rowKey else null
                                        },
                                        onDelete = { deleteListen(listen, rowKey) }
                                    ) { _ ->
                                        TrackRow(
                                            track = track,
                                            artist = artist,
                                            album = album,
                                            artwork = artwork,
                                            trailing = formatListenTime(listen.optString("listened_at")),
                                            showDivider = index < groupItems.lastIndex,
                                            onClick = {
                                                selectedSongJson = listen.toString()
                                                selectedSongArtwork = artwork
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (moreError != null) {
                        item { InlineMessage(moreError ?: "", error = true) }
                    }
                    item {
                        LoadMoreFooter(
                            hasMore = nextCursor != null,
                            loading = loadingMore,
                            onLoadMore = { loadMore() }
                        )
                    }
                }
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
private fun HistoryFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    dateFilter: HistoryDateFilter,
    onDateFilterChange: (HistoryDateFilter) -> Unit,
    hasActiveFilter: Boolean,
    shownCount: Int,
    totalCount: Int,
    onClear: () -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            placeholder = { Text("Search tracks, artists, albums") },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onDone() })
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(HistoryDateFilter.entries, key = { it.key }) { option ->
                val selected = option == dateFilter
                FilterChip(
                    selected = selected,
                    onClick = { onDateFilterChange(option) },
                    label = { Text(option.label, style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(8.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }
        if (hasActiveFilter) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Showing $shownCount of $totalCount loaded",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onClear,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Clear")
                }
            }
        }
    }
}

@Composable
private fun DateHeader(label: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(10.dp))
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun LoadMoreFooter(hasMore: Boolean, loading: Boolean, onLoadMore: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (hasMore) {
            OutlinedButton(onClick = onLoadMore, enabled = !loading) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Loading")
                } else {
                    Text("Load older listens")
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "You're all caught up",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun JSONArray.objects(): List<JSONObject> =
    (0 until length()).mapNotNull { optJSONObject(it) }

private fun listenKey(item: JSONObject): String =
    item.optString("id").ifBlank {
        "${item.optString("artist")}|${item.optString("track")}|${item.optString("listened_at")}"
    }
