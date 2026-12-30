package app.resonance.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Holds the shared graphics layer and root coordinates for real-time AGSL Liquid Glass
 * backdrop refraction on Android 13+ (API 33+).
 */
class LiquidGlassState internal constructor(
    internal val backdropLayer: GraphicsLayer
) {
    internal var sourceOriginInRoot by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberLiquidGlassState(): LiquidGlassState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidGlassState(layer) }
}

fun Modifier.liquidGlassSource(state: LiquidGlassState): Modifier =
    this
        .onGloballyPositioned { coords ->
            state.sourceOriginInRoot = coords.positionInRoot()
        }
        .drawWithContent {
            state.backdropLayer.record {
                this@drawWithContent.drawContent()
            }
            drawLayer(state.backdropLayer)
        }

@Composable
fun LiquidGlassBackdropLayer(
    state: LiquidGlassState,
    cornerRadius: Dp,
    blurRadiusDp: Int,
    darkTheme: Boolean,
    tintColor: Color,
    modifier: Modifier = Modifier
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return

    val density = LocalDensity.current
    val dockLayer = rememberGraphicsLayer()
    var dockOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val shader = remember { LiquidGlassApi33.createShader() }

    val cornerPx = with(density) { cornerRadius.toPx() }
    // Wider, gentler meniscus yields genuine curved optical magnification instead of smearing.
    val bezelWidthPx = with(density) { 22.dp.toPx() }
    val refractionAmountPx = with(density) { 14.dp.toPx() }
    val dispersionPx = with(density) { 1.15.dp.toPx() }
    // Controlled soft blur keeps underlying colors vibrant while preventing harsh text clashing.
    val effectiveBlurPx = with(density) { (blurRadiusDp * 0.48f).coerceIn(5f, 18f).dp.toPx() }
    // Extra halo ensures meniscus refraction samples REAL neighboring content, never clamped borders.
    val samplePaddingPx = ceil(refractionAmountPx + dispersionPx + 6f)

    val vibrancy = if (darkTheme) 1.38f else 1.24f
    val contrast = if (darkTheme) 1.04f else 1.02f
    val keySpecularAlpha = if (darkTheme) 0.56f else 0.92f
    val bounceSpecularAlpha = if (darkTheme) 0.22f else 0.46f
    val innerShadowAlpha = if (darkTheme) 0.22f else 0.08f
    val isDarkFlag = if (darkTheme) 1f else 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                dockOriginInRoot = coords.positionInRoot()
            }
            .drawWithContent {
                val widthInt = size.width.roundToInt()
                val heightInt = size.height.roundToInt()
                if (widthInt > 0 && heightInt > 0) {
                    val padInt = samplePaddingPx.roundToInt()
                    val paddedWidth = widthInt + padInt * 2
                    val paddedHeight = heightInt + padInt * 2
                    val dx = -(dockOriginInRoot.x - state.sourceOriginInRoot.x) + padInt
                    val dy = -(dockOriginInRoot.y - state.sourceOriginInRoot.y) + padInt

                    dockLayer.renderEffect = LiquidGlassApi33.buildEffect(
                        shader = shader,
                        panelWidth = size.width,
                        panelHeight = size.height,
                        paddingPx = padInt.toFloat(),
                        cornerRadiusPx = cornerPx,
                        bezelWidthPx = bezelWidthPx,
                        refractionAmountPx = refractionAmountPx,
                        dispersionPx = dispersionPx,
                        blurPx = effectiveBlurPx,
                        tintColor = tintColor,
                        vibrancy = vibrancy,
                        contrast = contrast,
                        keySpecularAlpha = keySpecularAlpha,
                        bounceSpecularAlpha = bounceSpecularAlpha,
                        innerShadowAlpha = innerShadowAlpha,
                        isDark = isDarkFlag
                    ).asComposeRenderEffect()

                    dockLayer.record(size = IntSize(paddedWidth, paddedHeight)) {
                        translate(dx, dy) {
                            drawLayer(state.backdropLayer)
                        }
                    }

                    clipRect(0f, 0f, size.width, size.height) {
                        translate(left = -padInt.toFloat(), top = -padInt.toFloat()) {
                            drawLayer(dockLayer)
                        }
                    }
                }
            }
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object LiquidGlassApi33 {
    fun createShader(): RuntimeShader = RuntimeShader(LIQUID_GLASS_AGSL)

    fun buildEffect(
        shader: RuntimeShader,
        panelWidth: Float,
        panelHeight: Float,
        paddingPx: Float,
        cornerRadiusPx: Float,
        bezelWidthPx: Float,
        refractionAmountPx: Float,
        dispersionPx: Float,
        blurPx: Float,
        tintColor: Color,
        vibrancy: Float,
        contrast: Float,
        keySpecularAlpha: Float,
        bounceSpecularAlpha: Float,
        innerShadowAlpha: Float,
        isDark: Float
    ): RenderEffect {
        shader.setFloatUniform("panelSize", panelWidth, panelHeight)
        shader.setFloatUniform("padding", paddingPx)
        shader.setFloatUniform("cornerRadius", cornerRadiusPx)
        shader.setFloatUniform("bezelWidth", bezelWidthPx)
        shader.setFloatUniform("refractionAmount", refractionAmountPx)
        shader.setFloatUniform("dispersion", dispersionPx)
        shader.setFloatUniform(
            "tintColor",
            tintColor.red,
            tintColor.green,
            tintColor.blue,
            tintColor.alpha
        )
        shader.setFloatUniform("vibrancy", vibrancy)
        shader.setFloatUniform("contrast", contrast)
        shader.setFloatUniform("keySpecularAlpha", keySpecularAlpha)
        shader.setFloatUniform("bounceSpecularAlpha", bounceSpecularAlpha)
        shader.setFloatUniform("innerShadowAlpha", innerShadowAlpha)
        shader.setFloatUniform("isDark", isDark)

        // Apply Gaussian blur FIRST, then feed into the optical refraction shader so
        // curved meniscus distortion bends silky color fields without aliasing or ghosting.
        val lensEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
        return if (blurPx >= 1f) {
            val blurEffect = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
            RenderEffect.createChainEffect(lensEffect, blurEffect)
        } else {
            lensEffect
        }
    }

    private const val LIQUID_GLASS_AGSL = """
        uniform shader content;
        uniform float2 panelSize;
        uniform float padding;
        uniform float cornerRadius;
        uniform float bezelWidth;
        uniform float refractionAmount;
        uniform float dispersion;
        uniform float4 tintColor;
        uniform float vibrancy;
        uniform float contrast;
        uniform float keySpecularAlpha;
        uniform float bounceSpecularAlpha;
        uniform float innerShadowAlpha;
        uniform float isDark;

        float sdRoundedBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + float2(r);
            return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
        }

        float2 sdNormal(float2 p, float2 b, float r) {
            float eps = 1.2;
            float dx = sdRoundedBox(p + float2(eps, 0.0), b, r) - sdRoundedBox(p - float2(eps, 0.0), b, r);
            float dy = sdRoundedBox(p + float2(0.0, eps), b, r) - sdRoundedBox(p - float2(0.0, eps), b, r);
            float2 g = float2(dx, dy);
            float len = length(g);
            return len > 0.0001 ? g / len : float2(0.0, -1.0);
        }

        half4 samplePadded(float2 coord) {
            float2 maxCoord = panelSize + float2(padding * 2.0) - float2(1.0);
            float2 clamped = clamp(coord, float2(1.0), maxCoord);
            return content.eval(clamped);
        }

        float hash12(float2 p) {
            float3 p3 = fract(float3(p.xyx) * 0.1031);
            p3 += dot(p3, p3.yzx + 33.33);
            return fract((p3.x + p3.y) * p3.z);
        }

        half4 main(float2 fragCoord) {
            float2 localCoord = fragCoord - float2(padding);
            float2 halfSize = panelSize * 0.5;
            float r = min(cornerRadius, min(halfSize.x, halfSize.y));
            float2 p = localCoord - halfSize;
            float sd = sdRoundedBox(p, halfSize, r);

            // Normalized depth inside the rounded glass meniscus (0 at outer edge, 1 inside flat core).
            float t = clamp(-sd / max(bezelWidth, 1.0), 0.0, 1.0);
            float oneMinusT = 1.0 - t;
            // Spherical-dome lens profile: zero bend in center, silky steepening near rim.
            float domeProfile = 1.0 - sqrt(max(1.0 - oneMinusT * oneMinusT, 0.0));
            float refractionFactor = domeProfile * oneMinusT;

            float2 normal = sdNormal(p, halfSize, r);
            // Pull pixels inward smoothly like a convex thick glass lens.
            float2 baseOffset = -normal * refractionAmount * refractionFactor;
            // Concentrate subtle chromatic aberration strictly along the curved meniscus.
            float dispFactor = pow(oneMinusT, 2.2);
            float2 dispOffset = normal * dispersion * dispFactor;

            half4 cR = samplePadded(fragCoord + baseOffset + dispOffset);
            half4 cG = samplePadded(fragCoord + baseOffset);
            half4 cB = samplePadded(fragCoord + baseOffset - dispOffset);
            float3 rgb = float3(cR.r, cG.g, cB.b);

            // Vibrancy boost preserves vivid album artwork tones through translucent glass.
            float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
            rgb = mix(float3(luma), rgb, vibrancy);
            // Gentle optical contrast & neutral glass tint.
            rgb = (rgb - 0.5) * contrast + 0.5;
            rgb = mix(rgb, tintColor.rgb, tintColor.a);

            // Subtle convex internal caustic glow near the bottom half.
            float innerDepth = smoothstep(0.0, 1.0, t) * (1.0 - smoothstep(0.0, 0.85, t));
            float bottomLight = clamp(p.y / max(halfSize.y, 1.0), 0.0, 1.0);
            rgb += float3(innerDepth * bottomLight * (isDark > 0.5 ? 0.045 : 0.11));

            // Soft inner meniscus depth shadow for real physical glass thickness.
            float aoMask = smoothstep(-2.0, -14.0, sd) * (1.0 - smoothstep(-14.0, -28.0, sd));
            float topAo = clamp(0.5 - normal.y * 0.5, 0.0, 1.0);
            rgb *= 1.0 - (aoMask * topAo * innerShadowAlpha * 0.45);

            // Dual opposing Fresnel specular highlights along the curved edge.
            float2 keyDir = normalize(float2(-0.42, -0.91));
            float keyAlign = pow(clamp(dot(normal, keyDir), 0.0, 1.0), 2.2);
            float bounceAlign = pow(clamp(dot(normal, -keyDir), 0.0, 1.0), 2.6);

            float tightRim = smoothstep(2.0, 0.0, abs(sd + 0.85));
            float softBezelRim = smoothstep(9.0, 0.0, abs(sd + 1.5)) * 0.24;
            float baseRim = smoothstep(1.8, 0.0, abs(sd + 0.7)) * (isDark > 0.5 ? 0.16 : 0.34);

            float specular =
                (tightRim * keyAlign * keySpecularAlpha) +
                (tightRim * bounceAlign * bounceSpecularAlpha) +
                (softBezelRim * (keyAlign * 0.8 + bounceAlign * 0.5) * keySpecularAlpha) +
                baseRim;

            // Gentle micro-glaze across the upper face of the lens.
            float topGlaze = smoothstep(0.1, -0.95, p.y / max(halfSize.y, 1.0));
            rgb += float3(topGlaze * (isDark > 0.5 ? 0.04 : 0.12));

            // Specular highlight addition + subtle anti-banding OLED dither.
            rgb += float3(specular);
            float dither = (hash12(fragCoord) - 0.5) * 0.006;
            rgb = clamp(rgb + float3(dither), 0.0, 1.0);

            return half4(rgb, 1.0);
        }
    """
}

