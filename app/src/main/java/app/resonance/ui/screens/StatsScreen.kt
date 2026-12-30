package app.resonance.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import app.resonance.ui.kit.RGhostButton
import app.resonance.ui.kit.RHairline
import app.resonance.ui.kit.RIcon
import app.resonance.ui.kit.RLoadingDots
import app.resonance.ui.kit.RProgressBar
import app.resonance.ui.kit.RPullToRefresh
import app.resonance.ui.kit.RSurface
import app.resonance.ui.kit.RText
import app.resonance.ui.theme.RTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.resonance.data.ResonanceApi
import app.resonance.data.SecureStore
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import app.resonance.ui.components.DestinationTitle
import app.resonance.ui.components.EmptyState
import app.resonance.ui.components.Eyebrow
import app.resonance.ui.components.InlineMessage
import app.resonance.ui.components.PeriodSelector
import app.resonance.ui.components.ResonanceCard
import app.resonance.ui.components.SectionHeader
import app.resonance.ui.components.ShimmerRefreshBar
import app.resonance.ui.components.StatCell
import app.resonance.ui.components.StatsPortraitSkeleton
import app.resonance.ui.components.StatusPill
import app.resonance.ui.components.formatCount
import app.resonance.ui.components.formatMinutes
import app.resonance.ui.share.renderStatsCard
import app.resonance.ui.share.shareStatsCard
import app.resonance.ui.theme.Amber
import app.resonance.ui.theme.LocalResonanceDarkTheme
import app.resonance.ui.theme.dividerHairlineColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PeriodOptions = listOf(
    "day" to "Day",
    "week" to "Week",
    "month" to "Month",
    "year" to "Year",
    "all" to "All"
)

