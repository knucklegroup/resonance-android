package app.resonance.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import app.resonance.BuildConfig
import app.resonance.discord.isValidDiscordApplicationId
import org.json.JSONArray
import org.json.JSONObject

private val QUEUE_LOCK = Any()

/** Encrypted local storage for the session, profile identity and pending scrobbles. */
class SecureStore(context: Context) {
    private val appContext: Context = context.applicationContext
    private val prefs = EncryptedSharedPreferences.create(
        context,
        "resonance_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun saveSession(token: String, username: String, displayName: String?, avatar: String?) {
        prefs.edit()
            .putString("token", token)
            .putString("username", username)
            .putString("display_name", displayName)
            .putString("avatar", avatar)
            .apply()
    }

    fun token(): String? = prefs.getString("token", null)
    fun username(): String? = prefs.getString("username", null)
    fun displayName(): String? = prefs.getString("display_name", null)
    fun avatar(): String? = prefs.getString("avatar", null)

    /** Device-wide accent choice, stored as an [AccentOption] key in the UI layer. */
    fun accentKey(): String? = prefs.getString("accent_key", null)

    fun setAccentKey(key: String) {
        prefs.edit().putString("accent_key", key).apply()
    }

    /** Device-wide light/dark choice; null means follow the system. */
    fun themeModeKey(): String? = prefs.getString("theme_mode", null)

    fun setThemeModeKey(key: String) {
        prefs.edit().putString("theme_mode", key).apply()
    }

    fun floatingNavigationBarEnabled(): Boolean =
        prefs.getBoolean("floating_navigation_bar_enabled", true)

