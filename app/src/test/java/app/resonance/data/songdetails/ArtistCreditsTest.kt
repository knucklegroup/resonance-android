package app.resonance.data.songdetails

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistCreditsTest {

    @Test
    fun splitsCommaAndAmpersandCredits() {
        assertEquals(
            listOf("Sukhwinder Singh", "Sapna Awasthi"),
            ArtistCredits.split("Sukhwinder Singh, Sapna Awasthi")
        )
        assertEquals(
            listOf("Guru Randhawa", "Arjun"),
            ArtistCredits.split("Guru Randhawa & Arjun")
        )
    }

    @Test
    fun splitsFeaturedArtists() {
        assertEquals(
            listOf("Tanishk Bagchi", "Guru Randhawa", "Heer"),
            ArtistCredits.split("Tanishk Bagchi feat. Guru Randhawa ft. Heer")
        )
        assertEquals(
            listOf("Guru Randhawa", "Dhvani Bhanushali"),
            ArtistCredits.split("Guru Randhawa featuring Dhvani Bhanushali")
        )
    }

    @Test
    fun splitsCollaborationXAndWith() {
        assertEquals(listOf("A", "B"), ArtistCredits.split("A x B"))
        assertEquals(listOf("A", "B"), ArtistCredits.split("A with B"))
    }

    @Test
    fun keepsOneArtistCreditsUntouched() {
        assertEquals(listOf("Sukhwinder Singh"), ArtistCredits.split("Sukhwinder Singh"))
    }

    @Test
    fun removesDuplicatesAndBlankFragmentsFromTheCredit() {
        assertEquals(
            listOf("Rehman", "Sukhwinder Singh"),
            ArtistCredits.split("Rehman, , Sukhwinder Singh, Rehman")
        )
    }

    @Test
    fun namesFallsBackToTheRawCreditWhenNothingCanBeSplit() {
        assertEquals(listOf("Asha  Bhosle"), ArtistCredits.names(" Asha  Bhosle "))
        assertEquals(emptyList<String>(), ArtistCredits.names("   "))
    }

    @Test
    fun releaseSeedStripsTheSingleSuffixSoSearchLinksStayUseful() {
        val seed = ArtistRelease(
            title = "Lahore - Single",
            coverUrl = "https://cdn.example/lahore.jpg",
            year = 2017,
            isSingle = true
        ).toSeed("Guru Randhawa")

        assertEquals("Lahore", seed.title)
        assertEquals("Guru Randhawa", seed.artist)
        assertEquals("Lahore", seed.album)
        assertEquals("https://cdn.example/lahore.jpg", seed.coverUrl)
        assertEquals(2017, seed.releaseYear)
    }

    @Test
    fun releaseSeedKeepsAlbumNamesWithoutASuffix() {
        val seed = ArtistRelease(title = "Tumhari Sulu (Original Motion Picture Soundtrack)")
            .toSeed("Guru Randhawa")

        assertEquals("Tumhari Sulu (Original Motion Picture Soundtrack)", seed.title)
    }
}
