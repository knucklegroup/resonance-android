package app.resonance.ui.screens

import app.resonance.BuildConfig
import app.resonance.data.SecureStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class FriendMainTab(val label: String) {
    STATS("Stats"),
    SCROBBLES("Scrobbles"),
    COMMON("Common")
}

enum class FriendStatsView(val label: String) {
    OVERALL("Overall"),
    GENRE("Genre"),
    LANGUAGE("Language"),
    COUNTRY("Country")
}

enum class FriendScrobblesView(val label: String) {
    RECENT("Recent"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    TRACKS("Tracks")
}

data class RadarMetrics(
    val variety: Int,
    val discovery: Int,
    val consistency: Int,
    val intensity: Int,
    val loyalty: Int
) {
    val overallScore: Int
        get() = ((variety + discovery + consistency + intensity + loyalty) / 5.0).roundToInt()

    fun axes(): List<Pair<String, Int>> = listOf(
        "Variety" to variety,
        "Discovery" to discovery,
        "Consistency" to consistency,
        "Intensity" to intensity,
        "Loyalty" to loyalty
    )
}

data class CategoryShare(
    val name: String,
    val percent: Float
)

data class CategoryComparisonRow(
    val name: String,
    val friendPercent: Float,
    val selfPercent: Float?
)

data class TasteOverlapSummary(
    val rating: String,
    val sharedCount: Int?,
    val compatScore: String?
)

data class RecapStatsInput(
    val totalPlays: Long,
    val totalArtists: Long,
    val totalTracks: Long,
    val daysActive: Long,
    val streakDays: Long,
    val newArtists: Long,
    val avgDailyPlays: Double
)

data class ArtistTags(
    val genres: List<String>,
    val country: String?
)

data class FriendTagProfile(
    val genres: List<CategoryShare> = emptyList(),
    val languages: List<CategoryShare> = emptyList(),
    val countries: List<CategoryShare> = emptyList(),
    val enrichedFromMusicBrainz: Boolean = false
)

/**
 * Computes the five 0..100 radar dimensions from a Resonance wrapped recap payload.
 * Empty recaps produce 0 across all axes.
 */
fun computeRadarMetrics(recap: JSONObject?, period: String): RadarMetrics {
    if (recap == null) return RadarMetrics(0, 0, 0, 0, 0)
    val avg = recap.optDouble("avg_daily_plays", 0.0)
        .let { if (it.isNaN()) 0.0 else it.coerceAtLeast(0.0) }
    return computeRadarMetrics(
        input = RecapStatsInput(
            totalPlays = recap.optLong("total_plays", 0L),
            totalArtists = recap.optLong("total_artists", 0L),
            totalTracks = recap.optLong("total_tracks", 0L),
            daysActive = recap.optLong("days_active", 0L),
            streakDays = recap.optLong("streak_days", 0L),
            newArtists = recap.optLong("new_artists", 0L),
            avgDailyPlays = avg
        ),
        period = period
    )
}

fun computeRadarMetrics(input: RecapStatsInput, period: String): RadarMetrics {
    val plays = input.totalPlays.coerceAtLeast(0L)
    val artists = input.totalArtists.coerceAtLeast(0L)
    val tracks = input.totalTracks.coerceAtLeast(0L)
    val daysActive = input.daysActive.coerceAtLeast(0L)
    val streakDays = input.streakDays.coerceAtLeast(0L)
    val newArtists = input.newArtists.coerceAtLeast(0L)
    val avgDaily = if (input.avgDailyPlays.isNaN()) 0.0 else input.avgDailyPlays.coerceAtLeast(0.0)

    if (plays == 0L && daysActive == 0L) {
        return RadarMetrics(0, 0, 0, 0, 0)
    }

    val variety = if (plays == 0L || artists == 0L) {
        0
    } else {
        val ratio = ((artists.toDouble() / plays.toDouble()) / 0.65).coerceIn(0.0, 1.0)
        val breadthTarget = when (period) {
            "week" -> 20.0
            "month" -> 50.0
            "year" -> 150.0
            else -> 250.0
        }
        val breadth = (artists.toDouble() / breadthTarget).coerceIn(0.0, 1.0)
        ((0.55 * ratio + 0.45 * breadth) * 100.0).roundToInt().coerceIn(0, 100)
    }

    val discovery = if (artists == 0L) {
        0
    } else {
        val share = (newArtists.toDouble() / artists.toDouble()).coerceIn(0.0, 1.0)
        val targetNew = when (period) {
            "week" -> 8.0
            "month" -> 20.0
            "year" -> 60.0
            else -> 100.0
        }
        val volume = (newArtists.toDouble() / targetNew).coerceIn(0.0, 1.0)
        ((0.65 * share + 0.35 * volume) * 100.0).roundToInt().coerceIn(0, 100)
    }

    val windowDays = when (period) {
        "week" -> 7.0
        "month" -> 30.0
        "year" -> 365.0
        else -> maxOf(daysActive.toDouble(), 90.0)
    }
    val activeRatio = (daysActive.toDouble() / windowDays).coerceIn(0.0, 1.0)
    val streakTarget = when (period) {
        "week" -> 7.0
        "month" -> 21.0
        "year" -> 60.0
        else -> 90.0
    }
    val streakRatio = (streakDays.toDouble() / streakTarget).coerceIn(0.0, 1.0)
    val consistency = ((0.65 * activeRatio + 0.35 * streakRatio) * 100.0).roundToInt().coerceIn(0, 100)

    val effectiveAvg = if (avgDaily > 0.0) avgDaily else if (daysActive > 0L) plays.toDouble() / daysActive else 0.0
    val intensity = if (effectiveAvg <= 0.0) {
        0
    } else {
        ((effectiveAvg / (effectiveAvg + 15.0)) * 115.0).roundToInt().coerceIn(0, 100)
    }

    val loyalty = if (plays == 0L || tracks == 0L) {
        0
    } else {
        val repeatFraction = (1.0 - (tracks.toDouble() / plays.toDouble())).coerceIn(0.0, 1.0)
        ((repeatFraction / 0.75) * 100.0).roundToInt().coerceIn(0, 100)
    }

    return RadarMetrics(
        variety = variety,
        discovery = discovery,
        consistency = consistency,
        intensity = intensity,
        loyalty = loyalty
    )
}

/**
 * Parses server-provided category breakdowns (genres, languages, countries) when present
 * on the wrapped payload, normalizing raw counts into 0..100 shares.
 */
fun parseServerCategoryShares(
    recap: JSONObject?,
    view: FriendStatsView,
    limit: Int = 5
): List<CategoryShare> {
    if (recap == null) return emptyList()
    val candidateKeys = when (view) {
        FriendStatsView.GENRE -> listOf("top_genres", "genres", "genre_breakdown")
        FriendStatsView.LANGUAGE -> listOf("top_languages", "languages", "language_breakdown")
        FriendStatsView.COUNTRY -> listOf("top_countries", "countries", "country_breakdown")
        FriendStatsView.OVERALL -> return emptyList()
    }
    val array = candidateKeys.firstNotNullOfOrNull { key ->
        recap.optJSONArray(key)?.takeIf { it.length() > 0 }
    } ?: return emptyList()

    val rawItems = mutableListOf<Pair<String, Double>>()
    for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val label = sequenceOf("name", "genre", "language", "country", "label", "title")
            .map { obj.optString(it).trim() }
            .firstOrNull { it.isNotBlank() && it != "null" }
            ?: continue
        val weight = when {
            obj.has("percent") -> obj.optDouble("percent", 0.0)
            obj.has("percentage") -> obj.optDouble("percentage", 0.0)
            obj.has("share") -> obj.optDouble("share", 0.0).let { if (it <= 1.0) it * 100.0 else it }
            obj.has("plays") -> obj.optDouble("plays", 0.0)
            obj.has("count") -> obj.optDouble("count", 0.0)
            else -> 0.0
        }.let { if (it.isNaN() || it <= 0.0) 0.0 else it }
        if (weight > 0.0) rawItems += label to weight
    }
    return normalizeCategoryShares(rawItems, limit)
}

