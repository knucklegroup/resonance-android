package app.resonance.data.songdetails

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

interface ArtistCache {
    fun get(key: String): ArtistProfile?
    fun put(key: String, profile: ArtistProfile)
}

class SharedPreferencesArtistCache(
    context: Context,
    private val maxEntries: Int = 120,
    private val ttlMs: Long = TimeUnit.DAYS.toMillis(14),
    private val nowMs: () -> Long = System::currentTimeMillis
) : ArtistCache {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    override fun get(key: String): ArtistProfile? = synchronized(lock) {
        val raw = prefs.getString(key, null) ?: return null
        val parsed = runCatching { JSONObject(raw) }.getOrNull()?.let(ArtistProfile::fromJson)
        if (parsed == null) {
            prefs.edit().remove(key).apply()
            return null
        }
        val age = nowMs() - parsed.fetchedAtMs
        if (parsed.fetchedAtMs <= 0L || age < 0L || age > ttlMs) {
            prefs.edit().remove(key).apply()
            return null
        }
        return parsed
    }

    override fun put(key: String, profile: ArtistProfile) {
        synchronized(lock) {
            val editor = prefs.edit().putString(key, profile.toJson().toString())
            val allKeys = prefs.all.keys
            if (allKeys.size >= maxEntries) {
                val oldestKey = allKeys
                    .filter { it != key }
                    .minByOrNull { candidate ->
                        runCatching {
                            prefs.getString(candidate, null)?.let { JSONObject(it).optLong("fetched_at_ms", 0L) }
                        }.getOrNull() ?: 0L
                    }
                if (oldestKey != null) editor.remove(oldestKey)
            }
            editor.apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "resonance_artist_cache_v9"
    }
}

/**
 * Profile, top tracks, releases and related artists for one artist name, fetched from the same
 * third-party catalogue already used by [SongDetailsRepository]. Only catalogue facts are sent
 * out (the artist's name); no account, token or listening history leaves the device.
 */
class ArtistRepository(
    private val cache: ArtistCache,
    private val gateway: SongMetadataGateway,
    private val isOnlineLookupEnabled: () -> Boolean,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val nowMs: () -> Long = System::currentTimeMillis
) {
    private val inFlight = ConcurrentHashMap<String, MutableStateFlow<ArtistProfile>>()

    fun observeArtist(name: String): Flow<ArtistProfile> {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            return flow {
                emit(
                    ArtistProfile(
                        cacheKey = ArtistKeys.forName(cleanName),
                        name = cleanName,
                        loadState = ArtistLoadState.NOT_FOUND
                    )
                )
            }
        }

        val key = ArtistKeys.forName(cleanName)
        val cached = cache.get(key)
        if (cached != null) {
            return flow {
                emit(
                    cached.copy(
                        loadState = if (cached.hasCompleteMetadata) {
                            ArtistLoadState.COMPLETE
                        } else {
                            ArtistLoadState.PARTIAL
                        },
                        statusMessage = null
                    )
                )
            }
        }

        if (!isOnlineLookupEnabled()) {
            return flow {
                emit(
                    ArtistProfile(
                        cacheKey = key,
                        name = cleanName,
                        loadState = ArtistLoadState.PARTIAL,
                        statusMessage = "Online artist lookup is off in Profile"
                    )
                )
            }
        }

        val stateFlow = inFlight.getOrPut(key) {
            val initial = ArtistProfile.pending(cleanName)
            MutableStateFlow(initial).also { flowState ->
                scope.launch {
                    try {
                        runPipeline(cleanName, key, initial, flowState)
                    } finally {
                        inFlight.remove(key)
                    }
                }
            }
        }

        return stateFlow.transformWhile { snapshot ->
            emit(snapshot)
            snapshot.loadState == ArtistLoadState.LOADING
        }
    }

    private suspend fun runPipeline(
        name: String,
        key: String,
        initial: ArtistProfile,
        flowState: MutableStateFlow<ArtistProfile>
    ) = coroutineScope {
        val stateMutex = Mutex()
        var current = initial
        var anyAttemptSucceeded = false
        var anyOffline = false
        var anyError = false

        suspend fun updateState(transform: (ArtistProfile) -> ArtistProfile) {
            stateMutex.withLock {
                current = transform(current)
                flowState.value = current
            }
        }

        // Stage 1: identity (photo, fan/album counts, Deezer id).
        val artistOutcome = gateway.fetchDeezerArtist(name)
        val artist = artistOutcome.value
        if (artist != null) {
            anyAttemptSucceeded = true
            updateState { state ->
                state.copy(
                    deezerId = artist.id,
                    name = artist.name.ifBlank { state.name },
                    imageUrl = state.imageUrl ?: artist.imageUrl,
                    fanCount = artist.fanCount,
                    albumCount = artist.albumCount,
                    loadState = ArtistLoadState.LOADING
                )
            }
        } else {
            if (artistOutcome.offline) anyOffline = true
            if (artistOutcome.errorMessage != null) anyError = true
        }

        // Stage 2: tracks, releases, related artists and archival facts run together.
        val artistId = current.deezerId
        val topJob = launch {
            val deezerOutcome = artistId?.let { gateway.fetchDeezerArtistTop(it) }
            var tracks = deezerOutcome?.value.orEmpty()
            // Deezer has no regional catalogue for many artists; iTunes fills the gap.
            if (tracks.isEmpty()) {
                tracks = gateway.fetchItunesArtistSongs(name).value.orEmpty()
            }
            if (tracks.isNotEmpty()) {
                anyAttemptSucceeded = true
                updateState { state ->
                    state.copy(topTracks = tracks, loadState = ArtistLoadState.LOADING)
                }
            } else if (deezerOutcome != null) {
                if (deezerOutcome.offline) anyOffline = true
                if (deezerOutcome.errorMessage != null) anyError = true
            }
        }

        val releasesJob = launch {
            val deezerOutcome = artistId?.let { gateway.fetchDeezerArtistAlbums(it) }
            var releases = deezerOutcome?.value.orEmpty()
            if (releases.isEmpty()) {
                releases = gateway.fetchItunesArtistAlbums(name).value.orEmpty()
            }
            if (releases.isNotEmpty()) {
                anyAttemptSucceeded = true
                updateState { state ->
                    state.copy(latestReleases = releases, loadState = ArtistLoadState.LOADING)
                }
            } else if (deezerOutcome != null) {
                if (deezerOutcome.offline) anyOffline = true
                if (deezerOutcome.errorMessage != null) anyError = true
            }
        }

        val relatedJob = artistId?.let { id ->
            launch {
                val outcome = gateway.fetchDeezerRelatedArtists(id)
                val related = outcome.value
                if (!related.isNullOrEmpty()) {
                    anyAttemptSucceeded = true
                    updateState { state ->
                        state.copy(relatedArtists = related, loadState = ArtistLoadState.LOADING)
                    }
                } else {
                    if (outcome.offline) anyOffline = true
                    if (outcome.errorMessage != null) anyError = true
                }
            }
        }

        val factsJob = launch {
            // Look archival facts up under the catalogue's canonical name when one was found.
            val factsName = current.name.ifBlank { name }
            val outcome = gateway.fetchArtistFacts(factsName)
            val facts = outcome.value
            if (facts != null &&
                (facts.facts.isNotEmpty() ||
                    facts.genres.isNotEmpty() ||
                    !facts.bio.isNullOrBlank() ||
                    !facts.realName.isNullOrBlank() ||
                    !facts.hometown.isNullOrBlank() ||
                    !facts.knownAs.isNullOrBlank() ||
                    !facts.birthDate.isNullOrBlank())
            ) {
                anyAttemptSucceeded = true
                updateState { state ->
                    state.copy(
                        realName = facts.realName,
                        hometown = facts.hometown,
                        knownAs = facts.knownAs,
                        birthDate = facts.birthDate,
                        deathDate = facts.deathDate,
                        facts = facts.facts,
                        genres = facts.genres,
                        bio = facts.bio,
                        loadState = ArtistLoadState.LOADING
                    )
                }
            } else {
                if (outcome.offline) anyOffline = true
                if (outcome.errorMessage != null) anyError = true
            }
        }

        topJob?.join()
        releasesJob?.join()
        relatedJob?.join()
        factsJob.join()

        val finalState = when {
            current.hasAnyMetadata -> {
                if (current.hasCompleteMetadata) ArtistLoadState.COMPLETE else ArtistLoadState.PARTIAL
            }
            anyOffline -> ArtistLoadState.OFFLINE
            anyError -> ArtistLoadState.ERROR
            else -> ArtistLoadState.NOT_FOUND
        }

        val statusMessage = when (finalState) {
            ArtistLoadState.OFFLINE -> "You're offline. Showing what is already on this device."
            ArtistLoadState.ERROR -> "Couldn't reach artist lookup services."
            ArtistLoadState.NOT_FOUND -> "No catalogue entry found for this artist."
            else -> null
        }

        val completed = current.copy(
            loadState = finalState,
            statusMessage = statusMessage,
            fetchedAtMs = nowMs()
        )

        if (finalState == ArtistLoadState.COMPLETE || finalState == ArtistLoadState.PARTIAL) {
            cache.put(key, completed)
        }

        flowState.value = completed
    }

    companion object {
        @Volatile
        private var instance: ArtistRepository? = null

        fun shared(
            context: Context,
            isOnlineLookupEnabled: () -> Boolean
        ): ArtistRepository {
            return instance ?: synchronized(this) {
                instance ?: ArtistRepository(
                    cache = SharedPreferencesArtistCache(context.applicationContext),
                    gateway = HttpSongMetadataGateway(),
                    isOnlineLookupEnabled = isOnlineLookupEnabled
                ).also { instance = it }
            }
        }
    }
}
