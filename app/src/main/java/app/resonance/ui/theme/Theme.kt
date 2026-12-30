package app.resonance.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

private val ErrorContainer = Color(0xFF311618)

/** Lets screens (such as the share card) paint in the active light/dark mode. */
val LocalResonanceDarkTheme = staticCompositionLocalOf { true }

/** Custom Material-free Resonance color tokens tuned for borderless tonal minimalism. */
@Immutable
data class RColorPalette(
    val dark: Boolean,
    val accent: Color,
    val accentLip: Color,
    val accentHighlight: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val canvas: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val cardLip: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val imageRim: Color,
    val amber: Color,
    val amberLip: Color,
    val infoBlue: Color,
    val infoBlueLip: Color,
    val danger: Color,
    val dangerLip: Color,
    val onDanger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val skeletonBase: Color,
    val skeletonHighlight: Color,
    val scrim: Color
)

val LocalRColors = staticCompositionLocalOf {
    buildRColors(AccentOption.Emerald, darkTheme = true)
}

val LocalRType = staticCompositionLocalOf { ResonanceTypeScale }

val LocalRContentColor = staticCompositionLocalOf { Mist }

val LocalRTextStyle = staticCompositionLocalOf { ResonanceTypeScale.bodyMedium }

/** Ergonomic accessor for the custom Resonance design system. */
object RTheme {
    val colors: RColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalRColors.current

    val type: RTypeScale
        @Composable
        @ReadOnlyComposable
        get() = LocalRType.current

    val dark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalResonanceDarkTheme.current
}

private fun tinted(base: Color, accent: Color, amount: Float): Color =
    lerp(base, accent, amount)

fun computeLipColor(base: Color, amount: Float = 0.0f): Color = base

fun computeHighlightColor(base: Color, amount: Float = 0.20f): Color =
    lerp(base, Color.White, amount)

private fun buildRColors(accent: AccentOption, darkTheme: Boolean): RColorPalette =
    if (darkTheme) {
        RColorPalette(
            dark = true,
            accent = accent.primary,
            accentLip = Color.Transparent,
            accentHighlight = computeHighlightColor(accent.primary, 0.22f),
            onAccent = accent.onPrimary,
            accentContainer = accent.container,
            onAccentContainer = accent.soft,
            canvas = tinted(Ink, accent.primary, 0.008f),
            surface = tinted(SurfaceLow, accent.primary, 0.012f),
            surfaceRaised = tinted(SurfaceContainer, accent.primary, 0.016f),
            surfaceHigh = tinted(SurfaceHigh, accent.primary, 0.022f),
            surfaceHighest = tinted(SurfaceHighest, accent.primary, 0.028f),
            cardLip = Color.Transparent,
            ink = Mist,
            inkSecondary = MistDim,
            inkMuted = Muted,
            hairline = Color.White.copy(alpha = 0.06f),
            hairlineStrong = Color.White.copy(alpha = 0.12f),
            imageRim = Color.Transparent,
            amber = Amber,
            amberLip = Color.Transparent,
            infoBlue = InfoBlue,
            infoBlueLip = Color.Transparent,
            danger = ErrorRed,
            dangerLip = Color.Transparent,
            onDanger = OnErrorRed,
            dangerContainer = ErrorContainer,
            onDangerContainer = Color(0xFFFCA5A5),
            skeletonBase = Color.White.copy(alpha = 0.055f),
            skeletonHighlight = Color.White.copy(alpha = 0.13f),
            scrim = Color.Black.copy(alpha = 0.60f)
        )
    } else {
        RColorPalette(
            dark = false,
            accent = accent.lightPrimary,
            accentLip = Color.Transparent,
            accentHighlight = computeHighlightColor(accent.lightPrimary, 0.22f),
            onAccent = Color.White,
            accentContainer = accent.lightContainer,
            onAccentContainer = accent.lightSoft,
            canvas = Paper,
            surface = PaperLowest,
            surfaceRaised = PaperContainerLow,
            surfaceHigh = PaperContainer,
            surfaceHighest = PaperHighest,
            cardLip = Color.Transparent,
            ink = LightInk,
            inkSecondary = LightSecondary,
            inkMuted = LightMuted,
            hairline = Color.Black.copy(alpha = 0.055f),
            hairlineStrong = Color.Black.copy(alpha = 0.10f),
            imageRim = Color.Transparent,
            amber = LightAmber,
            amberLip = Color.Transparent,
            infoBlue = LightInfoBlue,
            infoBlueLip = Color.Transparent,
            danger = LightErrorRed,
            dangerLip = Color.Transparent,
            onDanger = LightOnErrorRed,
            dangerContainer = LightErrorContainer,
            onDangerContainer = LightOnErrorContainer,
            skeletonBase = Color.Black.copy(alpha = 0.05f),
            skeletonHighlight = Color.Black.copy(alpha = 0.11f),
            scrim = Color.Black.copy(alpha = 0.36f)
        )
    }

@Composable
fun imageOutlineColor(): Color = Color.Transparent

@Composable
fun cardRimColor(): Color = Color.Transparent

@Composable
fun dividerHairlineColor(): Color = RTheme.colors.hairline

@Composable
fun ResonanceTheme(
    accent: AccentOption = AccentOption.Emerald,
    mode: ThemeMode = ThemeMode.System,
    content: @Composable () -> Unit
) {
    val darkTheme = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val rColors = remember(accent, darkTheme) { buildRColors(accent, darkTheme) }
    CompositionLocalProvider(
        LocalResonanceDarkTheme provides darkTheme,
        LocalRColors provides rColors,
        LocalRType provides ResonanceTypeScale,
        LocalRContentColor provides rColors.ink,
        LocalRTextStyle provides ResonanceTypeScale.bodyMedium,
        content = content
    )
}
