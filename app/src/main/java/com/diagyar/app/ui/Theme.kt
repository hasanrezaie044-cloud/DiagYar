package com.diagyar.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// DiagYar premium palette: deep indigo / midnight navy / dark petrol / electric blue / turquoise.
val DeepIndigo = Color(0xFF3342C8)
val Midnight = Color(0xFF070B18)
val NavySurface = Color(0xFF10172E)
val NavySurface2 = Color(0xFF182242)
val Petrol = Color(0xFF0B3D36)
val PetrolAccent = Color(0xFF147D6B)
val ElectricBlue = Color(0xFF38B6FF)
val Turquoise = Color(0xFF2CE8C0)
val StatusGood = Color(0xFF2CE8C0)
val StatusWarn = Color(0xFFFFB02E)
val StatusBad = Color(0xFFFF4D5E)
val StatusInfo = Color(0xFF38B6FF)

private val DarkColors = darkColorScheme(
    primary = ElectricBlue, onPrimary = Color(0xFF00182B),
    secondary = Turquoise, onSecondary = Color(0xFF00332A),
    tertiary = DeepIndigo,
    background = Midnight, onBackground = Color(0xFFEDF1FF),
    surface = NavySurface, onSurface = Color(0xFFEDF1FF),
    surfaceVariant = NavySurface2, onSurfaceVariant = Color(0xFFB9C4E4),
    error = StatusBad, outline = Color(0xFF2A3763)
)
private val LightColors = lightColorScheme(
    primary = Color(0xFF2456C8), onPrimary = Color.White,
    secondary = PetrolAccent, onSecondary = Color.White,
    tertiary = DeepIndigo,
    background = Color(0xFFF2F5FC), onBackground = Color(0xFF0D1530),
    surface = Color.White, onSurface = Color(0xFF0D1530),
    surfaceVariant = Color(0xFFE3EAF8), onSurfaceVariant = Color(0xFF3D4A73),
    error = Color(0xFFD92D3F), outline = Color(0xFFC3CEEA)
)

@Composable
fun DiagYarTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
