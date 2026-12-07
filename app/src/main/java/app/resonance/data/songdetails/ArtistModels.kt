package app.resonance.data.songdetails

import org.json.JSONArray
import org.json.JSONObject

/**
 * Metadata-only artist profile. Facts and links are factual catalogue data (name, origin,
 * active years, genres, track lists); no editorial bios or lyrics are fetched or stored.
 */
enum class ArtistLoadState {
    LOADING,
    PARTIAL,
    COMPLETE,
    OFFLINE,
    NOT_FOUND,
    ERROR
}

data class ArtistTrack(
    val title: String,
    val album: String? = null,
    val coverUrl: String? = null,
    val url: String? = null,
    val year: Int? = null
) {
    fun toSeed(artist: String): SongSeed = SongSeed(
        title = title,
        artist = artist,
        album = album,
        coverUrl = coverUrl,
        releaseYear = year
    )

    fun toJson(): JSONObject = JSONObject()
        .put("title", title)
        .put("album", album ?: JSONObject.NULL)
        .put("cover_url", coverUrl ?: JSONObject.NULL)
        .put("url", url ?: JSONObject.NULL)
        .put("year", year ?: JSONObject.NULL)

    companion object {
        fun fromJson(json: JSONObject): ArtistTrack? {
            val title = json.optString("title").trim().takeIf { it.isNotBlank() } ?: return null
            return ArtistTrack(
                title = title,
                album = json.cleanString("album"),
                coverUrl = json.cleanString("cover_url")?.takeIf(StreamingLinkBuilder::isValidHttpUrl),
                url = json.cleanString("url")?.takeIf(StreamingLinkBuilder::isValidHttpUrl),
                year = parseYear(json.opt("year"))
            )
        }
    }
}

data class ArtistRelease(
    val title: String,
    val coverUrl: String? = null,
    val year: Int? = null,
    val url: String? = null,
    val isSingle: Boolean = false
) {
    /**
     * Seeds the song sheet for this release, so tapping a release stays inside the app and the
     * listener chooses where to play it from the sheet's Listen row.
     */
    fun toSeed(artist: String): SongSeed {
        val cleanTitle = RELEASE_SUFFIX.replace(title, "").trim().ifBlank { title }
        return SongSeed(
            title = cleanTitle,
            artist = artist,
            album = cleanTitle,
            coverUrl = coverUrl,
            releaseYear = year
        )
    }

    fun toJson(): JSONObject = JSONObject()
        .put("title", title)
        .put("cover_url", coverUrl ?: JSONObject.NULL)
        .put("year", year ?: JSONObject.NULL)
        .put("url", url ?: JSONObject.NULL)
        .put("is_single", isSingle)

    companion object {
        private val RELEASE_SUFFIX = Regex(
            "\\s*[-(]\\s*(?:single|ep)\\s*\\)?\\s*$",
            RegexOption.IGNORE_CASE
        )
        fun fromJson(json: JSONObject): ArtistRelease? {
            val title = json.optString("title").trim().takeIf { it.isNotBlank() } ?: return null
            return ArtistRelease(
                title = title,
                coverUrl = json.cleanString("cover_url")?.takeIf(StreamingLinkBuilder::isValidHttpUrl),
                year = parseYear(json.opt("year")),
                url = json.cleanString("url")?.takeIf(StreamingLinkBuilder::isValidHttpUrl),
                isSingle = json.optBoolean("is_single", false)
            )
        }
    }
}

data class RelatedArtist(
    val name: String,
    val imageUrl: String? = null,
    val url: String? = null
) {
    fun toJson(): JSONObject = JSONObject()
        .put("name", name)
        .put("image_url", imageUrl ?: JSONObject.NULL)
        .put("url", url ?: JSONObject.NULL)

    companion object {
        fun fromJson(json: JSONObject): RelatedArtist? {
            val name = json.optString("name").trim().takeIf { it.isNotBlank() } ?: return null
            return RelatedArtist(
                name = name,
                imageUrl = json.cleanString("image_url")?.takeIf(StreamingLinkBuilder::isValidHttpUrl),
                url = json.cleanString("url")?.takeIf(StreamingLinkBuilder::isValidHttpUrl)
            )
        }
    }
}

