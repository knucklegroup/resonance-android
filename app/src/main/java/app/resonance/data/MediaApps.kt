package app.resonance.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.SystemClock
import java.util.Locale

/**
 * Decides whether a package is a music app. Android's media sessions do not say whether a
 * player is music or video, so a session from YouTube, a browser tab or a video app looks
 * exactly like one from Spotify. This class draws the line:
 *
 *  1. A curated block list (plus browsers and non-music app categories) always rejects.
 *  2. A curated allow list covers the common streaming services and local players.
 *  3. An app that answers `ACTION_MUSIC_PLAYER` / `CATEGORY_APP_MUSIC` or `CATEGORY_AUDIO`
 *     counts as music.
 *  4. An app that exposes a media session/library/browser service counts as music as long
 *     as it is not a browser, video, social, messaging, search or AI assistant app.
 *  5. Anything else is ignored.
 */
object MediaApps {

    private val knownMusicPackages = setOf(
        // Streaming services
        "com.spotify.music",
        "com.google.android.apps.youtube.music",
        "app.revanced.android.apps.youtube.music",
        "com.vanced.android.apps.youtube.music",
        "com.apple.android.music",
        "com.aspiro.tidal",
        "com.amazon.mp3",
        "com.qobuz.music",
        "com.jio.media.jiobeats",
        "deezer.android.app",
        "com.soundcloud.android",
        "com.gaana",
        "com.gaana.app",
        "com.wynk.music",
        "com.audiomack",
        "com.bandcamp.android",
        "com.anghami",
        "com.pandora.android",
        "com.rhapsody",
        "com.clearchannel.iheartradio.controller",
        "tunein.player",
        "ru.yandex.music",
        "com.google.android.music",
        // Third-party YouTube Music clients
        "com.zionhuang.music",
        "it.vfsfitvnm.vimusic",
        // Local players
        "com.maxmpz.audioplayer",
        "in.krosbits.musicolet",
        "com.kabouzeid.gramophone",
        "code.name.monkey.retromusic",
        "org.oxycblt.auxio",
        "com.poupa.vinylmusicplayer",
        "com.simplecity.amp_library",
        "com.aimp.player",
        "com.foobar2000.foobar2000",
        "com.neutroncode.mp",
        "com.jetappfactory.jetaudio",
        "com.extreamsd.usbaudioplayerpro",
        "com.kodarkooperativet.blackplayerfree",
        "com.kodarkooperativet.blackplayerex",
        "com.andrew.apollo",
        "com.android.music",
        "com.plexapp.android",
        "com.plexamp.plexamp",
        "org.videolan.vlc",
        "org.videolan.vlc.debug",
        // Podcast players
        "de.danoeh.antennapod",
        "au.com.shiftyjelly.pocketcasts",
        // OEM music apps
        "com.sec.android.app.music",
        "com.miui.player",
        "com.oppo.music",
        "com.coloros.music",
        "com.vivo.music",
        "com.android.bbkmusic",
        "com.huawei.music",
        "com.android.mediacenter",
        "com.transsion.music"
    )

    private val knownNonMusicPackages = setOf(
        // Video
        "com.google.android.youtube",
        "com.google.android.apps.youtube.kids",
        "com.google.android.youtube.tv",
        "app.revanced.android.youtube",
        "app.revanced.android.apps.youtube",
        "app.morphe.android.youtube",
        "com.vanced.android.youtube",
        "org.schabi.newpipe",
        "com.github.libretube",
        "com.google.android.videos",
        "com.netflix.mediaclient",
        "com.amazon.avod.thirdpartyclient",
        "com.disney.disneyplus",
        "tv.twitch.android.app",
        "com.mxtech.videoplayer.ad",
        "com.mxtech.videoplayer.pro",
        // Social feeds & messengers
        "com.instagram.android",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.facebook.orca",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.twitter.android",
        "com.snapchat.android",
        "com.reddit.frontpage",
        "com.linkedin.android",
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "org.thunderdog.challegram",
        "com.discord",
        "app.revenge",
        "org.thoughtcrime.securesms",
        "network.loki.messenger",
        "im.vector.app",
        // Search, AI & non-music utilities
        "com.google.android.googlequicksearchbox",
        "com.anthropic.claude",
        "com.openai.chatgpt",
        "com.jio.myjio",
        // Browsers
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "org.mozilla.firefox",
        "org.mozilla.firefox_beta",
        "org.mozilla.fenix",
        "org.mozilla.focus",
        "io.github.forkmaintainers.iceraven",
        "com.brave.browser",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.sec.android.app.sbrowser",
        "com.duckduckgo.mobile.android",
        "com.vivaldi.browser",
        "com.android.browser",
        "com.yandex.browser",
        "com.ucmobile.intl",
        "com.ecosia.android"
    )

