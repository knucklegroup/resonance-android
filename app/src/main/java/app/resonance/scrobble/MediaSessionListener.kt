package app.resonance.scrobble

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import app.resonance.data.ResonanceApi
import app.resonance.data.ScrobbleWork
import app.resonance.data.SecureStore
import app.resonance.discord.DiscordPlayback
import app.resonance.discord.DiscordPresence
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.util.concurrent.Executors

/**
 * Observes Android media sessions exposed by other apps. Does not control playback.
 * Derives now-playing and scrobble timer state strictly from [PlaybackState] and
 * [MediaController.Callback] / [MediaSessionManager.OnActiveSessionsChangedListener].
 */
class MediaSessionListener : NotificationListenerService() {
    private val handler = Handler(Looper.getMainLooper())
    private val store: SecureStore by lazy(LazyThreadSafetyMode.NONE) {
        SecureStore(applicationContext)
    }
    private val presenceExecutor = Executors.newSingleThreadExecutor()

    private var sessionManager: MediaSessionManager? = null
    private var sessionsListenerRegistered = false
    private var currentArtwork = ""
    private var lastArtworkTrackKey: String? = null
    private var discordArtworkKey: String? = null
    private var discordArtworkUrl: String? = null
    private var discordArtworkFetchingKey: String? = null
    private var lastDiscordSnapshot: SessionSnapshot? = null
    private var lastDiscordPositionMs = 0L
    private var lastPublishedKey: String? = null
    private var lastPublishedAtMs = 0L
    private var remotePresenceActive = false
    private var lastRemoteArtist = ""
    private var lastRemoteTrack = ""
    private var lastRemoteAlbum: String? = null

    private val engineHost: SessionEngineHost = object : SessionEngineHost {
        override fun isPackageAllowed(packageName: String): Boolean =
            store.isMediaSourceAllowed(packageName)

        override fun thresholdPercent(): Int =
            store.scrobbleThresholdPercent()

        override fun restoreCheckpoint(key: String): SavedTrackerState? {
            val prefs = getSharedPreferences(NOW_PLAYING_PREFS, MODE_PRIVATE)
            val raw = prefs.getString("tracker", null) ?: return null
            val saved = try {
                JSONObject(raw)
            } catch (e: JSONException) {
                Log.e(TAG, "Discarding unreadable playback checkpoint", e)
                prefs.edit().remove("tracker").apply()
                return null
            }
            if (saved.optString("key") != key) return null
            return SavedTrackerState(
                key = key,
                firstSeenWallMs = saved.optLong("first_seen_wall_ms", System.currentTimeMillis()),
                queued = saved.optBoolean("queued", false),
                accumulatedMs = saved.optLong("accumulated_ms", 0L).coerceAtLeast(0L),
                checkpointElapsedMs = saved.optLong("checkpoint_elapsed_ms", 0L),
                positionMs = saved.optLong("position_ms", -1L)
            )
        }

        override fun saveCheckpoint(state: SavedTrackerState) {
            val value = JSONObject()
                .put("key", state.key)
                .put("first_seen_wall_ms", state.firstSeenWallMs)
                .put("queued", state.queued)
                .put("accumulated_ms", state.accumulatedMs)
                .put("checkpoint_elapsed_ms", state.checkpointElapsedMs)
                .put("position_ms", state.positionMs)
            getSharedPreferences(NOW_PLAYING_PREFS, MODE_PRIVATE)
                .edit()
                .putString("tracker", value.toString())
                .apply()
        }

        override fun clearCheckpoint() {
            getSharedPreferences(NOW_PLAYING_PREFS, MODE_PRIVATE)
                .edit()
                .remove("tracker")
                .apply()
        }

        override fun onShowNowPlaying(active: ActivePlayingSession, trackChanged: Boolean) {
            val snapshot = active.snapshot
            val androidHandle = active.handle as? AndroidMediaSessionHandle
            val metadata = androidHandle?.controller?.metadata
            if (trackChanged || lastArtworkTrackKey != snapshot.trackKey || currentArtwork.isBlank()) {
                lastArtworkTrackKey = snapshot.trackKey
                currentArtwork = metadata?.let(::resolveArtwork).orEmpty()
            }
            writeNowPlaying(snapshot, active.estimatedPositionMs)
        }

        override fun onClearNowPlaying() {
            clearNowPlaying()
        }

        override fun onEnqueueEligible(
            artist: String,
            track: String,
            album: String?,
            listenedAtWallMs: Long,
            source: String,
            durationMs: Long?
        ): Boolean {
            if (store.token().isNullOrBlank()) return false
            val username = store.username() ?: return false
            val listenedAt = Instant.ofEpochMilli(listenedAtWallMs).toString()
            if (!store.enqueue(artist, track, album, listenedAt, source, durationMs)) {
                Log.e(TAG, "Could not persist an eligible listen to the local queue")
                return false
            }
            ScrobbleWork.enqueue(applicationContext, username)
            return true
        }

        override fun updateQueuedDuration(id: String, durationMs: Long): Boolean {
            if (store.token().isNullOrBlank()) return false
            return store.updateDuration(id, durationMs)
        }

        override fun schedulePositionPoll(delayMs: Long) {
            handler.removeCallbacks(positionPoll)
            handler.postDelayed(positionPoll, delayMs)
        }

        override fun cancelPositionPoll() {
            handler.removeCallbacks(positionPoll)
        }

        override fun scheduleThresholdCheck(delayMs: Long) {
            handler.removeCallbacks(thresholdCheck)
            handler.postDelayed(thresholdCheck, delayMs)
        }

        override fun cancelThresholdCheck() {
            handler.removeCallbacks(thresholdCheck)
        }

        override fun scheduleWatchdog(delayMs: Long) {
            handler.removeCallbacks(watchdogRunnable)
            handler.postDelayed(watchdogRunnable, delayMs)
        }

        override fun cancelWatchdog() {
            handler.removeCallbacks(watchdogRunnable)
        }
    }

