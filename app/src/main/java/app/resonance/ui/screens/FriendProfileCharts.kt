package app.resonance.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import app.resonance.ui.kit.RSurface
import app.resonance.ui.kit.RText
import app.resonance.ui.theme.RTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.resonance.ui.components.formatCount
import app.resonance.ui.components.formatMinutes
import org.json.JSONObject
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val RadarAxisDescriptions = listOf(
    "Unique artist spread",
    "New artists explored",
    "Steady active days & streak",
    "Concentration on top hits",
    "Repeat plays per artist"
)

@Composable
fun FriendRadarChart(
    friendLabel: String,
    friendMetrics: RadarMetrics,
    selfMetrics: RadarMetrics?,
    showComparison: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor = RTheme.colors.canvas
    val friendColor = RTheme.colors.accent
    val selfColor = RTheme.colors.amber
    val gridOuterColor = RTheme.colors.hairlineStrong
    val gridInnerColor = RTheme.colors.hairline
    val labelColor = RTheme.colors.inkMuted
    val labelStyle = RTheme.type.bodySmall.copy(fontWeight = FontWeight.Medium)
    val valueStyle = RTheme.type.labelMedium.copy(
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    )
    val textMeasurer = rememberTextMeasurer()
    val axes = friendMetrics.axes()
    val selfAxes = selfMetrics?.axes()
    val comparing = showComparison && selfMetrics != null && selfAxes != null
    var selectedAxisIndex by remember { mutableIntStateOf(0) }

    val a11yDescription = buildString {
        append("Taste Dimensions radar chart for $friendLabel")
        if (comparing) append(" compared with you")
        append(": ")
        axes.forEachIndexed { index, (name, score) ->
            if (index > 0) append(", ")
            append("$name $score")
            if (comparing) append(" vs ${selfAxes!![index].second}")
        }
    }

    RSurface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = a11yDescription },
        shape = RoundedCornerShape(24.dp),
        color = RTheme.colors.surfaceRaised,
        border = BorderStroke(1.dp, RTheme.colors.hairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RText(
                    text = "Taste Dimensions",
                    style = RTheme.type.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = RTheme.colors.ink
                )
                RText(
                    text = "Tap any axis to inspect",
                    style = RTheme.type.labelSmall,
                    color = labelColor
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .pointerInput(axes) {
                        detectTapGestures { tap ->
                            val centerX = size.width / 2f
                            val centerY = size.height / 2f + 4.dp.toPx()
                            val radius = (minOf(size.width * 0.44f, size.height * 0.56f) * 0.62f)
                                .coerceAtLeast(48f)
                            var closestIndex = 0
                            var bestDistSq = Float.MAX_VALUE
                            for (i in 0 until 5) {
                                val angle = -PI / 2.0 + (2.0 * PI * i / 5.0)
                                val targetX = centerX + (radius * 0.85f * cos(angle)).toFloat()
                                val targetY = centerY + (radius * 0.85f * sin(angle)).toFloat()
                                val dx = tap.x - targetX
                                val dy = tap.y - targetY
                                val distSq = dx * dx + dy * dy
                                if (distSq < bestDistSq) {
                                    bestDistSq = distSq
                                    closestIndex = i
                                }
                            }
                            selectedAxisIndex = closestIndex
                        }
                    }
            ) {
                val centerX = size.width / 2f
                val centerY = size.height / 2f + 4.dp.toPx()
                val radius = (minOf(size.width * 0.44f, size.height * 0.56f) * 0.62f).coerceAtLeast(48f)
                val labelOffset = 14.dp.toPx()

                fun vertex(index: Int, fraction: Float): Offset {
                    val angle = -PI / 2.0 + (2.0 * PI * index / 5.0)
                    return Offset(
                        x = centerX + (radius * fraction * cos(angle)).toFloat(),
                        y = centerY + (radius * fraction * sin(angle)).toFloat()
                    )
                }

                fun buildPentagonPath(fractions: List<Float>): Path = Path().apply {
                    fractions.forEachIndexed { index, fraction ->
                        val pt = vertex(index, fraction)
                        if (index == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                    }
                    close()
                }

                // 4 concentric guide pentagons (25%, 50%, 75%, 100%)
                listOf(0.25f, 0.50f, 0.75f).forEach { ringFraction ->
                    drawPath(
                        path = buildPentagonPath(List(5) { ringFraction }),
                        color = gridInnerColor,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                drawPath(
                    path = buildPentagonPath(List(5) { 1f }),
                    color = gridOuterColor,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Radial axis spokes
                for (i in 0 until 5) {
                    drawLine(
                        color = if (i == selectedAxisIndex) friendColor.copy(alpha = 0.45f) else gridInnerColor,
                        start = Offset(centerX, centerY),
                        end = vertex(i, 1f),
                        strokeWidth = if (i == selectedAxisIndex) 1.5.dp.toPx() else 1.dp.toPx()
                    )
                }

                // Optional user comparison polygon (dashed stroke + radial amber tint)
                if (comparing) {
                    val selfFractions = selfAxes!!.map { (_, score) -> (score / 100f).coerceIn(0.04f, 1f) }
                    val selfPath = buildPentagonPath(selfFractions)
                    drawPath(
                        path = selfPath,
                        brush = Brush.radialGradient(
                            colors = listOf(selfColor.copy(alpha = 0.22f), selfColor.copy(alpha = 0.06f)),
                            center = Offset(centerX, centerY),
                            radius = radius
                        )
                    )
                    drawPath(
                        path = selfPath,
                        color = selfColor,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(5.dp.toPx(), 4.dp.toPx()),
                                0f
                            )
                        )
                    )
                    selfFractions.forEachIndexed { index, fraction ->
                        val isSelected = index == selectedAxisIndex
                        val pt = vertex(index, fraction)
                        drawCircle(
                            color = bgColor,
                            radius = (if (isSelected) 5.5.dp else 4.dp).toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = selfColor,
                            radius = (if (isSelected) 4.dp else 2.8.dp).toPx(),
                            center = pt
                        )
                    }
                }

                // Friend polygon (solid primary stroke + radial tint)
                val friendFractions = axes.map { (_, score) -> (score / 100f).coerceIn(0.04f, 1f) }
                val friendPath = buildPentagonPath(friendFractions)
                drawPath(
                    path = friendPath,
                    brush = Brush.radialGradient(
                        colors = listOf(friendColor.copy(alpha = 0.30f), friendColor.copy(alpha = 0.10f)),
                        center = Offset(centerX, centerY),
                        radius = radius
                    )
                )
                drawPath(
                    path = friendPath,
                    color = friendColor,
                    style = Stroke(
                        width = 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
                friendFractions.forEachIndexed { index, fraction ->
                    val isSelected = index == selectedAxisIndex
                    val pt = vertex(index, fraction)
                    drawCircle(
                        color = bgColor,
                        radius = (if (isSelected) 6.5.dp else 4.5.dp).toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = friendColor,
                        radius = (if (isSelected) 5.dp else 3.2.dp).toPx(),
                        center = pt
                    )
                }

                // Axis labels and numeric scores positioned outside each vertex
                axes.forEachIndexed { index, (name, score) ->
                    val anchor = vertex(index, 1f)
                    val isSelected = index == selectedAxisIndex
                    val nameLayout = textMeasurer.measure(AnnotatedString(name), style = labelStyle)
                    val scoreAnnotated = buildAnnotatedString {
                        withStyle(SpanStyle(color = friendColor)) {
                            append(score.toString())
                        }
                        if (comparing) {
                            withStyle(SpanStyle(color = labelColor)) {
                                append(" / ")
                            }
                            withStyle(SpanStyle(color = selfColor)) {
                                append(selfAxes!![index].second.toString())
                            }
                        }
                    }
                    val scoreLayout = textMeasurer.measure(scoreAnnotated, style = valueStyle)
                    val blockWidth = maxOf(nameLayout.size.width, scoreLayout.size.width).toFloat()
                    val blockHeight = (nameLayout.size.height + scoreLayout.size.height).toFloat()

                    val nameTopLeft = when (index) {
                        0 -> Offset(
                            x = (anchor.x - nameLayout.size.width / 2f),
                            y = (anchor.y - blockHeight - labelOffset * 0.55f).coerceAtLeast(0f)
                        )
                        1 -> Offset(
                            x = (anchor.x + labelOffset * 0.65f).coerceAtMost(size.width - blockWidth),
                            y = anchor.y - blockHeight * 0.65f
                        )
                        2 -> Offset(
                            x = (anchor.x + labelOffset * 0.35f).coerceAtMost(size.width - blockWidth),
                            y = (anchor.y + labelOffset * 0.35f).coerceAtMost(size.height - blockHeight)
                        )
                        3 -> Offset(
                            x = (anchor.x - labelOffset * 0.35f - nameLayout.size.width).coerceAtLeast(0f),
                            y = (anchor.y + labelOffset * 0.35f).coerceAtMost(size.height - blockHeight)
                        )
                        else -> Offset(
                            x = (anchor.x - labelOffset * 0.65f - nameLayout.size.width).coerceAtLeast(0f),
                            y = anchor.y - blockHeight * 0.65f
                        )
                    }

                    val scoreX = when (index) {
                        0 -> anchor.x - scoreLayout.size.width / 2f
                        1, 2 -> nameTopLeft.x
                        else -> (nameTopLeft.x + nameLayout.size.width - scoreLayout.size.width)
                            .coerceAtLeast(0f)
                    }

                    drawText(
                        textLayoutResult = nameLayout,
                        color = if (isSelected) Color.White.copy(alpha = 0.96f).let {
                            if (bgColor.red + bgColor.green + bgColor.blue < 1.5f) it else labelColor
                        } else labelColor,
                        topLeft = nameTopLeft
                    )
                    drawText(
                        textLayoutResult = scoreLayout,
                        topLeft = Offset(scoreX, nameTopLeft.y + nameLayout.size.height.toFloat())
                    )
                }
            }

            // Inspected axis summary strip matching the Canvas prototype
            val (selectedName, selectedScore) = axes[selectedAxisIndex.coerceIn(axes.indices)]
            val selectedDescription = RadarAxisDescriptions.getOrElse(selectedAxisIndex) { "" }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(RTheme.colors.surfaceHigh)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(friendColor)
                )
                RText(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = RTheme.colors.ink, fontWeight = FontWeight.SemiBold)) {
                            append(selectedName)
                        }
                        if (selectedDescription.isNotEmpty()) {
                            withStyle(SpanStyle(color = labelColor)) {
                                append(" · $selectedDescription")
                            }
                        }
                    },
                    style = RTheme.type.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                RText(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = friendColor)) {
                            append(selectedScore.toString())
                        }
                        if (comparing) {
                            withStyle(SpanStyle(color = labelColor)) {
                                append(" / ")
                            }
                            withStyle(SpanStyle(color = selfColor)) {
                                append(selfAxes!![selectedAxisIndex].second.toString())
                            }
                        }
                    },
                    style = RTheme.type.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    )
                )
            }
        }
    }
}

