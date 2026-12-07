package app.resonance.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.PeopleAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.resonance.data.ResonanceApi
import app.resonance.data.SecureStore
import app.resonance.data.songdetails.toSongSeed
import app.resonance.ui.ArtworkTarget
import app.resonance.ui.artworkUrlFor
import app.resonance.ui.directArtworkUrl
import app.resonance.ui.toArtworkTarget
import app.resonance.ui.components.Avatar
import app.resonance.ui.components.ArtworkImage
import app.resonance.ui.components.DestinationTitle
import app.resonance.ui.components.EmptyState
import app.resonance.ui.components.InlineMessage
import app.resonance.ui.components.SectionHeader
import app.resonance.ui.components.SongDetailsSheet
import app.resonance.ui.components.TrackRow
import app.resonance.ui.components.formatCount
import app.resonance.ui.components.formatListenTime
import app.resonance.ui.resolveArtwork
import kotlinx.coroutines.CancellationException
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
import java.util.Locale

private enum class CommunityPage {
    FEED,
    FOLLOWERS,
    FRIENDS,
    PROFILE
}

private const val CommunityAvatarPrefix = "community-avatar|"

private data class CommunityFeedResponses(
    val feed: Result<List<JSONObject>>,
    val friends: Result<List<String>>
)

private data class CommunityProfileResponses(
    val profile: Result<ResonanceApi.Profile>,
    val relationship: Result<Boolean>,
    val recap: Result<JSONObject>,
    val comparison: Result<JSONObject?>
)

private data class CommunitySearchHit(
    val username: String,
    val displayName: String,
    val avatar: String?,
    val following: Boolean
)

internal val CommunityPeriods = listOf(
    "week" to "Week",
    "month" to "Month",
    "year" to "Year",
    "all" to "All"
)

