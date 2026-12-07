package app.resonance.data.songdetails

/**
 * Splits a credit line into the individual artists it names, e.g.
 * "Sukhwinder Singh, Sapna Awasthi" or "A feat. B" -> ["Sukhwinder Singh", "Sapna Awasthi"].
 * The same rules apply everywhere a credit is matched or listed so the app never disagrees
 * with itself about who an artist is.
 */
internal object ArtistCredits {
    private val separator = Regex(
        "\\s*(?:,|&|;|/|\\b(?:feat(?:uring)?|ft)\\.?|\\bwith\\b|\\s+x\\s+)\\s*",
        RegexOption.IGNORE_CASE
    )

    fun split(raw: String): List<String> = raw.split(separator)
        .map { it.trim() }
        .filter { it.isNotBlank() && it != "null" }
        .distinct()

    /** Individual artists, falling back to the raw credit when nothing can be split off. */
    fun names(raw: String): List<String> = split(raw).ifEmpty {
        listOf(raw.trim()).filter { it.isNotBlank() }
    }
}
