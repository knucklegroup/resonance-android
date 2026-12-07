package app.resonance.data.songdetails

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ArtistFactsSupportTest {

    @Test
    fun normalizeTreatsUnicodeDashesLikeSpaces() {
        assertEquals("sachin jigar", SongDetailsKeys.normalize("Sachin–Jigar"))
        assertEquals("sachin jigar", SongDetailsKeys.normalize("Sachin-Jigar"))
        assertEquals("shankar ehsaan loy", SongDetailsKeys.normalize("Shankar–Ehsaan–Loy"))
    }

    @Test
    fun picksMusicalEntityOverHomonymsAndDiscographies() {
        val id = ArtistFactsSupport.pickBestEntityId(
            name = "Badshah",
            candidates = listOf(
                WikidataSearchCandidate("Q37050825", "Badshah", "family name"),
                WikidataSearchCandidate("Q21646130", "Badshah", "1954 film"),
                WikidataSearchCandidate("Q999", "Badshah discography", "Indian singer discography"),
                WikidataSearchCandidate("Q19609660", "Badshah", "Indian rapper and singer")
            )
        )
        assertEquals("Q19609660", id)
    }

    @Test
    fun picksEntityByAliasAndNormalizedUnicodeDash() {
        val id = ArtistFactsSupport.pickBestEntityId(
            name = "Shankar Ehsaan Loy",
            candidates = listOf(
                WikidataSearchCandidate("Q7488736", "Shankar–Ehsaan–Loy discography", "Wikimedia band discography"),
                WikidataSearchCandidate(
                    id = "Q2531621",
                    label = "Shankar–Ehsaan–Loy",
                    description = "Indian musical trio",
                    matchText = "Shankar-Ehsaan-Loy"
                )
            )
        )
        assertEquals("Q2531621", id)
    }

    @Test
    fun fallsBackToLooseMatchWhenFullNameDiffers() {
        val id = ArtistFactsSupport.pickBestEntityId(
            name = "Pritam",
            candidates = listOf(
                WikidataSearchCandidate("Q3633978", "Pritam Chakraborty", "Indian music director and composer"),
                WikidataSearchCandidate("Q124838788", "Pritam", "family name")
            )
        )
        assertEquals("Q3633978", id)
    }

    @Test
    fun rejectsDiscographyAndNonMusicalDescriptions() {
        assertFalse(ArtistFactsSupport.looksLikeArtistDescription("discography of Indian singer Sonu Nigam"))
        assertFalse(ArtistFactsSupport.looksLikeArtistDescription("Indian politician"))
        assertTrue(ArtistFactsSupport.looksLikeArtistDescription("Indian playback singer"))
        assertTrue(ArtistFactsSupport.looksLikeArtistDescription("Indian DJ and record producer"))
    }

    @Test
    fun extractsWikidataYearFromTimestamp() {
        assertEquals(1985, ArtistFactsSupport.extractWikidataYear("+1985-11-19T00:00:00Z"))
        assertEquals(1997, ArtistFactsSupport.extractWikidataYear("+1997-00-00T00:00:00Z"))
        assertNull(ArtistFactsSupport.extractWikidataYear("+0000-00-00T00:00:00Z"))
        assertNull(ArtistFactsSupport.extractWikidataYear(""))
    }

    @Test
    fun mergeUsesWikidataWhenMusicBrainzMissingOrLacksStartYear() {
        val onlyWd = ArtistFactsSupport.merge(
            musicBrainz = ArtistFacts(),
            wikidata = ArtistFacts(
                facts = listOf("Born 1985"),
                genres = listOf("Hip-hop"),
                bio = "Aditya Prateek Singh, known professionally as Badshah, is an Indian rapper."
            )
        )
        assertEquals(listOf("Born 1985"), onlyWd.facts)
        assertEquals(listOf("Hip-hop"), onlyWd.genres)
        assertEquals("Aditya Prateek Singh, known professionally as Badshah, is an Indian rapper.", onlyWd.bio)

        val partialMb = ArtistFactsSupport.merge(
            musicBrainz = ArtistFacts(facts = listOf("Indian rapper"), genres = emptyList()),
            wikidata = ArtistFacts(facts = listOf("Born 1985"), genres = listOf("Hip-hop"))
        )
        assertEquals(listOf("Born 1985", "Indian rapper"), partialMb.facts)
        assertEquals(listOf("Hip-hop"), partialMb.genres)

        val withBioAndMbNote = ArtistFactsSupport.merge(
            musicBrainz = ArtistFacts(facts = listOf("Born 1971", "Music director and composer"), genres = emptyList()),
            wikidata = ArtistFacts(facts = listOf("Born 1971"), bio = "Pritam Chakraborty is an Indian composer.")
        )
        assertEquals(listOf("Born 1971"), withBioAndMbNote.facts)
        assertEquals("Pritam Chakraborty is an Indian composer.", withBioAndMbNote.bio)

        val completeMb = ArtistFactsSupport.merge(
            musicBrainz = ArtistFacts(facts = listOf("Born 1973"), genres = listOf("Pop Rock")),
            wikidata = ArtistFacts(facts = listOf("Born 1973"), genres = listOf("Dance-pop"))
        )
        assertEquals(listOf("Born 1973"), completeMb.facts)
        assertEquals(listOf("Pop Rock"), completeMb.genres)
    }

    @Test
    fun normalizesIsoDatesAndFormatsBirthAndDeathAges() {
        assertEquals("1983-03-15", ArtistFactsSupport.normalizeIsoDate("+1983-03-15T00:00:00Z", 11))
        assertEquals("1983-03", ArtistFactsSupport.normalizeIsoDate("+1983-03-00T00:00:00Z", 10))
        assertEquals("1997", ArtistFactsSupport.normalizeIsoDate("+1997-00-00T00:00:00Z", 9))

        val today = LocalDate.of(2026, 12, 7)
        assertEquals(
            "15 Mar 1983 (Age 43)",
            ArtistFactsSupport.formatBirthDetail("1983-03-15", null, today)
        )
        assertEquals(
            "23 Aug 1968",
            ArtistFactsSupport.formatBirthDetail("1968-08-23", "2022-05-31", today)
        )
        assertEquals(
            "31 May 2022 (Age 53)",
            ArtistFactsSupport.formatDeathDetail("1968-08-23", "2022-05-31")
        )
    }

    @Test
    fun extractsDistinctRealNameFromBioOrClaims() {
        assertEquals(
            "Hirdesh Singh",
            ArtistFactsSupport.extractRealNameFromBio(
                "Hirdesh Singh, known professionally as Yo Yo Honey Singh, is an Indian singer.",
                "Yo Yo Honey Singh"
            )
        )
        assertNull(
            ArtistFactsSupport.pickDistinctRealName("Himesh Reshammiya", "Himesh Reshammiya")
        )
        assertEquals(
            "Pritam Chakraborty",
            ArtistFactsSupport.pickDistinctRealName("Pritam Chakraborty", "Pritam")
        )
    }

    @Test
    fun mergePrefersPreciseBirthDateAndCombinesRealNameAndHometown() {
        val merged = ArtistFactsSupport.merge(
            musicBrainz = ArtistFacts(
                facts = listOf("Born 1984"),
                birthDate = "1984",
                hometown = "India",
                knownAs = "Rapper"
            ),
            wikidata = ArtistFacts(
                facts = listOf("Born 1983"),
                realName = "Hirdesh Singh",
                hometown = "Delhi",
                knownAs = "Indian rapper and singer",
                birthDate = "1983-03-15",
                bio = "Hirdesh Singh is an Indian singer."
            )
        )
        assertEquals("Hirdesh Singh", merged.realName)
        assertEquals("Delhi", merged.hometown)
        assertEquals("Indian rapper and singer", merged.knownAs)
        assertEquals("1983-03-15", merged.birthDate)
        assertTrue(merged.facts.isEmpty())
    }
}
