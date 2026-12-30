package app.resonance.ui

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PeopleAlt
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PeopleAlt
import androidx.compose.material.icons.rounded.Person
import app.resonance.ui.kit.RButton
import app.resonance.ui.kit.RDialog
import app.resonance.ui.kit.RGhostButton
import app.resonance.ui.kit.RHairline
import app.resonance.ui.kit.RIcon
import app.resonance.ui.kit.RIconButton
import app.resonance.ui.kit.RModalSheet
import app.resonance.ui.kit.RSurface
import app.resonance.ui.kit.RText
import app.resonance.ui.kit.RTextField
import app.resonance.ui.theme.RTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import app.resonance.data.AppUpdateStatus
import app.resonance.data.ResonanceApi
import app.resonance.data.ResonanceServer
import app.resonance.data.SecureStore
import app.resonance.ui.components.InlineMessage
import app.resonance.ui.components.LiquidGlassBackdropLayer
import app.resonance.ui.components.LiquidGlassState
import app.resonance.ui.components.NowPlayingStrip
import app.resonance.ui.components.Wordmark
import app.resonance.ui.components.liquidGlassSource
import app.resonance.ui.components.rememberLiquidGlassState
import app.resonance.ui.screens.HistoryScreen
import app.resonance.ui.screens.HomeScreen
import app.resonance.ui.screens.ArtistPage
import app.resonance.ui.screens.OwnProfilePage
import app.resonance.ui.screens.CommunityScreen
import app.resonance.ui.screens.ProfileScreen
import app.resonance.ui.screens.StatsScreen
import app.resonance.ui.theme.DockStyle
import app.resonance.ui.theme.LocalResonanceDarkTheme
import app.resonance.ui.theme.cardRimColor
import app.resonance.ui.theme.dividerHairlineColor
import app.resonance.ui.components.pressFeedback
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.absoluteValue