@Composable
fun FriendCategoryBarChart(
    friendLabel: String,
    rows: List<CategoryComparisonRow>,
    showComparison: Boolean,
    modifier: Modifier = Modifier
) {
    val friendColor = RTheme.colors.accent
    val selfColor = RTheme.colors.amber
    val trackColor = RTheme.colors.surfaceHigh
    val comparing = showComparison && rows.any { it.selfPercent != null }

    RSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = RTheme.colors.surfaceRaised,
        border = BorderStroke(1.dp, RTheme.colors.hairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            rows.forEach { row ->
                val friendPct = row.friendPercent.roundToInt()
                val selfPct = row.selfPercent?.roundToInt()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RText(
                            text = row.name,
                            style = RTheme.type.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = RTheme.colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        RText(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = friendColor)) {
                                    append("$friendPct%")
                                }
                                if (comparing && selfPct != null) {
                                    withStyle(SpanStyle(color = RTheme.colors.inkMuted)) {
                                        append(" / ")
                                    }
                                    withStyle(SpanStyle(color = selfColor)) {
                                        append("$selfPct%")
                                    }
                                }
                            },
                            style = RTheme.type.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }

                    CategoryProgressBar(
                        fraction = (row.friendPercent / 100f).coerceIn(0f, 1f),
                        fillColor = friendColor,
                        trackColor = trackColor,
                        heightDp = if (comparing) 7 else 8
                    )

                    if (comparing && row.selfPercent != null) {
                        CategoryProgressBar(
                            fraction = (row.selfPercent / 100f).coerceIn(0f, 1f),
                            fillColor = selfColor,
                            trackColor = trackColor,
                            heightDp = 6
                        )
                    }
                }
            }

            if (!comparing) {
                ChartLegendRow(
                    friendLabel = friendLabel,
                    friendScore = null,
                    showComparison = false,
                    selfScore = null,
                    friendColor = friendColor,
                    selfColor = selfColor
                )
            }
        }
    }
}

