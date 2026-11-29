package com.diagyar.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Indigo = Color(0xFF3D5AFE)
val DeepIndigo = Color(0xFF1A237E)
val Petrol = Color(0xFF004D40)
val PetrolDark = Color(0xFF00251A)
val ElectricBlue = Color(0xFF00B0FF)
val Turquoise = Color(0xFF1DE9B6)
val DarkBg = Color(0xFF0B1020)
val DarkSurface = Color(0xFF141B33)

private val DarkColors = darkColorScheme(
    primary = ElectricBlue, secondary = Turquoise, tertiary = Indigo,
    background = DarkBg, surface = DarkSurface, onBackground = Color(0xFFE8EAF6),
    onSurface = Color(0xFFE8EAF6), error = Color(0xFFFF5252)
)
private val LightColors = lightColorScheme(
    primary = DeepIndigo, secondary = Petrol, tertiary = ElectricBlue,
    background = Color(0xFFF4F6FB), surface = Color.White
)

@Composable
fun DiagYarTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
