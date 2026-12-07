package app.resonance.data.songdetails

import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class WikidataSearchCandidate(
    val id: String,
    val label: String,
    val description: String,
    val matchText: String = ""
)

/**
 * Pure matching, date/age formatting, and merging helpers for Wikidata + MusicBrainz artist facts.
 * Kept free of Android/JSON stubs so unit tests can exercise every branch on the JVM.
 */
internal object ArtistFactsSupport {

    private val fullDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
    private val bioRealNameRegex = Regex(
        "^([^,(]{2,60}?)\\s*,\\s*(?:also\\s+)?(?:popularly\\s+|better\\s+|widely\\s+)?known\\s+(?:professionally|mononymously|popularly|simply)?\\s*as\\b",
        RegexOption.IGNORE_CASE
    )

    fun looksLikeArtistDescription(description: String): Boolean {
        val desc = description.lowercase(Locale.ROOT)
        if (desc.isBlank()) return false
        if (desc.contains("discography") ||
            desc.contains("filmography") ||
            desc.contains("list of")
        ) {
            return false
        }
        return desc.contains("singer") ||
            desc.contains("musician") ||
            desc.contains("composer") ||
            desc.contains("band") ||
            desc.contains("duo") ||
            desc.contains("trio") ||
            desc.contains("rapper") ||
            desc.contains("songwriter") ||
            desc.contains("music") ||
            desc.contains("artist") ||
            desc.contains("vocalist") ||
            desc.contains("lyricist") ||
            desc.contains("disc jockey") ||
            desc.contains("record producer") ||
            desc.contains("playback") ||
            desc.contains("orchestra") ||
            desc.contains("ensemble") ||
            desc.contains("pianist") ||
            desc.contains("guitarist") ||
            desc.contains("violinist") ||
            desc.contains("drummer") ||
            Regex("\\bdj\\b").containsMatchIn(desc)
    }

    fun pickBestEntityId(name: String, candidates: List<WikidataSearchCandidate>): String? {
        val wanted = SongDetailsKeys.normalize(name)
        if (wanted.isBlank()) return null
        val wantedCompact = wanted.replace(" ", "")

        var loose: String? = null
        for (candidate in candidates) {
            val id = candidate.id.trim().takeIf { it.isNotBlank() } ?: continue
            if (!looksLikeArtistDescription(candidate.description)) continue

            val terms = listOf(candidate.label, candidate.matchText)
                .map(SongDetailsKeys::normalize)
                .filter { it.isNotBlank() }

            if (terms.any { it == wanted || it.replace(" ", "") == wantedCompact }) {
                return id
            }
            if (loose == null && terms.any { it.contains(wanted) || wanted.contains(it) }) {
                loose = id
            }
        }
        return loose
    }

    fun extractWikidataYear(time: String?): Int? {
        val clean = time?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val match = Regex("([+-]?\\d{4})-").find(clean) ?: return null
        return match.groupValues[1].toIntOrNull()?.takeIf { it in 1800..2100 }
    }

    /**
     * Parses a Wikidata timestamp (`+1983-03-15T00:00:00Z`) or MusicBrainz date (`1983-03-15`,
     * `1983-03`, `1983`) into an ISO string keeping as much precision as is valid.
     */
    fun normalizeIsoDate(raw: String?, precision: Int = 11): String? {
        val clean = raw?.trim()?.takeIf { it.isNotBlank() && it != "null" } ?: return null
        val match = Regex("^[+]?(\\d{4})(?:-(\\d{2})(?:-(\\d{2}))?)?").find(clean) ?: return null
        val year = match.groupValues[1].toIntOrNull()?.takeIf { it in 1800..2100 } ?: return null
        val month = match.groupValues[2].toIntOrNull()?.takeIf { it in 1..12 }
        val day = match.groupValues[3].toIntOrNull()?.takeIf { it in 1..31 }

        if (precision >= 11 && month != null && day != null) {
            val validDay = runCatching { LocalDate.of(year, month, day) }.isSuccess
            if (validDay) return "%04d-%02d-%02d".format(Locale.ROOT, year, month, day)
        }
        if (precision >= 10 && month != null) {
            return "%04d-%02d".format(Locale.ROOT, year, month)
        }
        return "%04d".format(Locale.ROOT, year)
    }

    fun pickDistinctRealName(candidate: String?, stageName: String): String? {
        val clean = candidate?.trim()?.takeIf { it.isNotBlank() && it != "null" } ?: return null
        val normCandidate = SongDetailsKeys.normalize(clean)
        val normStage = SongDetailsKeys.normalize(stageName)
        if (normCandidate.isBlank() || normCandidate == normStage) return null
        return clean
    }

    fun extractRealNameFromBio(bio: String?, stageName: String): String? {
        val cleanBio = bio?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val match = bioRealNameRegex.find(cleanBio) ?: return null
        return pickDistinctRealName(match.groupValues[1], stageName)
    }

