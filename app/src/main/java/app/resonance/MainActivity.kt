package app.resonance

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import app.resonance.data.AppUpdate
import app.resonance.data.AppUpdateStatus
import app.resonance.data.GitHubUpdateChecker
import app.resonance.data.ResonanceApi
import app.resonance.data.ResonanceServer
import app.resonance.data.SecureStore
import app.resonance.data.ScrobbleWork
import app.resonance.scrobble.MediaSessionListener
import app.resonance.ui.LauncherIcon
import app.resonance.ui.ResonanceApp
import app.resonance.ui.theme.AccentOption
import app.resonance.ui.theme.ResonanceTheme
import app.resonance.ui.theme.ThemeMode
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.IOException

class MainActivity : ComponentActivity() {
    private var detectionAccessGranted by mutableStateOf(false)
    private var batteryOptimizationExempt by mutableStateOf(true)
    private var updateStatus by mutableStateOf<AppUpdateStatus>(AppUpdateStatus.Idle)

    private fun checkForUpdates(manual: Boolean) {
        val updatePreferences = getSharedPreferences(UPDATE_PREFERENCES, MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastCheck = updatePreferences.getLong(LAST_UPDATE_CHECK_KEY, 0L)
        if (!manual && lastCheck > 0L && now >= lastCheck &&
            now - lastCheck < UPDATE_CHECK_INTERVAL_MS
        ) return
        if (updateStatus == AppUpdateStatus.Checking) return

        updateStatus = AppUpdateStatus.Checking
        lifecycleScope.launch {
            var completed = false
            try {
                val latest = withContext(Dispatchers.IO) {
                    GitHubUpdateChecker.latestUpdate(BuildConfig.VERSION_NAME)
                }
                updateStatus = latest?.let(AppUpdateStatus::Available) ?: AppUpdateStatus.UpToDate
                val editor = updatePreferences.edit()
                if (latest == null) {
                    editor.remove(UPDATE_VERSION_KEY).remove(UPDATE_URL_KEY).remove(UPDATE_APK_URL_KEY)
                } else {
                    editor.putString(UPDATE_VERSION_KEY, latest.version)
                        .putString(UPDATE_URL_KEY, latest.releasePageUrl)
                    if (latest.apkUrl != null) {
                        editor.putString(UPDATE_APK_URL_KEY, latest.apkUrl)
                    } else {
                        editor.remove(UPDATE_APK_URL_KEY)
                    }
                }
                editor.apply()
                completed = true
            } catch (e: IOException) {
                Log.w(TAG, "Could not check for app updates", e)
                updateStatus = AppUpdateStatus.Failed
                completed = true
            } catch (e: JSONException) {
                Log.w(TAG, "GitHub returned invalid release data", e)
                updateStatus = AppUpdateStatus.Failed
                completed = true
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "Could not compare the app release version", e)
                updateStatus = AppUpdateStatus.Failed
                completed = true
            } finally {
                if (completed) {
                    updatePreferences.edit()
                        .putLong(LAST_UPDATE_CHECK_KEY, System.currentTimeMillis())
                        .apply()
                }
            }
        }
    }

    private fun readDetectionAccess(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        val component = ComponentName(this, MediaSessionListener::class.java)
        return enabled.split(":").any { entry ->
            entry.equals(component.flattenToString(), ignoreCase = true) ||
                entry.equals(component.flattenToShortString(), ignoreCase = true)
        }
    }

    private fun refreshDetectionAccess() {
        detectionAccessGranted = readDetectionAccess()
    }

    private fun readBatteryOptimizationExempt(): Boolean {
        val powerManager = getSystemService(PowerManager::class.java) ?: return true
        return powerManager.isIgnoringBatteryOptimizations(packageName)
    }

    private fun refreshBatteryOptimizationExempt() {
        batteryOptimizationExempt = readBatteryOptimizationExempt()
    }

    private fun requestRebindListener() {
        if (!detectionAccessGranted) return
        val component = ComponentName(this, MediaSessionListener::class.java)
        runCatching { NotificationListenerService.requestRebind(component) }
    }

