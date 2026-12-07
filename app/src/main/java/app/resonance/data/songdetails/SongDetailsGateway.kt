package app.resonance.data.songdetails

import app.resonance.BuildConfig
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit

data class DeezerTrackResult(
    val trackUrl: String?,
    val coverUrl: String?,
    val releaseYear: Int?,
    val isrc: String?,
    val artistName: String?,
    val genre: String? = null
)

data class MusicBrainzResult(
    val releaseYear: Int?,
    val genre: String?,
    val artistSummary: String?
)

data class CatalogFallbackResult(
    val coverUrl: String? = null,
    val releaseYear: Int? = null,
    val genre: String? = null,
    val appleMusicUrl: String? = null
)

data class DeezerArtistResult(
    val id: Long,
    val name: String,
    val imageUrl: String? = null,
    val fanCount: Long? = null,
    val albumCount: Int? = null
)

data class ArtistFacts(
    val facts: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val bio: String? = null,
    val realName: String? = null,
    val hometown: String? = null,
    val knownAs: String? = null,
    val birthDate: String? = null,
    val deathDate: String? = null
)

data class GatewayOutcome<T>(
    val value: T? = null,
    val notFound: Boolean = false,
    val offline: Boolean = false,
    val errorMessage: String? = null
)

interface SongMetadataGateway {
    suspend fun fetchDeezer(isrc: String?, artist: String, track: String): GatewayOutcome<DeezerTrackResult>
    suspend fun fetchMusicBrainz(isrc: String?, artist: String, track: String): GatewayOutcome<MusicBrainzResult>
    suspend fun fetchOdesliLinks(trackUrl: String): GatewayOutcome<Map<StreamingService, String>>
    suspend fun fetchCatalogFallback(artist: String, track: String): GatewayOutcome<CatalogFallbackResult> =
        GatewayOutcome(notFound = true)
    suspend fun fetchWikidataGenre(artist: String, track: String): GatewayOutcome<String> =
        GatewayOutcome(notFound = true)

    // Artist page lookups. Defaults keep existing gateways (and test doubles) source-compatible.
    suspend fun fetchDeezerArtist(name: String): GatewayOutcome<DeezerArtistResult> =
        GatewayOutcome(notFound = true)
    suspend fun fetchDeezerArtistTop(artistId: Long, limit: Int = 10): GatewayOutcome<List<ArtistTrack>> =
        GatewayOutcome(notFound = true)
    suspend fun fetchDeezerArtistAlbums(artistId: Long, limit: Int = 18): GatewayOutcome<List<ArtistRelease>> =
        GatewayOutcome(notFound = true)
    suspend fun fetchDeezerRelatedArtists(artistId: Long, limit: Int = 8): GatewayOutcome<List<RelatedArtist>> =
        GatewayOutcome(notFound = true)
    suspend fun fetchArtistFacts(name: String): GatewayOutcome<ArtistFacts> =
        GatewayOutcome(notFound = true)

    /**
     * Keyless fallback for artists Deezer has no regional catalogue for (common for Indian
     * and other regional acts). The iTunes Search API needs no credentials or user account.
     */
    suspend fun fetchItunesArtistSongs(artist: String, limit: Int = 12): GatewayOutcome<List<ArtistTrack>> =
        GatewayOutcome(notFound = true)
    suspend fun fetchItunesArtistAlbums(artist: String, limit: Int = 12): GatewayOutcome<List<ArtistRelease>> =
        GatewayOutcome(notFound = true)
}

