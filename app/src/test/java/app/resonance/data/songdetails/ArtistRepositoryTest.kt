package app.resonance.data.songdetails

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistRepositoryTest {

    private class FakeArtistCache : ArtistCache {
        private val map = mutableMapOf<String, ArtistProfile>()
        var putCount = 0

        override fun get(key: String): ArtistProfile? = map[key]

        override fun put(key: String, profile: ArtistProfile) {
            putCount++
            map[key] = profile
        }
    }

    private class FakeGateway : SongMetadataGateway {
        var artistCalls = 0
        var topCalls = 0
        var albumCalls = 0
        var relatedCalls = 0
        var factsCalls = 0
        var itunesSongCalls = 0
        var itunesAlbumCalls = 0

        var artistResult: GatewayOutcome<DeezerArtistResult> = GatewayOutcome(notFound = true)
        var topResult: GatewayOutcome<List<ArtistTrack>> = GatewayOutcome(notFound = true)
        var albumsResult: GatewayOutcome<List<ArtistRelease>> = GatewayOutcome(notFound = true)
        var relatedResult: GatewayOutcome<List<RelatedArtist>> = GatewayOutcome(notFound = true)
        var factsResult: GatewayOutcome<ArtistFacts> = GatewayOutcome(notFound = true)
        var itunesSongsResult: GatewayOutcome<List<ArtistTrack>> = GatewayOutcome(notFound = true)
        var itunesAlbumsResult: GatewayOutcome<List<ArtistRelease>> = GatewayOutcome(notFound = true)

        override suspend fun fetchDeezer(
            isrc: String?,
            artist: String,
            track: String
        ): GatewayOutcome<DeezerTrackResult> = GatewayOutcome(notFound = true)

        override suspend fun fetchMusicBrainz(
            isrc: String?,
            artist: String,
            track: String
        ): GatewayOutcome<MusicBrainzResult> = GatewayOutcome(notFound = true)

        override suspend fun fetchOdesliLinks(trackUrl: String): GatewayOutcome<Map<StreamingService, String>> =
            GatewayOutcome(notFound = true)

        override suspend fun fetchDeezerArtist(name: String): GatewayOutcome<DeezerArtistResult> {
            artistCalls++
            return artistResult
        }

        override suspend fun fetchDeezerArtistTop(
            artistId: Long,
            limit: Int
        ): GatewayOutcome<List<ArtistTrack>> {
            topCalls++
            return topResult
        }

        override suspend fun fetchDeezerArtistAlbums(
            artistId: Long,
            limit: Int
        ): GatewayOutcome<List<ArtistRelease>> {
            albumCalls++
            return albumsResult
        }

        override suspend fun fetchDeezerRelatedArtists(
            artistId: Long,
            limit: Int
        ): GatewayOutcome<List<RelatedArtist>> {
            relatedCalls++
            return relatedResult
        }

        override suspend fun fetchArtistFacts(name: String): GatewayOutcome<ArtistFacts> {
            factsCalls++
            return factsResult
        }

        override suspend fun fetchItunesArtistSongs(
            artist: String,
            limit: Int
        ): GatewayOutcome<List<ArtistTrack>> {
            itunesSongCalls++
            return itunesSongsResult
        }

        override suspend fun fetchItunesArtistAlbums(
            artist: String,
            limit: Int
        ): GatewayOutcome<List<ArtistRelease>> {
            itunesAlbumCalls++
            return itunesAlbumsResult
        }
    }

    private fun completeGateway() = FakeGateway().apply {
        artistResult = GatewayOutcome(
            value = DeezerArtistResult(
                id = 42L,
                name = "Radiohead",
                imageUrl = "https://cdn.example/artist.jpg",
                fanCount = 8_500_000L,
                albumCount = 12
            )
        )
        topResult = GatewayOutcome(
            value = listOf(
                ArtistTrack(
                    title = "Creep",
                    album = "Pablo Honey",
                    coverUrl = "https://cdn.example/creep.jpg",
                    url = "https://www.deezer.com/track/1",
                    year = 1993
                )
            )
        )
        albumsResult = GatewayOutcome(
            value = listOf(
                ArtistRelease(
                    title = "A Moon Shaped Pool",
                    coverUrl = "https://cdn.example/amsp.jpg",
                    year = 2016,
                    url = "https://www.deezer.com/album/9"
                )
            )
        )
        relatedResult = GatewayOutcome(
            value = listOf(RelatedArtist(name = "Atoms for Peace", imageUrl = null))
        )
        factsResult = GatewayOutcome(
            value = ArtistFacts(
                facts = listOf("Group from United Kingdom", "Active since 1985"),
                genres = listOf("Alternative Rock"),
                bio = "Radiohead are an English rock band formed in Abingdon, Oxfordshire, in 1985.",
                hometown = "Abingdon-on-Thames"
            )
        )
    }

    @Test
    fun cacheHitSkipsEveryNetworkCall() = runBlocking {
        val cache = FakeArtistCache()
        cache.put(
            ArtistKeys.forName("Radiohead"),
            ArtistProfile(
                cacheKey = ArtistKeys.forName("Radiohead"),
                name = "Radiohead",
                imageUrl = "https://cdn.example/artist.jpg",
                topTracks = listOf(ArtistTrack(title = "Creep")),
                latestReleases = listOf(ArtistRelease(title = "Pablo Honey")),
                loadState = ArtistLoadState.COMPLETE,
                fetchedAtMs = 1_000L
            )
        )
        val gateway = completeGateway()
        val repo = ArtistRepository(
            cache = cache,
            gateway = gateway,
            isOnlineLookupEnabled = { true },
            nowMs = { 5_000L }
        )

        val emissions = repo.observeArtist("Radiohead").toList()

        assertEquals(1, emissions.size)
        assertEquals(ArtistLoadState.COMPLETE, emissions.first().loadState)
        assertEquals(0, gateway.artistCalls)
        assertEquals(0, gateway.topCalls)
        assertEquals(0, gateway.albumCalls)
        assertEquals(0, gateway.relatedCalls)
        assertEquals(0, gateway.factsCalls)
    }

    @Test
    fun coldLookupStreamsSectionsThenCachesAndSecondOpenIsOfflineFree() = runBlocking {
        val cache = FakeArtistCache()
        val gateway = completeGateway()
        val repo = ArtistRepository(
            cache = cache,
            gateway = gateway,
            isOnlineLookupEnabled = { true },
            nowMs = { 25_000L }
        )

        val emissions = repo.observeArtist("radiohead").toList()
        val final = emissions.last()

        assertEquals(ArtistLoadState.COMPLETE, final.loadState)
        assertEquals(42L, final.deezerId)
        assertEquals("https://cdn.example/artist.jpg", final.imageUrl)
        assertEquals("Creep", final.topTracks.single().title)
        assertEquals("A Moon Shaped Pool", final.latestReleases.single().title)
        assertEquals("Atoms for Peace", final.relatedArtists.single().name)
        assertTrue(final.facts.contains("Group from United Kingdom"))
        assertEquals(listOf("Alternative Rock"), final.genres)
        assertEquals("Abingdon-on-Thames", final.hometown)
        assertEquals(
            "Radiohead are an English rock band formed in Abingdon, Oxfordshire, in 1985.",
            final.bio
        )
        assertEquals(1, cache.putCount)

        val second = repo.observeArtist("Radiohead").toList()
        assertEquals(1, second.size)
        assertEquals(1, gateway.artistCalls)
        assertEquals(1, gateway.topCalls)
        assertEquals(1, gateway.albumCalls)
        assertEquals(1, gateway.relatedCalls)
        assertEquals(1, gateway.factsCalls)
        assertEquals(0, gateway.itunesSongCalls)
        assertEquals(0, gateway.itunesAlbumCalls)
    }

    @Test
    fun partialArtistStillRendersTracksWhenFactsAndReleasesFail() = runBlocking {
        val cache = FakeArtistCache()
        val gateway = FakeGateway().apply {
            artistResult = GatewayOutcome(
                value = DeezerArtistResult(id = 7L, name = "Sault", imageUrl = null, fanCount = 90_000L)
            )
            topResult = GatewayOutcome(value = listOf(ArtistTrack(title = "Wildfires")))
            albumsResult = GatewayOutcome(errorMessage = "HTTP 503")
            relatedResult = GatewayOutcome(notFound = true)
            factsResult = GatewayOutcome(offline = true)
        }
        val repo = ArtistRepository(
            cache = cache,
            gateway = gateway,
            isOnlineLookupEnabled = { true },
            nowMs = { 10_000L }
        )

        val final = repo.observeArtist("Sault").toList().last()

        assertEquals(ArtistLoadState.PARTIAL, final.loadState)
        assertEquals("Wildfires", final.topTracks.single().title)
        assertTrue(final.latestReleases.isEmpty())
        assertEquals(1, cache.putCount)
    }

    @Test
    fun offlineLookupCachesNothing() = runBlocking {
        val cache = FakeArtistCache()
        val gateway = FakeGateway().apply {
            artistResult = GatewayOutcome(offline = true, errorMessage = "No network")
            factsResult = GatewayOutcome(offline = true, errorMessage = "No network")
        }
        val repo = ArtistRepository(
            cache = cache,
            gateway = gateway,
            isOnlineLookupEnabled = { true },
            nowMs = { 10_000L }
        )

        val final = repo.observeArtist("Nobody").toList().last()

        assertEquals(ArtistLoadState.OFFLINE, final.loadState)
        assertEquals(0, cache.putCount)
    }

    @Test
    fun onlineToggleOffSkipsExternalCalls() = runBlocking {
        val cache = FakeArtistCache()
        val gateway = completeGateway()
        val repo = ArtistRepository(
            cache = cache,
            gateway = gateway,
            isOnlineLookupEnabled = { false }
        )

        val emissions = repo.observeArtist("Radiohead").toList()

        assertEquals(1, emissions.size)
        assertEquals(ArtistLoadState.PARTIAL, emissions.first().loadState)
        assertEquals("Online artist lookup is off in Profile", emissions.first().statusMessage)
        assertEquals(0, gateway.artistCalls)
        assertEquals(0, gateway.factsCalls)
    }

    @Test
    fun emptyDeezerCatalogFallsBackToItunes() = runBlocking {
        val cache = FakeArtistCache()
        val gateway = FakeGateway().apply {
            artistResult = GatewayOutcome(
                value = DeezerArtistResult(
                    id = 106752L,
                    name = "Guru Randhawa",
                    imageUrl = "https://cdn.example/guru.jpg",
                    fanCount = 7_190L
                )
            )
            topResult = GatewayOutcome(value = emptyList())
            albumsResult = GatewayOutcome(value = emptyList())
            itunesSongsResult = GatewayOutcome(
                value = listOf(ArtistTrack(title = "Lahore", album = "Lahore - Single", year = 2017))
            )
            itunesAlbumsResult = GatewayOutcome(
                value = listOf(ArtistRelease(title = "Lahore - Single", year = 2017, isSingle = true))
            )
        }
        val repo = ArtistRepository(
            cache = cache,
            gateway = gateway,
            isOnlineLookupEnabled = { true },
            nowMs = { 30_000L }
        )

        val final = repo.observeArtist("Guru Randhawa").toList().last()

        assertEquals(ArtistLoadState.COMPLETE, final.loadState)
        assertEquals("Lahore", final.topTracks.single().title)
        assertEquals("Lahore - Single", final.latestReleases.single().title)
        assertEquals(1, gateway.itunesSongCalls)
        assertEquals(1, gateway.itunesAlbumCalls)
        assertEquals(1, cache.putCount)
    }

    @Test
    fun artistMissingFromDeezerStillGetsItunesTracks() = runBlocking {
        val cache = FakeArtistCache()
        val gateway = FakeGateway().apply {
            itunesSongsResult = GatewayOutcome(
                value = listOf(ArtistTrack(title = "Local Hit", album = "Demo", year = 2024))
            )
        }
        val repo = ArtistRepository(
            cache = cache,
            gateway = gateway,
            isOnlineLookupEnabled = { true },
            nowMs = { 40_000L }
        )

        val final = repo.observeArtist("Band Not On Deezer").toList().last()

        assertEquals(ArtistLoadState.PARTIAL, final.loadState)
        assertEquals("Local Hit", final.topTracks.single().title)
        assertEquals(0, gateway.topCalls)
        assertEquals(1, gateway.itunesSongCalls)
        assertEquals(1, gateway.itunesAlbumCalls)
    }

    @Test
    fun blankNameReturnsNotFoundWithoutNetwork() = runBlocking {
        val gateway = completeGateway()
        val repo = ArtistRepository(
            cache = FakeArtistCache(),
            gateway = gateway,
            isOnlineLookupEnabled = { true }
        )

        val emissions = repo.observeArtist("   ").toList()

        assertEquals(1, emissions.size)
        assertEquals(ArtistLoadState.NOT_FOUND, emissions.first().loadState)
        assertEquals(0, gateway.artistCalls)
    }
}
