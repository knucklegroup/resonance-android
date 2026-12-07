package app.resonance.scrobble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class MediaSessionCoordinatorAndEngineTest {

    private class FakeMediaController(
        override val token: String,
        override val packageName: String,
        var snapshot: SessionSnapshot?
    ) : MediaSessionHandle {
        private data class Registration(
            val onChanged: () -> Unit,
            val onDestroyed: () -> Unit
        )

        private val registrations = mutableListOf<Registration>()
        var totalRegisters = 0
            private set
        var totalUnregisters = 0
            private set

        val activeCallbackCount: Int
            get() = registrations.size

        override fun currentSnapshot(): SessionSnapshot? = snapshot

        override fun registerCallback(
            onChanged: () -> Unit,
            onDestroyed: () -> Unit
        ): Any {
            val reg = Registration(onChanged, onDestroyed)
            registrations += reg
            totalRegisters++
            return reg
        }

        override fun unregisterCallback(registration: Any) {
            if (registrations.remove(registration)) {
                totalUnregisters++
            }
        }

        fun emitStateChange(newSnapshot: SessionSnapshot?) {
            snapshot = newSnapshot
            registrations.toList().forEach { it.onChanged() }
        }

        fun emitDestroyed() {
            snapshot = null
            registrations.toList().forEach { it.onDestroyed() }
        }
    }

    private data class RecordedScrobble(
        val artist: String,
        val track: String,
        val album: String?,
        val listenedAtWallMs: Long,
        val source: String,
        val durationMs: Long?
    )

    private class FakeHost(
        var allowedPackages: Set<String>? = null,
        var configuredPercent: Int = 50
    ) : SessionEngineHost {
        var nowPlaying: ActivePlayingSession? = null
        var clearCount = 0
        var checkpoint: SavedTrackerState? = null
        val scrobbles = mutableListOf<RecordedScrobble>()
        var scheduledWatchdogDelayMs: Long? = null
        var scheduledThresholdDelayMs: Long? = null
        var scheduledPollDelayMs: Long? = null

        override fun isPackageAllowed(packageName: String): Boolean =
            allowedPackages?.contains(packageName) ?: true

        override fun thresholdPercent(): Int = configuredPercent

        override fun restoreCheckpoint(key: String): SavedTrackerState? =
            checkpoint?.takeIf { it.key == key }

        override fun saveCheckpoint(state: SavedTrackerState) {
            checkpoint = state
        }

        override fun clearCheckpoint() {
            checkpoint = null
        }

        override fun onShowNowPlaying(active: ActivePlayingSession, trackChanged: Boolean) {
            nowPlaying = active
        }

        override fun onClearNowPlaying() {
            nowPlaying = null
            clearCount++
        }

        override fun onEnqueueEligible(
            artist: String,
            track: String,
            album: String?,
            listenedAtWallMs: Long,
            source: String,
            durationMs: Long?
        ): Boolean {
            scrobbles += RecordedScrobble(artist, track, album, listenedAtWallMs, source, durationMs)
            return true
        }

        val durationUpdates = mutableListOf<Pair<String, Long>>()

        override fun updateQueuedDuration(id: String, durationMs: Long): Boolean {
            durationUpdates += id to durationMs
            return true
        }

        override fun schedulePositionPoll(delayMs: Long) {
            scheduledPollDelayMs = delayMs
        }

        override fun cancelPositionPoll() {
            scheduledPollDelayMs = null
        }

        override fun scheduleThresholdCheck(delayMs: Long) {
            scheduledThresholdDelayMs = delayMs
        }

        override fun cancelThresholdCheck() {
            scheduledThresholdDelayMs = null
        }

        override fun scheduleWatchdog(delayMs: Long) {
            scheduledWatchdogDelayMs = delayMs
        }

        override fun cancelWatchdog() {
            scheduledWatchdogDelayMs = null
        }
    }

    private class TestHarness(
        var nowElapsedMs: Long = 10_000L,
        var nowWallMs: Long = 1_700_000_000_000L
    ) {
        val host = FakeHost()
        val engine = ScrobbleSessionEngine(
            host = host,
            elapsedMs = { nowElapsedMs },
            wallMs = { nowWallMs }
        )

        fun advance(ms: Long) {
            nowElapsedMs += ms
            nowWallMs += ms
        }
    }

    private fun snapshot(
        pkg: String,
        title: String,
        artist: String = "Artist",
        durationMs: Long? = 200_000L,
        state: Int = PlaybackStateCodes.PLAYING,
        positionMs: Long = 0L,
        updateElapsedMs: Long = 10_000L
    ) = SessionSnapshot(
        packageName = pkg,
        title = title,
        artist = artist,
        album = "Album",
        durationMs = durationMs,
        playbackState = state,
        positionMs = positionMs,
        playbackSpeed = 1.0f,
        lastPositionUpdateElapsedMs = updateElapsedMs
    )

    @Test
    fun selectsPlayingSessionOverPausedFirstSessionAndClearsOnPauseWithoutFallingBack() {
        val harness = TestHarness()
        val pausedPlayer = FakeMediaController(
            token = "player-a",
            packageName = "com.player.a",
            snapshot = snapshot(
                pkg = "com.player.a",
                title = "Stale Track",
                state = PlaybackStateCodes.PAUSED,
                updateElapsedMs = 9_000L
            )
        )
        val playingPlayer = FakeMediaController(
            token = "player-b",
            packageName = "com.player.b",
            snapshot = snapshot(
                pkg = "com.player.b",
                title = "Live Track",
                state = PlaybackStateCodes.PLAYING,
                updateElapsedMs = 10_000L
            )
        )

        // Paused player is first in the list, but playing player must win.
        harness.engine.onActiveSessionsChanged(listOf(pausedPlayer, playingPlayer))
        assertEquals("Live Track", harness.host.nowPlaying?.snapshot?.title)
        assertEquals(ScrobbleTimerState.RUNNING, harness.engine.currentTimerState())

        // Pausing the playing player clears now playing and does not fall back to player A.
        harness.advance(20_000L)
        playingPlayer.emitStateChange(
            snapshot(
                pkg = "com.player.b",
                title = "Live Track",
                state = PlaybackStateCodes.PAUSED,
                positionMs = 20_000L,
                updateElapsedMs = harness.nowElapsedMs
            )
        )
        assertNull(harness.host.nowPlaying)
        assertFalse(harness.engine.isShowingNowPlaying())
        assertEquals(ScrobbleTimerState.PAUSED, harness.engine.currentTimerState())
    }

    @Test
    fun pauseAndResumeNeverCountPausedTimeOrDoubleCount() {
        val harness = TestHarness()
        // 200s duration -> 50% threshold = 100s.
        val player = FakeMediaController(
            token = "spotify",
            packageName = "com.spotify.music",
            snapshot = snapshot(
                pkg = "com.spotify.music",
                title = "Song One",
                durationMs = 200_000L,
                state = PlaybackStateCodes.PLAYING,
                positionMs = 0L,
                updateElapsedMs = 10_000L
            )
        )

        harness.engine.onActiveSessionsChanged(listOf(player))
        assertNotNull(harness.host.nowPlaying)

        // Play for 60s, then pause.
        harness.advance(60_000L)
        player.emitStateChange(
            snapshot(
                pkg = "com.spotify.music",
                title = "Song One",
                durationMs = 200_000L,
                state = PlaybackStateCodes.PAUSED,
                positionMs = 60_000L,
                updateElapsedMs = harness.nowElapsedMs
            )
        )
        assertNull(harness.host.nowPlaying)
        assertEquals(60_000L, harness.engine.currentAccumulatedMs())
        assertTrue(harness.host.scrobbles.isEmpty())

        // Stay paused for 5 minutes (even longer than threshold!) and seek while paused.
        harness.advance(300_000L)
        harness.engine.onThresholdCheckTick()
        assertEquals(60_000L, harness.engine.currentAccumulatedMs())
        assertTrue(harness.host.scrobbles.isEmpty())

        // Resume at sought position; accumulated time remains 60s (no paused time counted).
        player.emitStateChange(
            snapshot(
                pkg = "com.spotify.music",
                title = "Song One",
                durationMs = 200_000L,
                state = PlaybackStateCodes.PLAYING,
                positionMs = 120_000L,
                updateElapsedMs = harness.nowElapsedMs
            )
        )
        assertEquals("Song One", harness.host.nowPlaying?.snapshot?.title)
        assertEquals(60_000L, harness.engine.currentAccumulatedMs())

        // Play 39s -> total 99s (not yet scrobbled).
        harness.advance(39_000L)
        harness.engine.onThresholdCheckTick()
        assertTrue(harness.host.scrobbles.isEmpty())

        // Play 1 more second -> total 100s -> scrobble submitted once.
        harness.advance(1_000L)
        harness.engine.onThresholdCheckTick()
        assertEquals(1, harness.host.scrobbles.size)
        assertEquals("Song One", harness.host.scrobbles.first().track)
    }

    @Test
    fun bufferingPausesTimerAndStoppedResetsTimer() {
        val harness = TestHarness()
        val player = FakeMediaController(
            token = "ytm",
            packageName = "com.google.android.apps.youtube.music",
            snapshot = snapshot(
                pkg = "com.google.android.apps.youtube.music",
                title = "Track A",
                durationMs = 200_000L,
                state = PlaybackStateCodes.PLAYING,
                positionMs = 0L,
                updateElapsedMs = harness.nowElapsedMs
            )
        )
        harness.engine.onActiveSessionsChanged(listOf(player))
        harness.advance(40_000L)

        player.emitStateChange(
            snapshot(
                pkg = "com.google.android.apps.youtube.music",
                title = "Track A",
                durationMs = 200_000L,
                state = PlaybackStateCodes.BUFFERING,
                positionMs = 40_000L,
                updateElapsedMs = harness.nowElapsedMs
            )
        )
        assertNull(harness.host.nowPlaying)
        assertEquals(ScrobbleTimerState.PAUSED, harness.engine.currentTimerState())
        assertEquals(40_000L, harness.engine.currentAccumulatedMs())

        player.emitStateChange(
            snapshot(
                pkg = "com.google.android.apps.youtube.music",
                title = "Track A",
                durationMs = 200_000L,
                state = PlaybackStateCodes.STOPPED,
                positionMs = 40_000L,
                updateElapsedMs = harness.nowElapsedMs
            )
        )
        assertNull(harness.host.nowPlaying)
        assertEquals(ScrobbleTimerState.STOPPED, harness.engine.currentTimerState())
        assertEquals(0L, harness.engine.currentAccumulatedMs())
        assertNull(harness.host.checkpoint)
    }

    @Test
    fun sessionDestroyAndRepeatedTogglingLeakZeroCallbacks() {
        val harness = TestHarness()
        val player1 = FakeMediaController(
            token = "p1",
            packageName = "com.player.one",
            snapshot = snapshot("com.player.one", "Song 1", updateElapsedMs = harness.nowElapsedMs)
        )
        val player2 = FakeMediaController(
            token = "p2",
            packageName = "com.player.two",
            snapshot = snapshot("com.player.two", "Song 2", state = PlaybackStateCodes.PAUSED, updateElapsedMs = harness.nowElapsedMs)
        )

        repeat(5) {
            harness.engine.onActiveSessionsChanged(listOf(player1, player2))
            assertEquals(1, player1.activeCallbackCount)
            assertEquals(1, player2.activeCallbackCount)
            assertEquals(2, harness.engine.registeredCallbackCount())

            // Re-notifying with the same sessions must not register duplicate callbacks.
            harness.engine.onActiveSessionsChanged(listOf(player1, player2))
            assertEquals(1, player1.activeCallbackCount)
            assertEquals(1, player2.activeCallbackCount)

            player1.emitDestroyed()
            assertEquals(0, player1.activeCallbackCount)
            assertNull(harness.host.nowPlaying)
            assertEquals(ScrobbleTimerState.STOPPED, harness.engine.currentTimerState())

            harness.engine.onActiveSessionsChanged(emptyList())
            assertEquals(0, player2.activeCallbackCount)
            assertEquals(0, harness.engine.registeredCallbackCount())
        }

        harness.engine.onActiveSessionsChanged(listOf(player2))
        assertEquals(1, player2.activeCallbackCount)
        harness.engine.onDisconnect()
        assertEquals(0, player2.activeCallbackCount)
        assertEquals(0, harness.engine.registeredCallbackCount())
        assertEquals(player1.totalRegisters, player1.totalUnregisters)
        assertEquals(player2.totalRegisters, player2.totalUnregisters)
    }

    @Test
    fun scrobbleCarriesPlayedMsNotTrackLength() {
        val harness = TestHarness()
        // 200s duration -> 50% threshold = 100s of real playback.
        val player = FakeMediaController(
            token = "spotify",
            packageName = "com.spotify.music",
            snapshot = snapshot(
                pkg = "com.spotify.music",
                title = "Song One",
                durationMs = 200_000L,
                state = PlaybackStateCodes.PLAYING,
                positionMs = 0L,
                updateElapsedMs = 10_000L
            )
        )

        harness.engine.onActiveSessionsChanged(listOf(player))
        harness.advance(100_000L)
        harness.engine.onThresholdCheckTick()

        assertEquals(1, harness.host.scrobbles.size)
        // Played milliseconds (100s), never the 200s track length: the
        // server scores completion (played / track duration) from this.
        assertEquals(100_000L, harness.host.scrobbles.first().durationMs)
    }

    @Test
    fun trackEndRefreshesQueuedDurationToFinalPlayed() {
        val harness = TestHarness()
        val player = FakeMediaController(
            token = "spotify",
            packageName = "com.spotify.music",
            snapshot = snapshot(
                pkg = "com.spotify.music",
                title = "Song One",
                durationMs = 200_000L,
                state = PlaybackStateCodes.PLAYING,
                positionMs = 0L,
                updateElapsedMs = 10_000L
            )
        )

        harness.engine.onActiveSessionsChanged(listOf(player))
        harness.advance(100_000L)
        harness.engine.onThresholdCheckTick()
        assertEquals(1, harness.host.scrobbles.size)
        assertEquals(100_000L, harness.host.scrobbles.first().durationMs)

        // Keep playing to 190s, then switch tracks: the queued listen must
        // report the final played total, not the 100s threshold slice.
        harness.advance(90_000L)
        player.emitStateChange(
            snapshot(
                pkg = "com.spotify.music",
                title = "Song Two",
                durationMs = 200_000L,
                state = PlaybackStateCodes.PLAYING,
                positionMs = 30_000L,
                updateElapsedMs = harness.nowElapsedMs
            )
        )
        assertEquals(1, harness.host.scrobbles.size)
        assertEquals(1, harness.host.durationUpdates.size)
        val first = harness.host.scrobbles.first()
        val expectedId =
            "com.spotify.music|Artist|Song One|${Instant.ofEpochMilli(first.listenedAtWallMs)}"
        assertEquals(expectedId, harness.host.durationUpdates.first().first)
        assertEquals(190_000L, harness.host.durationUpdates.first().second)
    }

    @Test
    fun watchdogExpiryClearsNowPlayingAndStopsTimerWithoutResurrectingOnRefresh() {
        val harness = TestHarness(nowElapsedMs = 1_000L)
        val player = FakeMediaController(
            token = "stuck",
            packageName = "com.player.stuck",
            snapshot = snapshot(
                pkg = "com.player.stuck",
                title = "Ending Soon",
                durationMs = 100_000L,
                state = PlaybackStateCodes.PLAYING,
                positionMs = 95_000L,
                updateElapsedMs = 1_000L
            )
        )

        harness.engine.onActiveSessionsChanged(listOf(player))
        assertNotNull(harness.host.nowPlaying)
        // 5_000 ms left + 3_000 ms default grace = 8_000 ms.
        assertEquals(8_000L, harness.host.scheduledWatchdogDelayMs)

        // Advance right before deadline -> still showing now playing.
        harness.advance(7_999L)
        harness.engine.onWatchdogTick()
        assertNotNull(harness.host.nowPlaying)
        assertEquals(ScrobbleTimerState.RUNNING, harness.engine.currentTimerState())

        // Cross deadline with no new event -> clears now playing and stops timer.
        harness.advance(1L)
        harness.engine.onWatchdogTick()
        assertNull(harness.host.nowPlaying)
        assertEquals(ScrobbleTimerState.STOPPED, harness.engine.currentTimerState())
        assertNull(harness.host.scheduledWatchdogDelayMs)

        // Subsequent session refresh with the same stale STATE_PLAYING must not resurrect it.
        harness.advance(5_000L)
        harness.engine.onActiveSessionsChanged(listOf(player))
        assertNull(harness.host.nowPlaying)
        assertEquals(ScrobbleTimerState.STOPPED, harness.engine.currentTimerState())
    }
}
