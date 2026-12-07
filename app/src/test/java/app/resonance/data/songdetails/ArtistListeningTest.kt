package app.resonance.data.songdetails

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistListeningTest {

    private fun listen(title: String, artist: String, album: String? = null, at: String? = null) =
        ArtistListenRecord(title = title, artist = artist, album = album, listenedAt = at)

    @Test
    fun countsPlaysPerTrackAndKeepsTheNewestTimestamp() {
        val stats = ArtistListening.summarize(
            listens = listOf(
                listen("Lahore", "Guru Randhawa", at = "2026-12-01T10:00:00Z"),
                listen("Lahore", "Guru Randhawa", at = "2026-12-05T21:14:00Z"),
                listen("High Rated Gabru", "Guru Randhawa", at = "2026-12-03T09:00:00Z")
            ),
            artistName = "Guru Randhawa"
        )

        assertEquals(2, stats.size)
        assertEquals("Lahore", stats.first().title)
        assertEquals(2, stats.first().plays)
        assertEquals("2026-12-05T21:14:00Z", stats.first().lastListenedAt)
        assertEquals(1, stats.last().plays)
    }

    @Test
    fun matchesCombinedCreditsInEitherDirection() {
        val listens = listOf(
            listen("Chaiyya Chaiyya", "Sukhwinder Singh, Sapna Awasthi"),
            listen("Chaiyya Chaiyya", "Sukhwinder Singh"),
            listen("Unrelated", "Someone Else")
        )

        val stats = ArtistListening.summarize(listens, "Sukhwinder Singh")

        assertEquals(1, stats.size)
        assertEquals("Chaiyya Chaiyya", stats.first().title)
        assertEquals(2, stats.first().plays)
    }

    @Test
    fun ignoresOtherArtistsAndBlankTitles() {
        val stats = ArtistListening.summarize(
            listens = listOf(
                listen("Song A", "Other Artist"),
                listen("   ", "Guru Randhawa"),
                listen("Song B", "")
            ),
            artistName = "Guru Randhawa"
        )

        assertTrue(stats.isEmpty())
    }

    @Test
    fun respectsTheLimitAndOrdersByPlayCount() {
        val listens = buildList {
            repeat(3) { add(listen("Most Played", "Guru Randhawa")) }
            repeat(2) { add(listen("Second", "Guru Randhawa")) }
            add(listen("Third", "Guru Randhawa"))
            add(listen("Fourth", "Guru Randhawa"))
        }

        val stats = ArtistListening.summarize(listens, "Guru Randhawa", limit = 3)

        assertEquals(3, stats.size)
        assertEquals(
            listOf("Most Played", "Second", "Third"),
            stats.map { it.title }
        )
    }

    @Test
    fun blankArtistNameReturnsNothing() {
        val stats = ArtistListening.summarize(listOf(listen("Song", "Artist")), "  ")
        assertTrue(stats.isEmpty())
    }
}