@Composable
fun StatsScreen(
    store: SecureStore,
    username: String?,
    serverHost: String,
    floatingBarBottomPadding: Dp,
    onRequestLogin: () -> Unit
) {
    var period by rememberSaveable { mutableStateOf("month") }
    var recap by remember { mutableStateOf<JSONObject?>(null) }
    var loading by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var sharing by remember { mutableStateOf(false) }
    var shareError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accentColor = RTheme.colors.accent
    val darkTheme = LocalResonanceDarkTheme.current

    val retry: () -> Unit = {
        refreshing = true
        refreshKey++
    }

    val shareStats: () -> Unit = share@{
        val data = recap
        val account = username
        if (data == null || account == null || sharing) return@share
        sharing = true
        shareError = null
        val cardPeriod = period
        val cardDisplayName = store.displayName()
        scope.launch {
            val bitmap = withContext(Dispatchers.Default) {
                runCatching {
                    renderStatsCard(
                        context = context,
                        data = data,
                        period = cardPeriod,
                        username = account,
                        displayName = cardDisplayName,
                        accent = accentColor,
                        darkTheme = darkTheme,
                        serverHost = serverHost
                    )
                }.getOrNull()
            }
            if (bitmap == null) {
                shareError = "Couldn't create your stats card."
                sharing = false
                return@launch
            }
            val shared = runCatching { shareStatsCard(context, bitmap) }.isSuccess
            if (!shared) shareError = "No app is available to share the card."
            sharing = false
        }
    }

    LaunchedEffect(username, period, refreshKey) {
        val token = store.token()
        if (username == null || token == null) {
            recap = null
            loading = false
            refreshing = false
            return@LaunchedEffect
        }
        recap = store.cachedWrapped(username, period)
        loading = true
        error = null
        val result = withContext(Dispatchers.IO) {
            runCatching { ResonanceApi().wrapped(token, username, period) }
        }
        result.onSuccess {
            recap = it
            store.saveWrapped(username, period, it)
        }.onFailure {
            error = it.message ?: "Unable to load your statistics"
        }
        loading = false
        refreshing = false
    }

    RPullToRefresh(
        isRefreshing = refreshing,
        onRefresh = retry,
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                DestinationTitle(
                    title = "Statistics",
                    subtitle = "A portrait of your listening",
                    trailing = {
                        if (recap != null) {
                            RGhostButton(
                                onClick = shareStats,
                                enabled = !sharing,
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                if (sharing) {
                                    RLoadingDots(color = RTheme.colors.accent, dotSize = 4.dp)
                                } else {
                                    RIcon(
                                        Icons.Rounded.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    RText("Share", style = RTheme.type.labelLarge)
                                }
                            }
                        }
                    }
                )
            }
            item {
                PeriodSelector(
                    options = PeriodOptions,
                    selected = period,
                    onSelect = { period = it }
                )
            }
            if (shareError != null) {
                item { InlineMessage(shareError ?: "", error = true) }
            }
            if (loading && recap != null) {
                item { ShimmerRefreshBar() }
            }

            when {
                username == null -> item {
                    EmptyState(
                        icon = Icons.Rounded.BarChart,
                        title = "Your stats are waiting",
                        body = "Connect your Resonance account to see plays, streaks, top artists and your listening clock.",
                        actionLabel = "Connect account",
                        onAction = onRequestLogin
                    )
                }
                recap == null && loading -> item { StatsPortraitSkeleton() }
                recap == null -> item {
                    EmptyState(
                        icon = Icons.Rounded.CloudOff,
                        title = "Couldn't load statistics",
                        body = error ?: "Check your connection and try again.",
                        actionLabel = "Try again",
                        onAction = retry
                    )
                }
                else -> {
                    val data = recap ?: JSONObject()
                    if (error != null) {
                        item { InlineMessage("Couldn't refresh. Showing your saved statistics.", error = true) }
                    }
                    item { OverviewCard(data, period) }
                    item { ActivityCard(data.optJSONObject("activity"), data.optLong("streak_days", 0L)) }
                    item { ListeningClockCard(data.optJSONArray("listening_clock")) }
                    val topArtists = data.optJSONArray("top_artists")
                    val topTracks = data.optJSONArray("top_tracks")
                    val topAlbums = data.optJSONArray("top_albums")
                    val hasTopData = listOf(topArtists, topTracks, topAlbums).any { it != null && it.length() > 0 }
                    if (!hasTopData) {
                        item {
                            InlineMessage(
                                "Not enough listening data in this period yet. Keep playing and check back.",
                                error = false
                            )
                        }
                    } else {
                        if (topArtists != null && topArtists.length() > 0) {
                            item {
                                SectionHeader(
                                    title = "Top artists",
                                    supporting = "Top ${minOf(5, topArtists.length())} · ${periodLabel(period)}"
                                )
                            }
                            item { RankedCard(topArtists, "artist") }
                        }
                        if (topTracks != null && topTracks.length() > 0) {
                            item {
                                SectionHeader(
                                    title = "Top tracks",
                                    supporting = "Top ${minOf(5, topTracks.length())} · ${periodLabel(period)}"
                                )
                            }
                            item { RankedCard(topTracks, "track") }
                        }
                        if (topAlbums != null && topAlbums.length() > 0) {
                            item {
                                SectionHeader(
                                    title = "Top albums",
                                    supporting = "Top ${minOf(5, topAlbums.length())} · ${periodLabel(period)}"
                                )
                            }
                            item { RankedCard(topAlbums, "album") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewCard(data: JSONObject, period: String) {
    val plays = data.optLong("total_plays", 0L)
    val minutes = data.optLong("minutes", 0L)
    val artists = data.optLong("total_artists", 0L)
    val tracks = data.optLong("total_tracks", 0L)
    val albums = data.optLong("total_albums", 0L)
    val daysActive = data.optLong("days_active", 0L)
    val streak = data.optLong("streak_days", 0L)
    val longest = data.optLong("longest_streak", 0L)
    val avg = data.optDouble("avg_daily_plays", 0.0)
    val newArtists = data.optInt("new_artists", 0)

    val dark = LocalResonanceDarkTheme.current
    val primary = RTheme.colors.accent
    val base = RTheme.colors.surfaceRaised

    ResonanceCard(
        color = base,
        contentPadding = PaddingValues(0.dp),
        verticalArrangement = Arrangement.Top
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            primary.copy(alpha = if (dark) 0.12f else 0.07f),
                            base.copy(alpha = 0f)
                        ),
                        radius = 520f
                    )
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Eyebrow(periodLabel(period) + " · plays")
                    RText(
                        text = formatCount(plays),
                        style = RTheme.type.displayLarge.copy(fontFeatureSettings = "tnum"),
                        color = RTheme.colors.ink
                    )
                    RText(
                        text = "$daysActive active ${if (daysActive == 1L) "day" else "days"}",
                        style = RTheme.type.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = RTheme.colors.inkMuted
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Eyebrow("Listening")
                    RText(
                        text = formatMinutes(minutes),
                        style = RTheme.type.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        color = RTheme.colors.ink
                    )
                    RText(
                        text = String.format(Locale.US, "%.1f plays/day", avg),
                        style = RTheme.type.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = RTheme.colors.inkMuted
                    )
                }
            }
            RHairline(color = dividerHairlineColor())
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                StatCell(formatCount(artists), "Artists", Modifier.weight(1f))
                MiniDivider()
                StatCell(formatCount(tracks), "Tracks", Modifier.weight(1f))
                MiniDivider()
                StatCell(formatCount(albums), "Albums", Modifier.weight(1f))
            }
            RHairline(color = dividerHairlineColor())
            Row(verticalAlignment = Alignment.CenterVertically) {
                RIcon(
                    Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = RTheme.colors.amber,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                RText(
                    text = "$streak-day streak",
                    style = RTheme.type.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = RTheme.colors.ink
                )
                Spacer(Modifier.weight(1f))
                RText(
                    text = "Longest $longest · $newArtists new",
                    style = RTheme.type.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = RTheme.colors.inkMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End
                )
            }
        }
    }
}

@Composable
private fun ActivityCard(activity: JSONObject?, streak: Long) {
    val weeks = activity?.optJSONArray("weeks")
    val todayLabel = LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
    ResonanceCard(contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Eyebrow("Activity")
                RText("Last 26 weeks", style = RTheme.type.titleMedium)
                RText(
                    "Through today, $todayLabel",
                    style = RTheme.type.bodySmall,
                    color = RTheme.colors.inkMuted
                )
            }
            if (streak > 0) {
                StatusPill(
                    text = "$streak day streak",
                    icon = Icons.Rounded.LocalFireDepartment,
                    tint = RTheme.colors.amber,
                    container = RTheme.colors.amber.copy(alpha = if (RTheme.dark) 0.18f else 0.13f)
                )
            }
        }
        if (weeks == null || weeks.length() == 0) {
            RText(
                "Activity data isn't available for this period.",
                style = RTheme.type.bodySmall,
                color = RTheme.colors.inkMuted
            )
        } else {
            val recent = remember(weeks.toString()) { recentActivityWeeks(weeks) }
            ActivityHeatmap(recent)
            ActivityLegend(recent)
        }
    }
}

/** Trims the API grid to the newest 26 columns so the current week is always visible. */
private fun recentActivityWeeks(weeks: JSONArray): List<List<Int?>> {
    val result = mutableListOf<List<Int?>>()
    for (weekIndex in 0 until weeks.length()) {
        val week = weeks.optJSONArray(weekIndex) ?: continue
        result += (0..6).map { dayIndex ->
            if (week.isNull(dayIndex)) null else week.optInt(dayIndex, 0)
        }
    }
    return result.takeLast(26)
}

@Composable
private fun ActivityHeatmap(weeks: List<List<Int?>>) {
    if (weeks.isEmpty()) return
    val max = remember(weeks) {
        weeks.flatten().filterNotNull().maxOrNull()?.coerceAtLeast(1) ?: 1
    }
    val todayIndex = remember { LocalDate.now().dayOfWeek.value - 1 }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 3.dp
        val labelWidth = 18.dp
        val columns = weeks.size
        val available = (maxWidth - labelWidth - gap * (columns - 1)).coerceAtLeast(1.dp)
        val cell = (available / columns).coerceIn(6.dp, 11.dp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(
                Modifier.width(labelWidth).padding(end = 3.dp),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                for (day in 0..6) {
                    Box(
                        Modifier.fillMaxWidth().height(cell),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        if (day in setOf(0, 2, 4)) {
                            RText(
                                text = listOf("M", "W", "F")[day / 2],
                                style = RTheme.type.labelSmall.copy(
                                    fontSize = 7.sp,
                                    letterSpacing = 0.sp
                                ),
                                color = RTheme.colors.inkMuted
                            )
                        }
                    }
                }
            }
            val primaryColor = RTheme.colors.accent
            val emptyColor = RTheme.colors.surfaceHigh
            val cellCorner = 2.5.dp
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(cell * 7 + gap * 6)
            ) {
                val cellPx = cell.toPx()
                val gapPx = gap.toPx()
                val cornerPx = cellCorner.toPx()
                val strokePx = 1.dp.toPx()
                weeks.forEachIndexed { weekIndex, week ->
                    val x = weekIndex * (cellPx + gapPx)
                    week.forEachIndexed { dayIndex, count ->
                        if (count != null) {
                            val y = dayIndex * (cellPx + gapPx)
                            val fillColor = heatColorValue(count, max, primaryColor, emptyColor)
                            drawRoundRect(
                                color = fillColor,
                                topLeft = Offset(x, y),
                                size = Size(cellPx, cellPx),
                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                            )
                            if (weekIndex == weeks.lastIndex && dayIndex == todayIndex) {
                                drawRoundRect(
                                    color = primaryColor,
                                    topLeft = Offset(x, y),
                                    size = Size(cellPx, cellPx),
                                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                                    style = Stroke(width = strokePx)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityLegend(weeks: List<List<Int?>>) {
    val total = weeks.flatten().filterNotNull().sumOf { it.toLong() }
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RText(
            "Less",
            style = RTheme.type.labelSmall.copy(letterSpacing = 0.sp),
            color = RTheme.colors.inkMuted
        )
        Spacer(Modifier.width(5.dp))
        listOf(0, 1, 4, 8).forEach { level ->
            Box(
                Modifier
                    .padding(horizontal = 1.5.dp)
                    .size(8.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(heatColor(level, 8))
            )
        }
        Spacer(Modifier.width(5.dp))
        RText(
            "More",
            style = RTheme.type.labelSmall.copy(letterSpacing = 0.sp),
            color = RTheme.colors.inkMuted
        )
        Spacer(Modifier.weight(1f))
        RText(
            "${formatCount(total)} plays",
            style = RTheme.type.labelSmall.copy(letterSpacing = 0.sp),
            color = RTheme.colors.inkMuted
        )
    }
}

@Composable
private fun ListeningClockCard(clock: JSONArray?) {
    ResonanceCard(contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Eyebrow("Listening clock")
                RText("When you listen", style = RTheme.type.titleMedium)
            }
            RIcon(
                Icons.Rounded.Schedule,
                contentDescription = null,
                tint = RTheme.colors.inkMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        if (clock == null || clock.length() == 0) {
            RText(
                "Listening clock data isn't available for this period.",
                style = RTheme.type.bodySmall,
                color = RTheme.colors.inkMuted
            )
        } else {
            val max = remember(clock.toString()) {
                var highest = 1
                for (hour in 0 until clock.length()) {
                    val days = clock.optJSONArray(hour) ?: continue
                    for (day in 0..6) highest = maxOf(highest, days.optInt(day, 0))
                }
                highest
            }
            val hours = minOf(24, clock.length())
            val primaryColor = RTheme.colors.accent
            val emptyColor = RTheme.colors.surfaceHigh
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val gap = 2.dp
                val cell = ((maxWidth - gap * 23) / 24).coerceAtLeast(2.dp)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(cell * 7 + gap * 6)
                ) {
                    val gapPx = gap.toPx()
                    val cellPx = ((size.width - gapPx * 23f) / 24f).coerceAtLeast(1f)
                    val cornerPx = 1.5.dp.toPx()
                    for (hour in 0 until hours) {
                        val days = clock.optJSONArray(hour)
                        val x = hour * (cellPx + gapPx)
                        for (day in 0..6) {
                            val count = days?.optInt(day, 0) ?: 0
                            val y = day * (cellPx + gapPx)
                            drawRoundRect(
                                color = heatColorValue(count, max, primaryColor, emptyColor),
                                topLeft = Offset(x, y),
                                size = Size(cellPx, cellPx),
                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("00", "06", "12", "18", "23").forEach { label ->
                    RText(
                        label,
                        style = RTheme.type.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.sp),
                        color = RTheme.colors.inkMuted
                    )
                }
            }
            RText(
                "Monday to Sunday · brighter cells are busier hours",
                style = RTheme.type.bodySmall,
                color = RTheme.colors.inkMuted
            )
        }
    }
}

@Composable
private fun RankedCard(items: JSONArray, kind: String) {
    val count = minOf(5, items.length())
    var max = 1L
    for (index in 0 until count) {
        max = maxOf(max, items.optJSONObject(index)?.optLong("plays", 0L) ?: 0L)
    }
    ResonanceCard(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 3.dp),
        verticalArrangement = Arrangement.Top
    ) {
        for (index in 0 until count) {
            val item = items.optJSONObject(index) ?: continue
            val plays = item.optLong("plays", 0L)
            val title = when (kind) {
                "artist" -> item.optString("artist")
                "album" -> item.optString("album")
                else -> item.optString("track")
            }.ifBlank { "Unknown" }
            val subtitle = when (kind) {
                "artist" -> ""
                else -> item.optString("artist")
            }
            val fraction by animateFloatAsState(
                targetValue = (plays.toFloat() / max).coerceIn(0f, 1f),
                animationSpec = tween(650),
                label = "rank-bar-$index"
            )
            Row(
                Modifier.fillMaxWidth().padding(vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RankBadge(index + 1)
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RText(
                            text = title,
                            style = RTheme.type.titleSmall,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        RText(
                            text = formatCount(plays),
                            style = RTheme.type.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = RTheme.colors.inkMuted
                        )
                    }
                    if (subtitle.isNotBlank()) {
                        RText(
                            text = subtitle,
                            style = RTheme.type.bodySmall,
                            color = RTheme.colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    RProgressBar(
                        progress = fraction,
                        height = 4.dp,
                        trackColor = RTheme.colors.surfaceHigh,
                        fillColor = if (index == 0) RTheme.colors.accent else RTheme.colors.ink.copy(alpha = 0.75f)
                    )
                }
            }
            if (index < count - 1) {
                RHairline(
                    modifier = Modifier.padding(start = 45.dp),
                    color = dividerHairlineColor()
                )
            }
        }
    }
}

@Composable
private fun RankBadge(rank: Int) {
    val bg = when (rank) {
        1 -> RTheme.colors.amber.copy(alpha = 0.14f)
        2, 3 -> RTheme.colors.accent.copy(alpha = 0.12f)
        else -> RTheme.colors.surfaceHigh
    }
    val fg = when (rank) {
        1 -> RTheme.colors.amber
        2, 3 -> RTheme.colors.accent
        else -> RTheme.colors.inkMuted
    }
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        RText(
            text = rank.toString().padStart(2, '0'),
            style = RTheme.type.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = fg
        )
    }
}

@Composable
private fun MiniDivider() {
    Box(
        Modifier
            .padding(horizontal = 12.dp)
            .width(0.75.dp)
            .height(28.dp)
            .background(dividerHairlineColor())
    )
}

@Composable
private fun heatColor(count: Int, max: Int): Color =
    heatColorValue(
        count = count,
        max = max,
        primary = RTheme.colors.accent,
        empty = RTheme.colors.surfaceHigh
    )

private fun heatColorValue(count: Int, max: Int, primary: Color, empty: Color): Color {
    if (count <= 0) return empty
    val fraction = count.toFloat() / max.coerceAtLeast(1)
    return primary.copy(
        alpha = when {
            fraction < 0.25f -> 0.24f
            fraction < 0.5f -> 0.42f
            fraction < 0.75f -> 0.64f
            else -> 1f
        }
    )
}

private fun periodLabel(period: String): String = when (period) {
    "day" -> "Today"
    "week" -> "This week"
    "month" -> "This month"
    "year" -> "This year"
    else -> "All time"
}
