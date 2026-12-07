package app.resonance.data.songdetails

import org.json.JSONObject
import java.util.Locale

data class SongSeed(
    val title: String,
    val artist: String,
    val album: String? = null,
    val isrc: String? = null,
    val coverUrl: String? = null,
    val releaseYear: Int? = null,
    val genre: String? = null,
    val links: Map<StreamingService, String> = emptyMap(),
    val matchScore: Double? = null
) {
    val cacheKey: String
        get() = SongDetailsKeys.forTrack(isrc = isrc, artist = artist, title = title)
}

enum class SongDetailsLoadState {
    LOADING,
    PARTIAL,
    COMPLETE,
    OFFLINE,
    NOT_FOUND,
    ERROR
}

data class SongDetails(
    val cacheKey: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val isrc: String? = null,
    val coverUrl: String? = null,
    val releaseYear: Int? = null,
    val genre: String? = null,
    val artistSummary: String? = null,
    val deezerUrl: String? = null,
    val exactLinks: Map<StreamingService, String> = emptyMap(),
    val loadState: SongDetailsLoadState = SongDetailsLoadState.LOADING,
    val statusMessage: String? = null,
    val fetchedAtMs: Long = 0L
) {
    val hasAnyMetadata: Boolean
        get() = !coverUrl.isNullOrBlank() ||
            releaseYear != null ||
            !genre.isNullOrBlank() ||
            !artistSummary.isNullOrBlank() ||
            exactLinks.isNotEmpty()

    val hasCompleteMetadata: Boolean
        get() = !coverUrl.isNullOrBlank() &&
            releaseYear != null &&
            !genre.isNullOrBlank() &&
            !artistSummary.isNullOrBlank() &&
            exactLinks.isNotEmpty()

    fun toJson(): JSONObject {
        val linksJson = JSONObject()
        exactLinks.forEach { (service, url) -> linksJson.put(service.key, url) }
        return JSONObject()
            .put("cache_key", cacheKey)
            .put("title", title)
            .put("artist", artist)
            .put("album", album ?: JSONObject.NULL)
            .put("isrc", isrc ?: JSONObject.NULL)
            .put("cover_url", coverUrl ?: JSONObject.NULL)
            .put("release_year", releaseYear ?: JSONObject.NULL)
            .put("genre", genre ?: JSONObject.NULL)
            .put("artist_summary", artistSummary ?: JSONObject.NULL)
            .put("deezer_url", deezerUrl ?: JSONObject.NULL)
            .put("exact_links", linksJson)
            .put("fetched_at_ms", fetchedAtMs)
    }

    companion object {
        fun fromSeed(seed: SongSeed, loadState: SongDetailsLoadState = SongDetailsLoadState.LOADING): SongDetails =
            SongDetails(
                cacheKey = seed.cacheKey,
                title = seed.title,
                artist = seed.artist,
                album = seed.album,
                isrc = seed.isrc?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotBlank() },
                coverUrl = seed.coverUrl?.takeIf(StreamingLinkBuilder::isValidHttpUrl),
                releaseYear = seed.releaseYear?.takeIf { it in 1900..2100 },
                genre = seed.genre?.takeIf { it.isNotBlank() },
                exactLinks = seed.links.filterValues(StreamingLinkBuilder::isValidHttpUrl),
                loadState = loadState
            )

        fun fromJson(json: JSONObject): SongDetails? {
            val cacheKey = json.optString("cache_key").takeIf { it.isNotBlank() } ?: return null
            val title = json.optString("title").takeIf { it.isNotBlank() } ?: return null
            val artist = json.optString("artist").takeIf { it.isNotBlank() } ?: return null
            val linksObj = json.optJSONObject("exact_links")
            val links = buildMap {
                if (linksObj != null) {
                    val keys = linksObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val service = StreamingService.fromKey(key) ?: continue
                        val url = linksObj.optString(key)
                        if (StreamingLinkBuilder.isValidHttpUrl(url)) {
                            put(service, url)
                        }
                    }
                }
            }
            val year = if (json.has("release_year") && !json.isNull("release_year")) {
                json.optInt("release_year", 0).takeIf { it in 1900..2100 }
            } else null

            return SongDetails(
                cacheKey = cacheKey,
                title = title,
                artist = artist,
                album = json.cleanString("album"),
                isrc = json.cleanString("isrc"),
                coverUrl = json.cleanString("cover_url")?.takeIf(StreamingLinkBuilder::isValidHttpUrl),
                releaseYear = year,
                genre = json.cleanString("genre"),
                artistSummary = json.cleanString("artist_summary"),
                deezerUrl = json.cleanString("deezer_url")?.takeIf(StreamingLinkBuilder::isValidHttpUrl),
                exactLinks = links,
                loadState = SongDetailsLoadState.COMPLETE,
                fetchedAtMs = json.optLong("fetched_at_ms", 0L)
            )
        }
    }
}