internal fun normalizeCategoryShares(
    weightedItems: List<Pair<String, Double>>,
    limit: Int = 5
): List<CategoryShare> {
    if (weightedItems.isEmpty()) return emptyList()
    val merged = linkedMapOf<String, Pair<String, Double>>()
    for ((rawLabel, weight) in weightedItems) {
        if (weight <= 0.0) continue
        val clean = rawLabel.trim()
        if (clean.isBlank()) continue
        val key = clean.lowercase(Locale.ROOT)
        val existing = merged[key]
        if (existing == null) {
            merged[key] = clean to weight
        } else {
            merged[key] = existing.first to (existing.second + weight)
        }
    }
    val total = merged.values.sumOf { it.second }
    if (total <= 0.0) return emptyList()
    return merged.values
        .sortedByDescending { it.second }
        .take(limit)
        .map { (label, weight) ->
            CategoryShare(
                name = label,
                percent = ((weight / total) * 100.0).toFloat().coerceIn(0f, 100f)
            )
        }
}

/**
 * Aligns friend and user category shares onto the same top-N combined axes so horizontal
 * comparison bars can be read side-by-side.
 */
fun mergeComparisonCategories(
    friend: List<CategoryShare>,
    self: List<CategoryShare>?,
    limit: Int = 5
): List<CategoryComparisonRow> {
    if (self == null) {
        return friend.take(limit).map { CategoryComparisonRow(it.name, it.percent, null) }
    }
    val friendByKey = friend.associateBy { it.name.lowercase(Locale.ROOT) }
    val selfByKey = self.associateBy { it.name.lowercase(Locale.ROOT) }
    val allKeys = (friendByKey.keys + selfByKey.keys).distinct()
    return allKeys
        .map { key ->
            val f = friendByKey[key]
            val s = selfByKey[key]
            val label = f?.name ?: s?.name ?: key
            val sortScore = (f?.percent ?: 0f) + (s?.percent ?: 0f)
            Triple(
                sortScore,
                f?.percent ?: 0f,
                CategoryComparisonRow(
                    name = label,
                    friendPercent = f?.percent ?: 0f,
                    selfPercent = s?.percent ?: 0f
                )
            )
        }
        .sortedWith(compareByDescending<Triple<Float, Float, CategoryComparisonRow>> { it.first }.thenByDescending { it.second })
        .take(limit)
        .map { it.third }
}

