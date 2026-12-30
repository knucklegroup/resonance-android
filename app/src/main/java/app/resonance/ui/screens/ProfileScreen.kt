package app.resonance.ui.screens

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Shield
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
import app.resonance.data.songdetails.StreamingLinkBuilder
import app.resonance.data.songdetails.StreamingService
import app.resonance.discord.DiscordPresence
import app.resonance.ui.components.Avatar
import app.resonance.ui.components.BrandMark
import app.resonance.ui.components.DestinationTitle
import app.resonance.ui.components.DetailRow
import app.resonance.ui.components.ResonanceCard
import app.resonance.ui.components.SectionHeader
import app.resonance.ui.components.ShimmerRefreshBar
import app.resonance.ui.components.StatCell
import app.resonance.ui.components.StatusPill
import app.resonance.ui.components.StreamingServiceIcon
import app.resonance.ui.components.detectInstalledStreamingServices
import app.resonance.ui.components.formatCount
import app.resonance.ui.components.memberSince
import app.resonance.ui.kit.RButton
import app.resonance.ui.kit.RCheckbox
import app.resonance.ui.kit.RDialog
import app.resonance.ui.kit.RGhostButton
import app.resonance.ui.kit.RHairline
import app.resonance.ui.kit.RIcon
import app.resonance.ui.kit.RIconButton
import app.resonance.ui.kit.RModalSheet
import app.resonance.ui.kit.RProgressBar
import app.resonance.ui.kit.RPullToRefresh
import app.resonance.ui.kit.RSegmentedControl
import app.resonance.ui.kit.RSlider
import app.resonance.ui.kit.RSurface
import app.resonance.ui.kit.RSwitch
import app.resonance.ui.kit.RText
import app.resonance.ui.kit.RTextField
import app.resonance.ui.theme.AccentOption
import app.resonance.ui.theme.Amber
import app.resonance.ui.theme.DockStyle
import app.resonance.ui.theme.LocalResonanceDarkTheme
import app.resonance.ui.theme.RTheme
import app.resonance.ui.theme.ThemeMode
import java.net.URLEncoder
import kotlin.math.roundToInt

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
            discoverMediaApps(context.packageManager, context.packageName) to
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
        savedMediaApps == null -> "All supported apps"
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

    RPullToRefresh(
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
                            RIconButton(onClick = backAction) {
                                RIcon(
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
                    ShimmerRefreshBar()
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
                                RText(
                                    "Scrobble after",
                                    style = RTheme.type.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                RText(
                                    "$scrobbleThresholdPercent%",
                                    style = RTheme.type.titleSmall,
                                    color = RTheme.colors.accent
                                )
                            }
                            RText(
                                "Percent of track played. Tracks with unknown duration use 4 minutes.",
                                style = RTheme.type.bodySmall,
                                color = RTheme.colors.inkMuted
                            )
                            RSlider(
                                modifier = Modifier.padding(horizontal = 4.dp),
                                value = scrobbleThresholdPercent.toFloat(),
                                onValueChange = {
                                    scrobbleThresholdPercent = ((it / 5f).roundToInt() * 5).coerceIn(10, 100)
                                },
                                valueRange = 10f..100f,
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
                            tint = if (pendingCount == 0) RTheme.colors.accent else Amber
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
                            tint = RTheme.colors.danger,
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
                            RText(
                                "Manage visibility from your profile settings on $serverHost.",
                                style = RTheme.type.bodySmall,
                                color = RTheme.colors.inkMuted,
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
        RDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = "Sign out?",
            text = "Your encrypted session will be removed from this device. Listens already detected stay in the upload queue for this account.",
            confirmLabel = "Sign out",
            confirmContainerColor = RTheme.colors.danger,
            confirmContentColor = RTheme.colors.onDanger,
            onConfirm = {
                showLogoutConfirm = false
                onLogout()
            },
            dismissLabel = "Cancel",
            onDismiss = { showLogoutConfirm = false }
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
        color = RTheme.colors.surfaceRaised,
        borderColor = RTheme.colors.accent.copy(alpha = 0.28f),
        contentPadding = PaddingValues(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(RTheme.colors.accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            BrandMark(size = 38.dp, tint = RTheme.colors.accent)
        }
        RText("Bring your listening home.", style = RTheme.type.headlineMedium)
        RText(
            "Sign in to keep a permanent, private record of what you play. Resonance will detect listens from your music apps and sync them automatically.",
            style = RTheme.type.bodyMedium,
            color = RTheme.colors.inkMuted
        )
        RButton(onClick = onRequestLogin, modifier = Modifier.fillMaxWidth()) {
            RText("Connect account", modifier = Modifier.padding(vertical = 2.dp))
        }
        RGhostButton(
            onClick = onCreateAccount,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            RText("Create an account")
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
        color = RTheme.colors.surfaceRaised,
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
                RText(
                    text = displayName ?: username,
                    style = RTheme.type.headlineMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                RText(
                    text = "@$username",
                    style = RTheme.type.bodyMedium,
                    color = RTheme.colors.inkMuted,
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
                            icon = Icons.Rounded.Shield,
                            tint = Amber,
                            container = Amber.copy(alpha = 0.12f)
                        )
                    }
                }
            }
        }
        RHairline(color = app.resonance.ui.theme.dividerHairlineColor())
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
                valueColor = if (pendingCount == 0) RTheme.colors.ink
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
            RText(
                "Profile, history and now playing visibility are managed on the web.",
                style = RTheme.type.bodySmall,
                color = RTheme.colors.inkMuted,
                modifier = Modifier.weight(1f)
            )
            RIconButton(onClick = onOpenProfile) {
                RIcon(
                    Icons.Rounded.OpenInBrowser,
                    contentDescription = "View profile on the web",
                    tint = RTheme.colors.accent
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
            DetailRow("Typeface", "Geist Sans")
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
                    RProgressBar(
                        progress = downloadProgress / 100f,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    )
                }
                if (downloadError != null) {
                    RText(
                        text = downloadError!!,
                        style = RTheme.type.bodySmall,
                        color = RTheme.colors.danger
                    )
                }
                RButton(
                    onClick = {
                        if (downloadProgress >= 0) return@RButton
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
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                ) {
                    RText(if (downloadProgress >= 0) "Downloading… $downloadProgress%" else "Download & install")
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
            IconBadge(Icons.Rounded.BrightnessAuto, RTheme.colors.accent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                RText("Theme", style = RTheme.type.titleSmall)
                RText(
                    mode.subtitle,
                    style = RTheme.type.bodySmall,
                    color = RTheme.colors.inkMuted
                )
            }
        }
        RSegmentedControl(
            options = ThemeMode.all.map { it.key to it.label },
            selected = mode.key,
            onSelect = onThemeModeChange
        )
        RHairline(color = RTheme.colors.hairline)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onAccentClick)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(Icons.Rounded.Palette, RTheme.colors.accent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                RText("Accent colour", style = RTheme.type.titleSmall)
                RText(
                    "${accent.label} · buttons, charts and highlights",
                    style = RTheme.type.bodySmall,
                    color = RTheme.colors.inkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(RTheme.colors.accent)
            )
            Spacer(Modifier.width(4.dp))
            RIcon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = RTheme.colors.inkMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        RHairline(color = RTheme.colors.hairline)
        SwitchRow(
            icon = Icons.Rounded.Navigation,
            title = "Floating dock",
            subtitle = "Float the navigation dock above the bottom edge",
            checked = floatingNavigationBarEnabled,
            onCheckedChange = onFloatingNavigationBarChange
        )
        RHairline(color = RTheme.colors.hairline)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.BlurOn, RTheme.colors.accent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                RText("Dock material", style = RTheme.type.titleSmall)
                RText(
                    dockStyle.subtitle,
                    style = RTheme.type.bodySmall,
                    color = RTheme.colors.inkMuted
                )
            }
        }
        RSegmentedControl(
            options = DockStyle.entries.map { it.key to it.label },
            selected = dockStyle.key,
            onSelect = onDockStyleChange,
            enabled = floatingNavigationBarEnabled
        )
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, bottom = 2.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RText(
                    "Blur radius",
                    style = RTheme.type.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                RText(
                    "$floatingNavigationBarBlurRadiusDp dp",
                    style = RTheme.type.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = RTheme.colors.accent
                )
            }
            RSlider(
                modifier = Modifier.padding(horizontal = 4.dp),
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

@Composable
private fun AccentSheet(
    selected: AccentOption,
    onSelect: (AccentOption) -> Unit,
    onDismiss: () -> Unit
) {
    RModalSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            RText("Accent colour", style = RTheme.type.headlineMedium)
            RText(
                "Sixteen curated accents, used across buttons, charts, highlights and your shared stats card. Applied instantly.",
                style = RTheme.type.bodyMedium,
                color = RTheme.colors.inkMuted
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
                RGhostButton(onClick = onDismiss) { RText("Done") }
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

    RDialog(
        onDismissRequest = onDismiss,
        title = "Resonance server",
        text = "Use the official service or point the app at your own Resonance instance. Changing servers signs you out.",
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RTextField(
                    value = value,
                    onValueChange = {
                        value = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = "Instance URL",
                    placeholder = "https://resonance.example.com",
                    singleLine = true
                )
                if (error != null) {
                    RText(
                        error.orEmpty(),
                        style = RTheme.type.bodySmall,
                        color = RTheme.colors.danger
                    )
                }
                RGhostButton(
                    onClick = {
                        value = ResonanceServer.OFFICIAL
                        error = null
                    },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 6.dp)
                ) {
                    RText("Use official instance")
                }
            }
        },
        confirmLabel = "Save",
        onConfirm = { save() },
        dismissLabel = "Cancel",
        onDismiss = onDismiss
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
                else RTheme.colors.surfaceHigh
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
                RIcon(
                    Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = if (dark) option.onPrimary else Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        RText(
            text = option.label,
            style = RTheme.type.labelMedium,
            color = if (selected) selectedText else RTheme.colors.inkMuted,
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
        tint = if (detectionEnabled && listenerConnected) RTheme.colors.accent else Amber,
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
        tint = if (batteryOptimizationExempt) RTheme.colors.accent else Amber,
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
    tint: Color = RTheme.colors.accent,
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
            RText(title, style = RTheme.type.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
            if (!subtitle.isNullOrBlank()) {
                RText(
                    subtitle,
                    style = RTheme.type.bodySmall,
                    color = RTheme.colors.inkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!trailing.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            RText(
                trailing,
                style = RTheme.type.labelMedium,
                color = RTheme.colors.inkMuted
            )
        }
        if (onClick != null) {
            Spacer(Modifier.width(2.dp))
            RIcon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = RTheme.colors.inkMuted,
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
        IconBadge(icon, RTheme.colors.accent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            RText(title, style = RTheme.type.titleSmall)
            RText(
                subtitle,
                style = RTheme.type.bodySmall,
                color = RTheme.colors.inkMuted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        RSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
private fun IconBadge(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(tint.copy(alpha = if (RTheme.dark) 0.15f else 0.11f)),
        contentAlignment = Alignment.Center
    ) {
        RIcon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun IndentedDivider() {
    RHairline(
        modifier = Modifier.padding(start = 56.dp),
        color = app.resonance.ui.theme.dividerHairlineColor()
    )
}

@Composable
private fun ProfileDivider() {
    Box(
        Modifier
            .padding(horizontal = 10.dp)
            .width(0.75.dp)
            .height(28.dp)
            .background(RTheme.colors.hairline)
    )
}

@Composable
private fun MediaAppsSheet(
    apps: List<Pair<String, String>>,
    selected: Set<String>,
    onSelectedChange: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val allSelected = apps.isNotEmpty() && selected.containsAll(apps.map { it.first })
    RModalSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RText("Scrobble from apps", style = RTheme.type.headlineMedium)
            RText(
                "Only apps that advertise audio/video playback or a media session are listed. Unselected apps are ignored.",
                style = RTheme.type.bodyMedium,
                color = RTheme.colors.inkMuted
            )
            if (apps.isEmpty()) {
                RText(
                    "No media apps were found on this device yet.",
                    style = RTheme.type.bodyMedium,
                    color = RTheme.colors.inkMuted,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                val toggleAll = {
                    onSelectedChange(if (allSelected) emptySet() else apps.map { it.first }.toSet())
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = toggleAll)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RText(
                        "Select all",
                        style = RTheme.type.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    RCheckbox(checked = allSelected, onCheckedChange = { toggleAll() })
                }
                RHairline(color = RTheme.colors.hairline)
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
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RText(
                                label,
                                style = RTheme.type.bodyLarge,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            RCheckbox(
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
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RGhostButton(onClick = onDismiss, contentColor = RTheme.colors.inkMuted) {
                    RText("Cancel")
                }
                RButton(
                    onClick = onSave,
                    enabled = apps.isNotEmpty(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    RText("Save")
                }
            }
        }
    }
}

@Composable
private fun PreferredStreamingServiceSheet(
    selectedKey: String?,
    installed: Set<StreamingService>,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val autoDefault = StreamingLinkBuilder.defaultPreferredService(installed)
    RModalSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RText("Preferred streaming app", style = RTheme.type.headlineMedium)
            RText(
                "Shown first in the Listen row when viewing song details.",
                style = RTheme.type.bodyMedium,
                color = RTheme.colors.inkMuted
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
                    RHairline(color = RTheme.colors.hairline)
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
                RGhostButton(onClick = onDismiss) { RText("Close") }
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
                    .background(RTheme.colors.surfaceHigh),
                contentAlignment = Alignment.Center
            ) {
                RIcon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = RTheme.colors.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            RText(title, style = RTheme.type.bodyLarge)
            RText(
                subtitle,
                style = RTheme.type.bodySmall,
                color = RTheme.colors.inkMuted
            )
        }
        if (selected) {
            RIcon(
                Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = RTheme.colors.accent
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

private fun discoverMediaApps(packageManager: PackageManager, ownPackage: String): List<Pair<String, String>> {
    val mediaPackages = linkedSetOf<String>()
    val mediaIntents = listOf(
        Intent(Intent.ACTION_VIEW).setType("audio/*"),
        Intent(Intent.ACTION_GET_CONTENT).setType("audio/*"),
        Intent(Intent.ACTION_VIEW).setType("video/*"),
        Intent(Intent.ACTION_GET_CONTENT).setType("video/*"),
        Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.APP_MUSIC")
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
    return mediaPackages
        .asSequence()
        .filter { it != ownPackage }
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