data class ArtistProfile(
    val cacheKey: String,
    val name: String,
    val deezerId: Long? = null,
    val imageUrl: String? = null,
    val fanCount: Long? = null,
    val albumCount: Int? = null,
    val realName: String? = null,
    val hometown: String? = null,
    val knownAs: String? = null,
    val birthDate: String? = null,
    val deathDate: String? = null,
    val facts: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val bio: String? = null,
    val topTracks: List<ArtistTrack> = emptyList(),
    val latestReleases: List<ArtistRelease> = emptyList(),
    val relatedArtists: List<RelatedArtist> = emptyList(),
    val loadState: ArtistLoadState = ArtistLoadState.LOADING,
    val statusMessage: String? = null,
    val fetchedAtMs: Long = 0L
) {
    val hasAnyMetadata: Boolean
        get() = !imageUrl.isNullOrBlank() ||
            topTracks.isNotEmpty() ||
            latestReleases.isNotEmpty() ||
            !realName.isNullOrBlank() ||
            !hometown.isNullOrBlank() ||
            !knownAs.isNullOrBlank() ||
            !birthDate.isNullOrBlank() ||
            facts.isNotEmpty() ||
            genres.isNotEmpty() ||
            !bio.isNullOrBlank()

    val hasCompleteMetadata: Boolean
        get() = !imageUrl.isNullOrBlank() &&
            topTracks.isNotEmpty() &&
            latestReleases.isNotEmpty()

    fun toJson(): JSONObject = JSONObject()
        .put("cache_key", cacheKey)
        .put("name", name)
        .put("deezer_id", deezerId ?: JSONObject.NULL)
        .put("image_url", imageUrl ?: JSONObject.NULL)
        .put("fan_count", fanCount ?: JSONObject.NULL)
        .put("album_count", albumCount ?: JSONObject.NULL)
        .put("real_name", realName ?: JSONObject.NULL)
        .put("hometown", hometown ?: JSONObject.NULL)
        .put("known_as", knownAs ?: JSONObject.NULL)
        .put("birth_date", birthDate ?: JSONObject.NULL)
        .put("death_date", deathDate ?: JSONObject.NULL)
        .put("facts", facts.toStringArray())
        .put("genres", genres.toStringArray())
        .put("bio", bio ?: JSONObject.NULL)
        .put("top_tracks", topTracks.toJsonArray { it.toJson() })
        .put("latest_releases", latestReleases.toJsonArray { it.toJson() })
        .put("related_artists", relatedArtists.toJsonArray { it.toJson() })
        .put("fetched_at_ms", fetchedAtMs)

    companion object {
        fun pending(name: String): ArtistProfile = ArtistProfile(
            cacheKey = ArtistKeys.forName(name),
            name = name.trim(),
            loadState = ArtistLoadState.LOADING
        )

        fun fromJson(json: JSONObject): ArtistProfile? {
            val cacheKey = json.optString("cache_key").takeIf { it.isNotBlank() } ?: return null
            val name = json.optString("name").trim().takeIf { it.isNotBlank() } ?: return null
            return ArtistProfile(
                cacheKey = cacheKey,
                name = name,
                deezerId = json.optLong("deezer_id", 0L).takeIf { it > 0L },
                imageUrl = json.cleanString("image_url")?.takeIf(StreamingLinkBuilder::isValidHttpUrl),
                fanCount = json.optLong("fan_count", 0L).takeIf { it > 0L },
                albumCount = json.optInt("album_count", 0).takeIf { it > 0 },
                realName = json.cleanString("real_name"),
                hometown = json.cleanString("hometown"),
                knownAs = json.cleanString("known_as"),
                birthDate = json.cleanString("birth_date"),
                deathDate = json.cleanString("death_date"),
                facts = json.optJSONArray("facts").toStringList(),
                genres = json.optJSONArray("genres").toStringList(),
                bio = json.cleanString("bio"),
                topTracks = json.optJSONArray("top_tracks").toList(ArtistTrack::fromJson),
                latestReleases = json.optJSONArray("latest_releases").toList(ArtistRelease::fromJson),
                relatedArtists = json.optJSONArray("related_artists").toList(RelatedArtist::fromJson),
                loadState = ArtistLoadState.COMPLETE,
                fetchedAtMs = json.optLong("fetched_at_ms", 0L)
            )
        }
    }
}

object ArtistKeys {
    fun forName(name: String): String = "artist:" + SongDetailsKeys.normalize(name)
}

private fun List<String>.toStringArray(): JSONArray = JSONArray().also { array ->
    forEach { array.put(it) }
}

private fun <T> List<T>.toJsonArray(toJson: (T) -> JSONObject): JSONArray = JSONArray().also { array ->
    forEach { array.put(toJson(it)) }
}

private fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    return buildList {
        for (i in 0 until length()) {
            val value = optString(i).trim()
            if (value.isNotBlank() && value != "null") add(value)
        }
    }
}

private fun <T> JSONArray?.toList(parse: (JSONObject) -> T?): List<T> {
    if (this == null) return emptyList()
    return buildList {
        for (i in 0 until length()) {
            val item = optJSONObject(i) ?: continue
            parse(item)?.let(::add)
        }
    }
}