/**
 * Extracts compact Taste Overlap card metadata (rating, shared count, and primary compat score)
 * from the Resonance compare API JSON.
 */
fun parseTasteOverlapSummary(comparison: JSONObject?): TasteOverlapSummary? {
    if (comparison == null) return null

    var rating: String? = null
    var sharedCount: Int? = null
    var compatScore: String? = null

    fun visit(obj: JSONObject, depth: Int) {
        if (depth > 3) return
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val normalized = key.lowercase(Locale.ROOT)
            val value = obj.opt(key)
            when (value) {
                is JSONObject -> visit(value, depth + 1)
                is Number -> {
                    when {
                        sharedCount == null && (normalized == "shared_count" || normalized == "shared_artists_count") ->
                            sharedCount = value.toInt()
                        compatScore == null && (
                            normalized == "compat" ||
                                normalized == "compatibility" ||
                                normalized == "score" ||
                                normalized == "compat_score"
                            ) -> {
                            val d = value.toDouble()
                            compatScore = if (d % 1.0 == 0.0) d.toInt().toString() else String.format(Locale.US, "%.1f", d)
                        }
                    }
                }
                is String -> {
                    val clean = value.trim().takeIf { it.isNotBlank() && it != "null" }
                    if (clean != null) {
                        when {
                            rating == null && normalized.contains("rating") -> rating = clean
                            compatScore == null && (normalized == "compat" || normalized == "compatibility" || normalized == "score") ->
                                compatScore = clean
                        }
                    }
                }
                is JSONArray -> {
                    if (sharedCount == null && normalized.contains("artist") && (normalized.contains("shared") || normalized.contains("common"))) {
                        sharedCount = value.length()
                    }
                }
            }
        }
    }

    visit(comparison, 0)
    if (rating == null && sharedCount == null && compatScore == null) return null
    val resolvedRating = rating ?: when {
        (sharedCount ?: 0) >= 50 -> "Very High"
        (sharedCount ?: 0) >= 20 -> "High"
        (sharedCount ?: 0) >= 5 -> "Moderate"
        else -> "Low"
    }
    return TasteOverlapSummary(
        rating = resolvedRating,
        sharedCount = sharedCount,
        compatScore = compatScore
    )
}