class HttpSongMetadataGateway(
    private val client: OkHttpClient = defaultClient,
    private val musicBrainzRateLimiter: MusicBrainzRateLimiter = sharedRateLimiter,
    private val sleepMs: suspend (Long) -> Unit = { delay(it) },
    private val userAgent: String = "ResonanceAndroid/${BuildConfig.VERSION_NAME} (https://github.com/knucklegroup/resonance-android)"
) : SongMetadataGateway {

    override suspend fun fetchDeezer(
        isrc: String?,
        artist: String,
        track: String
    ): GatewayOutcome<DeezerTrackResult> {
        val cleanIsrc = isrc?.trim()?.takeIf { it.isNotBlank() }
        if (cleanIsrc != null) {
            val byIsrc = requestDeezer("https://api.deezer.com/track/isrc:${encodePathSegment(cleanIsrc)}") { json ->
                parseDeezerTrack(json)?.let { it to json.optLong("id", 0L) }
            }
            if (byIsrc.value != null) {
                val (base, trackId) = byIsrc.value
                return GatewayOutcome(value = enrichDeezerTrack(base, trackId, albumIdFromTrack = 0L))
            }
            if (byIsrc.offline) return GatewayOutcome(offline = true, errorMessage = byIsrc.errorMessage)
        }

        val cleanTrack = cleanSearchTitle(track).ifBlank { track.trim() }
        val primaryArtist = splitArtistNames(artist).firstOrNull() ?: artist.trim()
        val plainQuery = listOf(primaryArtist, cleanTrack).filter { it.isNotBlank() }.joinToString(" ")
        if (plainQuery.isBlank()) return GatewayOutcome(notFound = true)

        val searchOutcome = requestDeezer("https://api.deezer.com/search?q=${encodeQuery(plainQuery)}&limit=25") { json ->
            val items = json.optJSONArray("data") ?: return@requestDeezer null
            pickBestDeezerTrackWithIds(items, artist, cleanTrack)
        }

        val hit = searchOutcome.value
            ?: return GatewayOutcome(
                notFound = searchOutcome.notFound,
                offline = searchOutcome.offline,
                errorMessage = searchOutcome.errorMessage
            )

        return GatewayOutcome(value = enrichDeezerTrack(hit.result, hit.trackId, hit.albumId))
    }

    private suspend fun enrichDeezerTrack(
        base: DeezerTrackResult,
        trackId: Long,
        albumIdFromTrack: Long
    ): DeezerTrackResult = coroutineScope {
        val trackCall = if ((base.releaseYear == null || base.isrc.isNullOrBlank()) && trackId > 0L) {
            async {
                requestDeezer("https://api.deezer.com/track/$trackId") { json ->
                    val parsed = parseDeezerTrack(json)
                    val aid = json.optJSONObject("album")?.optLong("id", 0L) ?: 0L
                    parsed?.let { it to aid }
                }.value
            }
        } else null

        val albumCall = if (base.genre.isNullOrBlank() && albumIdFromTrack > 0L) {
            async {
                requestDeezer("https://api.deezer.com/album/$albumIdFromTrack") { json ->
                    val genresArray = json.optJSONObject("genres")?.optJSONArray("data")
                    val candidateGenres = buildList {
                        if (genresArray != null) {
                            for (i in 0 until genresArray.length()) {
                                add(genresArray.optJSONObject(i)?.optString("name"))
                            }
                        }
                    }
                    val genreName = GenreFilter.pickFirstMusicalGenre(candidateGenres)
                    val year = parseYear(json.optString("release_date"))
                    genreName to year
                }.value
            }
        } else null

        var current = base
        val fullTrack = trackCall?.await()
        if (fullTrack != null) {
            val (detailed, _) = fullTrack
            current = current.copy(
                trackUrl = current.trackUrl ?: detailed.trackUrl,
                coverUrl = current.coverUrl ?: detailed.coverUrl,
                releaseYear = current.releaseYear ?: detailed.releaseYear,
                isrc = current.isrc ?: detailed.isrc,
                artistName = current.artistName ?: detailed.artistName
            )
        }
        val albumInfo = albumCall?.await()
        if (albumInfo != null) {
            current = current.copy(
                genre = current.genre ?: albumInfo.first,
                releaseYear = current.releaseYear ?: albumInfo.second
            )
        }
        current
    }

    override suspend fun fetchMusicBrainz(
        isrc: String?,
        artist: String,
        track: String
    ): GatewayOutcome<MusicBrainzResult> {
        val cleanIsrc = isrc?.trim()?.takeIf { it.isNotBlank() }
        val cleanTrack = cleanSearchTitle(track).ifBlank { track.trim() }
        var recordingOutcome: GatewayOutcome<JSONObject>? = null

        if (cleanIsrc != null) {
            recordingOutcome = requestMusicBrainz(
                "https://musicbrainz.org/ws/2/isrc/${encodePathSegment(cleanIsrc)}?inc=artists+releases+genres+tags&fmt=json"
            ) { json ->
                val recordings = json.optJSONArray("recordings")
                if (recordings != null && recordings.length() > 0) {
                    pickBestRecording(recordings, artist, cleanTrack, requireArtistMatch = false)
                } else null
            }
            if (recordingOutcome.offline) {
                return GatewayOutcome(offline = true, errorMessage = recordingOutcome.errorMessage)
            }
        }

        if (recordingOutcome?.value == null) {
            val artistParts = splitArtistNames(artist)
            val lucene = buildString {
                if (cleanTrack.isNotBlank()) append("recording:(").append(escapeLucene(cleanTrack)).append(")")
                if (artistParts.isNotEmpty()) {
                    if (isNotEmpty()) append(" AND ")
                    if (artistParts.size == 1) {
                        append("artist:(").append(escapeLucene(artistParts.first())).append(")")
                    } else {
                        append("(")
                        append(artistParts.take(3).joinToString(" OR ") { "artist:(${escapeLucene(it)})" })
                        append(")")
                    }
                }
            }
            if (lucene.isBlank()) return GatewayOutcome(notFound = true)

            recordingOutcome = requestMusicBrainz(
                "https://musicbrainz.org/ws/2/recording?query=${encodeQuery(lucene)}&limit=6&fmt=json"
            ) { json ->
                val recordings = json.optJSONArray("recordings")
                if (recordings != null && recordings.length() > 0) {
                    pickBestRecording(recordings, artist, cleanTrack, requireArtistMatch = false)
                } else null
            }

            if (recordingOutcome.value == null && !recordingOutcome.offline && cleanTrack.isNotBlank() && artist.isNotBlank()) {
                val fallbackTrack = stripTrailingModifiers(cleanTrack).ifBlank { cleanTrack }
                recordingOutcome = requestMusicBrainz(
                    "https://musicbrainz.org/ws/2/recording?query=${encodeQuery("recording:(${escapeLucene(fallbackTrack)})")}&limit=8&fmt=json"
                ) { json ->
                    val recordings = json.optJSONArray("recordings")
                    if (recordings != null && recordings.length() > 0) {
                        pickBestRecording(recordings, artist, fallbackTrack, requireArtistMatch = true)
                    } else null
                }
            }
        }

        var recording = recordingOutcome.value
            ?: return GatewayOutcome(
                notFound = recordingOutcome.notFound,
                offline = recordingOutcome.offline,
                errorMessage = recordingOutcome.errorMessage
            )

        var releaseYear = extractRecordingYear(recording)
        var genre = GenreFilter.pickTopMusicalGenre(recording, artist = artist, track = cleanTrack)
        val recordingId = recording.optString("id").trim().takeIf { it.isNotBlank() }

        // MusicBrainz search results omit curated recording genres; fetch detailed recording when needed.
        if (genre.isNullOrBlank() && recordingId != null) {
            val detailedRecording = requestMusicBrainz(
                "https://musicbrainz.org/ws/2/recording/${encodePathSegment(recordingId)}?inc=artists+releases+genres+tags&fmt=json"
            ) { it }.value
            if (detailedRecording != null) {
                recording = detailedRecording
                releaseYear = releaseYear ?: extractRecordingYear(detailedRecording)
                genre = GenreFilter.pickTopMusicalGenre(detailedRecording, artist = artist, track = cleanTrack)
            }
        }

        val artistCredits = recording.optJSONArray("artist-credit")
        val firstArtistObj = artistCredits?.optJSONObject(0)?.optJSONObject("artist")
        val artistMbids = buildList {
            if (artistCredits != null) {
                for (i in 0 until artistCredits.length()) {
                    val mbid = artistCredits.optJSONObject(i)
                        ?.optJSONObject("artist")
                        ?.optString("id")
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                    if (mbid != null && mbid !in this) add(mbid)
                }
            }
        }.take(3)

        var summaryParts: String? = null
        if (artistMbids.isNotEmpty()) {
            artistMbids.forEachIndexed { idx, mbid ->
                if (idx == 0 || genre.isNullOrBlank()) {
                    val detailedArtist = requestMusicBrainz(
                        "https://musicbrainz.org/ws/2/artist/${encodePathSegment(mbid)}?inc=genres+tags&fmt=json"
                    ) { it }.value
                    if (detailedArtist != null) {
                        if (genre.isNullOrBlank()) {
                            genre = GenreFilter.pickTopMusicalGenre(detailedArtist, artist = artist, track = cleanTrack)
                        }
                        if (idx == 0) {
                            summaryParts = buildArchivalArtistSummary(detailedArtist)
                        }
                    } else if (idx == 0 && firstArtistObj != null) {
                        summaryParts = buildArchivalArtistSummary(firstArtistObj)
                    }
                }
            }
        } else if (firstArtistObj != null) {
            summaryParts = buildArchivalArtistSummary(firstArtistObj)
        }

        if (releaseYear == null && genre.isNullOrBlank() && summaryParts.isNullOrBlank()) {
            return GatewayOutcome(notFound = true)
        }

        return GatewayOutcome(
            value = MusicBrainzResult(
                releaseYear = releaseYear,
                genre = genre,
                artistSummary = summaryParts
            )
        )
    }

    override suspend fun fetchWikidataGenre(artist: String, track: String): GatewayOutcome<String> {
        val cleanTrack = cleanSearchTitle(track).ifBlank { track.trim() }
        if (cleanTrack.isBlank()) return fetchWikidataArtistGenre(artist, track)

        var matchedIds = searchWikidataSongCandidates(cleanTrack, artist)
        if (matchedIds.isEmpty()) {
            val baseTrack = stripTrailingModifiers(cleanTrack)
            if (baseTrack.isNotBlank() && baseTrack != cleanTrack) {
                matchedIds = searchWikidataSongCandidates(baseTrack, artist)
            }
        }
        if (matchedIds.isEmpty()) return fetchWikidataArtistGenre(artist, cleanTrack)

        val idsList = matchedIds.keys.toList()
        val entitiesUrl = "https://www.wikidata.org/w/api.php?action=wbgetentities" +
            "&ids=${encodeQuery(idsList.joinToString("|"))}&props=claims&format=json"
        val entitiesOutcome = executeJsonWithBackoff(
            Request.Builder()
                .url(entitiesUrl)
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .get()
                .build()
        )
        val entitiesObj = entitiesOutcome.value?.optJSONObject("entities")
            ?: return fetchWikidataArtistGenre(artist, cleanTrack)

        val refIds = linkedSetOf<String>()
        val entityGenreIds = mutableMapOf<String, List<String>>()
        val entityArtistIds = mutableMapOf<String, List<String>>()

        for (id in idsList) {
            val claims = entitiesObj.optJSONObject(id)?.optJSONObject("claims") ?: continue
            val gIds = extractClaimEntityIds(claims.optJSONArray("P136"))
            if (gIds.isEmpty()) continue
            val aIds = buildList {
                addAll(extractClaimEntityIds(claims.optJSONArray("P175")))
                addAll(extractClaimEntityIds(claims.optJSONArray("P86")))
                addAll(extractClaimEntityIds(claims.optJSONArray("P676")))
            }.distinct()
            entityGenreIds[id] = gIds
            entityArtistIds[id] = aIds
            refIds.addAll(gIds)
            refIds.addAll(aIds)
        }
        if (entityGenreIds.isEmpty()) return fetchWikidataArtistGenre(artist, cleanTrack)

        val labelsById = fetchWikidataLabels(refIds)

        for (id in idsList) {
            val gIds = entityGenreIds[id] ?: continue
            if (artist.isNotBlank()) {
                val desc = matchedIds[id].orEmpty()
                val creditNames = entityArtistIds[id].orEmpty().mapNotNull { labelsById[it] }
                val artistVerified = artistMatchesText(artist, desc) ||
                    creditNames.any { artistMatchesText(artist, it) }
                if (!artistVerified) continue
            }
            val candidateGenres = gIds.mapNotNull { labelsById[it] }
            val picked = GenreFilter.pickFirstMusicalGenre(candidateGenres, artist = artist, track = cleanTrack)
            if (picked != null) {
                return GatewayOutcome(value = picked)
            }
        }
        return fetchWikidataArtistGenre(artist, cleanTrack)
    }

    private suspend fun searchWikidataSongCandidates(query: String, artist: String): Map<String, String> {
        val searchUrl = "https://www.wikidata.org/w/api.php?action=wbsearchentities" +
            "&search=${encodeQuery(query)}&language=en&limit=8&format=json"
        val searchJson = executeJsonWithBackoff(
            Request.Builder()
                .url(searchUrl)
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .get()
                .build()
        ).value ?: return emptyMap()

        val candidates = searchJson.optJSONArray("search") ?: return emptyMap()
        val matched = linkedMapOf<String, String>()
        for (i in 0 until candidates.length()) {
            val item = candidates.optJSONObject(i) ?: continue
            val id = item.optString("id").trim().takeIf { it.isNotBlank() } ?: continue
            val desc = item.optString("description").trim()
            val lowerDesc = desc.lowercase(Locale.ROOT)
            val looksMusical = lowerDesc.contains("song") ||
                lowerDesc.contains("single") ||
                lowerDesc.contains("track") ||
                lowerDesc.contains("composition") ||
                lowerDesc.contains("soundtrack") ||
                (artist.isNotBlank() && artistMatchesText(artist, desc))
            if (looksMusical) {
                matched[id] = desc
            }
            if (matched.size >= 4) break
        }
        return matched
    }

    private suspend fun fetchWikidataLabels(refIds: Set<String>): Map<String, String> {
        if (refIds.isEmpty()) return emptyMap()
        val labelsUrl = "https://www.wikidata.org/w/api.php?action=wbgetentities" +
            "&ids=${encodeQuery(refIds.take(45).joinToString("|"))}&props=labels&languages=en|mul&format=json"
        val labelsObj = executeJsonWithBackoff(
            Request.Builder()
                .url(labelsUrl)
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .get()
                .build()
        ).value?.optJSONObject("entities") ?: return emptyMap()

        return buildMap {
            refIds.forEach { qid ->
                val labels = labelsObj.optJSONObject(qid)?.optJSONObject("labels") ?: return@forEach
                val label = (labels.optJSONObject("en") ?: labels.optJSONObject("mul"))
                    ?.optString("value")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                if (label != null) put(qid, label)
            }
        }
    }

    private suspend fun fetchWikidataArtistGenre(artist: String, track: String): GatewayOutcome<String> {
        for (candidate in splitArtistNames(artist).take(2)) {
            val artistId = findWikidataArtistEntity(candidate).value ?: continue
            val claims = fetchWikidataEntity(artistId).value?.optJSONObject("claims") ?: continue
            val genreIds = extractClaimEntityIds(claims.optJSONArray("P136"))
            if (genreIds.isEmpty()) continue
            val genreNames = fetchWikidataLabels(genreIds.toSet()).values
            val picked = GenreFilter.pickFirstMusicalGenre(genreNames, artist = artist, track = track)
            if (picked != null) return GatewayOutcome(value = picked)
        }
        return GatewayOutcome(notFound = true)
    }

    /** Best Wikidata entity for an artist name: a matching label or alias whose description reads musical. */
    private suspend fun findWikidataArtistEntity(name: String): GatewayOutcome<String> {
        if (SongDetailsKeys.normalize(name).isBlank()) return GatewayOutcome(notFound = true)
        val searchUrl = "https://www.wikidata.org/w/api.php?action=wbsearchentities" +
            "&search=${encodeQuery(name)}&language=en&limit=6&format=json"
        val outcome = executeJsonWithBackoff(
            Request.Builder()
                .url(searchUrl)
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .get()
                .build()
        )
        val searchJson = outcome.value ?: return GatewayOutcome(
            notFound = outcome.notFound,
            offline = outcome.offline,
            errorMessage = outcome.errorMessage
        )
        val items = searchJson.optJSONArray("search") ?: return GatewayOutcome(notFound = true)
        val candidates = buildList {
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val id = item.optString("id").trim().takeIf { it.isNotBlank() } ?: continue
                add(
                    WikidataSearchCandidate(
                        id = id,
                        label = item.optString("label"),
                        description = item.optString("description"),
                        matchText = item.optJSONObject("match")?.optString("text").orEmpty()
                    )
                )
            }
        }
        val picked = ArtistFactsSupport.pickBestEntityId(name, candidates)
        return if (picked != null) GatewayOutcome(value = picked) else GatewayOutcome(notFound = true)
    }

    private suspend fun fetchWikidataEntity(entityId: String): GatewayOutcome<JSONObject> {
        val url = "https://www.wikidata.org/w/api.php?action=wbgetentities" +
            "&ids=${encodeQuery(entityId)}&props=labels|claims|descriptions|sitelinks&languages=en|mul&sitefilter=enwiki&format=json"
        val outcome = executeJsonWithBackoff(
            Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .get()
                .build()
        )
        val entity = outcome.value?.optJSONObject("entities")?.optJSONObject(entityId)
        return when {
            entity != null -> GatewayOutcome(value = entity)
            outcome.value != null -> GatewayOutcome(notFound = true)
            else -> GatewayOutcome(
                notFound = outcome.notFound,
                offline = outcome.offline,
                errorMessage = outcome.errorMessage
            )
        }
    }

    private suspend fun fetchWikipediaSummary(title: String): String? {
        val cleanTitle = title.trim().takeIf { it.isNotBlank() && it != "null" } ?: return null
        val slug = encodePathSegment(cleanTitle.replace(' ', '_'))
        val json = executeJsonWithBackoff(
            Request.Builder()
                .url("https://en.wikipedia.org/api/rest_v1/page/summary/$slug")
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .get()
                .build()
        ).value ?: return null
        if (json.optString("type").equals("disambiguation", ignoreCase = true)) return null
        return json.optString("extract").trim().takeIf { it.isNotBlank() && it != "null" }
    }

    /**
     * Fills the gaps MusicBrainz leaves. Wikidata (CC0, keyless) carries birth, formation and
     * disbanded years, genres, and the artist's Wikipedia sitelink for a concise bio summary.
     */
    private suspend fun fetchWikidataArtistFacts(name: String): GatewayOutcome<ArtistFacts> {
        val entityOutcome = findWikidataArtistEntity(name)
        val artistId = entityOutcome.value ?: return GatewayOutcome(
            notFound = entityOutcome.notFound,
            offline = entityOutcome.offline,
            errorMessage = entityOutcome.errorMessage
        )
        val entityOutcomeDetails = fetchWikidataEntity(artistId)
        val entity = entityOutcomeDetails.value ?: return GatewayOutcome(
            notFound = entityOutcomeDetails.notFound,
            offline = entityOutcomeDetails.offline,
            errorMessage = entityOutcomeDetails.errorMessage
        )
        val claims = entity.optJSONObject("claims") ?: JSONObject()

        val isPerson = extractClaimEntityIds(claims.optJSONArray("P31")).contains("Q5")
        val birthIso = extractClaimIsoDate(claims.optJSONArray("P569"))
        val deathIso = extractClaimIsoDate(claims.optJSONArray("P570"))
        val birthYear = birthIso?.let { ArtistFactsSupport.extractWikidataYear("$it-") }
        val deathYear = deathIso?.let { ArtistFactsSupport.extractWikidataYear("$it-") }
        val inception = extractClaimYear(claims.optJSONArray("P571"))
        val dissolved = extractClaimYear(claims.optJSONArray("P576"))
        val startYear = if (isPerson) birthYear else inception ?: birthYear
        val endYear = if (isPerson) deathYear else dissolved

        val facts = buildList {
            if (startYear != null) add(if (isPerson) "Born $startYear" else "Formed $startYear")
            if (endYear != null) add(if (isPerson) "Died $endYear" else "Disbanded $endYear")
        }

        val genreIds = extractClaimEntityIds(claims.optJSONArray("P136"))
        val hometownId = (extractClaimEntityIds(claims.optJSONArray("P19")) +
            extractClaimEntityIds(claims.optJSONArray("P740")) +
            extractClaimEntityIds(claims.optJSONArray("P551")))
            .firstOrNull()
        val labelIds = (genreIds + listOfNotNull(hometownId)).toSet()
        val labels = if (labelIds.isEmpty()) emptyMap() else fetchWikidataLabels(labelIds)

        val genres = genreIds.mapNotNull { labels[it] }
            .mapNotNull { GenreFilter.clean(it, artist = name) }
            .distinct()
            .take(3)
        val hometown = hometownId?.let { labels[it] }?.trim()?.takeIf { it.isNotBlank() }

        val enwikiTitle = entity.optJSONObject("sitelinks")
            ?.optJSONObject("enwiki")
            ?.optString("title")
        val wdDescription = entity.optJSONObject("descriptions")
            ?.optJSONObject("en")
            ?.optString("value")
            ?.trim()
            ?.takeIf { it.isNotBlank() && it != "null" }
            ?.replace(Regex("\\s*\\(\\d{4}[–-]\\d{4}\\)\\s*$"), "")
            ?.replace(Regex("\\s*\\(born\\s+\\d{4}\\)\\s*$", RegexOption.IGNORE_CASE), "")
            ?.trim()
            ?.replaceFirstChar { it.uppercase() }
        val bio = enwikiTitle?.let { fetchWikipediaSummary(it) } ?: wdDescription

        val wdLabel = entity.optJSONObject("labels")?.let { lbls ->
            (lbls.optJSONObject("en") ?: lbls.optJSONObject("mul"))?.optString("value")
        }
        val realName = ArtistFactsSupport.pickDistinctRealName(
            extractBirthName(claims.optJSONArray("P1477")),
            name
        ) ?: ArtistFactsSupport.pickDistinctRealName(wdLabel, name)
            ?: ArtistFactsSupport.extractRealNameFromBio(bio, name)

        if (facts.isEmpty() && genres.isEmpty() && bio.isNullOrBlank() &&
            realName == null && hometown == null && wdDescription == null && birthIso == null
        ) {
            return GatewayOutcome(notFound = true)
        }
        return GatewayOutcome(
            value = ArtistFacts(
                facts = facts,
                genres = genres,
                bio = bio,
                realName = realName,
                hometown = hometown,
                knownAs = wdDescription,
                birthDate = if (isPerson || inception == null) birthIso else null,
                deathDate = if (isPerson || dissolved == null) deathIso else null
            )
        )
    }

    private fun extractBirthName(claims: JSONArray?): String? {
        if (claims == null || claims.length() == 0) return null
        var fallback: String? = null
        for (i in 0 until claims.length()) {
            val claim = claims.optJSONObject(i) ?: continue
            if (claim.optString("rank") == "deprecated") continue
            val valueObj = claim.optJSONObject("mainsnak")
                ?.optJSONObject("datavalue")
                ?.optJSONObject("value")
                ?: continue
            val text = valueObj.optString("text").trim().takeIf { it.isNotBlank() && it != "null" } ?: continue
            val lang = valueObj.optString("language").trim().lowercase(Locale.ROOT)
            if (lang == "en" || lang == "mul") return text
            if (fallback == null) fallback = text
        }
        return fallback
    }

    private fun extractClaimIsoDate(claims: JSONArray?): String? {
        if (claims == null || claims.length() == 0) return null
        val ordered = (0 until claims.length()).mapNotNull { claims.optJSONObject(it) }
            .filter { it.optString("rank") != "deprecated" }
            .sortedBy { if (it.optString("rank") == "preferred") 0 else 1 }
        for (claim in ordered) {
            val valueObj = claim.optJSONObject("mainsnak")
                ?.optJSONObject("datavalue")
                ?.optJSONObject("value")
                ?: continue
            val time = valueObj.optString("time").trim()
            val precision = valueObj.optInt("precision", 11)
            ArtistFactsSupport.normalizeIsoDate(time, precision)?.let { return it }
        }
        return null
    }

    private fun extractClaimYear(claims: JSONArray?): Int? {
        if (claims == null) return null
        for (i in 0 until claims.length()) {
            val time = claims.optJSONObject(i)
                ?.optJSONObject("mainsnak")
                ?.optJSONObject("datavalue")
                ?.optJSONObject("value")
                ?.optString("time")
                ?.trim()
                ?: continue
            ArtistFactsSupport.extractWikidataYear(time)?.let { return it }
        }
        return null
    }

    override suspend fun fetchCatalogFallback(
        artist: String,
        track: String
    ): GatewayOutcome<CatalogFallbackResult> {
        val cleanTrack = cleanSearchTitle(track).ifBlank { track.trim() }
        val primaryArtist = splitArtistNames(artist).firstOrNull() ?: artist.trim()
        val term = listOf(primaryArtist, cleanTrack).filter { it.isNotBlank() }.joinToString(" ")
        if (term.isBlank()) return GatewayOutcome(notFound = true)

        val outcome = executeJsonWithBackoff(
            Request.Builder()
                .url("https://itunes.apple.com/search?term=${encodeQuery(term)}&entity=song&limit=8")
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .get()
                .build()
        )
        val json = outcome.value ?: return GatewayOutcome(
            notFound = outcome.notFound,
            offline = outcome.offline,
            errorMessage = outcome.errorMessage
        )
        val results = json.optJSONArray("results") ?: return GatewayOutcome(notFound = true)
        val picked = pickBestItunesSong(results, artist, track) ?: return GatewayOutcome(notFound = true)
        return GatewayOutcome(value = picked)
    }

    override suspend fun fetchOdesliLinks(trackUrl: String): GatewayOutcome<Map<StreamingService, String>> {
        if (!StreamingLinkBuilder.isValidHttpUrl(trackUrl)) return GatewayOutcome(notFound = true)
        val url = "https://api.song.link/v1-alpha.1/links?url=${encodeQuery(trackUrl)}"
        val response = executeJsonWithBackoff(
            Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .get()
                .build()
        )
        val json = response.value
            ?: return GatewayOutcome(
                notFound = response.notFound,
                offline = response.offline,
                errorMessage = response.errorMessage
            )

        val platforms = json.optJSONObject("linksByPlatform") ?: return GatewayOutcome(notFound = true)
        val parsed = buildMap {
            StreamingService.entries.forEach { service ->
                val link = platforms.optJSONObject(service.odesliKey)
                    ?.optString("url")
                    ?.takeIf(StreamingLinkBuilder::isValidHttpUrl)
                if (link != null) put(service, link)
            }
        }
        return if (parsed.isEmpty()) {
            GatewayOutcome(notFound = true)
        } else {
            GatewayOutcome(value = parsed)
        }
    }

    override suspend fun fetchDeezerArtist(name: String): GatewayOutcome<DeezerArtistResult> {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return GatewayOutcome(notFound = true)

        // Combined credits ("A, B" / "A feat. B") have no Deezer artist entry; fall back to
        // the individual names, primary first.
        val candidates = (listOf(cleanName) + splitArtistNames(cleanName))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(3)

        var offline = false
        var errorMessage: String? = null
        for (candidate in candidates) {
            val outcome = requestDeezer(
                "https://api.deezer.com/search/artist?q=${encodeQuery(candidate)}&limit=8"
            ) { json -> pickDeezerArtist(json.optJSONArray("data"), candidate) }
            outcome.value?.let { return GatewayOutcome(value = it) }
            if (outcome.offline) {
                offline = true
                errorMessage = outcome.errorMessage
                break
            }
            if (outcome.errorMessage != null) errorMessage = outcome.errorMessage
        }
        return GatewayOutcome(
            notFound = !offline && errorMessage == null,
            offline = offline,
            errorMessage = errorMessage
        )
    }

    override suspend fun fetchDeezerArtistTop(
        artistId: Long,
        limit: Int
    ): GatewayOutcome<List<ArtistTrack>> {
        if (artistId <= 0L) return GatewayOutcome(notFound = true)
        return requestDeezer("https://api.deezer.com/artist/$artistId/top?limit=$limit") { json ->
            parseDeezerArtistTracks(json.optJSONArray("data")).takeIf { it.isNotEmpty() }
        }
    }

    override suspend fun fetchDeezerArtistAlbums(
        artistId: Long,
        limit: Int
    ): GatewayOutcome<List<ArtistRelease>> {
        if (artistId <= 0L) return GatewayOutcome(notFound = true)
        return requestDeezer("https://api.deezer.com/artist/$artistId/albums?limit=${limit * 2}") { json ->
            parseDeezerArtistAlbums(json.optJSONArray("data"), limit).takeIf { it.isNotEmpty() }
        }
    }

    override suspend fun fetchDeezerRelatedArtists(
        artistId: Long,
        limit: Int
    ): GatewayOutcome<List<RelatedArtist>> {
        if (artistId <= 0L) return GatewayOutcome(notFound = true)
        return requestDeezer("https://api.deezer.com/artist/$artistId/related?limit=$limit") { json ->
            parseDeezerRelatedArtists(json.optJSONArray("data")).takeIf { it.isNotEmpty() }
        }
    }

    override suspend fun fetchArtistFacts(name: String): GatewayOutcome<ArtistFacts> = coroutineScope {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return@coroutineScope GatewayOutcome(notFound = true)

        val query = "artist:(\"${escapeLucene(cleanName)}\")"
        val mbDeferred = async {
            requestMusicBrainz(
                "https://musicbrainz.org/ws/2/artist?query=${encodeQuery(query)}&limit=5&fmt=json"
            ) { json ->
                pickBestMusicBrainzArtist(json.optJSONArray("artists"), cleanName)
            }
        }
        // Run Wikidata in parallel so a MusicBrainz miss, rate-limit, or timeout never blocks
        // birth/formation years or genres from showing up on the artist page.
        val wdDeferred = async { fetchWikidataArtistFacts(cleanName) }

        val wdOutcome = wdDeferred.await()
        val mbOutcome = if (wdOutcome.value != null) {
            withTimeoutOrNull(3_500L) { mbDeferred.await() }.also {
                if (it == null) mbDeferred.cancel()
            }
        } else {
            mbDeferred.await()
        }

        val artist = mbOutcome?.value
        val mbFacts = artist?.let { buildMusicBrainzArtistFacts(it) }.orEmpty()
        // Curated MusicBrainz genres first; community tags only when there are none, and only
        // tags someone actually voted for (count >= 1) so junk tags never reach the page.
        val mbGenres = artist?.let { mb ->
            buildList {
                addAll(readScoredNames(mb.optJSONArray("genres"), minCount = 0))
                if (isEmpty()) addAll(readScoredNames(mb.optJSONArray("tags"), minCount = 1))
            }.mapNotNull { GenreFilter.clean(it, artist = cleanName, track = "") }
                .distinct()
                .take(3)
        }.orEmpty()

        val mbIsPerson = artist?.let { isMusicBrainzPerson(it) } ?: false
        val mbLifeSpan = artist?.optJSONObject("life-span")
        val mbBirthIso = if (mbIsPerson) {
            ArtistFactsSupport.normalizeIsoDate(mbLifeSpan?.optString("begin"))
        } else null
        val mbDeathIso = if (mbIsPerson) {
            ArtistFactsSupport.normalizeIsoDate(mbLifeSpan?.optString("end"))
        } else null
        val mbHometown = artist?.let { mb ->
            mb.optJSONObject("begin-area")?.optString("name")?.trim()
                ?.takeIf { it.isNotBlank() && it != "null" }
                ?: mb.optJSONObject("area")?.optString("name")?.trim()
                    ?.takeIf { it.isNotBlank() && it != "null" }
        }

        val mbDisambiguation = artist?.optString("disambiguation")?.trim()
            ?.takeIf { it.isNotBlank() && it != "null" }
            ?.replaceFirstChar { it.uppercase() }

        val merged = ArtistFactsSupport.merge(
            musicBrainz = ArtistFacts(
                facts = mbFacts,
                genres = mbGenres,
                hometown = mbHometown,
                knownAs = mbDisambiguation,
                birthDate = mbBirthIso,
                deathDate = mbDeathIso
            ),
            wikidata = wdOutcome.value
        )
        if (merged.facts.isNotEmpty() || merged.genres.isNotEmpty() || !merged.bio.isNullOrBlank() ||
            !merged.realName.isNullOrBlank() || !merged.hometown.isNullOrBlank() ||
            !merged.knownAs.isNullOrBlank() || !merged.birthDate.isNullOrBlank()
        ) {
            return@coroutineScope GatewayOutcome(value = merged)
        }

        if ((mbOutcome == null || mbOutcome.offline) && wdOutcome.offline) {
            return@coroutineScope GatewayOutcome(
                offline = true,
                errorMessage = wdOutcome.errorMessage ?: mbOutcome?.errorMessage
            )
        }
        val error = wdOutcome.errorMessage ?: mbOutcome?.errorMessage
        if (error != null) {
            return@coroutineScope GatewayOutcome(errorMessage = error)
        }
        GatewayOutcome(notFound = true)
    }

    override suspend fun fetchItunesArtistSongs(
        artist: String,
        limit: Int
    ): GatewayOutcome<List<ArtistTrack>> {
        val cleanArtist = artist.trim()
        if (cleanArtist.isBlank()) return GatewayOutcome(notFound = true)
        val term = splitArtistNames(cleanArtist).firstOrNull() ?: cleanArtist
        val outcome = executeJsonWithBackoff(
            Request.Builder()
                .url("https://itunes.apple.com/search?term=${encodeQuery(term)}&entity=song&limit=${limit * 3}")
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .get()
                .build()
        )
        val json = outcome.value ?: return GatewayOutcome(
            notFound = outcome.notFound,
            offline = outcome.offline,
            errorMessage = outcome.errorMessage
        )
        val results = json.optJSONArray("results") ?: return GatewayOutcome(notFound = true)

        val tracks = buildList {
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val title = item.optString("trackName").trim()
                    .takeIf { it.isNotBlank() && it != "null" } ?: continue
                val credit = item.optString("artistName")
                if (!artistMatchesText(cleanArtist, credit) && !artistMatchesText(term, credit)) continue
                add(
                    ArtistTrack(
                        title = title,
                        album = item.optString("collectionName").trim()
                            .takeIf { it.isNotBlank() && it != "null" },
                        coverUrl = itunesArtwork(item.optString("artworkUrl100")),
                        url = item.optString("trackViewUrl").trim()
                            .takeIf(StreamingLinkBuilder::isValidHttpUrl),
                        year = parseYear(item.optString("releaseDate"))
                    )
                )
            }
        }.distinctBy { SongDetailsKeys.normalize(it.title) }
            .take(limit)

        return if (tracks.isEmpty()) GatewayOutcome(notFound = true) else GatewayOutcome(value = tracks)
    }

    override suspend fun fetchItunesArtistAlbums(
        artist: String,
        limit: Int
    ): GatewayOutcome<List<ArtistRelease>> {
        val cleanArtist = artist.trim()
        if (cleanArtist.isBlank()) return GatewayOutcome(notFound = true)
        val term = splitArtistNames(cleanArtist).firstOrNull() ?: cleanArtist
        val outcome = executeJsonWithBackoff(
            Request.Builder()
                .url("https://itunes.apple.com/search?term=${encodeQuery(term)}&entity=album&limit=${limit * 2}")
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .get()
                .build()
        )
        val json = outcome.value ?: return GatewayOutcome(
            notFound = outcome.notFound,
            offline = outcome.offline,
            errorMessage = outcome.errorMessage
        )
        val results = json.optJSONArray("results") ?: return GatewayOutcome(notFound = true)

        val dated = buildList {
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val title = item.optString("collectionName").trim()
                    .takeIf { it.isNotBlank() && it != "null" } ?: continue
                val credit = item.optString("artistName")
                if (!artistMatchesText(cleanArtist, credit) && !artistMatchesText(term, credit)) continue
                val date = item.optString("releaseDate").trim()
                add(
                    date to ArtistRelease(
                        title = title,
                        coverUrl = itunesArtwork(item.optString("artworkUrl100")),
                        year = parseYear(date),
                        url = item.optString("collectionViewUrl").trim()
                            .takeIf(StreamingLinkBuilder::isValidHttpUrl),
                        isSingle = title.contains("- Single", ignoreCase = true) ||
                            item.optInt("trackCount", 0) in 1..2
                    )
                )
            }
        }
        val releases = dated.sortedByDescending { it.first }
            .map { it.second }
            .distinctBy { SongDetailsKeys.normalize(it.title) }
            .take(limit)

        return if (releases.isEmpty()) GatewayOutcome(notFound = true) else GatewayOutcome(value = releases)
    }

    private fun itunesArtwork(url: String): String? =
        url.trim()
            .takeIf(StreamingLinkBuilder::isValidHttpUrl)
            ?.replace(Regex("/\\d+x\\d+bb"), "/600x600bb")

    private fun pickDeezerArtist(items: JSONArray?, name: String): DeezerArtistResult? {
        if (items == null) return null
        val wanted = SongDetailsKeys.normalize(name)
        var loose: DeezerArtistResult? = null
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val id = item.optLong("id", 0L)
            if (id <= 0L) continue
            val foundName = item.optString("name").trim()
            val result = DeezerArtistResult(
                id = id,
                name = foundName.ifBlank { name.trim() },
                imageUrl = deezerImage(item),
                fanCount = item.optLong("nb_fan", 0L).takeIf { it > 0L },
                albumCount = item.optInt("nb_album", 0).takeIf { it > 0 }
            )
            val normFound = SongDetailsKeys.normalize(foundName)
            if (normFound == wanted || normFound.replace(" ", "") == wanted.replace(" ", "")) {
                return result
            }
            if (loose == null && normFound.isNotBlank() &&
                (normFound.contains(wanted) || wanted.contains(normFound))
            ) {
                loose = result
            }
        }
        return loose
    }

    private fun deezerImage(json: JSONObject): String? = listOf(
        "picture_xl",
        "picture_big",
        "picture_medium",
        "picture"
    ).firstNotNullOfOrNull { key ->
        json.optString(key).trim().takeIf(StreamingLinkBuilder::isValidHttpUrl)
    }

    private fun deezerAlbumCover(album: JSONObject?): String? {
        if (album == null) return null
        return listOf("cover_xl", "cover_big", "cover_medium", "cover")
            .firstNotNullOfOrNull { key -> album.optString(key).trim().takeIf(StreamingLinkBuilder::isValidHttpUrl) }
    }

    private fun parseDeezerArtistTracks(items: JSONArray?): List<ArtistTrack> {
        if (items == null) return emptyList()
        return buildList {
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val title = item.optString("title").trim().takeIf { it.isNotBlank() && it != "null" } ?: continue
                val album = item.optJSONObject("album")
                add(
                    ArtistTrack(
                        title = title,
                        album = album?.optString("title")?.trim()?.takeIf { it.isNotBlank() && it != "null" },
                        coverUrl = deezerAlbumCover(album),
                        url = item.optString("link").trim().takeIf(StreamingLinkBuilder::isValidHttpUrl),
                        year = parseYear(album?.optString("release_date"))
                    )
                )
            }
        }
    }

    private fun parseDeezerArtistAlbums(items: JSONArray?, limit: Int): List<ArtistRelease> {
        if (items == null) return emptyList()
        val dated = buildList {
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val title = item.optString("title").trim().takeIf { it.isNotBlank() && it != "null" } ?: continue
                val recordType = item.optString("record_type").trim().lowercase(Locale.ROOT)
                if (recordType == "compile") continue
                val date = item.optString("release_date").trim()
                add(
                    date to ArtistRelease(
                        title = title,
                        coverUrl = deezerAlbumCover(item),
                        year = parseYear(date),
                        url = item.optString("link").trim().takeIf(StreamingLinkBuilder::isValidHttpUrl),
                        isSingle = recordType == "single"
                    )
                )
            }
        }
        return dated.sortedByDescending { it.first }
            .map { it.second }
            .distinctBy { it.title.lowercase(Locale.ROOT) }
            .take(limit)
    }

    private fun parseDeezerRelatedArtists(items: JSONArray?): List<RelatedArtist> {
        if (items == null) return emptyList()
        return buildList {
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val name = item.optString("name").trim().takeIf { it.isNotBlank() && it != "null" } ?: continue
                add(
                    RelatedArtist(
                        name = name,
                        imageUrl = deezerImage(item),
                        url = item.optString("link").trim().takeIf(StreamingLinkBuilder::isValidHttpUrl)
                    )
                )
            }
        }.distinctBy { SongDetailsKeys.normalize(it.name) }
    }

    private fun pickBestMusicBrainzArtist(artists: JSONArray?, name: String): JSONObject? {
        if (artists == null) return null
        val wanted = SongDetailsKeys.normalize(name)
        var loose: JSONObject? = null
        for (i in 0 until artists.length()) {
            val item = artists.optJSONObject(i) ?: continue
            val norm = SongDetailsKeys.normalize(item.optString("name"))
            if (norm == wanted || norm.replace(" ", "") == wanted.replace(" ", "")) return item
            if (loose == null && norm.isNotBlank() && (norm.contains(wanted) || wanted.contains(norm))) {
                loose = item
            }
        }
        return loose
    }

    private fun isMusicBrainzPerson(artist: JSONObject): Boolean {
        val type = artist.optString("type").trim().takeIf { it.isNotBlank() && it != "null" }
        val gender = artist.optString("gender").trim().takeIf { it.isNotBlank() && it != "null" }
        return type?.equals("Person", ignoreCase = true) == true || (type == null && gender != null)
    }

    private fun buildMusicBrainzArtistFacts(artist: JSONObject): List<String> {
        val lifeSpan = artist.optJSONObject("life-span")
        val begin = parseYear(lifeSpan?.optString("begin"))
        val end = parseYear(lifeSpan?.optString("end"))
        val disambiguation = artist.optString("disambiguation").trim()
            .takeIf { it.isNotBlank() && it != "null" }
        // MusicBrainz uses the life span for a person's birth and a group's formation year.
        val isPerson = isMusicBrainzPerson(artist)

        return buildList {
            if (begin != null) add(if (isPerson) "Born $begin" else "Formed $begin")
            if (end != null) add(if (isPerson) "Died $end" else "Disbanded $end")
            if (disambiguation != null) add(disambiguation.replaceFirstChar { it.uppercase() })
        }
    }

    private fun readScoredNames(array: JSONArray?, minCount: Int): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                if (item.optInt("count", 0) < minCount) continue
                val name = item.optString("name").trim()
                if (name.isNotBlank() && name != "null") add(name)
            }
        }
    }

    private suspend fun <T> requestDeezer(
        url: String,
        parser: (JSONObject) -> T?
    ): GatewayOutcome<T> {
        for (attempt in 0..MAX_RETRIES) {
            val outcome = executeJsonWithBackoff(
                Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", userAgent)
                    .get()
                    .build()
            )
            val json = outcome.value ?: return GatewayOutcome(
                notFound = outcome.notFound,
                offline = outcome.offline,
                errorMessage = outcome.errorMessage
            )
            val error = json.optJSONObject("error")
            if (error != null) {
                val code = error.optInt("code", 0)
                if (code == 4 && attempt < MAX_RETRIES) {
                    sleepMs(backoffMs(attempt, null))
                    continue
                }
                return if (code == 800) {
                    GatewayOutcome(notFound = true)
                } else {
                    GatewayOutcome(errorMessage = error.optString("message").ifBlank { "Deezer error" })
                }
            }
            val parsed = parser(json)
            return if (parsed != null) GatewayOutcome(value = parsed) else GatewayOutcome(notFound = true)
        }
        return GatewayOutcome(errorMessage = "Deezer rate limit exceeded")
    }

    private suspend fun <T> requestMusicBrainz(
        url: String,
        parser: (JSONObject) -> T?
    ): GatewayOutcome<T> {
        val outcome = executeJsonWithBackoff(
            request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .get()
                .build(),
            maxRetries = 2,
            retryOn5xx = true,
            beforeAttempt = { musicBrainzRateLimiter.acquire() }
        )
        val json = outcome.value ?: return GatewayOutcome(
            notFound = outcome.notFound,
            offline = outcome.offline,
            errorMessage = outcome.errorMessage
        )
        val parsed = parser(json)
        return if (parsed != null) GatewayOutcome(value = parsed) else GatewayOutcome(notFound = true)
    }

    private suspend fun executeJsonWithBackoff(
        request: Request,
        maxRetries: Int = MAX_RETRIES,
        retryOn5xx: Boolean = true,
        beforeAttempt: (suspend () -> Unit)? = null
    ): GatewayOutcome<JSONObject> {
        for (attempt in 0..maxRetries) {
            beforeAttempt?.invoke()
            try {
                client.newCall(request).execute().use { response ->
                    val code = response.code
                    val retryAfter = response.header("Retry-After")?.toLongOrNull()
                    val body = response.body?.string().orEmpty()

                    if (response.isSuccessful) {
                        return runCatching { GatewayOutcome(value = JSONObject(body)) }
                            .getOrElse { GatewayOutcome(errorMessage = "Invalid JSON response") }
                    }
                    if (code == 404) {
                        return GatewayOutcome(notFound = true)
                    }
                    if (code == 429 || (retryOn5xx && code >= 500)) {
                        if (attempt < maxRetries) {
                            sleepMs(backoffMs(attempt, retryAfter))
                            return@use
                        }
                        return GatewayOutcome(errorMessage = "Upstream HTTP $code")
                    }
                    if (code >= 500) {
                        return GatewayOutcome(errorMessage = "Upstream HTTP $code")
                    }
                    return GatewayOutcome(errorMessage = "HTTP $code")
                }
            } catch (e: IOException) {
                val isOffline = e is UnknownHostException || e is ConnectException || e is SocketTimeoutException
                if (attempt < maxRetries) {
                    sleepMs(backoffMs(attempt, null))
                    continue
                }
                return GatewayOutcome(offline = isOffline, errorMessage = e.message ?: "Network error")
            }
        }
        return GatewayOutcome(errorMessage = "Request failed")
    }

    private fun backoffMs(attempt: Int, retryAfterSeconds: Long?): Long {
        if (retryAfterSeconds != null && retryAfterSeconds > 0L) {
            return (retryAfterSeconds * 1_000L).coerceAtMost(3_000L)
        }
        return when (attempt) {
            0 -> 450L
            else -> 1_100L
        }
    }

    private data class DeezerSearchHit(
        val result: DeezerTrackResult,
        val trackId: Long,
        val albumId: Long
    )

    private fun parseDeezerTrack(json: JSONObject): DeezerTrackResult? {
        val link = json.optString("link").takeIf(StreamingLinkBuilder::isValidHttpUrl) ?: return null
        val album = json.optJSONObject("album")
        val artist = json.optJSONObject("artist")
        val cover = listOf(
            album?.optString("cover_xl"),
            album?.optString("cover_big"),
            album?.optString("cover_medium")
        ).firstOrNull(StreamingLinkBuilder::isValidHttpUrl)
        val year = parseYear(json.optString("release_date"))
            ?: parseYear(album?.optString("release_date"))
        val isrc = json.optString("isrc").trim().takeIf { it.isNotBlank() && it != "null" }
        val artistName = artist?.optString("name")?.trim()?.takeIf { it.isNotBlank() && it != "null" }
        return DeezerTrackResult(
            trackUrl = link,
            coverUrl = cover,
            releaseYear = year,
            isrc = isrc,
            artistName = artistName
        )
    }

    private fun pickBestDeezerTrackWithIds(
        items: JSONArray,
        artist: String,
        track: String
    ): DeezerSearchHit? {
        val wantedArtist = SongDetailsKeys.normalize(artist)
        val wantedTrack = SongDetailsKeys.normalize(track)
        var fallback: DeezerSearchHit? = null
        var artistTrackContainsFallback: DeezerSearchHit? = null

        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val parsed = parseDeezerTrack(item) ?: continue
            val hit = DeezerSearchHit(
                result = parsed,
                trackId = item.optLong("id", 0L),
                albumId = item.optJSONObject("album")?.optLong("id", 0L) ?: 0L
            )
            if (fallback == null) fallback = hit
            val foundArtist = SongDetailsKeys.normalize(item.optJSONObject("artist")?.optString("name").orEmpty())
            val foundTrack = SongDetailsKeys.normalize(item.optString("title"))
            if (foundArtist == wantedArtist && foundTrack == wantedTrack) {
                return hit
            }
            if (artistTrackContainsFallback == null &&
                (foundArtist.contains(wantedArtist) || wantedArtist.contains(foundArtist)) &&
                (foundTrack.contains(wantedTrack) || wantedTrack.contains(foundTrack))
            ) {
                artistTrackContainsFallback = hit
            }
        }
        return artistTrackContainsFallback ?: fallback
    }

    private fun pickBestItunesSong(
        results: JSONArray,
        artist: String,
        track: String
    ): CatalogFallbackResult? {
        val wantedArtist = SongDetailsKeys.normalize(artist)
        val wantedTrack = SongDetailsKeys.normalize(cleanSearchTitle(track).ifBlank { track })
        val artistParts = splitArtistNames(artist).map(SongDetailsKeys::normalize).filter { it.isNotBlank() }
        var bestExact: CatalogFallbackResult? = null
        var bestLoose: CatalogFallbackResult? = null

        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val foundArtist = SongDetailsKeys.normalize(item.optString("artistName"))
            val rawTrack = item.optString("trackName")
            val foundTrack = SongDetailsKeys.normalize(cleanSearchTitle(rawTrack).ifBlank { rawTrack })
            val cover = item.optString("artworkUrl100")
                .takeIf(StreamingLinkBuilder::isValidHttpUrl)
                ?.replace(Regex("/\\d+x\\d+bb"), "/600x600bb")
            val year = parseYear(item.optString("releaseDate"))
            val genre = GenreFilter.clean(item.optString("primaryGenreName"))
            val appleUrl = item.optString("trackViewUrl").takeIf(StreamingLinkBuilder::isValidHttpUrl)

            val candidate = CatalogFallbackResult(
                coverUrl = cover,
                releaseYear = year,
                genre = genre,
                appleMusicUrl = appleUrl
            )
            if (foundArtist == wantedArtist && foundTrack == wantedTrack) {
                bestExact = candidate
                break
            }
            val artistMatches = foundArtist.contains(wantedArtist) ||
                wantedArtist.contains(foundArtist) ||
                artistParts.any { foundArtist.contains(it) }
            val trackMatches = foundTrack.contains(wantedTrack) || wantedTrack.contains(foundTrack)
            if (bestLoose == null && artistMatches && trackMatches) {
                bestLoose = candidate
            }
        }
        return bestExact ?: bestLoose
    }

    private fun pickBestRecording(
        recordings: JSONArray,
        artist: String,
        track: String,
        requireArtistMatch: Boolean = false
    ): JSONObject? {
        val wantedTrack = SongDetailsKeys.normalize(track)
        val variantKeywords = listOf("remix", "slowed", "reverb", "lofi", "lo fi", "instrumental", "karaoke", "live", "cover")
        val wantsVariant = variantKeywords.any { wantedTrack.contains(it) }
        var best: JSONObject? = null
        var bestScore = Int.MIN_VALUE

        for (i in 0 until recordings.length()) {
            val rec = recordings.optJSONObject(i) ?: continue
            val rawTitle = rec.optString("title")
            val foundTrack = SongDetailsKeys.normalize(cleanSearchTitle(rawTitle).ifBlank { rawTitle })
            val creditNames = buildList {
                val credits = rec.optJSONArray("artist-credit")
                if (credits != null) {
                    for (c in 0 until credits.length()) {
                        val ac = credits.optJSONObject(c) ?: continue
                        val name = ac.optString("name").ifBlank { ac.optJSONObject("artist")?.optString("name").orEmpty() }
                        if (name.isNotBlank()) add(name)
                    }
                }
            }

            val artistMatchScore = if (artist.isBlank()) {
                10
            } else {
                creditNames.maxOfOrNull { credit -> artistSimilarityScore(artist, credit) } ?: 0
            }
            if (requireArtistMatch && artistMatchScore <= 0) continue

            var score = artistMatchScore
            if (wantedTrack.isNotBlank()) {
                when {
                    foundTrack == wantedTrack -> score += 50
                    foundTrack.contains(wantedTrack) || wantedTrack.contains(foundTrack) -> score += 25
                }
            }
            val normRaw = SongDetailsKeys.normalize(rawTitle)
            if (!wantsVariant && variantKeywords.any { normRaw.contains(it) }) {
                score -= 30
            }
            if (GenreFilter.pickTopMusicalGenre(rec, artist = artist, track = track) != null) {
                score += 12
            }
            // Slight tie-breaker preferring earlier results from MusicBrainz relevance order.
            score -= i

            if (score > bestScore) {
                bestScore = score
                best = rec
            }
        }
        return best
    }

    private fun cleanSearchTitle(raw: String): String =
        raw.replace(Regex("\\s*[\\(\\[]\\s*(from|feat\\.?|ft\\.?|with)\\b[^\\)\\]]*[\\)\\]]", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+-\\s+from\\s+\"?[^\"]+\"?$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+-\\s+original\\s+motion\\s+picture\\s+soundtrack$", RegexOption.IGNORE_CASE), "")
            .trim()

    private fun stripTrailingModifiers(raw: String): String =
        raw.replace(Regex("\\s*[\\(\\[][^\\)\\]]*[\\)\\]]\\s*$"), "")
            .replace(Regex("\\s*[\\-|]\\s+[^\\-|]+$"), "")
            .trim()

    private fun splitArtistNames(raw: String): List<String> = ArtistCredits.split(raw)

    private fun artistSimilarityScore(wanted: String, candidate: String): Int {
        val candidatesWanted = listOf(wanted) + splitArtistNames(wanted)
        return candidatesWanted.maxOfOrNull { singleWanted ->
            val normWanted = SongDetailsKeys.normalize(singleWanted)
            val normCandidate = SongDetailsKeys.normalize(candidate)
            when {
                normWanted.isBlank() || normCandidate.isBlank() -> 0
                normWanted == normCandidate -> 50
                normWanted.replace(" ", "") == normCandidate.replace(" ", "") -> 45
                normCandidate.contains(normWanted) || normWanted.contains(normCandidate) -> 30
                else -> {
                    val wantedTokens = normWanted.split(' ').filter { it.length >= 3 }.toSet()
                    val candidateTokens = normCandidate.split(' ').filter { it.length >= 3 }.toSet()
                    val overlap = wantedTokens.intersect(candidateTokens).size
                    if (overlap > 0) 20 + overlap * 5 else 0
                }
            }
        } ?: 0
    }

    private fun artistMatchesText(wantedArtist: String, text: String): Boolean {
        val normText = SongDetailsKeys.normalize(text)
        if (normText.isBlank()) return false
        return (listOf(wantedArtist) + splitArtistNames(wantedArtist)).any { single ->
            val normArtist = SongDetailsKeys.normalize(single)
            if (normArtist.isBlank()) false
            else if (normText.contains(normArtist) || normText.replace(" ", "").contains(normArtist.replace(" ", ""))) {
                true
            } else {
                val artistTokens = normArtist.split(' ').filter { it.length >= 4 }
                artistTokens.any { token -> normText.contains(token) }
            }
        }
    }

    private fun extractClaimEntityIds(claims: JSONArray?): List<String> {
        if (claims == null || claims.length() == 0) return emptyList()
        return buildList {
            for (i in 0 until claims.length()) {
                val id = claims.optJSONObject(i)
                    ?.optJSONObject("mainsnak")
                    ?.optJSONObject("datavalue")
                    ?.optJSONObject("value")
                    ?.optString("id")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                if (id != null) add(id)
            }
        }
    }

    private fun extractRecordingYear(recording: JSONObject): Int? {
        parseYear(recording.optString("first-release-date"))?.let { return it }
        val releases = recording.optJSONArray("releases") ?: return null
        val years = mutableListOf<Int>()
        for (i in 0 until releases.length()) {
            parseYear(releases.optJSONObject(i)?.optString("date"))?.let(years::add)
        }
        return years.minOrNull()
    }

    private fun buildArchivalArtistSummary(artist: JSONObject): String? {
        val name = artist.optString("name").trim().takeIf { it.isNotBlank() && it != "null" } ?: return null
        val type = artist.optString("type").trim().takeIf { it.isNotBlank() && it != "null" }
        val country = artist.optString("country").trim().takeIf { it.isNotBlank() && it != "null" }
        val disambiguation = artist.optString("disambiguation").trim().takeIf { it.isNotBlank() && it != "null" }
        val lifeSpan = artist.optJSONObject("life-span")
        val begin = parseYear(lifeSpan?.optString("begin"))
        val end = parseYear(lifeSpan?.optString("end"))
        val parts = buildList {
            if (type != null && country != null) add("$type from $country")
            else if (type != null) add(type)
            else if (country != null) add("Based in $country")
            if (begin != null && end != null) add("active $begin–$end")
            else if (begin != null) add("active since $begin")
            if (disambiguation != null) add(disambiguation)
        }
        return if (parts.isEmpty()) null else "$name — ${parts.joinToString(", ")}."
    }

    private fun escapeLucene(value: String): String =
        value.trim().replace(Regex("([+\\-!(){}\\[\\]^\"~*?:\\\\/]|&&|\\|\\|)"), "\\\\$1")

    private fun encodeQuery(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun encodePathSegment(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    companion object {
        private const val MAX_RETRIES = 1

        private val sharedRateLimiter = MusicBrainzRateLimiter()

        private val defaultClient: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .callTimeout(7, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