@Composable
fun CommunityScreen(
    store: SecureStore,
    topInset: Dp,
    username: String?,
    floatingBarBottomPadding: Dp,
    onRequestLogin: () -> Unit,
    isActivePage: Boolean = true,
    onOpenArtist: (String) -> Unit = {}
) {
    if (username == null) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topInset),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 2.dp,
                bottom = 28.dp + floatingBarBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                DestinationTitle(
                    title = "Friends",
                    subtitle = "Find friends and share what you play"
                )
            }
            item {
                EmptyState(
                    icon = Icons.Rounded.PeopleAlt,
                    title = "Your friends circle starts here",
                    body = "Sign in to find friends, follow people back, and see their recent activity.",
                    actionLabel = "Sign in",
                    onAction = onRequestLogin
                )
            }
        }
        return
    }

    var page by rememberSaveable { mutableStateOf(CommunityPage.FEED) }
    var people by remember { mutableStateOf(emptyList<String>()) }
    var friends by remember { mutableStateOf(emptyList<String>()) }
    var feed by remember { mutableStateOf(emptyList<JSONObject>()) }
    var feedArtworkUrls by remember(username) {
        mutableStateOf(store.cachedArtworkUrls(username))
    }
    var profileAvatarUrls by remember(username) {
        mutableStateOf(
            store.cachedArtworkUrls(username).filterKeys {
                it.startsWith(CommunityAvatarPrefix)
            }
        )
    }
    var viewedUsername by rememberSaveable { mutableStateOf("") }
    var following by rememberSaveable { mutableStateOf(false) }
    var followingKnown by rememberSaveable { mutableStateOf(false) }
    var profile by remember { mutableStateOf<ResonanceApi.Profile?>(null) }
    var profileNowPlaying by remember { mutableStateOf<JSONObject?>(null) }
    var profileNowPlayingError by remember { mutableStateOf<String?>(null) }
    var profileRecentScrobbles by remember { mutableStateOf(emptyList<JSONObject>()) }
    var profileRecentScrobblesLoading by remember { mutableStateOf(false) }
    var profileRecentScrobblesUnavailable by remember { mutableStateOf(false) }
    var profileRecentScrobblesError by remember { mutableStateOf<String?>(null) }
    var recap by remember { mutableStateOf<JSONObject?>(null) }
    var selfRecap by remember { mutableStateOf<JSONObject?>(null) }
    var selfRecapLoading by remember { mutableStateOf(false) }
    var selfRecapError by remember { mutableStateOf<String?>(null) }
    var friendTags by remember { mutableStateOf<FriendTagProfile?>(null) }
    var selfTags by remember { mutableStateOf<FriendTagProfile?>(null) }
    var tagsLoading by remember { mutableStateOf(false) }
    var profileArtworkUrls by remember(username) {
        mutableStateOf(emptyMap<String, String>())
    }
    var comparison by remember { mutableStateOf<JSONObject?>(null) }
    var period by rememberSaveable { mutableStateOf("month") }
    var mainTab by rememberSaveable { mutableStateOf(FriendMainTab.STATS) }
    var statsView by rememberSaveable { mutableStateOf(FriendStatsView.OVERALL) }
    var scrobblesView by rememberSaveable { mutableStateOf(FriendScrobblesView.RECENT) }
    var compareWithMe by rememberSaveable { mutableStateOf(true) }
    var searchUsername by rememberSaveable { mutableStateOf("") }
    var searchResults by remember { mutableStateOf(emptyList<CommunitySearchHit>()) }
    var searchLoading by remember { mutableStateOf(false) }
    var searchSubmitted by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var searchGeneration by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var actionLoading by remember { mutableStateOf(false) }
    var profileActionGeneration by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var circleError by remember { mutableStateOf<String?>(null) }
    var recapError by remember { mutableStateOf<String?>(null) }
    var comparisonError by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var relationshipError by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var selectedSongJson by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSongArtwork by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    BackHandler(enabled = isActivePage && page != CommunityPage.FEED) {
        page = CommunityPage.FEED
    }

    fun openProfile(target: String, isFriend: Boolean) {
        profileActionGeneration++
        actionLoading = false
        viewedUsername = target
        following = isFriend
        followingKnown = isFriend
        searchGeneration++
        searchLoading = false
        profile = null
        profileNowPlaying = null
        profileNowPlayingError = null
        profileRecentScrobbles = emptyList()
        profileRecentScrobblesLoading = false
        profileRecentScrobblesUnavailable = false
        profileRecentScrobblesError = null
        recap = null
        selfRecap = null
        selfRecapLoading = false
        selfRecapError = null
        friendTags = null
        selfTags = null
        tagsLoading = false
        comparison = null
        profileArtworkUrls = emptyMap()
        mainTab = FriendMainTab.STATS
        statsView = FriendStatsView.OVERALL
        scrobblesView = FriendScrobblesView.RECENT
        actionError = null
        relationshipError = null
        page = CommunityPage.PROFILE
    }

    LaunchedEffect(page, username, viewedUsername, period, refreshKey) {
        val token = store.token()
        if (token == null) {
            loading = false
            error = "Your session has expired. Sign in again to view community profiles."
            return@LaunchedEffect
        }

        val api = ResonanceApi()
        loading = true
        error = null
        when (page) {
            CommunityPage.FEED -> {
                circleError = null
                val results = withContext(Dispatchers.IO) {
                    coroutineScope {
                        val feedRequest = async {
                            runCatching { parseFeedItems(api.friendFeed(token, username)) }
                        }
                        val friendsRequest = async {
                            runCatching {
                                parseSocialUsernames(api.friends(token, username), "friends")
                            }
                        }
                        CommunityFeedResponses(
                            feed = feedRequest.await(),
                            friends = friendsRequest.await()
                        )
                    }
                }
                results.friends.onSuccess { friends = it }
                    .onFailure { circleError = it.message ?: "Couldn't load your friends." }
                // The server feed groups by friend and truncates, so a busy friend
                // can crowd out everyone else. Read each mutual friend's privacy-
                // visible listens directly, merge with the server's loves, then sort
                // newest-first so "Latest activity" is genuinely the latest.
                val mutualFriends = results.friends.getOrNull().orEmpty()
                val serverFeed = results.feed.getOrNull().orEmpty()
                val recentScrobbles = withContext(Dispatchers.IO) {
                    fetchFriendScrobbles(api, token, mutualFriends)
                }
                feed = mergeFriendFeed(recentScrobbles, serverFeed)
                if (feed.isEmpty() && results.feed.isFailure) {
                    error = results.feed.exceptionOrNull()?.message
                        ?: "Couldn't load your friends' feed."
                }
            }
            CommunityPage.FOLLOWERS, CommunityPage.FRIENDS -> {
                val kind = if (page == CommunityPage.FOLLOWERS) "followers" else "friends"
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val response = if (kind == "followers") {
                            api.followers(token, username)
                        } else {
                            api.friends(token, username)
                        }
                        parseSocialUsernames(response, kind)
                    }
                }
                result.onSuccess { people = it }
                    .onFailure { error = it.message ?: "Couldn't load $kind." }
            }
            CommunityPage.PROFILE -> {
                recap = store.cachedWrapped(viewedUsername, period)
                recapError = null
                comparisonError = null
                relationshipError = null
                val results = withContext(Dispatchers.IO) {
                    coroutineScope {
                        val profileRequest = async { runCatching { api.profile(token, viewedUsername) } }
                        val relationshipRequest = async {
                            runCatching {
                                if (viewedUsername.equals(username, ignoreCase = true)) {
                                    true
                                } else {
                                    val targetFollowers = parseSocialUsernames(
                                        api.followers(token, viewedUsername),
                                        "followers"
                                    )
                                    targetFollowers.any { it.equals(username, ignoreCase = true) }
                                }
                            }
                        }
                        val recapRequest = async { runCatching { api.wrapped(token, viewedUsername, period) } }
                        val compareRequest = async {
                            if (viewedUsername.equals(username, ignoreCase = true)) {
                                Result.success(null)
                            } else {
                                runCatching { api.compareTaste(token, username, viewedUsername) }
                            }
                        }
                        CommunityProfileResponses(
                            profile = profileRequest.await(),
                            relationship = relationshipRequest.await(),
                            recap = recapRequest.await(),
                            comparison = compareRequest.await()
                        )
                    }
                }
                results.profile.onSuccess { profile = it }
                    .onFailure { error = it.message ?: "Couldn't load this profile." }
                results.relationship.onSuccess {
                    following = it
                    followingKnown = true
                }.onFailure {
                    followingKnown = false
                    relationshipError = it.message ?: "Couldn't check follow status."
                }
                results.recap.onSuccess {
                    recap = it
                    store.saveWrapped(viewedUsername, period, it)
                    recapError = null
                }.onFailure { recapError = it.message ?: "Listening statistics aren't available." }
                results.comparison.onSuccess {
                    comparison = it
                    comparisonError = null
                }.onFailure {
                    comparisonError = it.message ?: "Taste comparison isn't available."
                }
            }
        }
        loading = false
    }

    LaunchedEffect(page, username, viewedUsername, refreshKey) {
        if (
            page != CommunityPage.PROFILE ||
            viewedUsername.isBlank() ||
            viewedUsername.equals(username, ignoreCase = true)
        ) {
            return@LaunchedEffect
        }

        profileRecentScrobblesLoading = true
        profileRecentScrobblesUnavailable = false
        profileRecentScrobblesError = null
        val result = withContext(Dispatchers.IO) {
            try {
                val response = ResonanceApi().publicRecentListens(viewedUsername, 8)
                val items = response.optJSONArray("items")
                    ?: throw IllegalStateException("The server returned an unexpected listening history response.")
                Result.success((0 until items.length()).mapNotNull(items::optJSONObject))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Result.failure(failure)
            }
        }
        result.onSuccess { listens ->
            profileRecentScrobbles = listens
        }.onFailure { failure ->
            profileRecentScrobbles = emptyList()
            if ((failure as? ResonanceApi.ApiException)?.statusCode == 404) {
                profileRecentScrobblesUnavailable = true
            } else {
                profileRecentScrobblesError =
                    failure.message ?: "Couldn't load recent scrobbles."
            }
        }
        profileRecentScrobblesLoading = false
    }

    LaunchedEffect(page, username, viewedUsername, refreshKey) {
        if (page != CommunityPage.PROFILE || viewedUsername.isBlank()) {
            return@LaunchedEffect
        }
        val token = store.token() ?: return@LaunchedEffect
        profileNowPlayingError = null
        val result = withContext(Dispatchers.IO) {
            try {
                Result.success(ResonanceApi().nowPlaying(token, viewedUsername))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Result.failure(failure)
            }
        }
        result.onSuccess {
            profileNowPlaying = it?.optJSONObject("now_playing")
        }.onFailure {
            profileNowPlaying = null
            profileNowPlayingError = it.message ?: "Couldn't load now playing."
        }
    }

    LaunchedEffect(page, username, viewedUsername, period, compareWithMe, refreshKey) {
        if (
            page != CommunityPage.PROFILE ||
            !compareWithMe ||
            viewedUsername.isBlank() ||
            viewedUsername.equals(username, ignoreCase = true)
        ) {
            return@LaunchedEffect
        }
        val token = store.token() ?: return@LaunchedEffect
        selfRecap = store.cachedWrapped(username, period)
        selfRecapLoading = true
        selfRecapError = null
        val result = withContext(Dispatchers.IO) {
            try {
                Result.success(ResonanceApi().wrapped(token, username, period))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Result.failure(failure)
            }
        }
        result.onSuccess {
            selfRecap = it
            store.saveWrapped(username, period, it)
        }.onFailure {
            if (selfRecap == null) {
                selfRecapError = it.message ?: "Couldn't load your listening stats for comparison."
            }
        }
        selfRecapLoading = false
    }

    LaunchedEffect(
        page,
        mainTab,
        statsView,
        compareWithMe,
        recap,
        selfRecap
    ) {
        if (
            page != CommunityPage.PROFILE ||
            mainTab != FriendMainTab.STATS ||
            statsView == FriendStatsView.OVERALL
        ) {
            return@LaunchedEffect
        }
        val friendSnapshot = recap ?: return@LaunchedEffect
        val needSelf = compareWithMe && !viewedUsername.equals(username, ignoreCase = true)
        val selfSnapshot = if (needSelf) selfRecap else null
        tagsLoading = true
        val resolvedFriend = withContext(Dispatchers.IO) {
            FriendTagEnricher.resolveTagProfile(friendSnapshot, store)
        }
        friendTags = resolvedFriend
        if (selfSnapshot != null) {
            selfTags = withContext(Dispatchers.IO) {
                FriendTagEnricher.resolveTagProfile(selfSnapshot, store)
            }
        }
        tagsLoading = false
    }

    val feedArtworkTargets = remember(feed) {
        feed.mapNotNull { item ->
            val event = feedEvent(item)
            val artist = event.firstText("artist")
            val track = event.firstText("track", "title")
            if (artist.isBlank() || track.isBlank()) {
                null
            } else {
                ArtworkTarget(
                    artist = artist,
                    track = track,
                    album = event.firstText("album").takeIf(String::isNotBlank)
                )
            }
        }.distinctBy { it.key }
    }
    val sharedArtists = remember(comparison?.toString()) {
        sharedArtistNames(comparison)
    }
    val profileArtworkTargets = remember(recap, viewedUsername) {
        recap?.let { publicArtworkTargets(it, viewedUsername) }.orEmpty()
    }
    val profileTrackArtworkTargets = remember(profileRecentScrobbles, profileNowPlaying) {
        (listOfNotNull(profileNowPlaying?.toArtworkTarget()) +
            profileRecentScrobbles.mapNotNull { it.toArtworkTarget() })
            .distinctBy { it.key }
    }
    val commonArtistArtworkTargets = remember(sharedArtists, viewedUsername) {
        sharedArtists.take(12).map { artist ->
            FriendArtworkTarget(
                kind = "artists",
                cacheKey = communityArtworkKey(viewedUsername, "artists", artist, artist),
                name = artist,
                artist = artist,
                track = null,
                album = null,
                plays = 0L,
                artwork = null
            )
        }
    }
    val profileArtworkResolutionTargets = remember(
        profileArtworkTargets,
        commonArtistArtworkTargets
    ) {
        (profileArtworkTargets + commonArtistArtworkTargets).distinctBy { it.cacheKey }
    }
    val avatarTargets = remember(page, people, friends, feed) {
        val candidates = if (page == CommunityPage.FRIENDS || page == CommunityPage.FOLLOWERS) {
            people
        } else {
            friends + feed.map(::feedUsername)
        }
        candidates
            .filter(String::isNotBlank)
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(24)
    }
    LaunchedEffect(username, page, feedArtworkTargets) {
        if (page != CommunityPage.FEED) return@LaunchedEffect
        feedArtworkUrls = feedArtworkUrls + store.cachedArtworkUrls(username)
        val resolved = resolveArtwork(
            store = store,
            account = username,
            targets = feedArtworkTargets,
            maxFetches = 24
        )
        if (resolved.isNotEmpty()) {
            feedArtworkUrls = feedArtworkUrls + resolved
        }
    }

    LaunchedEffect(
        username,
        page,
        viewedUsername,
        profileArtworkResolutionTargets,
        profileTrackArtworkTargets
    ) {
        if (
            page != CommunityPage.PROFILE ||
            (profileArtworkResolutionTargets.isEmpty() && profileTrackArtworkTargets.isEmpty())
        ) {
            return@LaunchedEffect
        }
        val token = store.token() ?: return@LaunchedEffect
        val cached = store.cachedArtworkUrls(username)
        val targetKeys = profileArtworkResolutionTargets.mapTo(mutableSetOf()) { it.cacheKey }
        profileArtworkUrls = profileArtworkUrls + cached.filterKeys { it in targetKeys }
        val recentTargetKeys = profileTrackArtworkTargets.mapTo(mutableSetOf()) { it.key }
        feedArtworkUrls = feedArtworkUrls + cached.filterKeys { it in recentTargetKeys }
        val missing = profileArtworkResolutionTargets.filterNot { target ->
            cached.containsKey(target.cacheKey)
        }
        val resolved = withContext(Dispatchers.IO) {
            val semaphore = Semaphore(4)
            coroutineScope {
                missing.map { target ->
                    async {
                        semaphore.withPermit {
                            val image = target.artwork ?: runCatching {
                                if (target.artist.isBlank()) null
                                else ResonanceApi().artwork(
                                    token,
                                    target.artist,
                                    target.track,
                                    target.album
                                )
                            }.getOrNull()
                            image
                                ?.takeIf { it.isCommunityArtwork() }
                                ?.let { target.cacheKey to it }
                        }
                    }
                }.awaitAll().filterNotNull().toMap()
            }
        }
        if (resolved.isNotEmpty()) {
            store.saveArtworkUrls(username, resolved)
            profileArtworkUrls = profileArtworkUrls + resolved
        }
        if (profileTrackArtworkTargets.isNotEmpty()) {
            val recentResolved = resolveArtwork(
                store = store,
                account = username,
                targets = profileTrackArtworkTargets,
                maxFetches = 24
            )
            if (recentResolved.isNotEmpty()) {
                feedArtworkUrls = feedArtworkUrls + recentResolved
            }
        }
    }

    LaunchedEffect(username, avatarTargets) {
        if (avatarTargets.isEmpty()) return@LaunchedEffect
        val cached = store.cachedArtworkUrls(username)
        val avatarCache = avatarTargets.mapNotNull { person ->
            cached[communityAvatarKey(person)]?.let { communityAvatarKey(person) to it }
        }.toMap()
        if (avatarCache.isNotEmpty()) {
            profileAvatarUrls = profileAvatarUrls + avatarCache
        }
        val missing = avatarTargets.filterNot { cached.containsKey(communityAvatarKey(it)) }
        val token = store.token() ?: return@LaunchedEffect
        if (missing.isEmpty()) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            val semaphore = Semaphore(4)
            coroutineScope {
                missing.map { person ->
                    async {
                        semaphore.withPermit {
                            runCatching { ResonanceApi().profile(token, person).avatar }
                                .getOrNull()
                                ?.takeIf(String::isCommunityArtwork)
                                ?.let { communityAvatarKey(person) to it }
                        }
                    }
                }.awaitAll().filterNotNull().toMap()
            }
        }
        if (loaded.isNotEmpty()) {
            store.saveArtworkUrls(username, loaded)
            profileAvatarUrls = profileAvatarUrls + loaded
        }
    }

    val title = when (page) {
        CommunityPage.FEED -> "Friends"
        CommunityPage.FOLLOWERS -> "Your followers"
        CommunityPage.FRIENDS -> "Your friends"
        CommunityPage.PROFILE -> "Friends"
    }
    val submitSearch: () -> Unit = {
        focusManager.clearFocus()
        val query = searchUsername.trim().removePrefix("@").trim()
        searchSubmitted = true
        searchResults = emptyList()
        searchError = null
        searchGeneration++
        val requestGeneration = searchGeneration
        if (query.codePointCount(0, query.length) < 2) {
            searchLoading = false
            searchError = "Enter at least 2 characters to search."
        } else {
            searchLoading = true
            scope.launch {
                val token = store.token()
                if (token == null) {
                    if (requestGeneration == searchGeneration) {
                        searchLoading = false
                        searchError = "Your session has expired. Sign in again."
                    }
                    return@launch
                }
                val result = withContext(Dispatchers.IO) {
                    try {
                        Result.success(
                            parseCommunitySearchHits(
                                ResonanceApi().searchUsers(token, query)
                            )
                        )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        Result.failure(failure)
                    }
                }
                if (requestGeneration != searchGeneration) return@launch
                result.onSuccess {
                    searchResults = it
                }.onFailure {
                    searchError = it.message ?: "Couldn't search listeners."
                }
                searchLoading = false
            }
        }
    }

    if (page == CommunityPage.PROFILE) {
        FriendProfileView(
            profile = profile,
            topInset = topInset,
            loading = loading,
            error = error,
            currentUsername = username,
            currentAvatar = store.avatar(),
            viewedUsername = viewedUsername,
            following = following,
            followingKnown = followingKnown,
            actionLoading = actionLoading,
            actionError = actionError,
            relationshipError = relationshipError,
            comparison = comparison,
            comparisonError = comparisonError,
            recap = recap,
            recapError = recapError,
            selfRecap = selfRecap,
            selfRecapLoading = selfRecapLoading,
            selfRecapError = selfRecapError,
            friendTags = friendTags,
            selfTags = selfTags,
            tagsLoading = tagsLoading,
            period = period,
            onPeriodChange = {
                friendTags = null
                selfTags = null
                period = it
            },
            periodOptions = CommunityPeriods,
            compareWithMe = compareWithMe,
            onCompareWithMeChange = { compareWithMe = it },
            mainTab = mainTab,
            onMainTabChange = { mainTab = it },
            statsView = statsView,
            onStatsViewChange = { statsView = it },
            scrobblesView = scrobblesView,
            onScrobblesViewChange = { scrobblesView = it },
            nowPlaying = profileNowPlaying,
            nowPlayingArtwork = profileNowPlaying?.directArtworkUrl()
                ?: profileNowPlaying?.toArtworkTarget()?.let {
                    feedArtworkUrls.artworkUrlFor(it.artist, it.track)
                },
            nowPlayingError = profileNowPlayingError,
            recentScrobbles = profileRecentScrobbles,
            recentScrobblesLoading = profileRecentScrobblesLoading,
            recentScrobblesUnavailable = profileRecentScrobblesUnavailable,
            recentScrobblesError = profileRecentScrobblesError,
            topItems = profileArtworkTargets,
            sharedArtists = sharedArtists,
            commonArtistTargets = commonArtistArtworkTargets,
            profileArtworkUrls = profileArtworkUrls,
            recentArtworkUrls = feedArtworkUrls,
            floatingBarBottomPadding = floatingBarBottomPadding,
            isProfileActive = isActivePage,
            onBack = { page = CommunityPage.FEED },
            onRefresh = {
                friendTags = null
                selfTags = null
                refreshKey++
            },
            onFollowToggle = {
                val actionUsername = viewedUsername
                val shouldFollow = !following
                profileActionGeneration++
                val actionGeneration = profileActionGeneration
                actionLoading = true
                actionError = null
                scope.launch {
                    val token = store.token()
                    if (
                        profileActionGeneration != actionGeneration ||
                        !viewedUsername.equals(actionUsername, ignoreCase = true)
                    ) {
                        return@launch
                    }
                    if (token == null) {
                        actionError = "Your session has expired. Sign in again."
                        actionLoading = false
                        return@launch
                    }
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            if (shouldFollow) {
                                ResonanceApi().follow(token, actionUsername)
                            } else {
                                ResonanceApi().unfollow(token, actionUsername)
                            }
                        }
                    }
                    if (
                        profileActionGeneration != actionGeneration ||
                        !viewedUsername.equals(actionUsername, ignoreCase = true)
                    ) {
                        return@launch
                    }
                    val failure = result.exceptionOrNull()
                    if (failure != null) {
                        actionError = failure.message ?: "Couldn't update follow status."
                    } else {
                        following = shouldFollow
                        followingKnown = true
                        actionError = null
                        relationshipError = null
                    }
                    actionLoading = false
                }
            }
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = topInset),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 2.dp,
            bottom = 28.dp + floatingBarBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(
            if (page == CommunityPage.FEED) 10.dp else 14.dp
        )
    ) {
        item {
            DestinationTitle(
                title = title,
                subtitle = when (page) {
                    CommunityPage.FEED -> "Your circle of friends, in motion"
                    CommunityPage.FOLLOWERS -> "People following your profile"
                    CommunityPage.FRIENDS -> "People you follow who follow you back"
                    CommunityPage.PROFILE -> "Friend profile · @$viewedUsername"
                },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (page != CommunityPage.FEED) {
                            IconButton(onClick = { page = CommunityPage.FEED }) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to Friends"
                                )
                            }
                        }
                        IconButton(
                            onClick = { refreshKey++ },
                            enabled = !loading
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                        }
                    }
                }
            )
        }

        if (loading) {
            item {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (error != null) {
            item {
                InlineMessage(error ?: "", error = true)
            }
        }

        when (page) {
            CommunityPage.FEED -> {
                item {
                    OutlinedTextField(
                        value = searchUsername,
                        onValueChange = {
                            searchUsername = it
                            searchGeneration++
                            searchResults = emptyList()
                            searchLoading = false
                            searchSubmitted = false
                            searchError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp),
                        placeholder = { Text("Search listeners") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            FilledIconButton(
                                onClick = submitSearch,
                                enabled = searchUsername.isNotBlank(),
                                modifier = Modifier.padding(end = 4.dp).size(48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Search listeners"
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitSearch() })
                    )
                }
                if (searchSubmitted) {
                    item {
                        SectionHeader(
                            title = "Listeners",
                            supporting = "Matching accounts"
                        )
                    }
                    if (searchLoading) {
                        item {
                            Text(
                                "Searching listeners…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (searchError != null) {
                        item { InlineMessage(searchError.orEmpty(), error = true) }
                    } else if (searchResults.isEmpty()) {
                        item { InlineMessage("No matching listeners.", error = false) }
                    } else {
                        itemsIndexed(
                            searchResults,
                            key = { _, hit -> hit.username }
                        ) { index, hit ->
                            ListenerSearchRow(
                                hit = hit,
                                showDivider = index < searchResults.lastIndex,
                                onClick = {
                                    openProfile(hit.username, isFriend = hit.following)
                                }
                            )
                        }
                    }
                } else {
                    item {
                        SectionHeader(
                            title = "Your circle",
                            supporting = "People you follow who follow you back",
                            action = {
                                TextButton(
                                    onClick = {
                                        people = friends
                                        page = CommunityPage.FRIENDS
                                    }
                                ) {
                                    Text("See all")
                                }
                            }
                        )
                    }
                    if (circleError != null) {
                        item { InlineMessage(circleError ?: "", error = true) }
                    } else if (friends.isEmpty() && !loading) {
                        item {
                            InlineMessage(
                                "Follow listeners to build a circle and fill your feed.",
                                error = false
                            )
                        }
                    }
                    if (friends.isNotEmpty()) {
                        item {
                            FriendsMarquee(
                                friends = friends,
                                avatarUrls = profileAvatarUrls,
                                onOpen = { openProfile(it, isFriend = true) }
                            )
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    people = emptyList()
                                    page = CommunityPage.FOLLOWERS
                                }
                            ) {
                                Icon(Icons.Rounded.PeopleAlt, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Followers")
                            }
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    people = friends
                                    page = CommunityPage.FRIENDS
                                }
                            ) {
                                Icon(Icons.Rounded.Group, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Friends")
                            }
                        }
                    }
                    item {
                        SectionHeader(
                            title = "Latest activity",
                            supporting = "Recent listens from your friends"
                        )
                    }
                    if (!loading && error == null && feed.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Rounded.DynamicFeed,
                                title = "Your feed is quiet",
                                body = "Recent listens and loves from mutual friends will show up here."
                            )
                        }
                    }
                    items(feed.withIndex().toList(), key = { (index, item) ->
                        item.optString("id").ifBlank {
                            "${item.optString("username")}-${item.optString("type")}-$index"
                        }
                    }) { (index, item) ->
                        val event = feedEvent(item)
                        val artist = event.firstText("artist")
                        val track = event.firstText("track", "title")
                        val directArtwork = event.firstText("artwork", "artwork_url", "cover", "cover_url", "image")
                            .takeIf(String::isCommunityArtwork)
                        val cardArtwork = directArtwork ?: feedArtworkUrls.artworkUrlFor(artist, track)
                        FeedCard(
                            item = item,
                            artworkUrls = feedArtworkUrls,
                            avatarUrls = profileAvatarUrls,
                            showDivider = index < feed.lastIndex,
                            onClick = if (artist.isNotBlank() && track.isNotBlank()) {
                                {
                                    selectedSongJson = event.toString()
                                    selectedSongArtwork = cardArtwork
                                }
                            } else null
                        )
                    }
                }
            }
            CommunityPage.FOLLOWERS, CommunityPage.FRIENDS -> {
                if (!loading && error == null && people.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.Person,
                            title = if (page == CommunityPage.FOLLOWERS) "No followers yet" else "No mutual friends yet",
                            body = if (page == CommunityPage.FOLLOWERS) {
                                "When someone follows you, they will appear here."
                            } else {
                                "Follow someone who follows you back and they will appear here."
                            }
                        )
                    }
                }
                itemsIndexed(people, key = { _, person -> person }) { index, person ->
                    PersonRow(
                        username = person,
                        image = profileAvatarUrls[communityAvatarKey(person)],
                        showDivider = index < people.lastIndex,
                        onClick = { openProfile(person, isFriend = page == CommunityPage.FRIENDS) }
                    )
                }
            }
            CommunityPage.PROFILE -> Unit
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
private fun ListenerSearchRow(
    hit: CommunitySearchHit,
    showDivider: Boolean,
    onClick: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(image = hit.avatar, name = hit.displayName, size = 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    hit.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    hit.username,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (hit.following) {
                Text(
                    "Following",
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            } else {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        }
    }
}

@Composable
private fun PersonRow(
    username: String,
    image: String?,
    showDivider: Boolean,
    onClick: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(image = image, name = username, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                text = username,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = "View profile",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        }
    }
}

