package app.resonance.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.resonance.R

/** Real static Geist Sans weight files driving every glyph across the custom Resonance UI. */
val GeistSans = FontFamily(
    Font(R.font.geist_regular, weight = FontWeight.Light),
    Font(R.font.geist_regular, weight = FontWeight.Normal),
    Font(R.font.geist_medium, weight = FontWeight.Medium),
    Font(R.font.geist_semibold, weight = FontWeight.SemiBold),
    Font(R.font.geist_bold, weight = FontWeight.Bold),
    Font(R.font.geist_extrabold, weight = FontWeight.ExtraBold),
    Font(R.font.geist_black, weight = FontWeight.Black)
)

/** Kept as aliases so any legacy reference resolves directly to Geist Sans. */
val Lexend: FontFamily = GeistSans
val MavenPro: FontFamily = GeistSans

@Immutable
data class RTypeScale(
    val displayLarge: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 42.sp,
        lineHeight = 45.sp,
        letterSpacing = (-1.6).sp,
        fontFeatureSettings = "tnum"
    ),
    val displayMedium: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-1.1).sp,
        fontFeatureSettings = "tnum"
    ),
    val displaySmall: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.8).sp
    ),
    val headlineLarge: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.85).sp
    ),
    val headlineMedium: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.45).sp
    ),
    val headlineSmall: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.3).sp
    ),
    val titleLarge: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.Bold,
        fontSize = 16.5.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.2).sp
    ),
    val titleMedium: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.15).sp
    ),
    val titleSmall: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.1).sp
    ),
    val bodyLarge: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.05).sp
    ),
    val bodyMedium: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    val bodySmall: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.sp
    ),
    val labelLarge: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.1).sp
    ),
    val labelMedium: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    val labelSmall: TextStyle = TextStyle(
        fontFamily = GeistSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum"
    )
)

val ResonanceTypeScale = RTypeScale()