    fun formatBirthDetail(
        birthDate: String?,
        deathDate: String?,
        today: LocalDate = LocalDate.now()
    ): String? {
        val formattedBirth = formatIsoDate(birthDate) ?: return null
        val birthLocal = parseFullIsoDate(birthDate)
        val deathLocal = parseFullIsoDate(deathDate)
        if (deathDate != null) return formattedBirth
        if (birthLocal != null && !birthLocal.isAfter(today)) {
            val age = Period.between(birthLocal, today).years
            if (age in 1..130) return "$formattedBirth (Age $age)"
        }
        return formattedBirth
    }

    fun formatDeathDetail(
        birthDate: String?,
        deathDate: String?
    ): String? {
        val formattedDeath = formatIsoDate(deathDate) ?: return null
        val birthLocal = parseFullIsoDate(birthDate)
        val deathLocal = parseFullIsoDate(deathDate)
        if (birthLocal != null && deathLocal != null && !deathLocal.isBefore(birthLocal)) {
            val age = Period.between(birthLocal, deathLocal).years
            if (age in 1..130) return "$formattedDeath (Age $age)"
        }
        return formattedDeath
    }

    private fun parseFullIsoDate(iso: String?): LocalDate? {
        val clean = iso?.trim() ?: return null
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(clean)) return null
        return runCatching { LocalDate.parse(clean) }.getOrNull()
    }

    private fun formatIsoDate(iso: String?): String? {
        val clean = iso?.trim()?.takeIf { it.isNotBlank() } ?: return null
        parseFullIsoDate(clean)?.let { return it.format(fullDateFormatter) }
        val ym = Regex("^(\\d{4})-(\\d{2})$").find(clean)
        if (ym != null) {
            val y = ym.groupValues[1].toIntOrNull() ?: return null
            val m = ym.groupValues[2].toIntOrNull()?.takeIf { it in 1..12 } ?: return null
            return LocalDate.of(y, m, 1).format(monthYearFormatter)
        }
        return Regex("^\\d{4}$").find(clean)?.value
    }

    private fun datePrecision(iso: String?): Int = when {
        iso.isNullOrBlank() -> 0
        Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(iso) -> 3
        Regex("^\\d{4}-\\d{2}$").matches(iso) -> 2
        Regex("^\\d{4}$").matches(iso) -> 1
        else -> 0
    }

    private fun pickMorePreciseDate(preferred: String?, fallback: String?): String? =
        if (datePrecision(preferred) >= datePrecision(fallback)) preferred ?: fallback else fallback

    fun merge(musicBrainz: ArtistFacts?, wikidata: ArtistFacts?): ArtistFacts {
        val bio = wikidata?.bio?.trim()?.takeIf { it.isNotBlank() }
            ?: musicBrainz?.bio?.trim()?.takeIf { it.isNotBlank() }

        val realName = wikidata?.realName?.trim()?.takeIf { it.isNotBlank() }
            ?: musicBrainz?.realName?.trim()?.takeIf { it.isNotBlank() }
        val hometown = wikidata?.hometown?.trim()?.takeIf { it.isNotBlank() }
            ?: musicBrainz?.hometown?.trim()?.takeIf { it.isNotBlank() }
        val knownAs = wikidata?.knownAs?.trim()?.takeIf { it.isNotBlank() }
            ?: musicBrainz?.knownAs?.trim()?.takeIf { it.isNotBlank() }

        val birthDate = pickMorePreciseDate(wikidata?.birthDate, musicBrainz?.birthDate)
        val deathDate = pickMorePreciseDate(wikidata?.deathDate, musicBrainz?.deathDate)

        val mbFacts = musicBrainz?.facts.orEmpty()
        val wdFacts = wikidata?.facts.orEmpty()
        // When structured birthDate is present, drop redundant "Born YYYY" / "Died YYYY" strings
        // while keeping "Formed YYYY" / "Disbanded YYYY" (for bands/duos) and fallback notes.
        val rawLifespan = (mbFacts.filter(::isLifespanFact) + wdFacts.filter(::isLifespanFact)).distinct()
        val filteredLifespan = if (birthDate != null) {
            rawLifespan.filterNot { it.startsWith("Born ") || it.startsWith("Died ") }
        } else {
            rawLifespan
        }
        val mbNotes = if (bio == null) mbFacts.filterNot(::isLifespanFact) else emptyList()
        val mergedFacts = (filteredLifespan + mbNotes).distinct()

        val mbGenres = musicBrainz?.genres.orEmpty()
        val wdGenres = wikidata?.genres.orEmpty()
        val mergedGenres = mbGenres.ifEmpty { wdGenres }

        return ArtistFacts(
            facts = mergedFacts,
            genres = mergedGenres,
            bio = bio,
            realName = realName,
            hometown = hometown,
            knownAs = knownAs,
            birthDate = birthDate,
            deathDate = deathDate
        )
    }

    private fun isLifespanFact(fact: String): Boolean =
        fact.startsWith("Born ") ||
            fact.startsWith("Formed ") ||
            fact.startsWith("Died ") ||
            fact.startsWith("Disbanded ")
}