internal fun extractTopArtistWeights(recap: JSONObject?, maxArtists: Int = 5): List<Pair<String, Double>> {
    if (recap == null) return emptyList()
    val rows = recap.optJSONArray("top_artists") ?: return emptyList()
    val result = mutableListOf<Pair<String, Double>>()
    for (i in 0 until minOf(maxArtists, rows.length())) {
        val raw = rows.opt(i)
        when (raw) {
            is JSONObject -> {
                val name = sequenceOf("artist", "artist_name", "name", "title")
                    .map { raw.optString(it).trim() }
                    .firstOrNull { it.isNotBlank() && it != "null" }
                    ?: continue
                val plays = raw.optDouble("plays", 0.0).let {
                    if (it.isNaN() || it <= 0.0) (maxArtists - i).toDouble() else it
                }
                result += name to plays
            }
            is String -> {
                val name = raw.trim()
                if (name.isNotBlank()) result += name to (maxArtists - i).toDouble()
            }
        }
    }
    return result
}

internal fun aggregateArtistTagProfiles(
    artistWeights: List<Pair<String, Double>>,
    metadataByArtist: Map<String, ArtistTags>
): FriendTagProfile {
    val genreWeights = mutableListOf<Pair<String, Double>>()
    val countryWeights = mutableListOf<Pair<String, Double>>()

    for ((artist, weight) in artistWeights) {
        val meta = metadataByArtist[artist.lowercase(Locale.ROOT)] ?: continue
        val topGenres = meta.genres.map { it.trim() }.filter { it.isNotBlank() }.take(3)
        if (topGenres.isNotEmpty()) {
            val perGenreWeight = weight / topGenres.size
            topGenres.forEach { tag -> genreWeights += tag to perGenreWeight }
        }
        val country = meta.country?.trim()?.takeIf { it.isNotBlank() && it != "null" }
        if (country != null) {
            countryWeights += country to weight
        }
    }

    return FriendTagProfile(
        genres = normalizeCategoryShares(genreWeights, limit = 5),
        languages = emptyList(),
        countries = normalizeCategoryShares(countryWeights, limit = 5),
        enrichedFromMusicBrainz = metadataByArtist.isNotEmpty()
    )
}

private fun JSONObject.toArtistTags(): ArtistTags {
    val arr = optJSONArray("genres")
    val genres = if (arr == null) {
        emptyList()
    } else {
        (0 until arr.length()).mapNotNull { i ->
            arr.optString(i).trim().takeIf { it.isNotBlank() && it != "null" }
        }
    }
    val country = optString("country").trim().takeIf { it.isNotBlank() && it != "null" }
    return ArtistTags(genres = genres, country = country)
}

/**
 * Lazily resolves artist genre and country tags from MusicBrainz when the server wrapped
 * response does not include genre/language/country arrays, respecting MusicBrainz's ~1 req/s
 * etiquette and caching results in SecureStore.
 */