/**
 * "Your circle" drifts like a slow marquee so the row stays alive and every
 * mutual friend eventually moves through, even when the list is wider than the
 * screen. Two identical copies make the wrap-around seamless.
 *
 * The row is translated with a graphics layer instead of being scrollable.
 * A continuously animating [ScrollState] reports `isScrollInProgress` the whole
 * time, which makes its scrollable capture every touch immediately and cancel
 * the avatars' clicks. Translating the content keeps every chip tappable while
 * it moves, and the motion pauses under a finger so taps are not chasing it.
 */
@Composable
private fun FriendsMarquee(
    friends: List<String>,
    avatarUrls: Map<String, String>,
    onOpen: (String) -> Unit
) {
    val visible = remember(friends) { friends.take(16) }
    if (visible.isEmpty()) return
    val spacing = 16.dp
    val density = LocalDensity.current
    val spacingPx = with(density) { spacing.roundToPx() }
    val speedPxPerSecond = with(density) { 26.dp.toPx() }
    var copyWidthPx by remember { mutableIntStateOf(0) }
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    var offsetPx by remember { mutableFloatStateOf(0f) }
    var touching by remember { mutableStateOf(false) }
    val loopWidthPx = copyWidthPx + spacingPx
    val canScroll = viewportWidthPx > 0 && copyWidthPx > viewportWidthPx

    LaunchedEffect(canScroll, touching, loopWidthPx) {
        if (!canScroll || touching || loopWidthPx <= 0) return@LaunchedEffect
        var lastFrame = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastFrame != 0L) {
                    val delta = (now - lastFrame) / 1_000_000_000f * speedPxPerSecond
                    // The second copy is identical, so wrapping is invisible.
                    offsetPx = (offsetPx + delta) % loopWidthPx
                }
                lastFrame = now
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            .onSizeChanged { viewportWidthPx = it.width }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        touching = event.changes.any { it.pressed }
                    }
                }
            }
            .pointerInput(canScroll, loopWidthPx) {
                if (!canScroll || loopWidthPx <= 0) return@pointerInput
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    val next = (offsetPx - dragAmount) % loopWidthPx
                    offsetPx = if (next < 0f) next + loopWidthPx else next
                }
            }
    ) {
        Row(
            modifier = Modifier
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .graphicsLayer { translationX = -offsetPx }
        ) {
            FriendsMarqueeCopy(
                friends = visible,
                avatarUrls = avatarUrls,
                onOpen = onOpen,
                onMeasured = { copyWidthPx = it }
            )
            Spacer(Modifier.width(spacing))
            FriendsMarqueeCopy(
                friends = visible,
                avatarUrls = avatarUrls,
                onOpen = onOpen
            )
        }
    }
}