    private fun requestBatteryOptimizationExemption() {
        val directIntent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:$packageName")
        )
        try {
            startActivity(directIntent)
        } catch (_: Exception) {
            runCatching {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshDetectionAccess()
        refreshBatteryOptimizationExempt()
        if (detectionAccessGranted && !MediaSessionListener.isConnected.value) {
            requestRebindListener()
        }
        checkForUpdates(manual = false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        refreshDetectionAccess()
        refreshBatteryOptimizationExempt()
        restoreCachedUpdate()

        val store = SecureStore(applicationContext)
        LauncherIcon.sync(applicationContext, AccentOption.fromKey(store.accentKey()))
        Coil.setImageLoader(
            ImageLoader.Builder(applicationContext)
                .memoryCache {
                    MemoryCache.Builder(applicationContext)
                        .maxSizePercent(0.25)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(cacheDir.resolve("resonance-artwork"))
                        .maxSizeBytes(250L * 1024L * 1024L)
                        .build()
                }
                .crossfade(160)
                .build()
        )

        setContent {
            var accentKey by rememberSaveable { mutableStateOf(store.accentKey()) }
            var themeModeKey by rememberSaveable { mutableStateOf(store.themeModeKey()) }
            var serverUrl by rememberSaveable { mutableStateOf(store.baseUrl()) }
            val listenerConnected by MediaSessionListener.isConnected.collectAsState()
            ResonanceTheme(
                accent = AccentOption.fromKey(accentKey),
                mode = ThemeMode.fromKey(themeModeKey)
            ) {
                ResonanceApp(
                    store = store,
                    accentKey = AccentOption.fromKey(accentKey).key,
                    onAccentChange = { key ->
                        accentKey = key
                        store.setAccentKey(key)
                        LauncherIcon.sync(applicationContext, AccentOption.fromKey(key))
                    },
                    themeModeKey = ThemeMode.fromKey(themeModeKey).key,
                    onThemeModeChange = { key ->
                        themeModeKey = key
                        store.setThemeModeKey(key)
                    },
                    serverUrl = serverUrl,
                    onServerChange = { url ->
                        val normalized = ResonanceServer.normalize(url) ?: url
                        serverUrl = normalized
                        ResonanceServer.baseUrl = normalized
                        store.setBaseUrl(normalized)
                        // Tokens are scoped to an instance, so changing servers
                        // starts a fresh session rather than leaking a token.
                        store.clearSession()
                    },
                    detectionAccessGranted = { detectionAccessGranted },
                    listenerConnected = listenerConnected,
                    batteryOptimizationExempt = batteryOptimizationExempt,
                    onRequestBatteryOptimizationExemption = ::requestBatteryOptimizationExemption,
                    onReconnectListener = ::requestRebindListener,
                    updateStatus = updateStatus,
                    onCheckForUpdates = { checkForUpdates(manual = true) },
                    onOpenRelease = { releaseUrl ->
                        try {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(releaseUrl)))
                        } catch (e: ActivityNotFoundException) {
                            Log.e(TAG, "No app can open the GitHub release page", e)
                            updateStatus = AppUpdateStatus.Failed
                        }
                    },
                    onLogin = { username, password, onResult ->
                        lifecycleScope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching { ResonanceApi().login(username, password) }
                            }
                            result.onSuccess { session ->
                                store.saveSession(
                                    token = session.token,
                                    username = session.username,
                                    displayName = session.displayName,
                                    avatar = session.avatar
                                )
                                if (store.pendingCount() > 0) {
                                    ScrobbleWork.enqueue(applicationContext, session.username)
                                }
                            }
                            onResult(result)
                        }
                    },
                    onLogout = {
                        // Drop the local session immediately so the UI never shows stale
                        // account data, then revoke the token on the server in the background.
                        val token = store.token()
                        val username = store.username()
                        store.clearSession()
                        if (token != null && username != null) {
                            lifecycleScope.launch(Dispatchers.IO) {
                                runCatching { ResonanceApi().logout(token, username) }
                            }
                        }
                    },
                    onEnableDetection = {
                        runCatching {
                            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                    },
                    onOpenWebsite = {
                        runCatching {
                            startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(ResonanceServer.baseUrl)
                                )
                            )
                        }
                    }
                )
            }
        }
    }

    companion object {
        private const val TAG = "MainActivity"
        private const val UPDATE_PREFERENCES = "resonance_updates"
        private const val LAST_UPDATE_CHECK_KEY = "last_check_at_ms"
        private const val UPDATE_VERSION_KEY = "latest_version"
        private const val UPDATE_URL_KEY = "latest_release_url"
        private const val UPDATE_APK_URL_KEY = "latest_apk_url"
        private const val UPDATE_CHECK_INTERVAL_MS = 24 * 60 * 60 * 1_000L
    }

    private fun restoreCachedUpdate() {
        val preferences = getSharedPreferences(UPDATE_PREFERENCES, MODE_PRIVATE)
        val version = preferences.getString(UPDATE_VERSION_KEY, null) ?: return
        val releaseUrl = preferences.getString(UPDATE_URL_KEY, null)
        val isNewer = try {
            GitHubUpdateChecker.isNewerVersion(version, BuildConfig.VERSION_NAME)
        } catch (_: IllegalArgumentException) {
            false
        }
        if (releaseUrl == null || !GitHubUpdateChecker.isOfficialReleasePage(releaseUrl) || !isNewer) {
            preferences.edit()
                .remove(UPDATE_VERSION_KEY)
                .remove(UPDATE_URL_KEY)
                .remove(UPDATE_APK_URL_KEY)
                .apply()
            return
        }
        updateStatus = AppUpdateStatus.Available(
            AppUpdate(
                version = version,
                releasePageUrl = releaseUrl,
                apkUrl = preferences.getString(UPDATE_APK_URL_KEY, null)?.takeIf { it.isNotBlank() },
            )
        )
    }
}
