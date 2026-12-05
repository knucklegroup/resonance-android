package app.resonance.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import app.resonance.data.ResonanceApi
import app.resonance.data.SecureStore
import app.resonance.ui.ArtworkTarget
import app.resonance.ui.NowPlaying
import app.resonance.ui.resolveArtwork
import app.resonance.ui.toArtworkTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale

@Composable
fun OwnProfilePage(
    store: SecureStore,
    username: String?,
    displayName: String?,
    avatar: String?,
    profile: ResonanceApi.Profile?,
    profileLoading: Boolean,
    nowPlaying: NowPlaying?,
    nowPlayingArtwork: String?,
    floatingBarBottomPadding: Dp,
    isActivePage: Boolean,
    onRefreshAccountProfile: () -> Unit,
    settingsContent: @Composable (onBack: (() -> Unit)?) -> Unit
) {
    if (username == null) {
        settingsContent(null)
        return
    }

    var showSettings by rememberSaveable(username) { mutableStateOf(false) }
    var period by rememberSaveable(username) { mutableStateOf("month") }
    var mainTab by rememberSaveable(username) { mutableStateOf(FriendMainTab.STATS) }
    var statsView by rememberSaveable(username) { mutableStateOf(FriendStatsView.OVERALL) }
    var scrobblesView by rememberSaveable(username) { mutableStateOf(FriendScrobblesView.RECENT) }
    var localRefreshKey by remember { mutableIntStateOf(0) }

    var recap by remember(username, period) { mutableStateOf(store.cachedWrapped(username, period)) }
    var recapLoading by remember { mutableStateOf(false) }
    var recapError by remember { mutableStateOf<String?>(null) }

    var recentScrobbles by remember(username) {
        mutableStateOf(
            store.cachedHistory(username)?.let { arr ->
                (0 until minOf(20, arr.length())).mapNotNull { arr.optJSONObject(it) }
            }.orEmpty()
        )
    }
    var recentLoading by remember { mutableStateOf(false) }
    var recentError by remember { mutableStateOf<String?>(null) }

    var remoteNowPlaying by remember(username) { mutableStateOf<JSONObject?>(null) }
    var remoteNowPlayingArtwork by remember(username) { mutableStateOf<String?>(null) }

    var friendTags by remember { mutableStateOf<FriendTagProfile?>(null) }
    var tagsLoading by remember { mutableStateOf(false) }

    var profileArtworkUrls by remember(username) { mutableStateOf(emptyMap<String, String>()) }
    var recentArtworkUrls by remember(username) { mutableStateOf(store.cachedArtworkUrls(username)) }

    BackHandler(enabled = isActivePage && showSettings) {
        showSettings = false
    }

    if (showSettings) {
        settingsContent { showSettings = false }
        return
    }

    LaunchedEffect(username, period, localRefreshKey) {
        val token = store.token() ?: return@LaunchedEffect
        recap = store.cachedWrapped(username, period)
        recapLoading = true
        recapError = null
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
            recap = it
            store.saveWrapped(username, period, it)
        }.onFailure {
            if (recap == null) {
                recapError = it.message ?: "Listening statistics aren't available."
            }
        }
        recapLoading = false
    }

    LaunchedEffect(username, localRefreshKey) {
        val token = store.token() ?: return@LaunchedEffect
        recentLoading = true
        recentError = null
        val (recentResult, npResult) = withContext(Dispatchers.IO) {
            coroutineScope {
                val recentDeferred = async {
                    try {
                        val page = ResonanceApi().recentListens(token, username, 20)
                        val arr = page.optJSONArray("items")
                        Result.success((0 until (arr?.length() ?: 0)).mapNotNull { arr?.optJSONObject(it) })
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        Result.failure(failure)
                    }
                }
                val npDeferred = async {
                    try {
                        Result.success(ResonanceApi().nowPlaying(token, username)?.optJSONObject("now_playing"))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        Result.failure(failure)
                    }
                }
                recentDeferred.await() to npDeferred.await()
            }
        }
        recentResult.onSuccess { recentScrobbles = it }
            .onFailure {
                if (recentScrobbles.isEmpty()) {
                    recentError = it.message ?: "Couldn't load recent scrobbles."
                }
            }
        npResult.onSuccess { remoteNowPlaying = it }
        recentLoading = false
    }

    LaunchedEffect(mainTab, statsView, recap) {
        if (mainTab != FriendMainTab.STATS || statsView == FriendStatsView.OVERALL) {
            return@LaunchedEffect
        }
        val snapshot = recap ?: return@LaunchedEffect
        tagsLoading = true
        friendTags = withContext(Dispatchers.IO) {
            FriendTagEnricher.resolveTagProfile(snapshot, store)
        }
        tagsLoading = false
    }

    val topItems = remember(recap, username) {
        recap?.let { publicArtworkTargets(it, username) }.orEmpty()
    }
    val recentArtworkTargets = remember(recentScrobbles, remoteNowPlaying) {
        (listOfNotNull(remoteNowPlaying?.toArtworkTarget()) +
            recentScrobbles.mapNotNull { it.toArtworkTarget() })
            .distinctBy { it.key }
    }

    LaunchedEffect(username, topItems, recentArtworkTargets) {
        val token = store.token() ?: return@LaunchedEffect
        val cached = store.cachedArtworkUrls(username)
        val targetKeys = topItems.mapTo(mutableSetOf()) { it.cacheKey }
        profileArtworkUrls = profileArtworkUrls + cached.filterKeys { it in targetKeys }
        val recentKeys = recentArtworkTargets.mapTo(mutableSetOf()) { it.key }
        recentArtworkUrls = recentArtworkUrls + cached.filterKeys { it in recentKeys }

        val missingTop = topItems.filterNot { cached.containsKey(it.cacheKey) }
        if (missingTop.isNotEmpty()) {
            val resolvedTop = withContext(Dispatchers.IO) {
                val semaphore = Semaphore(4)
                coroutineScope {
                    missingTop.map { target ->
                        async {
                            semaphore.withPermit {
                                val image = target.artwork ?: runCatching {
                                    if (target.artist.isBlank()) null
                                    else ResonanceApi().artwork(token, target.artist, target.track, target.album)
                                }.getOrNull()
                                image?.takeIf { it.isCommunityArtwork() }?.let { target.cacheKey to it }
                            }
                        }
                    }.awaitAll().filterNotNull().toMap()
                }
            }
            if (resolvedTop.isNotEmpty()) {
                store.saveArtworkUrls(username, resolvedTop)
                profileArtworkUrls = profileArtworkUrls + resolvedTop
            }
        }

        if (recentArtworkTargets.isNotEmpty()) {
            val resolvedRecent = resolveArtwork(
                store = store,
                account = username,
                targets = recentArtworkTargets,
                maxFetches = 10
            )
            if (resolvedRecent.isNotEmpty()) {
                recentArtworkUrls = recentArtworkUrls + resolvedRecent
            }
        }
    }

    val effectiveNowPlayingJson = remember(nowPlaying, remoteNowPlaying) {
        if (nowPlaying != null) {
            JSONObject()
                .put("track", nowPlaying.track)
                .put("artist", nowPlaying.artist)
                .apply {
                    if (!nowPlaying.album.isNullOrBlank()) put("album", nowPlaying.album)
                }
        } else {
            remoteNowPlaying
        }
    }
    val effectiveNowPlayingArtwork = remember(nowPlaying, nowPlayingArtwork, remoteNowPlaying, recentArtworkUrls) {
        if (nowPlaying != null) {
            nowPlayingArtwork ?: nowPlaying.artwork
        } else {
            val target = remoteNowPlaying?.toArtworkTarget()
            target?.key?.let { recentArtworkUrls[it] } ?: remoteNowPlayingArtwork
        }
    }

    val effectiveProfile = remember(profile, username, displayName, avatar) {
        profile ?: ResonanceApi.Profile(
            username = username,
            displayName = displayName,
            avatar = avatar,
            createdAt = null,
            isAdmin = false,
            scrobbleCount = null,
            privacyProfile = null,
            privacyHistory = null,
            privacyNowPlaying = null
        )
    }

    FriendProfileView(
        profile = effectiveProfile,
        loading = profileLoading || recapLoading,
        error = null,
        currentUsername = username,
        currentAvatar = avatar,
        viewedUsername = username,
        following = true,
        followingKnown = false,
        actionLoading = false,
        actionError = null,
        relationshipError = null,
        comparison = null,
        comparisonError = null,
        recap = recap,
        recapError = recapError,
        selfRecap = null,
        selfRecapLoading = false,
        selfRecapError = null,
        friendTags = friendTags,
        selfTags = null,
        tagsLoading = tagsLoading,
        period = period,
        onPeriodChange = {
            friendTags = null
            period = it
        },
        periodOptions = CommunityPeriods,
        compareWithMe = false,
        onCompareWithMeChange = {},
        mainTab = mainTab,
        onMainTabChange = { mainTab = it },
        statsView = statsView,
        onStatsViewChange = { statsView = it },
        scrobblesView = scrobblesView,
        onScrobblesViewChange = { scrobblesView = it },
        nowPlaying = effectiveNowPlayingJson,
        nowPlayingArtwork = effectiveNowPlayingArtwork,
        nowPlayingError = null,
        recentScrobbles = recentScrobbles,
        recentScrobblesLoading = recentLoading,
        recentScrobblesUnavailable = false,
        recentScrobblesError = recentError,
        topItems = topItems,
        sharedArtists = emptyList(),
        commonArtistTargets = emptyList(),
        profileArtworkUrls = profileArtworkUrls,
        recentArtworkUrls = recentArtworkUrls,
        floatingBarBottomPadding = floatingBarBottomPadding,
        headerTitle = "Profile",
        showBack = false,
        isProfileActive = isActivePage,
        onOpenSettings = { showSettings = true },
        onBack = {},
        onRefresh = {
            friendTags = null
            localRefreshKey++
            onRefreshAccountProfile()
        },
        onFollowToggle = {}
    )
}
