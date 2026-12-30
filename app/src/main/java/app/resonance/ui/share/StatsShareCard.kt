package app.resonance.ui.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import app.resonance.R
import app.resonance.ui.components.formatCount
import app.resonance.ui.components.formatMinutes
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private const val CARD_WIDTH = 1080
private const val CARD_HEIGHT = 1350
private const val PAD = 76f
private const val RIGHT = CARD_WIDTH - PAD
private const val CONTENT_WIDTH = RIGHT - PAD

/**
 * Renders a focused, editorial 4:5 listening poster using real static Geist Sans
 * weights, a flat fluted three-stat strip, proportional top-artist bars, and a
 * full-width 28-day listening pulse — no borders, blooms, or duplicated stats.
 */
fun renderStatsCard(
    context: Context,
    data: JSONObject,
    period: String,
    username: String,
    displayName: String?,
    accent: androidx.compose.ui.graphics.Color,
    darkTheme: Boolean,
    serverHost: String
): Bitmap {
    val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val accentInt = accent.toArgb()

    // Crisp monochrome palette with one accent color.
    val background = if (darkTheme) Color.rgb(10, 10, 12) else Color.rgb(245, 245, 242)
    val tileSurface = if (darkTheme) Color.rgb(20, 20, 23) else Color.rgb(235, 235, 230)
    val ink = if (darkTheme) Color.rgb(246, 246, 244) else Color.rgb(16, 16, 18)
    val muted = if (darkTheme) Color.rgb(142, 142, 150) else Color.rgb(102, 102, 108)
    val subtleTrack = withAlpha(ink, if (darkTheme) 0.09f else 0.08f)
    val hairline = withAlpha(ink, if (darkTheme) 0.11f else 0.10f)
    val accentInk = if (darkTheme) Color.rgb(8, 12, 10) else Color.WHITE

    val w = CARD_WIDTH.toFloat()
    val h = CARD_HEIGHT.toFloat()

    // Flat matte canvas — zero outer border, zero muddy radial blobs.
    canvas.drawRect(0f, 0f, w, h, Paint().apply { color = background })

    // Quiet architectural vertical flutes along the bottom third for subtle craft.
    drawFlutes(
        canvas = canvas,
        bounds = RectF(0f, 0f, w, h),
        pitch = 28f,
        lightColor = if (darkTheme) Color.argb(5, 255, 255, 255) else Color.argb(6, 0, 0, 0),
        shadowColor = Color.TRANSPARENT,
        clipRadius = 0f
    )

    val black = context.resources.getFont(R.font.geist_black)
    val extraBold = context.resources.getFont(R.font.geist_extrabold)
    val bold = context.resources.getFont(R.font.geist_bold)
    val semibold = context.resources.getFont(R.font.geist_semibold)
    val medium = context.resources.getFont(R.font.geist_medium)

    // 1. Minimal header: brand left, period badge right.
    drawLogo(canvas, context, accentInt, PAD, 76f, 38)
    canvas.drawText(
        "resonance",
        PAD + 50f,
        107f,
        paint(34f, ink, extraBold, spacing = -0.035f)
    )

    val periodText = periodLabel(period).uppercase(Locale.getDefault())
    val pillPaint = paint(18f, accentInt, bold, spacing = 0.10f)
    val pillTextW = pillPaint.measureText(periodText)
    val pillW = pillTextW + 40f
    val pillH = 44f
    val pillRect = RectF(RIGHT - pillW, 73f, RIGHT, 73f + pillH)
    canvas.drawRoundRect(
        pillRect,
        pillH / 2f,
        pillH / 2f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accentInt, if (darkTheme) 0.16f else 0.12f)
        }
    )
    val pillBaseline = pillRect.centerY() - (pillPaint.ascent() + pillPaint.descent()) / 2f
    canvas.drawText(periodText, pillRect.left + 20f, pillBaseline, pillPaint)

    // 2. Hero number: single unmistakable focus.
    val plays = data.optLong("total_plays", 0L)
    val minutes = data.optLong("minutes", 0L)
    val artistsCount = data.optLong("total_artists", 0L)
    val tracksCount = data.optLong("total_tracks", 0L)
    val streak = data.optLong("streak_days", 0L)
    val longest = data.optLong("longest_streak", 0L)

    canvas.drawCircle(PAD + 6f, 214f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt })
    canvas.drawText(
        "SCROBBLES",
        PAD + 24f,
        221f,
        paint(20f, muted, bold, spacing = 0.14f)
    )

    val playsText = formatCount(plays)
    val playsSize = when {
        playsText.length <= 2 -> 286f
        playsText.length == 3 -> 262f
        playsText.length == 4 -> 222f
        playsText.length == 5 -> 192f
        playsText.length == 6 -> 168f
        else -> 144f
    }
    canvas.drawText(
        playsText,
        PAD - 10f,
        444f,
        paint(playsSize, ink, black, spacing = -0.055f)
    )

    // 3. Fluted flat bento strip: 3 essential metrics, zero gradients, zero borders.
    val stripRect = RectF(PAD, 498f, RIGHT, 646f)
    canvas.drawRoundRect(
        stripRect,
        30f,
        30f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tileSurface }
    )
    drawFlutes(
        canvas = canvas,
        bounds = stripRect,
        pitch = 16f,
        lightColor = if (darkTheme) Color.argb(12, 255, 255, 255) else Color.argb(18, 255, 255, 255),
        shadowColor = if (darkTheme) Color.argb(18, 0, 0, 0) else Color.argb(9, 0, 0, 0),
        clipRadius = 30f
    )

    val useCurrentStreak = streak > 0L
    val streakValue = if (useCurrentStreak) streak else longest
    val metrics = listOf(
        MetricCell("TIME", formatMinutes(minutes), false),
        MetricCell("ARTISTS", if (artistsCount > 0) formatCount(artistsCount) else "—", false),
        MetricCell(
            label = if (useCurrentStreak) "STREAK" else "BEST STREAK",
            value = if (streakValue > 0) "${streakValue}d" else "—",
            accented = streakValue > 0
        )
    )

    val colWidth = stripRect.width() / 3f
    metrics.forEachIndexed { index, metric ->
        val colLeft = stripRect.left + index * colWidth
        val colCenterX = colLeft + colWidth / 2f
        if (index > 0) {
            canvas.drawRect(
                colLeft,
                stripRect.top + 32f,
                colLeft + 1.5f,
                stripRect.bottom - 32f,
                Paint().apply { color = hairline }
            )
        }
        val valuePaint = paint(
            size = if (metric.value.length >= 7) 42f else 50f,
            color = if (metric.accented) accentInt else ink,
            typeface = extraBold,
            spacing = -0.03f
        ).apply { textAlign = Paint.Align.CENTER }
        canvas.drawEllipsizedCentered(metric.value, colCenterX, 574f, colWidth - 32f, valuePaint)

        val labelPaint = paint(17f, muted, semibold, spacing = 0.14f).apply {
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(metric.label, colCenterX, 610f, labelPaint)
    }

    // 4. Top Artists with proportional horizontal bars.
    canvas.drawText(
        "TOP ARTISTS",
        PAD,
        722f,
        paint(19f, muted, bold, spacing = 0.14f)
    )
    if (tracksCount > 0) {
        canvas.drawText(
            "${formatCount(tracksCount)} tracks",
            RIGHT,
            722f,
            paint(19f, muted, semibold).apply { textAlign = Paint.Align.RIGHT }
        )
    }

    val top = artistsFrom(data.optJSONArray("top_artists"))
    if (top.isEmpty()) {
        val topTrack = firstTrackFrom(data.optJSONArray("top_tracks"))
        if (topTrack != null) {
            canvas.drawEllipsized(
                topTrack.first,
                PAD,
                806f,
                CONTENT_WIDTH,
                paint(46f, ink, extraBold, spacing = -0.025f)
            )
            if (topTrack.second.isNotBlank()) {
                canvas.drawEllipsized(
                    topTrack.second,
                    PAD,
                    850f,
                    CONTENT_WIDTH,
                    paint(26f, muted, semibold)
                )
            }
        } else {
            canvas.drawText(
                "Keep listening to build your chart.",
                PAD,
                804f,
                paint(28f, muted, semibold)
            )
        }
    } else {
        val maxArtistPlays = top.first().plays.coerceAtLeast(1L)
        val rowBaselines = listOf(788f, 878f, 962f)
        top.forEachIndexed { index, artist ->
            val isLeader = index == 0
            val baseline = rowBaselines[index]
            val indexText = (index + 1).toString().padStart(2, '0')
            val indexColor = if (isLeader) accentInt else muted
            val nameSize = if (isLeader) 50f else 36f
            val nameType = if (isLeader) extraBold else bold
            val countText = if (artist.plays > 0) formatCount(artist.plays) else ""
            val countSize = if (isLeader) 28f else 24f

            canvas.drawText(
                indexText,
                PAD,
                baseline - if (isLeader) 4f else 2f,
                paint(if (isLeader) 24f else 20f, indexColor, bold, spacing = 0.04f)
            )

            val countWidth = if (countText.isNotEmpty()) {
                val cp = paint(countSize, if (isLeader) ink else muted, bold).apply {
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText(countText, RIGHT, baseline, cp)
                cp.measureText(countText) + 24f
            } else {
                0f
            }

            val nameLeft = PAD + 52f
            val namePaint = paint(nameSize, ink, nameType, spacing = -0.025f)
            canvas.drawEllipsized(
                artist.name,
                nameLeft,
                baseline,
                RIGHT - nameLeft - countWidth,
                namePaint
            )

            // Clean proportional fill bar beneath each artist row.
            val barTop = baseline + if (isLeader) 20f else 17f
            val barHeight = if (isLeader) 10f else 7f
            val barRect = RectF(nameLeft, barTop, RIGHT, barTop + barHeight)
            canvas.drawRoundRect(
                barRect,
                barHeight / 2f,
                barHeight / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = subtleTrack }
            )
            val fraction = (artist.plays.toFloat() / maxArtistPlays.toFloat()).coerceIn(0.08f, 1f)
            val fillColor = when (index) {
                0 -> accentInt
                1 -> withAlpha(accentInt, if (darkTheme) 0.58f else 0.62f)
                else -> withAlpha(accentInt, if (darkTheme) 0.34f else 0.38f)
            }
            val fillRight = nameLeft + barRect.width() * fraction
            canvas.drawRoundRect(
                RectF(nameLeft, barTop, fillRight, barTop + barHeight),
                barHeight / 2f,
                barHeight / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
            )
        }
    }

    // 5. Full-width 28-day listening rhythm pulse (crisp rounded bars, zero cramped grid).
    val dailyCounts = recentDailyCounts(data.optJSONObject("activity")?.optJSONArray("weeks"), 28)
    val rhythmTopLabel = 1044f
    canvas.drawText(
        "RHYTHM",
        PAD,
        rhythmTopLabel,
        paint(19f, muted, bold, spacing = 0.14f)
    )
    canvas.drawText(
        "LAST 28 DAYS",
        RIGHT,
        rhythmTopLabel,
        paint(19f, muted, semibold).apply { textAlign = Paint.Align.RIGHT }
    )
    drawPulseBars(
        canvas = canvas,
        counts = dailyCounts,
        bounds = RectF(PAD, 1068f, RIGHT, 1184f),
        accent = accentInt,
        empty = subtleTrack,
        darkTheme = darkTheme
    )

    // 6. Clean single-line identity footer.
    canvas.drawRect(PAD, 1226f, RIGHT, 1227.5f, Paint().apply { color = hairline })

    val handle = "@$username"
    val shownName = displayName?.trim()?.takeIf { it.isNotBlank() && !it.equals(username, true) }
    val primaryIdentity = shownName ?: handle
    val initial = (shownName ?: username).trim().firstOrNull()?.uppercaseChar() ?: 'R'

    val avatarCenterY = 1272f
    val avatarRadius = 24f
    canvas.drawCircle(
        PAD + avatarRadius,
        avatarCenterY,
        avatarRadius,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt }
    )
    val initPaint = paint(24f, accentInk, extraBold).apply { textAlign = Paint.Align.CENTER }
    val initBase = avatarCenterY - (initPaint.ascent() + initPaint.descent()) / 2f
    canvas.drawText(initial.toString(), PAD + avatarRadius, initBase, initPaint)

    val dateText = LocalDate.now()
        .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
    val metaText = if (serverHost.isNotBlank()) "$serverHost  ·  $dateText" else dateText
    val metaPaint = paint(19f, muted, semibold).apply { textAlign = Paint.Align.RIGHT }
    val metaWidth = metaPaint.measureText(metaText) + 28f
    canvas.drawText(metaText, RIGHT, 1279f, metaPaint)

    val identityLeft = PAD + avatarRadius * 2f + 16f
    val identityPaint = paint(25f, ink, bold, spacing = -0.02f)
    if (shownName != null) {
        canvas.drawEllipsized(
            primaryIdentity,
            identityLeft,
            1268f,
            RIGHT - identityLeft - metaWidth,
            identityPaint
        )
        canvas.drawEllipsized(
            handle,
            identityLeft,
            1294f,
            RIGHT - identityLeft - metaWidth,
            paint(18f, muted, medium)
        )
    } else {
        canvas.drawEllipsized(
            primaryIdentity,
            identityLeft,
            1280f,
            RIGHT - identityLeft - metaWidth,
            identityPaint
        )
    }

    return bitmap
}