object SongDetailsKeys {
    fun forTrack(isrc: String?, artist: String, title: String): String {
        val cleanIsrc = isrc?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
        if (cleanIsrc != null) return "isrc:$cleanIsrc"
        return "track:${normalize(artist)}|${normalize(title)}"
    }

    fun normalize(value: String): String =
        value.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[\\s\\p{P}\\p{S}]+"), " ")
            .trim()
}

fun JSONObject.toSongSeed(fallbackArtworkUrl: String? = null): SongSeed? {
    val track = cleanString("track") ?: cleanString("title") ?: return null
    val artist = cleanString("artist") ?: return null
    val album = cleanString("album")
    val isrc = cleanString("isrc")
    val coverUrl = listOfNotNull(
        cleanString("cover_url"),
        cleanString("coverUrl"),
        cleanString("artwork_url"),
        cleanString("artwork"),
        fallbackArtworkUrl?.takeIf(StreamingLinkBuilder::isValidHttpUrl)
    ).firstOrNull(StreamingLinkBuilder::isValidHttpUrl)

    val releaseYear = parseYear(opt("release_year"))
        ?: parseYear(opt("year"))
        ?: parseYear(opt("release_date"))

    val genreCandidates = buildList {
        add(cleanString("genre"))
        add(cleanString("primary_genre"))
        add(cleanString("primaryGenre"))
        optJSONArray("genres")?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.opt(i)
                when (item) {
                    is String -> add(item)
                    is JSONObject -> add(item.optString("name"))
                }
            }
        }
        optJSONArray("tags")?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.opt(i)
                when (item) {
                    is String -> add(item)
                    is JSONObject -> add(item.optString("name"))
                }
            }
        }
    }
    val genre = GenreFilter.pickFirstMusicalGenre(genreCandidates, artist = artist, track = track)

    val linksObj = optJSONObject("links")
    val links = buildMap {
        if (linksObj != null) {
            val keys = linksObj.keys()
            while (keys.hasNext()) {
                val rawKey = keys.next()
                val service = StreamingService.fromKey(rawKey)
                    ?: StreamingService.fromOdesliKey(rawKey)
                    ?: continue
                val url = linksObj.optString(rawKey)
                if (StreamingLinkBuilder.isValidHttpUrl(url)) {
                    put(service, url)
                }
            }
        }
    }

    val score = if (has("score") && !isNull("score")) {
        optDouble("score", -1.0).takeIf { it in 0.0..1.0 }
    } else null

    return SongSeed(
        title = track,
        artist = artist,
        album = album,
        isrc = isrc,
        coverUrl = coverUrl,
        releaseYear = releaseYear,
        genre = genre,
        links = links,
        matchScore = score
    )
}

internal fun parseYear(raw: Any?): Int? = when (raw) {
    is Number -> raw.toInt().takeIf { it in 1900..2100 }
    is String -> Regex("(19\\d{2}|20\\d{2})").find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
    else -> null
}

internal fun JSONObject.cleanString(key: String): String? =
    optString(key).trim().takeIf { it.isNotBlank() && it != "null" }