    fun setFloatingNavigationBarEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("floating_navigation_bar_enabled", enabled).apply()
    }

    fun floatingNavigationBarBlurEnabled(): Boolean =
        prefs.getBoolean("floating_navigation_bar_blur_enabled", true)

    fun setFloatingNavigationBarBlurEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("floating_navigation_bar_blur_enabled", enabled).apply()
    }

    fun dockStyleKey(): String {
        val saved = prefs.getString("dock_style", null)
        if (!saved.isNullOrBlank()) return saved
        return if (prefs.contains("floating_navigation_bar_blur_enabled") &&
            !prefs.getBoolean("floating_navigation_bar_blur_enabled", true)
        ) {
            "solid"
        } else {
            "frosted"
        }
    }

    fun setDockStyleKey(key: String) {
        prefs.edit()
            .putString("dock_style", key)
            .putBoolean("floating_navigation_bar_blur_enabled", key != "solid")
            .apply()
    }

    fun floatingNavigationBarBlurRadiusDp(): Int {
        val savedRadiusDp = prefs.getInt("floating_navigation_bar_blur_radius_dp", 28)
        return if (savedRadiusDp < 8) 28 else savedRadiusDp.coerceAtMost(48)
    }

    fun setFloatingNavigationBarBlurRadiusDp(radiusDp: Int) {
        prefs.edit().putInt("floating_navigation_bar_blur_radius_dp", radiusDp.coerceIn(8, 48)).apply()
    }

    /** The saved self-hosted instance, or the build default when unset. */
    fun baseUrl(): String =
        prefs.getString("base_url", null)
            ?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
            ?: ResonanceServer.defaultBaseUrl

    fun setBaseUrl(url: String) {
        prefs.edit().putString("base_url", url.trimEnd('/')).apply()
    }

    fun updateIdentity(displayName: String?, avatar: String?) {
        prefs.edit()
            .putString("display_name", displayName)
            .putString("avatar", avatar)
            .apply()
    }

    fun clearSession() {
        prefs.edit()
            .remove("token")
            .remove("username")
            .remove("display_name")
            .remove("avatar")
            .apply()
    }

    /** Live listening presence is opt-in and scoped to the signed-in account. */
    fun shareNowPlaying(): Boolean {
        val user = username() ?: return false
        return prefs.getBoolean("share_now_playing_$user", false)
    }

    fun setShareNowPlaying(enabled: Boolean) {
        val user = username() ?: return
        prefs.edit().putBoolean("share_now_playing_$user", enabled).apply()
    }

    /** Optional Discord Rich Presence. Device-level and off by default. */
    fun discordRpcEnabled(): Boolean =
        prefs.getBoolean("discord_rpc_enabled", false)

    fun setDiscordRpcEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("discord_rpc_enabled", enabled).apply()
    }

    /** The public Discord application ID baked into this build, if it is valid. */
    fun discordRpcApplicationId(): String? =
        BuildConfig.DISCORD_APP_ID.takeIf(::isValidDiscordApplicationId)

    fun scrobbleThresholdPercent(): Int =
        prefs.getInt("scrobble_threshold_percent", 50).coerceIn(10, 100)

    fun setScrobbleThresholdPercent(percent: Int) {
        prefs.edit().putInt("scrobble_threshold_percent", percent.coerceIn(10, 100)).apply()
    }

    fun batteryOptimizationPromptShown(): Boolean =
        prefs.getBoolean("battery_optimization_prompt_shown", false)

    fun setBatteryOptimizationPromptShown(shown: Boolean) {
        prefs.edit().putBoolean("battery_optimization_prompt_shown", shown).apply()
    }

    fun preferredStreamingServiceKey(): String? =
        prefs.getString("preferred_streaming_service", null)?.takeIf { it.isNotBlank() }

    fun setPreferredStreamingServiceKey(key: String?) {
        val editor = prefs.edit()
        if (key.isNullOrBlank()) editor.remove("preferred_streaming_service")
        else editor.putString("preferred_streaming_service", key)
        editor.apply()
    }

    fun fetchSongDetailsOnline(): Boolean =
        prefs.getBoolean("fetch_song_details_online", true)

    fun setFetchSongDetailsOnline(enabled: Boolean) {
        prefs.edit().putBoolean("fetch_song_details_online", enabled).apply()
    }

    /** Null means the user has not configured a source filter yet (music apps only). */
    fun selectedMediaPackages(): Set<String>? {
        if (!prefs.getBoolean("media_sources_configured", false)) return null
        return prefs.getStringSet("selected_media_packages", emptySet())?.toSet() ?: emptySet()
    }

    fun setSelectedMediaPackages(packages: Set<String>) {
        prefs.edit()
            .putStringSet("selected_media_packages", packages.toSet())
            .putBoolean("media_sources_configured", true)
            .apply()
    }

    fun resetMediaPackages() {
        prefs.edit().remove("selected_media_packages")
            .putBoolean("media_sources_configured", false).apply()
    }

    /**
     * Whether a media session from [packageName] may be scrobbled.
     *
     * Video, browser and social apps are always rejected: their "media sessions" are videos,
     * news articles and feeds, not music. Everything else follows the user's selection, and an
     * unconfigured install falls back to automatic music-app detection.
     */
    fun isMediaSourceAllowed(packageName: String): Boolean {
        if (MediaApps.isKnownNonMusic(packageName)) return false
        return selectedMediaPackages()?.contains(packageName)
            ?: MediaApps.isMusicApp(appContext, packageName)
    }

    /** Small persistent artwork URL index; image bytes themselves are cached by Coil on disk. */
    fun cachedArtworkUrls(username: String): Map<String, String> {
        val json = prefs.getString("artwork_urls_$username", null)?.let {
            runCatching { JSONObject(it) }.getOrNull()
        } ?: return emptyMap()
        return buildMap {
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                json.optString(key).takeIf { it.startsWith("http", true) }?.let { put(key, it) }
            }
        }
    }

    fun saveArtworkUrls(username: String, values: Map<String, String>) {
        if (values.isEmpty()) return
        val merged = JSONObject(prefs.getString("artwork_urls_$username", "{}") ?: "{}")
        values.forEach { (key, url) -> if (url.startsWith("http", true)) merged.put(key, url) }
        // Keep the index bounded; Coil owns the larger image-byte cache.
        val keys = merged.keys().asSequence().toList()
        if (keys.size > 300) keys.take(keys.size - 300).forEach(merged::remove)
        prefs.edit().putString("artwork_urls_$username", merged.toString()).apply()
    }

    /** Wrapped statistics are displayed from cache first, then refreshed in the background. */
    fun cachedWrapped(username: String, period: String): JSONObject? =
        prefs.getString("wrapped_${username}_$period", null)?.let {
            runCatching { JSONObject(it) }.getOrNull()
        }

    fun saveWrapped(username: String, period: String, value: JSONObject) {
        prefs.edit().putString("wrapped_${username}_$period", value.toString()).apply()
    }

    /** Cached MusicBrainz artist genres/country metadata keyed by normalized artist name. */
    fun cachedArtistTags(normalizedArtist: String): JSONObject? {
        val raw = prefs.getString("mb_artist_tags_cache", null) ?: return null
        return runCatching { JSONObject(raw).optJSONObject(normalizedArtist) }.getOrNull()
    }

    fun saveArtistTags(entries: Map<String, JSONObject>) {
        if (entries.isEmpty()) return
        val existing = runCatching {
            JSONObject(prefs.getString("mb_artist_tags_cache", "{}") ?: "{}")
        }.getOrElse { JSONObject() }
        entries.forEach { (key, value) -> existing.put(key, value) }
        val keys = existing.keys().asSequence().toList()
        if (keys.size > 200) keys.take(keys.size - 200).forEach(existing::remove)
        prefs.edit().putString("mb_artist_tags_cache", existing.toString()).apply()
    }

    /** Cached recommendation snapshot; shown immediately while the network refreshes. */
    fun cachedRecommendations(username: String): JSONObject? =
        prefs.getString("recommendations_$username", null)?.let { runCatching { JSONObject(it) }.getOrNull() }

    /**
     * Position in the ranked recommendation catalog, persisted per account.
     * -1 means the account has never rotated, so the first launch starts at 0.
     */
    fun recommendationOffset(username: String): Int =
        prefs.getInt("recommendations_offset_$username", -1)

    fun setRecommendationOffset(username: String, offset: Int) {
        prefs.edit().putInt("recommendations_offset_$username", offset).apply()
    }

    fun saveRecommendations(username: String, value: JSONObject) {
        prefs.edit()
            .putString("recommendations_$username", value.toString())
            .putLong("recommendations_time_$username", System.currentTimeMillis())
            .apply()
    }

    fun recommendationsCacheAgeMs(username: String): Long {
        val savedAt = prefs.getLong("recommendations_time_$username", 0L)
        return if (savedAt <= 0L) Long.MAX_VALUE else (System.currentTimeMillis() - savedAt).coerceAtLeast(0L)
    }

    /** Last successfully fetched history page, scoped per account. */
    fun cachedHistory(username: String): JSONArray? =
        prefs.getString("history_$username", null)?.let { runCatching { JSONArray(it) }.getOrNull() }

    fun cachedHistoryNextCursor(username: String): String? =
        prefs.getString("history_cursor_$username", null)?.takeIf { it.isNotBlank() }

    fun saveHistory(username: String, items: JSONArray, nextCursor: String? = null) {
        prefs.edit()
            .putString("history_$username", items.toString())
            .putString("history_cursor_$username", nextCursor)
            .putLong("history_time_$username", System.currentTimeMillis())
            .apply()
    }

    fun historyCacheAgeMs(username: String): Long {
        val savedAt = prefs.getLong("history_time_$username", 0L)
        return if (savedAt <= 0L) Long.MAX_VALUE else (System.currentTimeMillis() - savedAt).coerceAtLeast(0L)
    }

    /**
     * Pending listens are scoped to the account that detected them. Switching
     * accounts can never upload one listener's queue to another account.
     */
    @Synchronized fun enqueue(
        artist: String, track: String, album: String?, listenedAt: String,
        source: String, durationMs: Long? = null
    ): Boolean {
        val key = queueKey() ?: return false
        synchronized(QUEUE_LOCK) {
            val queue = JSONArray(prefs.getString(key, "[]"))
            val id = "$source|$artist|$track|$listenedAt"
            for (i in 0 until queue.length()) {
                if (queue.getJSONObject(i).optString("id") == id) {
                    return prefs.edit().putString(key, queue.toString()).commit()
                }
            }
            val item = JSONObject()
                .put("id", id)
                .put("artist", artist)
                .put("track", track)
                .put("album", album ?: JSONObject.NULL)
                .put("listened_at", listenedAt)
            if (durationMs != null && durationMs > 0L) item.put("duration_ms", durationMs)
            queue.put(item)
            return prefs.edit().putString(key, queue.toString()).commit()
        }
    }

    @Synchronized fun pending(): JSONArray {
        val key = queueKey() ?: return JSONArray()
        return synchronized(QUEUE_LOCK) {
            JSONArray(prefs.getString(key, "[]"))
        }
    }

    /** Refresh a queued listen's played duration once the final total is
     * known (track end). Returns false when the item already uploaded. */
    @Synchronized fun updateDuration(id: String, durationMs: Long): Boolean {
        if (durationMs <= 0L) return false
        val key = queueKey() ?: return false
        return synchronized(QUEUE_LOCK) {
            val queue = JSONArray(prefs.getString(key, "[]"))
            for (i in 0 until queue.length()) {
                val item = queue.getJSONObject(i)
                if (item.optString("id") == id) {
                    item.put("duration_ms", durationMs)
                    return prefs.edit().putString(key, queue.toString()).commit()
                }
            }
            false
        }
    }

    @Synchronized fun remove(id: String): Boolean {
        val key = queueKey() ?: return false
        synchronized(QUEUE_LOCK) {
            val old = JSONArray(prefs.getString(key, "[]"))
            val next = JSONArray()
            for (i in 0 until old.length()) {
                val item = old.getJSONObject(i)
                if (item.optString("id") != id) next.put(item)
            }
            return prefs.edit().putString(key, next.toString()).commit()
        }
    }

    fun pendingCount(): Int = pending().length()

    private fun queueKey(): String? = username()?.let { "queue_$it" }
}