/** Writes the card into the app cache and opens the Android share sheet. */
fun shareStatsCard(context: Context, bitmap: Bitmap): Boolean {
    val dir = File(context.cacheDir, "share").apply { mkdirs() }
    val file = File(dir, "resonance-stats-${System.currentTimeMillis()}.png")
    file.outputStream().use { stream ->
        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) return false
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "My listening on Resonance")
        clipData = ClipData.newRawUri("Resonance stats card", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share stats card"))
    return true
}

private data class MetricCell(val label: String, val value: String, val accented: Boolean)
private data class ArtistRow(val name: String, val plays: Long)

private fun drawFlutes(
    canvas: Canvas,
    bounds: RectF,
    pitch: Float,
    lightColor: Int,
    shadowColor: Int,
    clipRadius: Float
) {
    canvas.save()
    if (clipRadius > 0f) {
        val clipPath = android.graphics.Path().apply {
            addRoundRect(bounds, clipRadius, clipRadius, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
    } else {
        canvas.clipRect(bounds)
    }
    val lightPaint = Paint().apply { color = lightColor }
    val shadowPaint = Paint().apply { color = shadowColor }
    val stripeW = (pitch * 0.24f).coerceAtLeast(2f)
    var x = bounds.left
    while (x < bounds.right) {
        canvas.drawRect(x, bounds.top, x + stripeW, bounds.bottom, lightPaint)
        if (shadowColor != Color.TRANSPARENT) {
            canvas.drawRect(x + stripeW, bounds.top, x + stripeW * 1.8f, bounds.bottom, shadowPaint)
        }
        x += pitch
    }
    canvas.restore()
}

private fun drawPulseBars(
    canvas: Canvas,
    counts: List<Int>,
    bounds: RectF,
    accent: Int,
    empty: Int,
    darkTheme: Boolean
) {
    val barCount = 28
    val padded = if (counts.size >= barCount) {
        counts.takeLast(barCount)
    } else {
        List(barCount - counts.size) { 0 } + counts
    }
    val max = padded.maxOrNull()?.coerceAtLeast(1) ?: 1
    val totalGap = bounds.width() * 0.34f
    val gap = totalGap / (barCount - 1)
    val barW = (bounds.width() - totalGap) / barCount
    val minH = 12f
    val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val lastActive = padded.indexOfLast { it > 0 }

    padded.forEachIndexed { index, count ->
        val left = bounds.left + index * (barW + gap)
        val fraction = if (count <= 0) 0f else count.toFloat() / max.toFloat()
        val height = if (count <= 0) minH else (minH + (bounds.height() - minH) * fraction)
        val top = bounds.bottom - height
        barPaint.color = when {
            count <= 0 -> empty
            index == lastActive || index == barCount - 1 -> accent
            fraction >= 0.72f -> withAlpha(accent, if (darkTheme) 0.88f else 0.90f)
            fraction >= 0.40f -> withAlpha(accent, if (darkTheme) 0.56f else 0.60f)
            else -> withAlpha(accent, if (darkTheme) 0.34f else 0.38f)
        }
        val radius = barW / 2f
        canvas.drawRoundRect(
            RectF(left, top, left + barW, bounds.bottom),
            radius,
            radius,
            barPaint
        )
    }
}

private fun drawLogo(
    canvas: Canvas,
    context: Context,
    tint: Int,
    left: Float,
    top: Float,
    size: Int
) {
    context.getDrawable(R.drawable.ic_resonance_logo)?.mutate()?.apply {
        setTint(tint)
        setBounds(left.toInt(), top.toInt(), left.toInt() + size, top.toInt() + size)
        draw(canvas)
    }
}

private fun artistsFrom(items: JSONArray?): List<ArtistRow> {
    if (items == null) return emptyList()
    val result = mutableListOf<ArtistRow>()
    for (index in 0 until minOf(items.length(), 3)) {
        val item = items.optJSONObject(index) ?: continue
        val name = item.optString("artist").ifBlank { "Unknown artist" }
        result += ArtistRow(name, item.optLong("plays", 0L))
    }
    return result
}

private fun firstTrackFrom(items: JSONArray?): Pair<String, String>? {
    val item = items?.optJSONObject(0) ?: return null
    val track = item.optString("track").ifBlank { return null }
    val artist = item.optString("artist")
    return track to artist
}

private fun recentDailyCounts(weeks: JSONArray?, limit: Int): List<Int> {
    if (weeks == null) return emptyList()
    val days = mutableListOf<Int>()
    for (i in 0 until weeks.length()) {
        val week = weeks.optJSONArray(i) ?: continue
        for (d in 0..6) {
            if (!week.isNull(d)) days += week.optInt(d, 0)
        }
    }
    return days.takeLast(limit)
}

private fun paint(
    size: Float,
    color: Int,
    typeface: Typeface,
    spacing: Float = 0f
): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
    textSize = size
    this.color = color
    this.typeface = typeface
    letterSpacing = spacing
}

private fun Canvas.drawEllipsized(
    text: String,
    x: Float,
    baseline: Float,
    maxWidth: Float,
    paint: Paint
) {
    if (maxWidth <= 0f) return
    if (paint.measureText(text) <= maxWidth) {
        drawText(text, x, baseline, paint)
        return
    }
    val ellipsis = "…"
    val available = (maxWidth - paint.measureText(ellipsis)).coerceAtLeast(0f)
    val fitted = paint.breakText(text, true, available, null)
    drawText(text.take(fitted).trimEnd() + ellipsis, x, baseline, paint)
}

private fun Canvas.drawEllipsizedCentered(
    text: String,
    centerX: Float,
    baseline: Float,
    maxWidth: Float,
    paint: Paint
) {
    if (maxWidth <= 0f) return
    if (paint.measureText(text) <= maxWidth) {
        drawText(text, centerX, baseline, paint)
        return
    }
    val ellipsis = "…"
    val available = (maxWidth - paint.measureText(ellipsis)).coerceAtLeast(0f)
    val fitted = paint.breakText(text, true, available, null)
    drawText(text.take(fitted).trimEnd() + ellipsis, centerX, baseline, paint)
}

private fun withAlpha(color: Int, alpha: Float): Int =
    Color.argb(
        (alpha * 255).roundToInt().coerceIn(0, 255),
        Color.red(color),
        Color.green(color),
        Color.blue(color)
    )

private fun periodLabel(period: String): String = when (period) {
    "day" -> "Today"
    "week" -> "This week"
    "month" -> "This month"
    "year" -> "This year"
    else -> "All time"
}