object FriendTagEnricher {
    private val rateMutex = Mutex()
    private var lastRequestAtMs = 0L

    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun resolveTagProfile(
        recap: JSONObject?,
        store: SecureStore
    ): FriendTagProfile {
        val serverGenres = parseServerCategoryShares(recap, FriendStatsView.GENRE)
        val serverLanguages = parseServerCategoryShares(recap, FriendStatsView.LANGUAGE)
        val serverCountries = parseServerCategoryShares(recap, FriendStatsView.COUNTRY)
        if (serverGenres.isNotEmpty() || serverCountries.isNotEmpty()) {
            return FriendTagProfile(
                genres = serverGenres,
                languages = serverLanguages,
                countries = serverCountries,
                enrichedFromMusicBrainz = false
            )
        }

        val topArtists = extractTopArtistWeights(recap, maxArtists = 5)
        if (topArtists.isEmpty()) {
            return FriendTagProfile(languages = serverLanguages)
        }

        val resolvedMeta = linkedMapOf<String, ArtistTags>()
        val newCacheEntries = linkedMapOf<String, JSONObject>()

        for ((artist, _) in topArtists) {
            val key = artist.lowercase(Locale.ROOT)
            val cached = store.cachedArtistTags(key)
            if (cached != null) {
                resolvedMeta[key] = cached.toArtistTags()
                continue
            }
            val fetched = fetchMusicBrainzArtistMeta(artist)
            if (fetched != null) {
                resolvedMeta[key] = fetched.toArtistTags()
                newCacheEntries[key] = fetched
            }
        }

        if (newCacheEntries.isNotEmpty()) {
            store.saveArtistTags(newCacheEntries)
        }

        val aggregated = aggregateArtistTagProfiles(topArtists, resolvedMeta)
        return aggregated.copy(languages = serverLanguages)
    }

    private suspend fun fetchMusicBrainzArtistMeta(artist: String): JSONObject? {
        rateMutex.withLock {
            val elapsed = System.currentTimeMillis() - lastRequestAtMs
            if (elapsed < 1_100L) {
                delay(1_100L - elapsed)
            }
            lastRequestAtMs = System.currentTimeMillis()
        }

        val encoded = URLEncoder.encode("artist:\"$artist\"", Charsets.UTF_8.name())
        val url = "https://musicbrainz.org/ws/2/artist?query=$encoded&fmt=json&limit=1"
        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "ResonanceAndroid/${BuildConfig.VERSION_NAME} (https://resonance.env.pm)"
            )
            .header("Accept", "application/json")
            .get()
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string().orEmpty()
                val artists = JSONObject(body).optJSONArray("artists") ?: return@use null
                val hit = artists.optJSONObject(0) ?: return@use null
                val tags = hit.optJSONArray("tags")
                val cleanGenres = JSONArray()
                if (tags != null) {
                    val ranked = (0 until tags.length())
                        .mapNotNull { tags.optJSONObject(it) }
                        .mapNotNull { tag ->
                            val name = tag.optString("name").trim()
                            val count = tag.optInt("count", 0)
                            if (name.isBlank() || count < 0 || isNonGenreMetaTag(name)) null
                            else name to count
                        }
                        .sortedByDescending { it.second }
                        .take(3)
                    ranked.forEach { (name, _) ->
                        cleanGenres.put(formatTagLabel(name))
                    }
                }
                val areaName = hit.optJSONObject("area")?.optString("name")
                    ?.takeIf { it.isNotBlank() && it != "null" }
                    ?: hit.optString("country").takeIf { it.isNotBlank() && it != "null" }
                        ?.let { code ->
                            Locale("", code).getDisplayCountry(Locale.ENGLISH).ifBlank { code }
                        }
                JSONObject()
                    .put("genres", cleanGenres)
                    .put("country", areaName ?: "")
            }
        }.getOrNull()
    }

    private fun formatTagLabel(tag: String): String =
        tag.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
            }

    private fun isNonGenreMetaTag(tag: String): Boolean {
        val lower = tag.lowercase(Locale.ROOT)
        return lower in setOf(
            "seen live", "favorites", "favourite", "awesome", "love",
            "under 2000 listeners", "spotify", "fixme"
        )
    }
}