@Composable
private fun FriendsMarqueeCopy(
    friends: List<String>,
    avatarUrls: Map<String, String>,
    onOpen: (String) -> Unit,
    onMeasured: ((Int) -> Unit)? = null
) {
    Row(
        modifier = if (onMeasured != null) {
            Modifier.onSizeChanged { onMeasured(it.width) }
        } else {
            Modifier
        },
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        friends.forEach { friend ->
            FriendChip(
                username = friend,
                image = avatarUrls[communityAvatarKey(friend)],
                onClick = { onOpen(friend) }
            )
        }
    }
}

@Composable
private fun FriendChip(username: String, image: String?, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(68.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Avatar(image = image, name = username, size = 52.dp)
        Text(
            text = username,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FeedCard(
    item: JSONObject,
    artworkUrls: Map<String, String>,
    avatarUrls: Map<String, String>,
    showDivider: Boolean,
    onClick: (() -> Unit)? = null
) {
    val event = feedEvent(item)
    val username = feedUsername(item)
    val actorLabel = feedDisplayName(item).ifBlank { username }
    val artist = event.firstText("artist")
    val track = event.firstText("track", "title")
    val album = event.firstText("album").takeIf(String::isNotBlank)
    val kind = item.firstText("type", "event_type").ifBlank { "listen" }
    val timestamp = event.firstText("listened_at", "created_at", "timestamp")
    val isLove = kind.contains("love", ignoreCase = true) || item.optJSONObject("love") != null
    val directArtwork = event.firstText("artwork", "artwork_url", "cover", "cover_url", "image")
        .takeIf(String::isCommunityArtwork)
    val artwork = directArtwork ?: artworkUrls.artworkUrlFor(artist, track)
    val avatar = feedAvatar(item) ?: avatarUrls[communityAvatarKey(username)]

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkImage(
                model = artwork,
                contentDescription = "Artwork for ${track.ifBlank { "shared track" }} by ${artist.ifBlank { "unknown artist" }}",
                modifier = Modifier.size(54.dp),
                cornerRadius = 8.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = track.ifBlank { "Shared a track" },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        artist.takeIf(String::isNotBlank),
                        album
                    ).joinToString(" · ").ifBlank { "Unknown artist" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (actorLabel.isNotBlank()) {
                        Avatar(
                            image = avatar,
                            name = actorLabel,
                            size = 20.dp,
                            bordered = false
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isLove) "$actorLabel loved this" else "$actorLabel played this",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Text(
                            text = if (isLove) "Loved" else "Played",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    timestamp.takeIf(String::isNotBlank)?.let {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = formatListenTime(it),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        }
    }
}

private fun feedUsername(item: JSONObject): String {
    val event = feedEvent(item)
    val actors = listOfNotNull(
        item.optJSONObject("user"),
        item.optJSONObject("actor"),
        event.optJSONObject("user"),
        event.optJSONObject("actor")
    )
    return sequenceOf(
        item.firstText("username", "user_name", "actor_username"),
        actors.firstNotNullOfOrNull { it.firstText("username", "user_name", "handle") }.orEmpty(),
        (item.opt("user") as? String).orEmpty(),
        (item.opt("actor") as? String).orEmpty(),
        event.firstText("username", "user_name")
    ).firstOrNull(String::isNotBlank).orEmpty().trim()
}

private fun feedDisplayName(item: JSONObject): String {
    val event = feedEvent(item)
    val actors = listOfNotNull(
        item.optJSONObject("user"),
        item.optJSONObject("actor"),
        event.optJSONObject("user"),
        event.optJSONObject("actor")
    )
    return sequenceOf(
        item.firstText("display_name"),
        actors.firstNotNullOfOrNull { it.firstText("display_name", "name") }.orEmpty(),
        event.firstText("display_name")
    ).firstOrNull(String::isNotBlank).orEmpty().trim()
}

private fun feedAvatar(item: JSONObject): String? {
    val event = feedEvent(item)
    val actors = listOfNotNull(
        item,
        item.optJSONObject("user"),
        item.optJSONObject("actor"),
        event,
        event.optJSONObject("user"),
        event.optJSONObject("actor")
    )
    return actors.firstNotNullOfOrNull {
        it.firstText(
            "avatar",
            "avatar_url",
            "profile_picture",
            "profile_image",
            "profile_avatar",
            "image_url"
        ).takeIf(String::isCommunityArtwork)
    }
}

private fun feedEvent(item: JSONObject): JSONObject =
    item.optJSONObject("listen")
        ?: item.optJSONObject("love")
        ?: item.optJSONObject("event")
        ?: item

private fun communityAvatarKey(username: String): String =
    "$CommunityAvatarPrefix${username.lowercase(Locale.ROOT)}"

@Composable
internal fun FriendProfileSkeleton(showTaste: Boolean) {
    val pulse = rememberProfileSkeletonPulse()

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            ProfileSkeletonShape(Modifier.size(76.dp), pulse, CircleShape)
            ProfileSkeletonShape(Modifier.width(108.dp).height(44.dp), pulse, RoundedCornerShape(22.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ProfileSkeletonShape(Modifier.fillMaxWidth(0.5f).height(26.dp), pulse)
            ProfileSkeletonShape(Modifier.fillMaxWidth(0.62f).height(14.dp), pulse)
        }

        if (showTaste) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileSkeletonShape(Modifier.width(62.dp).height(36.dp), pulse, RoundedCornerShape(18.dp))
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ProfileSkeletonShape(Modifier.fillMaxWidth(0.55f).height(16.dp), pulse)
                        ProfileSkeletonShape(Modifier.fillMaxWidth(0.75f).height(12.dp), pulse)
                    }
                    ProfileSkeletonShape(Modifier.width(38.dp).height(34.dp), pulse)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) {
                ProfileSkeletonShape(Modifier.weight(1f).height(38.dp), pulse, RoundedCornerShape(10.dp))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(4) {
                ProfileSkeletonShape(Modifier.weight(1f).height(34.dp), pulse, RoundedCornerShape(17.dp))
            }
        }

        ProfileSkeletonShape(Modifier.fillMaxWidth().height(212.dp), pulse, RoundedCornerShape(16.dp))
    }
}

@Composable
private fun rememberProfileSkeletonPulse(): Float {
    val transition = rememberInfiniteTransition(label = "friend-profile-skeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(950),
            repeatMode = RepeatMode.Reverse
        ),
        label = "friend-profile-skeleton-pulse"
    )
    return pulse
}

@Composable
private fun ProfileSkeletonShape(
    modifier: Modifier,
    pulse: Float,
    shape: Shape = RoundedCornerShape(7.dp)
) {
    Box(
        modifier
            .clip(shape)
            .background(
                MaterialTheme.colorScheme.onSurfaceVariant.copy(
                    alpha = 0.07f + pulse * 0.08f
                )
            )
    )
}

internal fun publicArtworkTargets(
    recap: JSONObject,
    profileUsername: String
): List<FriendArtworkTarget> = buildList {
    val collections = listOf(
        "artists" to "top_artists",
        "tracks" to "top_tracks",
        "albums" to "top_albums"
    )
    collections.forEach { (kind, key) ->
        val rows = recap.optJSONArray(key) ?: return@forEach
        // The profile's ranked tabs render the whole recap list, so resolve a
        // useful cover for every row instead of only the first five.
        for (index in 0 until minOf(20, rows.length())) {
            val raw = rows.opt(index)
            val item = raw as? JSONObject
            val name = when (kind) {
                "artists" -> item?.firstText("artist", "artist_name", "name", "title")
                "tracks" -> item?.firstText("track", "track_name", "title", "name")
                else -> item?.firstText("album", "album_name", "title", "name")
            }.orEmpty().ifBlank { (raw as? String).orEmpty().trim() }
            if (name.isBlank()) continue

            val artist = if (kind == "artists") {
                name
            } else {
                item?.firstText("artist", "artist_name").orEmpty()
            }
            val track = if (kind == "tracks") {
                name
            } else {
                item?.firstText("track", "track_name")?.takeIf(String::isNotBlank)
            }
            val album = if (kind == "albums") {
                name
            } else {
                item?.firstText("album", "album_name")?.takeIf(String::isNotBlank)
            }
            val directArtwork = item?.firstText(
                "artwork",
                "artwork_url",
                "cover",
                "cover_url",
                "image",
                "image_url",
                "artist_image",
                "thumbnail"
            )?.takeIf(String::isCommunityArtwork)
            val cacheKey = communityArtworkKey(profileUsername, kind, name, artist)
            add(
                FriendArtworkTarget(
                    kind = kind,
                    cacheKey = cacheKey,
                    name = name,
                    artist = artist,
                    track = track,
                    album = album,
                    plays = item?.optLong("plays", 0L) ?: 0L,
                    artwork = directArtwork
                )
            )
        }
    }
}.distinctBy { it.cacheKey }

internal fun communityArtworkKey(
    profileUsername: String,
    kind: String,
    name: String,
    artist: String
): String =
    "community|$profileUsername|$kind|${name.lowercase(Locale.ROOT)}|${artist.lowercase(Locale.ROOT)}"

internal fun String.isCommunityArtwork(): Boolean =
    startsWith("http", ignoreCase = true) || startsWith("data:image/", ignoreCase = true)

private fun parseSocialUsernames(response: JSONObject, section: String): List<String> {
    val nested = response.optJSONObject("data")
    val rows = sequenceOf(
        response.optJSONArray(section),
        response.optJSONArray("users"),
        response.optJSONArray("items"),
        response.optJSONArray("results"),
        nested?.optJSONArray(section),
        nested?.optJSONArray("users"),
        nested?.optJSONArray("items")
    ).firstOrNull { it != null }
        ?: throw IllegalStateException("The server returned an unexpected $section response.")

    return (0 until rows.length()).mapNotNull { index ->
        val row = rows.opt(index)
        when (row) {
            is JSONObject -> row.firstText("username", "name").takeIf(String::isNotBlank)
            is String -> row.trim().takeIf(String::isNotBlank)
            else -> null
        }
    }.distinctBy(String::lowercase)
}

private fun parseCommunitySearchHits(response: JSONObject): List<CommunitySearchHit> {
    val items = response.optJSONArray("items")
        ?: throw IllegalStateException("The server returned an unexpected people search response.")
    return (0 until items.length()).mapNotNull { index ->
        val row = items.optJSONObject(index) ?: return@mapNotNull null
        val username = row.firstText("username").takeIf(String::isNotBlank)
            ?: return@mapNotNull null
        CommunitySearchHit(
            username = username,
            displayName = row.firstText("display_name").ifBlank { username },
            avatar = row.firstText("avatar").takeIf(String::isCommunityArtwork),
            following = row.optBoolean("following")
        )
    }
}

private fun parseFeedItems(response: JSONObject): List<JSONObject> {
    val nested = response.optJSONObject("data")
    val items = sequenceOf(
        response.optJSONArray("items"),
        response.optJSONArray("feed"),
        response.optJSONArray("events"),
        response.optJSONArray("results"),
        nested?.optJSONArray("items"),
        nested?.optJSONArray("feed")
    ).firstOrNull { it != null }
        ?: throw IllegalStateException("The server returned an unexpected friends' feed response.")

    return (0 until items.length()).mapNotNull(items::optJSONObject)
}

/** Reads each mutual friend's privacy-visible recent listens, newest-first per friend. */
private suspend fun fetchFriendScrobbles(
    api: ResonanceApi,
    token: String,
    friends: List<String>,
    perFriend: Int = 20,
    maxFriends: Int = 30
): List<JSONObject> {
    if (friends.isEmpty()) return emptyList()
    val semaphore = Semaphore(4)
    return coroutineScope {
        friends.take(maxFriends).map { friend ->
            async {
                semaphore.withPermit {
                    val page = try {
                        api.recentListens(token, friend, perFriend)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    } ?: return@withPermit emptyList()
                    val items = page.optJSONArray("items") ?: return@withPermit emptyList()
                    (0 until items.length()).mapNotNull { index ->
                        val row = items.optJSONObject(index) ?: return@mapNotNull null
                        val artist = row.firstText("artist")
                        val track = row.firstText("track", "title")
                        if (artist.isBlank() || track.isBlank()) return@mapNotNull null
                        JSONObject()
                            .put("type", "scrobble")
                            .put("user", friend)
                            .put("artist", artist)
                            .put("track", track)
                            .apply {
                                row.firstText("album").takeIf(String::isNotBlank)
                                    ?.let { put("album", it) }
                                row.firstText("listened_at").takeIf(String::isNotBlank)
                                    ?.let { put("listened_at", it) }
                                row.firstText("id").takeIf(String::isNotBlank)
                                    ?.let { put("id", it) }
                            }
                    }
                }
            }
        }.awaitAll().flatten()
    }
}

/**
 * Merges friend scrobbles with the server feed (which also carries loves), removes
 * duplicates, and orders timestamped listens newest-first with loves last.
 */
private fun mergeFriendFeed(
    scrobbles: List<JSONObject>,
    serverFeed: List<JSONObject>
): List<JSONObject> {
    val seen = HashSet<String>()
    val combined = ArrayList<JSONObject>(scrobbles.size + serverFeed.size)
    for (item in scrobbles + serverFeed) {
        val event = feedEvent(item)
        val key = listOf(
            feedUsername(item).lowercase(Locale.ROOT),
            event.firstText("artist").lowercase(Locale.ROOT),
            event.firstText("track", "title").lowercase(Locale.ROOT),
            feedSortKey(item)
        ).joinToString("|")
        if (seen.add(key)) combined.add(item)
    }
    return combined.sortedWith(
        compareByDescending<JSONObject> { feedSortKey(it).isNotEmpty() }
            .thenByDescending { feedSortKey(it) }
    )
}

private fun feedSortKey(item: JSONObject): String =
    feedEvent(item).firstText("listened_at", "created_at", "timestamp")

private fun JSONObject.firstText(vararg keys: String): String =
    keys.firstNotNullOfOrNull { key ->
        optString(key).takeIf { it.isNotBlank() && it != "null" }
    }.orEmpty()

private fun sharedArtistNames(data: JSONObject?): List<String> {
    if (data == null) return emptyList()
    val names = linkedSetOf<String>()

    fun collect(value: Any?) {
        when (value) {
            is String -> value.trim().takeIf(String::isNotBlank)?.let(names::add)
            is JSONArray -> {
                for (index in 0 until value.length()) {
                    when (val entry = value.opt(index)) {
                        is String -> entry.trim().takeIf(String::isNotBlank)?.let(names::add)
                        is JSONObject -> entry.firstText(
                            "artist",
                            "artist_name",
                            "name",
                            "title",
                            "label"
                        ).takeIf(String::isNotBlank)?.let(names::add)
                    }
                }
            }
            is JSONObject -> {
                val artist = value.firstText("artist", "artist_name", "name", "title", "label")
                if (artist.isNotBlank()) {
                    names += artist
                } else {
                    listOf("artists", "items", "names", "values").forEach { key ->
                        collect(value.opt(key))
                    }
                }
            }
        }
    }

    fun visit(source: JSONObject, depth: Int) {
        if (depth > 4) return
        val keys = source.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = source.opt(key)
            val normalizedKey = key.lowercase(Locale.ROOT)
            if (
                normalizedKey.contains("artist") &&
                (normalizedKey.contains("shared") || normalizedKey.contains("common"))
            ) {
                collect(value)
            }
            if (value is JSONObject) visit(value, depth + 1)
        }
    }

    visit(data, 0)
    return names.distinctBy { it.lowercase(Locale.ROOT) }
}