    private val nonMusicAppCategories = setOf(
        ApplicationInfo.CATEGORY_VIDEO,
        ApplicationInfo.CATEGORY_SOCIAL,
        ApplicationInfo.CATEGORY_NEWS,
        ApplicationInfo.CATEGORY_GAME,
        ApplicationInfo.CATEGORY_MAPS
    )

    private val mediaServiceActions = listOf(
        "android.media.browse.MediaBrowserService",
        "androidx.media3.session.MediaLibraryService",
        "androidx.media3.session.MediaSessionService"
    )

    /** Pure decision used by [isMusicApp] and by unit tests. */
    fun classify(
        packageName: String,
        categoryIsAudio: Boolean,
        handlesMusicIntent: Boolean,
        exposesMediaService: Boolean = false,
        categoryIsNonMusic: Boolean = false,
        isBrowser: Boolean = false
    ): Boolean {
        val key = packageName.trim().lowercase(Locale.ROOT)
        if (key.isBlank()) return false
        if (key in knownNonMusicPackages) return false
        if (key in knownMusicPackages) return true
        if (isBrowser || categoryIsNonMusic) return false
        if (handlesMusicIntent || categoryIsAudio) return true
        return exposesMediaService
    }

    fun isKnownNonMusic(packageName: String): Boolean =
        packageName.trim().lowercase(Locale.ROOT) in knownNonMusicPackages

    fun isKnownMusic(packageName: String): Boolean =
        packageName.trim().lowercase(Locale.ROOT) in knownMusicPackages

    fun isMusicApp(context: Context, packageName: String): Boolean {
        val key = packageName.trim().lowercase(Locale.ROOT)
        if (key.isBlank()) return false
        if (key in knownNonMusicPackages) return false
        if (key in knownMusicPackages) return true

        val signals = querySignals(context)
        val isBrowser = key in signals.browserPackages
        val appCategory = runCatching {
            context.packageManager.getApplicationInfo(key, 0).category
        }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)
        val categoryIsAudio = appCategory == ApplicationInfo.CATEGORY_AUDIO
        val categoryIsNonMusic = appCategory in nonMusicAppCategories
        val handlesMusicIntent = key in signals.musicIntentPackages
        val exposesMediaService = key in signals.mediaServicePackages

        return classify(
            packageName = key,
            categoryIsAudio = categoryIsAudio,
            handlesMusicIntent = handlesMusicIntent,
            exposesMediaService = exposesMediaService,
            categoryIsNonMusic = categoryIsNonMusic,
            isBrowser = isBrowser
        )
    }

    private data class PackageSignals(
        val musicIntentPackages: Set<String>,
        val mediaServicePackages: Set<String>,
        val browserPackages: Set<String>,
        val capturedAtElapsedMs: Long
    )

    @Volatile
    private var cachedSignals: PackageSignals? = null

    private const val SIGNAL_CACHE_TTL_MS = 30_000L

    @Synchronized
    private fun querySignals(context: Context): PackageSignals {
        val now = SystemClock.elapsedRealtime()
        cachedSignals?.let { cached ->
            if (now - cached.capturedAtElapsedMs < SIGNAL_CACHE_TTL_MS) return cached
        }

        val packageManager: PackageManager = context.packageManager

        val musicIntents = linkedSetOf<String>()
        listOf(
            Intent("android.intent.action.MUSIC_PLAYER"),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
        ).forEach { intent ->
            runCatching { packageManager.queryIntentActivities(intent, 0) }
                .getOrDefault(emptyList())
                .forEach { info ->
                    info.activityInfo?.packageName?.trim()?.lowercase(Locale.ROOT)?.let(musicIntents::add)
                }
        }

        val mediaServices = linkedSetOf<String>()
        mediaServiceActions.forEach { action ->
            runCatching { packageManager.queryIntentServices(Intent(action), 0) }
                .getOrDefault(emptyList())
                .forEach { info ->
                    info.serviceInfo?.packageName?.trim()?.lowercase(Locale.ROOT)?.let(mediaServices::add)
                }
        }

        val browsers = linkedSetOf<String>()
        runCatching {
            packageManager.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER),
                0
            )
        }.getOrDefault(emptyList()).forEach { info ->
            info.activityInfo?.packageName?.trim()?.lowercase(Locale.ROOT)?.let(browsers::add)
        }

        return PackageSignals(
            musicIntentPackages = musicIntents.toSet(),
            mediaServicePackages = mediaServices.toSet(),
            browserPackages = browsers.toSet(),
            capturedAtElapsedMs = now
        ).also { cachedSignals = it }
    }
}
