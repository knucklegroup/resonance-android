package app.resonance.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendProfileModelsTest {
    @Test
    fun emptyRecapProducesZeroRadarMetrics() {
        val metrics = computeRadarMetrics(
            RecapStatsInput(
                totalPlays = 0L,
                totalArtists = 0L,
                totalTracks = 0L,
                daysActive = 0L,
                streakDays = 0L,
                newArtists = 0L,
                avgDailyPlays = 0.0
            ),
            period = "month"
        )
        assertEquals(RadarMetrics(0, 0, 0, 0, 0), metrics)
        assertEquals(0, metrics.overallScore)
    }

    @Test
    fun radarScoresReflectListeningDimensionsAndStayBounded() {
        val activeDiverse = computeRadarMetrics(
            RecapStatsInput(
                totalPlays = 600L,
                totalArtists = 90L,
                totalTracks = 180L,
                daysActive = 26L,
                streakDays = 14L,
                newArtists = 30L,
                avgDailyPlays = 20.0
            ),
            period = "month"
        )
        val narrow = computeRadarMetrics(
            RecapStatsInput(
                totalPlays = 40L,
                totalArtists = 3L,
                totalTracks = 38L,
                daysActive = 3L,
                streakDays = 1L,
                newArtists = 0L,
                avgDailyPlays = 1.3
            ),
            period = "month"
        )

        activeDiverse.axes().forEach { (name, score) ->
            assertTrue("$name out of range: $score", score in 0..100)
        }
        assertTrue(activeDiverse.consistency > narrow.consistency)
        assertTrue(activeDiverse.discovery > narrow.discovery)
        assertTrue(activeDiverse.intensity > narrow.intensity)
        assertTrue(activeDiverse.loyalty > narrow.loyalty)
        assertTrue(activeDiverse.overallScore in 0..100)
    }

    @Test
    fun normalizeCategorySharesMergesCaseInsensitivelyAndCapsAtLimit() {
        val shares = normalizeCategoryShares(
            listOf(
                "Electronic" to 30.0,
                "electronic" to 20.0,
                "Indie Rock" to 25.0,
                "Synthpop" to 10.0,
                "Ambient" to 8.0,
                "Jazz" to 4.0,
                "Folk" to 3.0
            ),
            limit = 5
        )
        assertEquals(5, shares.size)
        assertEquals("Electronic", shares[0].name)
        assertEquals(50f, shares[0].percent, 0.01f)
        assertEquals("Indie Rock", shares[1].name)
        assertEquals(25f, shares[1].percent, 0.01f)
    }

    @Test
    fun mergeComparisonCategoriesCombinesAxesAcrossFriendAndUser() {
        val friend = listOf(
            CategoryShare("Indie", 50f),
            CategoryShare("Electronic", 30f),
            CategoryShare("Jazz", 20f)
        )
        val self = listOf(
            CategoryShare("Electronic", 60f),
            CategoryShare("Ambient", 25f),
            CategoryShare("Indie", 15f)
        )
        val merged = mergeComparisonCategories(friend, self, limit = 5)
        assertEquals(4, merged.size)
        assertEquals("Electronic", merged[0].name)
        assertEquals(30f, merged[0].friendPercent, 0.01f)
        assertEquals(60f, merged[0].selfPercent ?: -1f, 0.01f)

        val jazz = merged.first { it.name == "Jazz" }
        assertEquals(20f, jazz.friendPercent, 0.01f)
        assertEquals(0f, jazz.selfPercent ?: -1f, 0.01f)

        val friendOnly = mergeComparisonCategories(friend, null, limit = 5)
        assertNull(friendOnly[0].selfPercent)
    }

    @Test
    fun aggregateArtistTagProfilesWeightsGenresAndCountries() {
        val profile = aggregateArtistTagProfiles(
            artistWeights = listOf(
                "Arijit Singh" to 60.0,
                "Daft Punk" to 40.0
            ),
            metadataByArtist = mapOf(
                "arijit singh" to ArtistTags(listOf("Bollywood", "Filmi"), "India"),
                "daft punk" to ArtistTags(listOf("Electronic", "French House"), "France")
            )
        )

        assertTrue(profile.enrichedFromMusicBrainz)
        assertEquals(4, profile.genres.size)
        assertEquals(2, profile.countries.size)
        assertEquals("India", profile.countries[0].name)
        assertEquals(60f, profile.countries[0].percent, 0.01f)
        assertEquals("France", profile.countries[1].name)
        assertEquals(40f, profile.countries[1].percent, 0.01f)
    }
}
