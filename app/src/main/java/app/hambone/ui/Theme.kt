package app.hambone.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Navy = Color(0xFF0F1B2B)
val NavyDeep = Color(0xFF0A1421)
val CardBlue = Color(0xFF17293F)
val CardBlueHigh = Color(0xFF1F3550)
val Amber = Color(0xFFF2B134)
val Mint = Color(0xFF4CC9A4)
val GlowBlue = Color(0xFF4DA6FF)
val Coral = Color(0xFFE4675C)
val Paper = Color(0xFFE9EFF7)
val Muted = Color(0xFF9FB0C6)

private val HamColors = darkColorScheme(
    primary = Amber,
    onPrimary = NavyDeep,
    primaryContainer = Color(0xFF3A2E12),
    onPrimaryContainer = Amber,
    secondary = Mint,
    onSecondary = NavyDeep,
    secondaryContainer = Color(0xFF12352C),
    onSecondaryContainer = Mint,
    tertiary = Color(0xFF7FB2E5),
    background = Navy,
    onBackground = Paper,
    surface = CardBlue,
    onSurface = Paper,
    surfaceVariant = CardBlueHigh,
    onSurfaceVariant = Muted,
    error = Coral,
    onError = NavyDeep,
    outline = Color(0xFF33506F),
)

private val HamType = Typography(
    displayLarge = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp),
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun HamBoneTheme(content: @Composable () -> Unit) {
    // The app keeps one dark look for day and night; it matches the printed pages.
    isSystemInDarkTheme()
    MaterialTheme(colorScheme = HamColors, typography = HamType, content = content)
}
