package app.resonance.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaAppsTest {

    @Test
    fun rejectsVideoSocialAndBrowserAppsEvenWhenTheyLookLikeMusic() {
        listOf(
            "com.google.android.youtube",
            "com.netflix.mediaclient",
            "com.instagram.android",
            "com.android.chrome",
            "org.mozilla.firefox",
            "tv.twitch.android.app"
        ).forEach { packageName ->
            assertFalse(
                "Expected $packageName to be rejected",
                MediaApps.classify(packageName, categoryIsAudio = false, handlesMusicIntent = false)
            )
            assertFalse(MediaApps.classify(packageName, categoryIsAudio = true, handlesMusicIntent = true))
            assertFalse(MediaApps.classify(packageName, categoryIsAudio = true, handlesMusicIntent = false))
            assertTrue(MediaApps.isKnownNonMusic(packageName))
        }
    }

    @Test
    fun acceptsKnownMusicPackagesRegardlessOfDeclaredCategory() {
        listOf(
            "com.spotify.music",
            "com.google.android.apps.youtube.music",
            "com.apple.android.music",
            "org.videolan.vlc",
            "com.miui.player",
            "deezer.android.app"
        ).forEach { packageName ->
            assertTrue(
                "Expected $packageName to be accepted",
                MediaApps.classify(packageName, categoryIsAudio = false, handlesMusicIntent = false)
            )
        }
    }

    @Test
    fun acceptsUnknownAppsOnlyWhenTheyDeclareMusicBehaviour() {
        assertTrue(MediaApps.classify("com.example.player", categoryIsAudio = true, handlesMusicIntent = false))
        assertTrue(MediaApps.classify("com.example.player", categoryIsAudio = false, handlesMusicIntent = true))
        // Third-party players (like BeatBoss) that expose MediaSessionService/MediaBrowserService
        // without setting CATEGORY_APP_MUSIC or CATEGORY_AUDIO are accepted unless they are browsers/non-music.
        assertTrue(
            MediaApps.classify(
                "com.example.beatboss",
                categoryIsAudio = false,
                handlesMusicIntent = false,
                exposesMediaService = true
            )
        )
        assertFalse(
            MediaApps.classify(
                "com.example.browser",
                categoryIsAudio = false,
                handlesMusicIntent = false,
                exposesMediaService = true,
                isBrowser = true
            )
        )
        assertFalse(
            MediaApps.classify(
                "com.example.videoapp",
                categoryIsAudio = false,
                handlesMusicIntent = false,
                exposesMediaService = true,
                categoryIsNonMusic = true
            )
        )
        // Failing closed keeps a session from an unknown app with no media signal out of scrobbles.
        assertFalse(MediaApps.classify("com.example.unknown", categoryIsAudio = false, handlesMusicIntent = false))
    }

    @Test
    fun rejectsYouTubeForksMessengersAndAssistantsWithMediaServices() {
        listOf(
            "app.morphe.android.youtube",
            "app.revanced.android.youtube",
            "org.telegram.messenger",
            "network.loki.messenger",
            "com.anthropic.claude",
            "com.google.android.googlequicksearchbox",
            "io.github.forkmaintainers.iceraven",
            "com.jio.myjio"
        ).forEach { packageName ->
            assertFalse(
                "Expected $packageName to be rejected",
                MediaApps.classify(
                    packageName,
                    categoryIsAudio = false,
                    handlesMusicIntent = false,
                    exposesMediaService = true
                )
            )
        }
    }

    @Test
    fun normalisesPackageNamesBeforeMatching() {
        assertFalse(MediaApps.classify("  COM.Google.Android.YouTube  ", categoryIsAudio = true, handlesMusicIntent = true))
        assertTrue(MediaApps.classify("  COM.Spotify.Music  ", categoryIsAudio = false, handlesMusicIntent = false))
        assertFalse(MediaApps.classify("", categoryIsAudio = true, handlesMusicIntent = true))
        assertFalse(MediaApps.classify("   ", categoryIsAudio = true, handlesMusicIntent = true))
    }

    @Test
    fun musicAndNonMusicListsStayDisjoint() {
        val overlapping = listOf(
            "com.spotify.music",
            "com.google.android.apps.youtube.music",
            "org.videolan.vlc"
        ).filter { MediaApps.isKnownMusic(it) && MediaApps.isKnownNonMusic(it) }
        assertTrue("A package can never be both music and non-music: $overlapping", overlapping.isEmpty())
    }
}