private data class Destination(
    val id: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private const val ProfileDestinationId = 3
private const val CommunityDestinationId = 4

// Keep the original destination IDs stable because the selected tab is saveable state.
private val Destinations = listOf(
    Destination(0, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    Destination(1, "Stats", Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    Destination(2, "History", Icons.Rounded.History, Icons.Outlined.History),
    Destination(CommunityDestinationId, "Friends", Icons.Rounded.PeopleAlt, Icons.Outlined.PeopleAlt),
    Destination(ProfileDestinationId, "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
)

@Composable
private fun AppBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(RTheme.colors.surface)
            .navigationBarsPadding()
            .height(64.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Destinations.forEach { destination ->
            val active = selected == destination.id
            val tint by animateColorAsState(
                targetValue = if (active) RTheme.colors.accent else RTheme.colors.inkMuted,
                animationSpec = tween(durationMillis = 150, easing = DockEaseOut),
                label = "nav-tint-${destination.id}"
            )
            val pillAlpha by animateColorAsState(
                targetValue = if (active) RTheme.colors.accent.copy(alpha = 0.14f) else Color.Transparent,
                animationSpec = tween(durationMillis = 150, easing = DockEaseOut),
                label = "nav-pill-${destination.id}"
            )
            val interactionSource = remember { MutableInteractionSource() }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 6.dp, horizontal = 2.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(pillAlpha)
                    .pressFeedback(interactionSource, pressedScale = 0.93f, hoverScale = 1.02f)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelect(destination.id) }
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
            ) {
                RIcon(
                    imageVector = if (active) destination.selectedIcon else destination.unselectedIcon,
                    contentDescription = destination.label,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
                RText(
                    text = destination.label,
                    style = RTheme.type.labelSmall.copy(fontSize = 10.5.sp),
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private val DockEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Makes horizontal swipes that start on the bottom bar move the pager too, so
 * dragging across the dock feels the same as dragging across the page content.
 * Taps are left untouched so the destination buttons still work.
 */
@Composable
private fun Modifier.swipeToChangePage(pagerState: PagerState): Modifier {
    val scope = rememberCoroutineScope()
    return pointerInput(pagerState) {
        val distanceThreshold = 12.dp.toPx()
        // Roughly 220 dp/s: a short, deliberate flick counts even if it barely
        // travels, while a slow drag still needs the distance threshold.
        val minFling = 220.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val velocity = VelocityTracker()
            velocity.addPosition(down.uptimeMillis, down.position)
            var totalX = 0f
            var totalY = 0f
            var dragging: Boolean? = null
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                velocity.addPosition(change.uptimeMillis, change.position)
                val dx = change.positionChange().x
                val dy = change.positionChange().y
                if (dragging == null) {
                    totalX += dx
                    totalY += dy
                    val slop = viewConfiguration.touchSlop
                    if (abs(totalX) > slop || abs(totalY) > slop) {
                        dragging = abs(totalX) > abs(totalY) * 1.2f
                        if (dragging == false) break
                    }
                }
                if (dragging == true) {
                    change.consume()
                }
            }
            if (dragging == true) {
                val velocityX = velocity.calculateVelocity().x
                val flung = abs(velocityX) >= minFling
                if (flung || abs(totalX) >= distanceThreshold) {
                    val forward = if (flung) velocityX < 0f else totalX < 0f
                    val page = pagerState.currentPage
                    val lastPage = (pagerState.pageCount - 1).coerceAtLeast(0)
                    val target = (if (forward) page + 1 else page - 1)
                        .coerceIn(0, lastPage)
                    if (target != page) {
                        scope.launch {
                            pagerState.animateScrollToPage(
                                page = target,
                                animationSpec = tween(durationMillis = 220, easing = DockEaseOut)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingDockBar(
    pagerState: PagerState,
    dockStyle: DockStyle,
    onSelectPage: (Int) -> Unit
) {
    val dark = LocalResonanceDarkTheme.current
    val density = LocalDensity.current
    val count = Destinations.size
    val currentPage by remember(pagerState) { derivedStateOf { pagerState.currentPage } }
    // Concentric with FloatingMaterialPanel (28.dp outer - 6.dp padding = 22.dp pill).
    val pillShape = RoundedCornerShape(22.dp)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        val slotWidth = maxWidth / count
        val slotWidthPx = with(density) { slotWidth.toPx() }
        val pillBrush = when (dockStyle) {
            DockStyle.LiquidGlass -> Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (dark) 0.19f else 0.82f),
                    Color.White.copy(alpha = if (dark) 0.10f else 0.56f)
                )
            )
            DockStyle.Frosted, DockStyle.Solid -> Brush.verticalGradient(
                listOf(
                    RTheme.colors.surfaceHigh,
                    RTheme.colors.surfaceHigh
                )
            )
        }
        val pillShadow = if (dockStyle == DockStyle.LiquidGlass) {
            if (dark) 0.dp else 4.dp
        } else 0.dp

        // Read pagerState offset inside graphicsLayer so swiping never triggers recomposition.
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val progress = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                        .coerceIn(0f, (count - 1).toFloat())
                    translationX = slotWidthPx * progress
                    shadowElevation = pillShadow.toPx()
                    shape = pillShape
                    clip = true
                }
                .width(slotWidth)
                .fillMaxHeight()
                .background(pillBrush)
        ) {
            if (dockStyle == DockStyle.LiquidGlass) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (dark) 0.16f else 0.42f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Destinations.forEachIndexed { pageIndex, destination ->
                val active = currentPage == pageIndex
                val contentColor by animateColorAsState(
                    targetValue = if (active) RTheme.colors.accent
                    else RTheme.colors.inkMuted,
                    animationSpec = tween(durationMillis = 150, easing = DockEaseOut),
                    label = "dock-content-${destination.id}"
                )
                val interactionSource = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pressFeedback(interactionSource, pressedScale = 0.90f, hoverScale = 1.03f)
                        .clip(pillShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelectPage(pageIndex) }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                ) {
                    RIcon(
                        imageVector = if (active) destination.selectedIcon else destination.unselectedIcon,
                        contentDescription = destination.label,
                        tint = contentColor,
                        modifier = Modifier.size(21.dp)
                    )
                    RText(
                        text = destination.label,
                        style = RTheme.type.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalHazeApi::class)
private fun FloatingMaterialPanel(
    modifier: Modifier,
    shape: RoundedCornerShape,
    cornerRadiusDp: Int,
    hazeState: HazeState,
    liquidGlassState: LiquidGlassState,
    dockStyle: DockStyle,
    blurRadiusDp: Int,
    content: @Composable () -> Unit
) {
    val dark = LocalResonanceDarkTheme.current
    val pageBackground = RTheme.colors.canvas
    val surface = RTheme.colors.surface
    val useNativeLiquidGlass = dockStyle == DockStyle.LiquidGlass &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val useHaze = dockStyle == DockStyle.Frosted ||
        (dockStyle == DockStyle.LiquidGlass && !useNativeLiquidGlass)

    val liquidTint = if (dark) {
        Color(0xFF12141B).copy(alpha = 0.28f)
    } else {
        Color(0xFFFFFFFF).copy(alpha = 0.30f)
    }

    val hazeStyle = remember(pageBackground, surface, blurRadiusDp, dockStyle, dark) {
        when (dockStyle) {
            DockStyle.LiquidGlass -> HazeStyle(
                backgroundColor = pageBackground,
                tint = HazeTint(liquidTint),
                blurRadius = (blurRadiusDp * 0.52f).coerceIn(8f, 20f).dp,
                noiseFactor = 0f,
                fallbackTint = HazeTint(surface.copy(alpha = 0.86f))
            )
            DockStyle.Frosted -> HazeStyle(
                backgroundColor = pageBackground,
                tint = HazeTint(surface.copy(alpha = 0.72f)),
                blurRadius = blurRadiusDp.dp,
                noiseFactor = 0f,
                fallbackTint = HazeTint(surface.copy(alpha = 0.92f))
            )
            DockStyle.Solid -> HazeStyle(
                backgroundColor = surface,
                tint = HazeTint(surface),
                blurRadius = 0.dp,
                noiseFactor = 0f,
                fallbackTint = HazeTint(surface)
            )
        }
    }

    val glassShadow = when (dockStyle) {
        DockStyle.LiquidGlass -> if (dark) 18.dp else 14.dp
        DockStyle.Frosted -> 10.dp
        DockStyle.Solid -> 8.dp
    }

    RSurface(
        modifier = modifier
            .graphicsLayer {
                shadowElevation = glassShadow.toPx()
                this.shape = shape
                clip = false
                ambientShadowColor = Color.Black.copy(alpha = if (dark) 0.55f else 0.16f)
                spotShadowColor = Color.Black.copy(alpha = if (dark) 0.65f else 0.20f)
            }
            .clip(shape)
            .then(
                if (useHaze) {
                    Modifier.hazeEffect(state = hazeState, style = hazeStyle) {
                        inputScale = HazeInputScale.Fixed(0.5f)
                    }
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = if (useNativeLiquidGlass || useHaze) Color.Transparent else surface,
        contentColor = RTheme.colors.ink,
        shadowElevation = 0.dp
    ) {
        Box(modifier = Modifier.height(IntrinsicSize.Min)) {
            if (useNativeLiquidGlass) {
                LiquidGlassBackdropLayer(
                    state = liquidGlassState,
                    cornerRadius = cornerRadiusDp.dp,
                    blurRadiusDp = blurRadiusDp,
                    darkTheme = dark,
                    tintColor = liquidTint,
                    modifier = Modifier.matchParentSize()
                )
            } else if (dockStyle == DockStyle.LiquidGlass) {
                // Soft fallback Fresnel glaze on API < 33 so Liquid Glass stays luminous.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (dark) 0.12f else 0.36f),
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (dark) 0.04f else 0.16f)
                                )
                            )
                        )
                )
            }
            Box(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
fun ResonanceApp(
    store: SecureStore,
    accentKey: String,
    onAccentChange: (String) -> Unit,
    themeModeKey: String,
    onThemeModeChange: (String) -> Unit,
    serverUrl: String,
    onServerChange: (String) -> Unit,
    detectionAccessGranted: () -> Boolean,
    listenerConnected: Boolean,
    batteryOptimizationExempt: Boolean,
    onRequestBatteryOptimizationExemption: () -> Unit,
    onReconnectListener: () -> Unit,
    updateStatus: AppUpdateStatus,
    onCheckForUpdates: () -> Unit,
    onOpenRelease: (String) -> Unit,
    onLogin: (String, String, (Result<ResonanceApi.Session>) -> Unit) -> Unit,
    onLogout: () -> Unit,
    onEnableDetection: () -> Unit,
    onOpenWebsite: () -> Unit
) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val initialPage = remember {
        Destinations.indexOfFirst { it.id == selected }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { Destinations.size }
    )
    val scope = rememberCoroutineScope()
    val navigateToDestination: (Int) -> Unit = { destinationId ->
        val pageIndex = Destinations.indexOfFirst { it.id == destinationId }
        if (pageIndex >= 0) {
            selected = destinationId
            scope.launch {
                pagerState.animateScrollToPage(
                    page = pageIndex,
                    animationSpec = tween(durationMillis = 240, easing = DockEaseOut)
                )
            }
        }
    }
    LaunchedEffect(pagerState.currentPage) {
        selected = Destinations[pagerState.currentPage].id
    }
    var dismissedUpdateVersion by rememberSaveable { mutableStateOf<String?>(null) }
    var username by remember { mutableStateOf(store.username()) }
    var displayName by remember { mutableStateOf(store.displayName()) }
    var avatar by remember { mutableStateOf(store.avatar()) }
    var profile by remember { mutableStateOf<ResonanceApi.Profile?>(null) }
    var profileLoading by remember { mutableStateOf(false) }
    var profileRefreshKey by remember { mutableIntStateOf(0) }
    var showLogin by remember { mutableStateOf(false) }
    var showBatteryPrompt by rememberSaveable {
        mutableStateOf(!store.batteryOptimizationPromptShown() && !batteryOptimizationExempt)
    }
    var pendingCount by remember { mutableIntStateOf(store.pendingCount()) }
    var floatingNavigationBarEnabled by remember {
        mutableStateOf(store.floatingNavigationBarEnabled())
    }
    var dockStyleKey by remember {
        mutableStateOf(store.dockStyleKey())
    }
    var floatingNavigationBarBlurRadiusDp by remember {
        mutableIntStateOf(store.floatingNavigationBarBlurRadiusDp())
    }
    // Stack of artist pages so "similar artists" can be explored and Back retraces the journey.
    var artistStack by rememberSaveable(
        stateSaver = listSaver(save = { it }, restore = { it })
    ) { mutableStateOf(emptyList<String>()) }

    val dockStyle = remember(dockStyleKey) { DockStyle.fromKey(dockStyleKey) }
    val useNativeLiquidGlass = floatingNavigationBarEnabled &&
        dockStyle == DockStyle.LiquidGlass &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val useHazeBlur = floatingNavigationBarEnabled &&
        (dockStyle == DockStyle.Frosted || (dockStyle == DockStyle.LiquidGlass && !useNativeLiquidGlass))
    val nowPlaying = rememberNowPlaying()
    var nowPlayingArtwork by remember { mutableStateOf<String?>(null) }
    val detectionEnabled = detectionAccessGranted()
    val hazeState = rememberHazeState()
    val liquidGlassState = rememberLiquidGlassState()
    val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val floatingBarBottomPadding = if (floatingNavigationBarEnabled) {
        navBarBottomInset + 84.dp + if (nowPlaying != null) 60.dp else 0.dp
    } else {
        0.dp
    }

    LaunchedEffect(username, profileRefreshKey) {
        val account = username
        val token = store.token()
        if (account == null || token == null) {
            profile = null
            profileLoading = false
            return@LaunchedEffect
        }
        profileLoading = true
        val result = withContext(Dispatchers.IO) {
            runCatching { ResonanceApi().profile(token, account) }
        }
        result.onSuccess { fresh ->
            profile = fresh
            displayName = fresh.displayName
            avatar = fresh.avatar
            store.updateIdentity(fresh.displayName, fresh.avatar)
        }
        profileLoading = false
    }

    LaunchedEffect(username) {
        while (true) {
            pendingCount = store.pendingCount()
            delay(5_000L)
        }
    }

    LaunchedEffect(username, nowPlaying?.key) {
        val current = nowPlaying
        val account = username
        if (current == null || account == null) {
            nowPlayingArtwork = null
            return@LaunchedEffect
        }
        val cached = store.cachedArtworkUrls(account)[current.key]
        if (!cached.isNullOrBlank()) {
            nowPlayingArtwork = cached
            return@LaunchedEffect
        }
        val token = store.token() ?: return@LaunchedEffect
        val resolved = withContext(Dispatchers.IO) {
            runCatching {
                ResonanceApi().artwork(token, current.artist, current.track, current.album)
            }.getOrNull()
        }
        if (!resolved.isNullOrBlank()) {
            nowPlayingArtwork = resolved
            store.saveArtworkUrls(account, mapOf(current.key to resolved))
        }
    }

    val statusTopInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val layoutDirection = LocalLayoutDirection.current
    val navStartInset = WindowInsets.navigationBars.asPaddingValues().calculateStartPadding(layoutDirection)
    val navEndInset = WindowInsets.navigationBars.asPaddingValues().calculateEndPadding(layoutDirection)

    Box(
        Modifier
            .fillMaxSize()
            .background(RTheme.colors.canvas)
    ) {
        Column(Modifier.fillMaxSize()) {
            val topInset = statusTopInset
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(
                        when {
                            useNativeLiquidGlass -> Modifier.liquidGlassSource(liquidGlassState)
                            useHazeBlur -> Modifier.hazeSource(hazeState)
                            else -> Modifier
                        }
                    )
                    .background(RTheme.colors.canvas)
                    .padding(start = navStartInset, end = navEndInset)
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 0
                ) { pageIndex ->
                    val pageId = Destinations[pageIndex].id
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            // Profile surfaces draw their own top inset so the banner
                            // can sit behind the status bar while it stays visible.
                            .then(
                                if (pageId == ProfileDestinationId || pageId == CommunityDestinationId) {
                                    Modifier
                                } else {
                                    Modifier.padding(top = topInset)
                                }
                            )
                            .graphicsLayer {
                                val pageOffset = ((pagerState.currentPage - pageIndex) +
                                    pagerState.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                                alpha = lerp(0.84f, 1f, 1f - pageOffset)
                                val scale = lerp(0.988f, 1f, 1f - pageOffset)
                                scaleX = scale
                                scaleY = scale
                            }
                    ) {
                        when (Destinations[pageIndex].id) {
                            0 -> HomeScreen(
                                store = store,
                                username = username,
                                displayName = displayName,
                                avatar = avatar,
                                nowPlaying = nowPlaying,
                                nowPlayingArtwork = nowPlayingArtwork,
                                floatingBarBottomPadding = floatingBarBottomPadding,
                                detectionEnabled = detectionEnabled,
                                listenerConnected = listenerConnected,
                                onEnableDetection = onEnableDetection,
                                onReconnectListener = onReconnectListener,
                                onRequestLogin = { showLogin = true },
                                onOpenProfile = { navigateToDestination(ProfileDestinationId) },
                                onOpenHistory = { navigateToDestination(2) },
                                onOpenStats = { navigateToDestination(1) },
                                onOpenArtist = { name -> artistStack = artistStack + name }
                            )
                            1 -> StatsScreen(
                                store = store,
                                username = username,
                                serverHost = ResonanceServer.hostLabel(serverUrl),
                                floatingBarBottomPadding = floatingBarBottomPadding,
                                onRequestLogin = { showLogin = true }
                            )
                            2 -> HistoryScreen(
                                store = store,
                                username = username,
                                floatingBarBottomPadding = floatingBarBottomPadding,
                                onRequestLogin = { showLogin = true },
                                onOpenArtist = { name -> artistStack = artistStack + name }
                            )
                            ProfileDestinationId -> OwnProfilePage(
                                store = store,
                                topInset = topInset,
                                username = username,
                                displayName = displayName,
                                avatar = avatar,
                                profile = profile,
                                profileLoading = profileLoading,
                                nowPlaying = nowPlaying,
                                nowPlayingArtwork = nowPlayingArtwork,
                                floatingBarBottomPadding = floatingBarBottomPadding,
                                isActivePage = pagerState.currentPage == pageIndex,
                                onRefreshAccountProfile = { profileRefreshKey++ },
                                settingsContent = { onBack ->
                                    ProfileScreen(
                                        store = store,
                                        username = username,
                                        displayName = displayName,
                                        avatar = avatar,
                                        profile = profile,
                                        profileLoading = profileLoading,
                                        pendingCount = pendingCount,
                                        detectionEnabled = detectionEnabled,
                                        listenerConnected = listenerConnected,
                                        batteryOptimizationExempt = batteryOptimizationExempt,
                                        onRequestBatteryOptimizationExemption = onRequestBatteryOptimizationExemption,
                                        onReconnectListener = onReconnectListener,
                                        accentKey = accentKey,
                                        onAccentChange = onAccentChange,
                                        themeModeKey = themeModeKey,
                                        onThemeModeChange = onThemeModeChange,
                                        floatingNavigationBarEnabled = floatingNavigationBarEnabled,
                                        onFloatingNavigationBarChange = {
                                            floatingNavigationBarEnabled = it
                                            store.setFloatingNavigationBarEnabled(it)
                                        },
                                        dockStyleKey = dockStyleKey,
                                        onDockStyleChange = {
                                            dockStyleKey = it
                                            store.setDockStyleKey(it)
                                        },
                                        floatingNavigationBarBlurRadiusDp = floatingNavigationBarBlurRadiusDp,
                                        onFloatingNavigationBarBlurRadiusChange = {
                                            floatingNavigationBarBlurRadiusDp = it
                                        },
                                        onFloatingNavigationBarBlurRadiusChangeFinished = {
                                            store.setFloatingNavigationBarBlurRadiusDp(it)
                                        },
                                        floatingBarBottomPadding = floatingBarBottomPadding,
                                        serverUrl = serverUrl,
                                        onServerChange = { url ->
                                            onServerChange(url)
                                            username = null
                                            displayName = null
                                            avatar = null
                                            profile = null
                                            profileLoading = false
                                            navigateToDestination(0)
                                        },
                                        onEnableDetection = onEnableDetection,
                                        onOpenWebsite = onOpenWebsite,
                                        onRequestLogin = { showLogin = true },
                                        updateStatus = updateStatus,
                                        onCheckForUpdates = onCheckForUpdates,
                                        onOpenRelease = onOpenRelease,
                                        onRefreshProfile = { profileRefreshKey++ },
                                        onLogout = {
                                            onLogout()
                                            username = null
                                            displayName = null
                                            avatar = null
                                            profile = null
                                            navigateToDestination(0)
                                        },
                                        onBack = onBack
                                    )
                                }
                            )
                            else -> CommunityScreen(
                                store = store,
                                topInset = topInset,
                                username = username,
                                floatingBarBottomPadding = floatingBarBottomPadding,
                                onRequestLogin = { showLogin = true },
                                isActivePage = pagerState.currentPage == pageIndex,
                                onOpenArtist = { name -> artistStack = artistStack + name }
                            )
                        }
                    }
                }
            }

            if (!floatingNavigationBarEnabled) {
                Column(Modifier.swipeToChangePage(pagerState)) {
                    if (nowPlaying != null) {
                        NowPlayingStrip(
                            nowPlaying = nowPlaying,
                            artwork = nowPlayingArtwork,
                            onClick = { navigateToDestination(0) }
                        )
                    }
                    RHairline(color = dividerHairlineColor())
                    AppBottomBar(selected) { navigateToDestination(it) }
                }
            }
        }

        if (floatingNavigationBarEnabled) {
            val dark = LocalResonanceDarkTheme.current
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .swipeToChangePage(pagerState),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FloatingMaterialPanel(
                    modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    cornerRadiusDp = 28,
                    hazeState = hazeState,
                    liquidGlassState = liquidGlassState,
                    dockStyle = dockStyle,
                    blurRadiusDp = floatingNavigationBarBlurRadiusDp
                ) {
                    Column {
                        if (nowPlaying != null) {
                            NowPlayingStrip(
                                nowPlaying = nowPlaying,
                                artwork = nowPlayingArtwork,
                                onClick = { navigateToDestination(0) },
                                floating = true
                            )
                            RHairline(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = if (dockStyle == DockStyle.LiquidGlass) {
                                    Color.White.copy(alpha = if (dark) 0.12f else 0.36f)
                                } else {
                                    dividerHairlineColor()
                                }
                            )
                        }
                        FloatingDockBar(
                            pagerState = pagerState,
                            dockStyle = dockStyle,
                            onSelectPage = { pageIndex ->
                                navigateToDestination(Destinations[pageIndex].id)
                            }
                        )
                    }
                }
            }
        }

        val openArtistName = artistStack.lastOrNull()
        if (openArtistName != null) {
            ArtistPage(
                artistName = openArtistName,
                username = username,
                store = store,
                onBack = { artistStack = artistStack.dropLast(1) },
                onOpenArtist = { name -> artistStack = artistStack + name }
            )
        }
    }

    if (showLogin) {
        LoginSheet(
            onDismiss = { showLogin = false },
            onLogin = onLogin,
            onLoggedIn = { session ->
                username = session.username
                displayName = session.displayName
                avatar = session.avatar
                showLogin = false
                if (selected != CommunityDestinationId) {
                    navigateToDestination(ProfileDestinationId)
                }
            },
            onOpenWebsite = onOpenWebsite
        )
    }

    val availableUpdate = (updateStatus as? AppUpdateStatus.Available)?.update
    if (availableUpdate != null && dismissedUpdateVersion != availableUpdate.version) {
        RDialog(
            onDismissRequest = { dismissedUpdateVersion = availableUpdate.version },
            title = "Update available",
            text = "Resonance ${availableUpdate.version} is available. Open the official release page to download it. Android will handle installation and security checks.",
            confirmLabel = "Open release",
            onConfirm = {
                dismissedUpdateVersion = availableUpdate.version
                onOpenRelease(availableUpdate.releasePageUrl)
            },
            dismissLabel = "Later",
            onDismiss = { dismissedUpdateVersion = availableUpdate.version }
        )
    }

    if (showBatteryPrompt && !batteryOptimizationExempt) {
        RDialog(
            onDismissRequest = {
                store.setBatteryOptimizationPromptShown(true)
                showBatteryPrompt = false
            },
            title = "Keep music detection running",
            text = "Android battery optimization can stop Resonance from seeing what's playing in the background. Allow unrestricted battery usage for reliable scrobbling.",
            confirmLabel = "Allow",
            onConfirm = {
                store.setBatteryOptimizationPromptShown(true)
                showBatteryPrompt = false
                onRequestBatteryOptimizationExemption()
            },
            dismissLabel = "Not now",
            onDismiss = {
                store.setBatteryOptimizationPromptShown(true)
                showBatteryPrompt = false
            }
        )
    }
}

@Composable
private fun LoginSheet(
    onDismiss: () -> Unit,
    onLogin: (String, String, (Result<ResonanceApi.Session>) -> Unit) -> Unit,
    onLoggedIn: (ResonanceApi.Session) -> Unit,
    onOpenWebsite: () -> Unit
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }

    fun submit() {
        if (busy || username.isBlank() || password.isBlank()) return
        busy = true
        error = null
        onLogin(username.trim(), password) { result ->
            busy = false
            result.onSuccess { session ->
                password = ""
                onLoggedIn(session)
            }.onFailure {
                error = it.message ?: "Unable to sign in"
            }
        }
    }

    LaunchedEffect(Unit) {
        delay(280L)
        runCatching { focusRequester.requestFocus() }
    }

    RModalSheet(
        onDismissRequest = { if (!busy) onDismiss() },
        dismissEnabled = !busy
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Wordmark()
            RText("Welcome back", style = RTheme.type.headlineMedium)
            RText(
                "Sign in to sync your listening history, stats and recommendations.",
                style = RTheme.type.bodyMedium,
                color = RTheme.colors.inkMuted
            )
            RTextField(
                value = username,
                onValueChange = { username = it; error = null },
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                label = "Username",
                placeholder = "Enter your username",
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                )
            )
            RTextField(
                value = password,
                onValueChange = { password = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                label = "Password",
                placeholder = "Enter your password",
                singleLine = true,
                visualTransformation = if (passwordVisible) VisualTransformation.None
                else PasswordVisualTransformation(),
                trailingIcon = {
                    RIconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier.size(36.dp)
                    ) {
                        RIcon(
                            if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            tint = RTheme.colors.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submit() })
            )
            if (error != null) {
                InlineMessage(error ?: "", error = true)
            }
            RButton(
                onClick = { submit() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(top = 2.dp),
                shape = RoundedCornerShape(14.dp),
                enabled = !busy && username.isNotBlank() && password.isNotBlank(),
                loading = busy
            ) {
                RText("Sign in")
            }
            RGhostButton(
                onClick = onOpenWebsite,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                RText("Create an account on ${ResonanceServer.hostLabel()}")
            }
        }
    }
}
