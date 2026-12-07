package app.resonance.data.songdetails

data class ArtistListenRecord(
    val title: String,
    val artist: String,
    val album: String? = null,
    val listenedAt: String? = null
)

data class ArtistListenStat(
    val title: String,
    val album: String? = null,
    val plays: Int = 0,
    val lastListenedAt: String? = null
)

/**
 * Aggregates the listener's own cached scrobbles for one artist. Purely local: it never leaves
 * the device and works offline, which matters for artists the public catalogues barely cover.
 */
object ArtistListening {
    fun summarize(
        listens: List<ArtistListenRecord>,
        artistName: String,
        limit: Int = 5
    ): List<ArtistListenStat> {
        if (artistName.isBlank() || limit <= 0) return emptyList()
        val wanted = SongDetailsKeys.normalize(artistName)
        if (wanted.isBlank()) return emptyList()
        val wantedParts = splitCredits(artistName).map(SongDetailsKeys::normalize).filter { it.isNotBlank() }

        val grouped = linkedMapOf<String, MutableList<ArtistListenRecord>>()
        for (listen in listens) {
            if (!creditMatches(listen.artist, wanted, wantedParts)) continue
            val key = SongDetailsKeys.normalize(listen.title)
            if (key.isBlank()) continue
            grouped.getOrPut(key) { mutableListOf() }.add(listen)
        }

        return grouped.values.map { records ->
            val latest = records.mapNotNull { it.listenedAt?.takeIf(String::isNotBlank) }.maxOrNull()
            ArtistListenStat(
                title = records.first().title,
                album = records.asSequence().mapNotNull { it.album?.takeIf(String::isNotBlank) }.firstOrNull(),
                plays = records.size,
                lastListenedAt = latest
            )
        }.sortedByDescending { it.plays }
            .take(limit)
    }

    private fun creditMatches(credit: String, wanted: String, wantedParts: List<String>): Boolean {
        if (credit.isBlank()) return false
        val parts = splitCredits(credit).map(SongDetailsKeys::normalize)
            .filter { it.isNotBlank() }
        if (parts.isEmpty()) return false
        if (parts.any { it == wanted || it.contains(wanted) || wanted.contains(it) }) return true
        return wantedParts.any { wantedPart -> parts.any { it == wantedPart } }
    }

    private fun splitCredits(raw: String): List<String> = ArtistCredits.split(raw)
}
