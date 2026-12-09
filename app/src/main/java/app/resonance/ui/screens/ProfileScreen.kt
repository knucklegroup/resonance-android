package app.resonance.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import app.resonance.BuildConfig
import app.resonance.data.AppUpdateStatus
import app.resonance.data.GitHubUpdateChecker
import app.resonance.data.ResonanceApi
import app.resonance.data.ResonanceServer
import app.resonance.data.SecureStore
import app.resonance.data.MediaApps
import app.resonance.data.songdetails.StreamingLinkBuilder
import app.resonance.data.songdetails.StreamingService
import app.resonance.discord.DiscordPresence
import app.resonance.ui.components.Avatar
import app.resonance.ui.components.BrandMark
import app.resonance.ui.components.DestinationTitle
import app.resonance.ui.components.DetailRow
import app.resonance.ui.components.ResonanceCard
import app.resonance.ui.components.SectionHeader
import app.resonance.ui.components.StatCell
import app.resonance.ui.components.StatusPill
import app.resonance.ui.components.StreamingServiceIcon
import app.resonance.ui.components.detectInstalledStreamingServices
import app.resonance.ui.components.formatCount
import app.resonance.ui.components.memberSince
import app.resonance.ui.theme.AccentOption
import app.resonance.ui.theme.Amber
import app.resonance.ui.theme.DockStyle
import app.resonance.ui.theme.LocalResonanceDarkTheme
import app.resonance.ui.theme.ThemeMode
import java.net.URLEncoder
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    store: SecureStore,
    username: String?,
    displayName: String?,
    avatar: String?,
    profile: ResonanceApi.Profile?,
    profileLoading: Boolean,
    pendingCount: Int,
    detectionEnabled: Boolean,
    listenerConnected: Boolean,
    batteryOptimizationExempt: Boolean,
    onRequestBatteryOptimizationExemption: () -> Unit,
    onReconnectListener: () -> Unit,
    accentKey: String,
    onAccentChange: (String) -> Unit,
    themeModeKey: String,
    onThemeModeChange: (String) -> Unit,
    floatingNavigationBarEnabled: Boolean,
    onFloatingNavigationBarChange: (Boolean) -> Unit,
    dockStyleKey: String,
    onDockStyleChange: (String) -> Unit,
    floatingNavigationBarBlurRadiusDp: Int,
    onFloatingNavigationBarBlurRadiusChange: (Int) -> Unit,
    onFloatingNavigationBarBlurRadiusChangeFinished: (Int) -> Unit,
    floatingBarBottomPadding: Dp,
    serverUrl: String,
    onServerChange: (String) -> Unit,
    onEnableDetection: () -> Unit,
    onOpenWebsite: () -> Unit,
    onRequestLogin: () -> Unit,
    updateStatus: AppUpdateStatus,
    onCheckForUpdates: () -> Unit,
    onOpenRelease: (String) -> Unit,
    onRefreshProfile: () -> Unit,
    onLogout: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var shareNowPlaying by remember(username) { mutableStateOf(store.shareNowPlaying()) }
    var discordRpcEnabled by remember { mutableStateOf(store.discordRpcEnabled()) }
    val discordInstalled = remember(context) { DiscordPresence.isDiscordInstalled(context) }
    val onDiscordRpcChange: (Boolean) -> Unit = { enabled ->
        discordRpcEnabled = enabled
        store.setDiscordRpcEnabled(enabled)
        DiscordPresence.onSettingsChanged(
            context.applicationContext,
            enabled,
            store.discordRpcApplicationId()?.toLongOrNull()
        )
    }
    var scrobbleThresholdPercent by remember(username) {
        mutableStateOf(store.scrobbleThresholdPercent())
    }
    var savedMediaApps by remember(username) { mutableStateOf(store.selectedMediaPackages()) }
    var fetchSongDetailsOnline by remember(username) { mutableStateOf(store.fetchSongDetailsOnline()) }
    var preferredStreamingKey by remember(username) { mutableStateOf(store.preferredStreamingServiceKey()) }
    var showMediaApps by remember { mutableStateOf(false) }
    var showPreferredStreamingSheet by remember { mutableStateOf(false) }
    var draftMediaApps by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showAccentSheet by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }

    LaunchedEffect(profileLoading) {
        if (!profileLoading) refreshing = false
    }

    var launchableApps by remember(context) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var installedStreaming by remember(context) { mutableStateOf<Set<StreamingService>>(emptySet()) }
    LaunchedEffect(context) {
        val (apps, streaming) = withContext(Dispatchers.IO) {
            discoverMediaApps(context, context.packageManager, context.packageName) to
                detectInstalledStreamingServices(context.packageManager)
        }
        launchableApps = apps
        installedStreaming = streaming
    }
    val preferredStreamingLabel = remember(preferredStreamingKey, installedStreaming) {
        val explicit = StreamingService.fromKey(preferredStreamingKey)
        if (explicit != null) {
            explicit.displayName
        } else {
            val auto = StreamingLinkBuilder.defaultPreferredService(installedStreaming)
            if (auto != null) "Automatic · ${auto.displayName}" else "Automatic"
        }
    }
    val sourceSummary = when {
        savedMediaApps == null -> "Automatic · music apps only"
        savedMediaApps!!.isEmpty() -> "No apps selected"
        else -> "${savedMediaApps!!.size} apps selected"
    }
    val openUrl = { url: String ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        Unit
    }
    val profileUrl = username?.let {
        "${serverUrl.trimEnd('/')}/user/" +
            URLEncoder.encode(it, Charsets.UTF_8.name()).replace("+", "%20")
    }
    val serverHost = ResonanceServer.hostLabel(serverUrl)
    val serverSubtitle = if (ResonanceServer.isOfficial(serverUrl)) {
        "Official · $serverHost"
    } else {
        serverHost
    }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            refreshing = true
            onRefreshProfile()
        },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 2.dp,
                bottom = 28.dp + floatingBarBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DestinationTitle(
                    title = if (onBack != null) "Settings" else "Profile",
                    subtitle = when {
                        username == null -> "Connect your listening archive"
                        onBack != null -> "Account, scrobbling, and appearance"
                        else -> "Your Resonance account"
                    },
                    trailing = onBack?.let { backAction ->
                        {
                            IconButton(onClick = backAction) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to profile"
                                )
                            }
                        }
                    }
                )
            }

            if (profileLoading && profile != null) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }

            if (username == null) {
                item {
                    ConnectHero(
                        onRequestLogin = onRequestLogin,
                        onCreateAccount = onOpenWebsite
                    )
                }
                item { SectionHeader("This device") }
                item {
                    SettingsCard {
                        DetectionSettingsRows(
                            detectionEnabled = detectionEnabled,
                            listenerConnected = listenerConnected,
                            batteryOptimizationExempt = batteryOptimizationExempt,
                            signedIn = false,
                            onEnableDetection = onEnableDetection,
                            onReconnectListener = onReconnectListener,
                            onRequestBatteryOptimizationExemption = onRequestBatteryOptimizationExemption
                        )
                        IndentedDivider()
                        DiscordPresenceRow(
                            enabled = discordRpcEnabled,
                            installed = discordInstalled,
                            onCheckedChange = onDiscordRpcChange
                        )
                        IndentedDivider()
                        SettingRow(
                            icon = Icons.Rounded.OpenInBrowser,
                            title = "Import listening history",
                            subtitle = "Bring in Last.fm or ListenBrainz history on the web",
                            onClick = { openUrl("${serverUrl.trimEnd('/')}/import") }
                        )
                        IndentedDivider()
                        SettingRow(
                            icon = Icons.Rounded.Cloud,
                            title = "Resonance server",
                            subtitle = serverSubtitle,
                            trailing = "Change",
                            onClick = { showServerDialog = true }
                        )
                    }
                }
                item { SectionHeader("Appearance") }
                item {
                    AppearanceCard(
                        themeModeKey = themeModeKey,
                        accentKey = accentKey,
                        onThemeModeChange = onThemeModeChange,
                        onAccentClick = { showAccentSheet = true },
                        floatingNavigationBarEnabled = floatingNavigationBarEnabled,
                        onFloatingNavigationBarChange = onFloatingNavigationBarChange,
                        dockStyleKey = dockStyleKey,
                        onDockStyleChange = onDockStyleChange,
                        floatingNavigationBarBlurRadiusDp = floatingNavigationBarBlurRadiusDp,
                        onFloatingNavigationBarBlurRadiusChange = onFloatingNavigationBarBlurRadiusChange,
                        onFloatingNavigationBarBlurRadiusChangeFinished =
                            onFloatingNavigationBarBlurRadiusChangeFinished
                    )
                }
                item { AboutCard(serverHost, updateStatus, onCheckForUpdates, onOpenRelease) }
            } else {
                item {
                    IdentityCard(
                        username = username,
                        displayName = profile?.displayName ?: displayName,
                        avatar = profile?.avatar ?: avatar,
                        profile = profile,
                        pendingCount = pendingCount,
                        onOpenProfile = { profileUrl?.let(openUrl) }
                    )
                }
                item { SectionHeader("Scrobbling") }
                item {
                    SettingsCard {
                        DetectionSettingsRows(
                            detectionEnabled = detectionEnabled,
                            listenerConnected = listenerConnected,
                            batteryOptimizationExempt = batteryOptimizationExempt,
                            signedIn = true,
                            onEnableDetection = onEnableDetection,
                            onReconnectListener = onReconnectListener,
                            onRequestBatteryOptimizationExemption = onRequestBatteryOptimizationExemption
                        )
                        IndentedDivider()
                        SettingRow(
                            icon = Icons.Rounded.MusicNote,
                            title = "Scrobble from apps",
                            subtitle = sourceSummary,
                            trailing = "Choose",
                            onClick = {
                                draftMediaApps = savedMediaApps
                                    ?: launchableApps.map { it.first }.toSet()
                                showMediaApps = true
                            }
                        )
                        IndentedDivider()
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Scrobble after",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "$scrobbleThresholdPercent%",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                "Percent of track played. Tracks with unknown duration use 4 minutes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Slider(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                value = scrobbleThresholdPercent.toFloat(),
                                onValueChange = { scrobbleThresholdPercent = it.roundToInt() },
                                valueRange = 10f..100f,
                                steps = 17,
                                onValueChangeFinished = {
                                    store.setScrobbleThresholdPercent(scrobbleThresholdPercent)
                                }
                            )
                        }
                        IndentedDivider()
                        SwitchRow(
                            icon = Icons.Rounded.Share,
                            title = "Share now playing",
                            subtitle = "Publish your current track to your Resonance profile. Off by default.",
                            checked = shareNowPlaying,
                            onCheckedChange = {
                                shareNowPlaying = it
                                store.setShareNowPlaying(it)
                            }
                        )
                        IndentedDivider()
                        DiscordPresenceRow(
                            enabled = discordRpcEnabled,
                            installed = discordInstalled,
                            onCheckedChange = onDiscordRpcChange
                        )
                        IndentedDivider()
                        SettingRow(
                            icon = Icons.Rounded.CloudUpload,
                            title = "Upload queue",
                            subtitle = when (pendingCount) {
                                0 -> "All listens synced"
                                1 -> "1 listen waiting to upload"
                                else -> "$pendingCount listens waiting to upload"
                            },
                            tint = if (pendingCount == 0) MaterialTheme.colorScheme.primary else Amber
                        )
                    }
                }
                item { SectionHeader("Song details") }
                item {
                    SettingsCard {
                        SettingRow(
                            icon = Icons.Rounded.LibraryMusic,
                            title = "Preferred streaming app",
                            subtitle = preferredStreamingLabel,
                            trailing = "Choose",
                            onClick = { showPreferredStreamingSheet = true }
                        )
                        IndentedDivider()
                        SwitchRow(
                            icon = Icons.Rounded.Public,
                            title = "Fetch song details online",
                            subtitle = "Look up release year, genre, artist notes, and links using track title, artist, or ISRC",
                            checked = fetchSongDetailsOnline,
                            onCheckedChange = {
                                fetchSongDetailsOnline = it
                                store.setFetchSongDetailsOnline(it)
                            }
                        )
                    }
                }
                item { SectionHeader("Account") }
                item {
                    SettingsCard {
                        SettingRow(
                            icon = Icons.Rounded.Cloud,
                            title = "Resonance server",
                            subtitle = serverSubtitle,
                            trailing = "Change",
                            onClick = { showServerDialog = true }
                        )
                        IndentedDivider()
                        SettingRow(
                            icon = Icons.Rounded.Language,
                            title = "View profile on the web",
                            subtitle = "$serverHost/user/$username",
                            onClick = { profileUrl?.let(openUrl) }
                        )
                        IndentedDivider()
                        SettingRow(
                            icon = Icons.Rounded.OpenInBrowser,
                            title = "Import listening history",
                            subtitle = "Import from Last.fm or ListenBrainz on the web",
                            onClick = { openUrl("${serverUrl.trimEnd('/')}/import") }
                        )
                        IndentedDivider()
                        SettingRow(
                            icon = Icons.AutoMirrored.Rounded.Logout,
                            title = "Sign out",
                            subtitle = "Remove this session from the device",
                            tint = MaterialTheme.colorScheme.error,
                            onClick = { showLogoutConfirm = true }
                        )
                    }
                }
                item { SectionHeader("Appearance") }
                item {
                    AppearanceCard(
                        themeModeKey = themeModeKey,
                        accentKey = accentKey,
                        onThemeModeChange = onThemeModeChange,
                        onAccentClick = { showAccentSheet = true },
                        floatingNavigationBarEnabled = floatingNavigationBarEnabled,
                        onFloatingNavigationBarChange = onFloatingNavigationBarChange,
                        dockStyleKey = dockStyleKey,
                        onDockStyleChange = onDockStyleChange,
                        floatingNavigationBarBlurRadiusDp = floatingNavigationBarBlurRadiusDp,
                        onFloatingNavigationBarBlurRadiusChange = onFloatingNavigationBarBlurRadiusChange,
                        onFloatingNavigationBarBlurRadiusChangeFinished =
                            onFloatingNavigationBarBlurRadiusChangeFinished
                    )
                }
                val privacyRows = listOfNotNull(
                    profile?.privacyProfile?.let { "Profile" to it },
                    profile?.privacyHistory?.let { "Listening history" to it },
                    profile?.privacyNowPlaying?.let { "Now playing" to it }
                )
                if (privacyRows.isNotEmpty()) {
                    item { SectionHeader("Privacy") }
                    item {
                        SettingsCard {
                            privacyRows.forEachIndexed { index, (label, value) ->
                                DetailRow(label, visibilityLabel(value))
                                if (index < privacyRows.lastIndex) IndentedDivider()
                            }
                            Text(
                                "Manage visibility from your profile settings on $serverHost.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                item { AboutCard(serverHost, updateStatus, onCheckForUpdates, onOpenRelease) }
            }
        }
    }

    if (showMediaApps) {
        MediaAppsSheet(
            apps = launchableApps,
            selected = draftMediaApps,
            onSelectedChange = { draftMediaApps = it },
            onDismiss = { showMediaApps = false },
            onSave = {
                if (launchableApps.isNotEmpty() && draftMediaApps.containsAll(launchableApps.map { it.first })) {
                    store.resetMediaPackages()
                    savedMediaApps = null
                } else {
                    store.setSelectedMediaPackages(draftMediaApps)
                    savedMediaApps = draftMediaApps
                }
                showMediaApps = false
            }
        )
    }

    if (showAccentSheet) {
        AccentSheet(
            selected = AccentOption.fromKey(accentKey),
            onSelect = { onAccentChange(it.key) },
            onDismiss = { showAccentSheet = false }
        )
    }

    if (showServerDialog) {
        ServerDialog(
            currentUrl = serverUrl,
            onDismiss = { showServerDialog = false },
            onSave = { url ->
                showServerDialog = false
                if (url.trimEnd('/') != serverUrl.trimEnd('/')) onServerChange(url)
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            icon = { Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Sign out?") },
            text = {
                Text(
                    "Your encrypted session will be removed from this device. Listens already detected stay in the upload queue for this account.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutConfirm = false
                    onLogout()
                }) {
                    Text("Sign out", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showPreferredStreamingSheet) {
        PreferredStreamingServiceSheet(
            selectedKey = preferredStreamingKey,
            installed = installedStreaming,
            onSelect = { key ->
                preferredStreamingKey = key
                store.setPreferredStreamingServiceKey(key)
                showPreferredStreamingSheet = false
            },
            onDismiss = { showPreferredStreamingSheet = false }
        )
    }
}

@Composable
private fun ConnectHero(onRequestLogin: () -> Unit, onCreateAccount: () -> Unit) {
    ResonanceCard(
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
        contentPadding = PaddingValues(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            BrandMark(size = 38.dp, tint = MaterialTheme.colorScheme.primary)
        }
        Text("Bring your listening home.", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Sign in to keep a permanent, private record of what you play. Resonance will detect listens from your music apps and sync them automatically.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = onRequestLogin, modifier = Modifier.fillMaxWidth()) {
            Text("Connect account", modifier = Modifier.padding(vertical = 3.dp))
        }
        TextButton(
            onClick = onCreateAccount,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text("Create an account")
        }
    }
}

@Composable
private fun IdentityCard(
    username: String,
    displayName: String?,
    avatar: String?,
    profile: ResonanceApi.Profile?,
    pendingCount: Int,
    onOpenProfile: () -> Unit
) {
    val member = memberSince(profile?.createdAt)?.removePrefix("Member since ")
    ResonanceCard(
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(
                image = avatar,
                name = displayName ?: username,
                size = 84.dp
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = displayName ?: username,
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@$username",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill("Connected", icon = Icons.Rounded.CheckCircle)
                    if (profile?.isAdmin == true) {
                        StatusPill(
                            text = "Admin",
                            tint = Amber,
                            container = Amber.copy(alpha = 0.12f)
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            StatCell(
                value = profile?.scrobbleCount?.let(::formatCount) ?: "—",
                label = "Scrobbles",
                modifier = Modifier.weight(1f)
            )
            ProfileDivider()
            StatCell(
                value = if (pendingCount == 0) "0" else pendingCount.toString(),
                label = "Pending",
                modifier = Modifier.weight(1f),
                valueColor = if (pendingCount == 0) MaterialTheme.colorScheme.onBackground
                else Amber
            )
            ProfileDivider()
            StatCell(
                value = member ?: "—",
                label = "Member since",
                modifier = Modifier.weight(1.2f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Profile, history and now playing visibility are managed on the web.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onOpenProfile) {
                Icon(
                    Icons.Rounded.OpenInBrowser,
                    contentDescription = "View profile on the web",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun AboutCard(
    serverHost: String,
    updateStatus: AppUpdateStatus,
    onCheckForUpdates: () -> Unit,
    onOpenRelease: (String) -> Unit
) {
    val availableUpdate = (updateStatus as? AppUpdateStatus.Available)?.update
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloadProgress by remember { mutableIntStateOf(-1) }
    var downloadError by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader("About")
        ResonanceCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 5.dp)) {
            DetailRow("Version", BuildConfig.VERSION_NAME)
            IndentedDivider()
            DetailRow("API", serverHost)
            IndentedDivider()
            DetailRow("Typeface", "Maven Pro · SIL OFL")
            IndentedDivider()
            DetailRow("Licence", "AGPL-3.0-only")
            IndentedDivider()
            SettingRow(
                icon = Icons.Rounded.Info,
                title = "App updates",
                subtitle = when (updateStatus) {
                    AppUpdateStatus.Idle -> "Check GitHub releases for a newer version."
                    AppUpdateStatus.Checking -> "Checking the latest GitHub release…"
                    AppUpdateStatus.UpToDate -> "You're up to date."
                    AppUpdateStatus.Failed -> "Couldn't check. Tap to try again."
                    is AppUpdateStatus.Available -> "Version ${updateStatus.update.version} is available."
                },
                trailing = when {
                    updateStatus == AppUpdateStatus.Checking -> "Checking"
                    availableUpdate != null -> "View"
                    else -> "Check"
                },
                onClick = if (availableUpdate == null) {
                    onCheckForUpdates
                } else {
                    { onOpenRelease(availableUpdate.releasePageUrl) }
                }
            )
            val apkUrl = availableUpdate?.apkUrl
            if (apkUrl != null) {
                if (downloadProgress >= 0) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (downloadError != null) {
                    Text(text = downloadError!!, style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = {
                        if (downloadProgress >= 0) return@Button
                        downloadError = null
                        downloadProgress = 0
                        scope.launch {
                            val apk = GitHubUpdateChecker.downloadApk(context, apkUrl) {
                                downloadProgress = it
                            }
                            if (apk == null) {
                                downloadError = "Download failed — try again"
                                downloadProgress = -1
                            } else {
                                downloadProgress = -1
                                runCatching { GitHubUpdateChecker.installApk(context, apk) }
                                    .onFailure {
                                        downloadError = it.message ?: "Could not open installer"
                                    }
                            }
                        }
                    },
                    enabled = downloadProgress < 0,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (downloadProgress >= 0) "Downloading… $downloadProgress%" else "Download & install")
                }
            }
        }
    }
}

@Composable
private fun AppearanceCard(
    themeModeKey: String,
    accentKey: String,
    onThemeModeChange: (String) -> Unit,
    onAccentClick: () -> Unit,
    floatingNavigationBarEnabled: Boolean,
    onFloatingNavigationBarChange: (Boolean) -> Unit,
    dockStyleKey: String,
    onDockStyleChange: (String) -> Unit,
    floatingNavigationBarBlurRadiusDp: Int,
    onFloatingNavigationBarBlurRadiusChange: (Int) -> Unit,
    onFloatingNavigationBarBlurRadiusChangeFinished: (Int) -> Unit
) {
    val mode = ThemeMode.fromKey(themeModeKey)
    val accent = AccentOption.fromKey(accentKey)
    val dockStyle = DockStyle.fromKey(dockStyleKey)
    val blurEnabled = dockStyle != DockStyle.Solid
    ResonanceCard(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.BrightnessAuto, MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("Theme", style = MaterialTheme.typography.titleSmall)
                Text(
                    mode.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ThemeMode.all.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option.key == mode.key,
                    onClick = { onThemeModeChange(option.key) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = ThemeMode.all.size
                    ),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        activeContentColor = MaterialTheme.colorScheme.primary,
                        activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    label = {
                        Text(
                            option.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onAccentClick)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(Icons.Rounded.Palette, MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("Accent colour", style = MaterialTheme.typography.titleSmall)
                Text(
                    "${accent.label} · buttons, charts and highlights",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SwitchRow(
            icon = Icons.Rounded.Navigation,
            title = "Floating dock",
            subtitle = "Float the navigation dock above the bottom edge",
            checked = floatingNavigationBarEnabled,
            onCheckedChange = onFloatingNavigationBarChange
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.BlurOn, MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Dock material", style = MaterialTheme.typography.titleSmall)
                Text(
                    dockStyle.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            DockStyle.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option.key == dockStyle.key,
                    onClick = { onDockStyleChange(option.key) },
                    enabled = floatingNavigationBarEnabled,
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = DockStyle.entries.size
                    ),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        activeContentColor = MaterialTheme.colorScheme.primary,
                        activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    label = {
                        Text(
                            option.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, bottom = 2.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Blur radius",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "$floatingNavigationBarBlurRadiusDp dp",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                modifier = Modifier.padding(horizontal = 12.dp),
                value = floatingNavigationBarBlurRadiusDp.toFloat(),
                onValueChange = { onFloatingNavigationBarBlurRadiusChange(it.roundToInt()) },
                valueRange = 8f..48f,
                enabled = floatingNavigationBarEnabled && blurEnabled,
                onValueChangeFinished = {
                    onFloatingNavigationBarBlurRadiusChangeFinished(floatingNavigationBarBlurRadiusDp)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccentSheet(
    selected: AccentOption,
    onSelect: (AccentOption) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Text("Accent colour", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Sixteen curated accents, used across buttons, charts, highlights and your shared stats card. Applied instantly.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.fillMaxWidth().height(344.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                userScrollEnabled = true
            ) {
                gridItems(AccentOption.all, key = { it.key }) { option ->
                    AccentSwatch(
                        option = option,
                        selected = option == selected,
                        onClick = { onSelect(option) }
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Done") }
            }
        }
    }
}

@Composable
private fun ServerDialog(
    currentUrl: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var value by remember(currentUrl) { mutableStateOf(currentUrl) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save() {
        val normalized = ResonanceServer.normalize(value)
        if (normalized == null) {
            error = "Enter a valid instance URL, for example https://resonance.example.com"
            return
        }
        onSave(normalized)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Cloud, contentDescription = null) },
        title = { Text("Resonance server") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Use the official service or point the app at your own Resonance instance. Changing servers signs you out.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = {
                        value = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Instance URL") },
                    placeholder = { Text("https://resonance.example.com") },
                    isError = error != null,
                    supportingText = {
                        if (error != null) {
                            Text(error ?: "", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium
                )
                TextButton(
                    onClick = {
                        value = ResonanceServer.OFFICIAL
                        error = null
                    },
                    contentPadding = PaddingValues(horizontal = 0.dp)
                ) {
                    Text("Use official instance")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { save() }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AccentSwatch(option: AccentOption, selected: Boolean, onClick: () -> Unit) {
    val dark = LocalResonanceDarkTheme.current
    val dot = if (dark) option.primary else option.lightPrimary
    val selectedBackground = if (dark) option.container else option.lightContainer
    val selectedText = if (dark) option.soft else option.lightSoft
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (selected) selectedBackground
                else MaterialTheme.colorScheme.surfaceContainerLow
            )
            .border(
                width = 1.dp,
                color = if (selected) dot.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.outlineVariant,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(dot),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = if (dark) option.onPrimary else Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Text(
            text = option.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) selectedText else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetectionSettingsRows(
    detectionEnabled: Boolean,
    listenerConnected: Boolean,
    batteryOptimizationExempt: Boolean,
    signedIn: Boolean,
    onEnableDetection: () -> Unit,
    onReconnectListener: () -> Unit,
    onRequestBatteryOptimizationExemption: () -> Unit
) {
    SettingRow(
        icon = Icons.Rounded.GraphicEq,
        title = "Music detection",
        subtitle = when {
            !detectionEnabled -> if (signedIn) "Needs notification access" else "Grant notification access after signing in"
            !listenerConnected -> "Access granted · listener disconnected"
            else -> "Connected · listening for playback"
        },
        tint = if (detectionEnabled && listenerConnected) MaterialTheme.colorScheme.primary else Amber,
        trailing = when {
            !detectionEnabled -> "Enable"
            !listenerConnected -> "Reconnect"
            else -> "Manage"
        },
        onClick = if (detectionEnabled && !listenerConnected) onReconnectListener else onEnableDetection
    )
    IndentedDivider()
    SettingRow(
        icon = Icons.Rounded.BatteryChargingFull,
        title = "Background battery access",
        subtitle = if (batteryOptimizationExempt) {
            "Unrestricted · won't pause detection"
        } else {
            "Optimized · may pause detection in background"
        },
        tint = if (batteryOptimizationExempt) MaterialTheme.colorScheme.primary else Amber,
        trailing = if (batteryOptimizationExempt) "Allowed" else "Allow",
        onClick = onRequestBatteryOptimizationExemption
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    ResonanceCard(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.Top
    ) {
        content()
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailing: String? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 6.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, tint)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!trailing.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                trailing,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (onClick != null) {
            Spacer(Modifier.width(2.dp))
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DiscordPresenceRow(
    enabled: Boolean,
    installed: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    SwitchRow(
        icon = Icons.Rounded.Forum,
        title = "Discord Rich Presence",
        subtitle = when {
            enabled && !installed ->
                "Discord isn't installed. Install Discord to show your activity."
            enabled ->
                "Shown on Discord while a selected app is playing."
            else ->
                "Show the track playing in allowed apps on your Discord profile. Off by default."
        },
        checked = enabled,
        onCheckedChange = onCheckedChange
    )
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
private fun IconBadge(icon: ImageVector, tint: Color) {
    Box(
        Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(tint.copy(alpha = 0.11f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun IndentedDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 52.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    )
}

@Composable
private fun ProfileDivider() {
    Box(
        Modifier
            .padding(horizontal = 10.dp)
            .width(1.dp)
            .height(30.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaAppsSheet(
    apps: List<Pair<String, String>>,
    selected: Set<String>,
    onSelectedChange: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allSelected = apps.isNotEmpty() && selected.containsAll(apps.map { it.first })
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Scrobble from apps", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Video players, browsers and social feeds are never scrobbled, even if selected. Leave everything off to detect music apps automatically.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (apps.isEmpty()) {
                Text(
                    "No media apps were found on this device yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onSelectedChange(if (allSelected) emptySet() else apps.map { it.first }.toSet())
                        }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Select all",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    Checkbox(checked = allSelected, onCheckedChange = null)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LazyColumn(Modifier.heightIn(max = 390.dp)) {
                    items(apps, key = { it.first }) { (packageName, label) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onSelectedChange(
                                        if (packageName in selected) selected - packageName
                                        else selected + packageName
                                    )
                                }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Checkbox(
                                checked = packageName in selected,
                                onCheckedChange = { checked ->
                                    onSelectedChange(
                                        if (checked) selected + packageName
                                        else selected - packageName
                                    )
                                }
                            )
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Button(onClick = onSave, enabled = apps.isNotEmpty()) { Text("Save") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PreferredStreamingServiceSheet(
    selectedKey: String?,
    installed: Set<StreamingService>,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val autoDefault = StreamingLinkBuilder.defaultPreferredService(installed)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Preferred streaming app", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Shown first in the Listen row when viewing song details.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyColumn(Modifier.heightIn(max = 390.dp)) {
                item(key = "auto") {
                    StreamingChoiceRow(
                        title = "Automatic",
                        subtitle = autoDefault?.let { "First installed · ${it.displayName}" }
                            ?: "Default order",
                        selected = selectedKey == null,
                        onClick = { onSelect(null) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                items(StreamingService.entries, key = { it.key }) { service ->
                    StreamingChoiceRow(
                        title = service.displayName,
                        subtitle = if (service in installed) "Installed on this device" else "Opens in browser",
                        selected = selectedKey == service.key,
                        service = service,
                        onClick = { onSelect(service.key) }
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    }
}

@Composable
private fun StreamingChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    service: StreamingService? = null,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (service != null) {
            StreamingServiceIcon(
                service = service,
                modifier = Modifier.size(32.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private fun visibilityLabel(value: String): String = when (value) {
    "followers" -> "Followers"
    "friends" -> "Friends"
    "private" -> "Private"
    "public" -> "Public"
    else -> value.replaceFirstChar { it.uppercase() }
}

private fun discoverMediaApps(context: Context, packageManager: PackageManager, ownPackage: String): List<Pair<String, String>> {
    val mediaPackages = linkedSetOf<String>()
    // Only an app that exposes a media session can ever be scrobbled, so the chooser lists
    // music-category launchers, legacy MUSIC_PLAYER intents, media session services and known players.
    val mediaIntents = listOf(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC),
        Intent("android.intent.action.MUSIC_PLAYER")
    )
    mediaIntents.forEach { intent ->
        packageManager.queryIntentActivities(intent, 0).forEach { info ->
            info.activityInfo?.packageName?.let(mediaPackages::add)
        }
    }
    listOf(
        "android.media.browse.MediaBrowserService",
        "androidx.media3.session.MediaLibraryService",
        "androidx.media3.session.MediaSessionService"
    ).forEach { action ->
        packageManager.queryIntentServices(Intent(action), 0).forEach { info ->
            info.serviceInfo?.packageName?.let(mediaPackages::add)
        }
    }
    // A few players declare none of the above; include them when installed.
    packageManager.getInstalledApplications(0).forEach { info ->
        if (MediaApps.isKnownMusic(info.packageName)) mediaPackages += info.packageName
    }
    return mediaPackages
        .asSequence()
        .filter { it != ownPackage }
        .filter { MediaApps.isMusicApp(context, it) }
        .mapNotNull { packageName ->
            runCatching {
                packageName to packageManager.getApplicationLabel(
                    packageManager.getApplicationInfo(packageName, 0)
                ).toString()
            }.getOrNull()
        }
        .distinctBy { it.first }
        .sortedBy { it.second.lowercase() }
        .toList()
}
