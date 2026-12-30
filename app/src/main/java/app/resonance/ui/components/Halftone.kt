package app.resonance.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A sleek architectural banner veil combining a smooth multi-stop fade, soft
 * corner vignette, and subtle vertical fluted-glass ribs across the lower edge
 * so sharp cover artwork dissolves cleanly into the page canvas without dots.
 */
@Composable
fun HalftoneVeil(
    color: Color,
    modifier: Modifier = Modifier,
    cell: Dp = 5.dp,
    maxRadius: Dp = 2.dp,
    startFraction: Float = 0.44f,
    maxAlpha: Float = 1f
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Soft ambient edge vignette for photographic depth on the square cover.
        drawRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Black.copy(alpha = 0.16f),
                    0.18f to Color.Transparent,
                    0.82f to Color.Transparent,
                    1.0f to Color.Black.copy(alpha = 0.16f)
                )
            )
        )

        // Subtle vertical fluted-glass refraction bands fading smoothly downward.
        val ribWidth = (cell * 2.2f).toPx().coerceAtLeast(8f)
        val bandStartY = h * startFraction.coerceIn(0f, 0.85f)
        val bandHeight = h - bandStartY
        if (bandHeight > 1f) {
            var x = 0f
            while (x < w) {
                val sliceW = ribWidth.coerceAtMost(w - x)
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.55f to Color.White.copy(alpha = 0.045f),
                            1.0f to Color.Transparent
                        ),
                        startY = bandStartY,
                        endY = h
                    ),
                    topLeft = Offset(x, bandStartY),
                    size = Size(sliceW * 0.48f, bandHeight)
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.55f to Color.Black.copy(alpha = 0.055f),
                            1.0f to Color.Transparent
                        ),
                        startY = bandStartY,
                        endY = h
                    ),
                    topLeft = Offset(x + sliceW * 0.48f, bandStartY),
                    size = Size(sliceW * 0.52f, bandHeight)
                )
                x += ribWidth
            }
        }

        // Eased 5-stop bottom dissolve into the page canvas — zero banding or dots.
        val s = startFraction.coerceIn(0.1f, 0.85f)
        val span = 1f - s
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    s to Color.Transparent,
                    (s + span * 0.30f) to color.copy(alpha = maxAlpha * 0.14f),
                    (s + span * 0.58f) to color.copy(alpha = maxAlpha * 0.46f),
                    (s + span * 0.82f) to color.copy(alpha = maxAlpha * 0.82f),
                    1.0f to color.copy(alpha = maxAlpha)
                )
            )
        )
    }
}