    private val engine: ScrobbleSessionEngine = ScrobbleSessionEngine(
        host = engineHost,
        elapsedMs = { SystemClock.elapsedRealtime() },
        wallMs = { System.currentTimeMillis() }
    )

    private val activeSessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            runOnMain {
                applyControllers(controllers.orEmpty())
            }
        }

    private val positionPoll: Runnable = Runnable { engine.onPositionPollTick() }
    private val thresholdCheck: Runnable = Runnable { engine.onThresholdCheckTick() }
    private val watchdogRunnable: Runnable = Runnable { engine.onWatchdogTick() }

    private val sessionRefresh: Runnable = Runnable {
        refreshSessions()
        scheduleSessionRefresh()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        registerActiveSessionsListener()
        refreshSessions()
        scheduleSessionRefresh()
        enqueuePendingQueue()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshSessions()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshSessions()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
        tearDownSessionObservation()
    }

    override fun onDestroy() {
        _isConnected.value = false
        tearDownSessionObservation()
        presenceExecutor.shutdown()
        super.onDestroy()
    }

    private fun tearDownSessionObservation() {
        handler.removeCallbacks(sessionRefresh)
        unregisterActiveSessionsListener()
        engine.onDisconnect()
        lastDiscordSnapshot = null
        lastDiscordPositionMs = 0L
        discordArtworkKey = null
        discordArtworkUrl = null
        discordArtworkFetchingKey = null
        DiscordPresence.onDetectionStopped()
        handler.removeCallbacksAndMessages(null)
    }

    private fun registerActiveSessionsListener() {
        if (sessionsListenerRegistered) return
        val manager = getSystemService(MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        sessionManager = manager
        val component = ComponentName(this, MediaSessionListener::class.java)
        try {
            manager.addOnActiveSessionsChangedListener(activeSessionsListener, component, handler)
            sessionsListenerRegistered = true
        } catch (e: SecurityException) {
            Log.e(TAG, "Notification access does not permit active-session listener registration", e)
        }
    }

    private fun unregisterActiveSessionsListener() {
        if (!sessionsListenerRegistered) return
        runCatching {
            sessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener)
        }
        sessionsListenerRegistered = false
    }

    private fun enqueuePendingQueue() {
        val username = store.username() ?: return
        if (!store.token().isNullOrBlank() && store.pendingCount() > 0) {
            ScrobbleWork.enqueue(applicationContext, username)
        }
    }

    private fun scheduleSessionRefresh() {
        handler.removeCallbacks(sessionRefresh)
        handler.postDelayed(sessionRefresh, SESSION_REFRESH_INTERVAL_MS)
    }

    private fun refreshSessions() {
        val manager = sessionManager
            ?: (getSystemService(MEDIA_SESSION_SERVICE) as? MediaSessionManager)?.also {
                sessionManager = it
            }
            ?: return
        val component = ComponentName(this, MediaSessionListener::class.java)
        val sessions = try {
            manager.getActiveSessions(component)
        } catch (e: SecurityException) {
            Log.e(TAG, "Notification access no longer permits media-session discovery", e)
            emptyList()
        }
        applyControllers(sessions)
    }

    private fun applyControllers(controllers: List<MediaController>) {
        engine.onActiveSessionsChanged(controllers.map(::AndroidMediaSessionHandle))
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            handler.post(block)
        }
    }

    private fun resolveArtwork(metadata: MediaMetadata): String {
        val bitmap = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (bitmap != null) {
            return runCatching {
                val file = File(cacheDir, "now-playing-artwork.jpg")
                file.outputStream().use {
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, it)
                }
                file.absolutePath
            }.getOrDefault("")
        }
        return metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
            ?: ""
    }

    private fun publishPresence(
        isPlaying: Boolean,
        artist: String = lastRemoteArtist,
        track: String = lastRemoteTrack,
        album: String? = lastRemoteAlbum
    ) {
        val enabled = store.shareNowPlaying()
        val token = store.token()
        val username = store.username()
        if (!enabled || !isPlaying || token.isNullOrBlank() || username.isNullOrBlank()) {
            if (remotePresenceActive && !token.isNullOrBlank() && !username.isNullOrBlank() &&
                lastRemoteArtist.isNotBlank() && lastRemoteTrack.isNotBlank()
            ) {
                val oldArtist = lastRemoteArtist
                val oldTrack = lastRemoteTrack
                val oldAlbum = lastRemoteAlbum
                remotePresenceActive = false
                presenceExecutor.execute {
                    runCatching {
                        ResonanceApi().setNowPlaying(token, username, oldArtist, oldTrack, oldAlbum, 1)
                    }
                }
            } else {
                remotePresenceActive = false
            }
            return
        }
        val key = "$username|$artist|$track"
        val now = System.currentTimeMillis()
        if (key == lastPublishedKey && now - lastPublishedAtMs < 60_000L) return
        lastPublishedKey = key
        lastPublishedAtMs = now
        lastRemoteArtist = artist
        lastRemoteTrack = track
        lastRemoteAlbum = album
        remotePresenceActive = true
        presenceExecutor.execute {
            runCatching { ResonanceApi().setNowPlaying(token, username, artist, track, album, 180) }
        }
    }

    private fun writeNowPlaying(snapshot: SessionSnapshot, positionMs: Long) {
        val prefs = getSharedPreferences(NOW_PLAYING_PREFS, MODE_PRIVATE)
        prefs.edit().putString(
            "snapshot",
            JSONObject()
                .put("artist", snapshot.artist)
                .put("track", snapshot.title)
                .put("album", snapshot.album ?: JSONObject.NULL)
                .put("artwork", currentArtwork)
                .put("duration_ms", snapshot.durationMs ?: JSONObject.NULL)
                .put("position_ms", positionMs)
                .put("is_playing", true)
                .put("source", snapshot.packageName)
                .put("updated_at", System.currentTimeMillis())
                .toString()
        ).apply()
        publishPresence(
            isPlaying = true,
            artist = snapshot.artist,
            track = snapshot.title,
            album = snapshot.album
        )
        syncDiscordPresence(snapshot, positionMs)
    }

    private fun syncDiscordPresence(snapshot: SessionSnapshot, positionMs: Long) {
        val applicationId = store.discordRpcApplicationId()?.toLongOrNull()
        if (!store.discordRpcEnabled() ||
            applicationId == null ||
            !store.isMediaSourceAllowed(snapshot.packageName)
        ) {
            DiscordPresence.clear()
            return
        }

        lastDiscordSnapshot = snapshot
        lastDiscordPositionMs = positionMs
        val artworkKey = "${snapshot.artist}|||${snapshot.title}"
        if (artworkKey != discordArtworkKey) {
            discordArtworkKey = artworkKey
            discordArtworkUrl = store.cachedArtworkUrls(store.username().orEmpty())[artworkKey]
                ?.takeIf(::isRemoteArtworkUrl)
                ?: currentArtwork.takeIf(::isRemoteArtworkUrl)
            if (discordArtworkUrl == null) requestDiscordArtwork(snapshot, artworkKey)
        }

        DiscordPresence.update(
            context = applicationContext,
            applicationId = applicationId,
            playback = DiscordPlayback(
                packageName = snapshot.packageName,
                title = snapshot.title,
                artist = snapshot.artist,
                album = snapshot.album,
                artworkUrl = discordArtworkUrl,
                positionMs = positionMs,
                durationMs = snapshot.durationMs,
                trackKey = snapshot.trackKey
            )
        )
    }

    private fun requestDiscordArtwork(snapshot: SessionSnapshot, artworkKey: String) {
        if (discordArtworkFetchingKey == artworkKey) return
        val token = store.token()?.takeIf { it.isNotBlank() } ?: return
        val username = store.username()?.takeIf { it.isNotBlank() } ?: return

        discordArtworkFetchingKey = artworkKey
        presenceExecutor.execute {
            val remoteUrl = runCatching {
                ResonanceApi().artwork(token, snapshot.artist, snapshot.title, snapshot.album)
            }.getOrNull()?.takeIf(::isRemoteArtworkUrl)
            handler.post {
                if (discordArtworkFetchingKey != artworkKey) return@post
                discordArtworkFetchingKey = null
                if (remoteUrl == null || discordArtworkKey != artworkKey) return@post
                store.saveArtworkUrls(username, mapOf(artworkKey to remoteUrl))
                discordArtworkUrl = remoteUrl
                lastDiscordSnapshot?.let { syncDiscordPresence(it, lastDiscordPositionMs) }
            }
        }
    }

    private fun isRemoteArtworkUrl(value: String): Boolean =
        value.startsWith("https://", ignoreCase = true)

    private fun clearNowPlaying() {
        publishPresence(isPlaying = false)
        DiscordPresence.clear()
        lastDiscordSnapshot = null
        lastDiscordPositionMs = 0L
        getSharedPreferences(NOW_PLAYING_PREFS, MODE_PRIVATE)
            .edit()
            .remove("snapshot")
            .apply()
    }

    private inner class AndroidMediaSessionHandle(
        val controller: MediaController
    ) : MediaSessionHandle {
        override val token: Any = controller.sessionToken
        override val packageName: String = controller.packageName

        override fun currentSnapshot(): SessionSnapshot? {
            val metadata = controller.metadata ?: return null
            val state = controller.playbackState ?: return null
            val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
            val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty()
            val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM)
            val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION).takeIf { it > 0L }
            return SessionSnapshot(
                packageName = controller.packageName,
                title = title,
                artist = artist,
                album = album,
                durationMs = duration,
                playbackState = state.state,
                positionMs = state.position.coerceAtLeast(0L),
                playbackSpeed = state.playbackSpeed,
                lastPositionUpdateElapsedMs = state.lastPositionUpdateTime
            )
        }

        override fun registerCallback(
            onChanged: () -> Unit,
            onDestroyed: () -> Unit
        ): Any {
            val callback = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    runOnMain(onChanged)
                }

                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    runOnMain(onChanged)
                }

                override fun onSessionDestroyed() {
                    runOnMain(onDestroyed)
                }
            }
            controller.registerCallback(callback, handler)
            return callback
        }

        override fun unregisterCallback(registration: Any) {
            val callback = registration as? MediaController.Callback ?: return
            controller.unregisterCallback(callback)
        }
    }

    companion object {
        const val NOW_PLAYING_PREFS = "resonance_now_playing"
        private const val TAG = "MediaSessionListener"
        private const val SESSION_REFRESH_INTERVAL_MS = 5_000L

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    }
}
