package com.diagyar.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diagyar.app.R

// DiagYar light-first identity (reference design): white, light slate surfaces,
// electric blue brand, navy text, semantic green/red/orange.
val ElectricBlue = Color(0xFF1677E8)
val Navy = Color(0xFF172B4D)
val SlateSurface = Color(0xFFF1F5F9)
val DeepIndigo = Color(0xFF2456C8)
val Petrol = Color(0xFF0B3D36)
val PetrolAccent = Color(0xFF0E9F86)
val Turquoise = Color(0xFF12B5A5)
val StatusGood = Color(0xFF12B76A)
val StatusWarn = Color(0xFFF79009)
val StatusBad = Color(0xFFF04438)
val StatusInfo = Color(0xFF1677E8)
val DarkBg = Color(0xFF0B1220)
val NavySurface = Color(0xFF131E33)
val NavySurface2 = Color(0xFF1B2A47)

val VazirmatnFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

private fun dyTypography(): Typography {
    val f = VazirmatnFamily
    return Typography(
        headlineMedium = TextStyle(fontFamily = f, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 36.sp),
        headlineSmall = TextStyle(fontFamily = f, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 32.sp),
        titleLarge = TextStyle(fontFamily = f, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 30.sp),
        titleMedium = TextStyle(fontFamily = f, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 26.sp),
        titleSmall = TextStyle(fontFamily = f, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 22.sp),
        bodyLarge = TextStyle(fontFamily = f, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 27.sp),
        bodyMedium = TextStyle(fontFamily = f, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 24.sp),
        bodySmall = TextStyle(fontFamily = f, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 21.sp),
        labelLarge = TextStyle(fontFamily = f, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, lineHeight = 21.sp),
        labelMedium = TextStyle(fontFamily = f, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 19.sp),
        labelSmall = TextStyle(fontFamily = f, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 17.sp)
    )
}

private val LightColors = lightColorScheme(
    primary = ElectricBlue, onPrimary = Color.White,
    primaryContainer = Color(0xFFE3EEFD), onPrimaryContainer = Navy,
    secondary = PetrolAccent, onSecondary = Color.White,
    tertiary = DeepIndigo,
    background = Color.White, onBackground = Navy,
    surface = Color.White, onSurface = Navy,
    surfaceVariant = SlateSurface, onSurfaceVariant = Color(0xFF51638A),
    error = StatusBad, errorContainer = Color(0xFFFEE4E2), onErrorContainer = Color(0xFF7A271A),
    outline = Color(0xFFD9E2EC), outlineVariant = Color(0xFFE7EDF5)
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF5EA2FF), onPrimary = Color(0xFF00182B),
    secondary = Turquoise, onSecondary = Color(0xFF00332A),
    tertiary = DeepIndigo,
    background = DarkBg, onBackground = Color(0xFFEDF1FF),
    surface = NavySurface, onSurface = Color(0xFFEDF1FF),
    surfaceVariant = NavySurface2, onSurfaceVariant = Color(0xFFB9C4E4),
    error = StatusBad, outline = Color(0xFF2A3A5F)
)

/** DiagYar spacing scale (dp): one rhythm for every screen. */
object DySpacing {
    const val XS = 4; const val SM = 8; const val MD = 12; const val LG = 16
    const val XL = 20; const val XXL = 24; const val SCREEN = 16
}

private val DyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DiagYarTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = dyTypography(),
        shapes = DyShapes,
        content = content
    )
}