@Composable
private fun CategoryProgressBar(
    fraction: Float,
    fillColor: Color,
    trackColor: Color,
    heightDp: Int
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
    ) {
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceAtLeast(0.03f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(fillColor)
            )
        }
    }
}

@Composable
private fun ChartLegendRow(
    friendLabel: String,
    friendScore: String?,
    showComparison: Boolean,
    selfScore: String?,
    friendColor: Color,
    selfColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(friendColor)
            )
            RText(
                text = if (friendScore != null) "$friendLabel · $friendScore" else friendLabel,
                style = RTheme.type.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = RTheme.colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (showComparison) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Canvas(modifier = Modifier.width(14.dp).height(2.dp)) {
                    drawLine(
                        color = selfColor,
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width, size.height / 2f),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(4.dp.toPx(), 3.dp.toPx()),
                            0f
                        )
                    )
                }
                RText(
                    text = if (selfScore != null) "You · $selfScore" else "You",
                    style = RTheme.type.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = RTheme.colors.inkMuted
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FriendFactChips(
    recap: JSONObject,
    modifier: Modifier = Modifier
) {
    val plays = recap.optLong("total_plays", 0L)
    val minutes = recap.optLong("minutes", 0L)
    val days = recap.optLong("days_active", 0L)
    val streak = recap.optLong("streak_days", 0L)
    val newArtists = recap.optInt("new_artists", 0)
    val average = recap.optDouble("avg_daily_plays", 0.0)
        .let { if (it.isNaN()) 0.0 else it }

    val facts = buildList {
        add("${formatCount(plays)} plays")
        add(formatMinutes(minutes))
        add("${formatCount(days)} active days")
        add("$streak-day streak")
        add("${formatCount(newArtists.toLong())} new artists")
        add("${String.format(Locale.getDefault(), "%.1f", average)} plays/day")
    }

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        facts.forEach { label ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(RTheme.colors.surfaceRaised)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                RText(
                    text = label,
                    style = RTheme.type.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = RTheme.colors.inkMuted
                )
            }
        }
    }
}
