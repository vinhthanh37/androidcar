package com.autocar.os.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AutoBlack = Color(0xFF000000)
val AutoBgDark = Color(0xFF0A0D12)
val AutoCardDark = Color(0xFF141923)
val AutoCardElevated = Color(0xFF1C2331)
val AutoCyan = Color(0xFF00E5FF)
val AutoRed = Color(0xFFFF3B30)
val AutoOrange = Color(0xFFFF9500)
val AutoGreen = Color(0xFF34C759)
val AutoTextSecondary = Color(0xFF94A3B8)

private val AutoDarkColorScheme = darkColorScheme(
    primary = AutoCyan,
    secondary = AutoGreen,
    tertiary = AutoOrange,
    error = AutoRed,
    background = AutoBgDark,
    surface = AutoCardDark,
    surfaceVariant = AutoCardElevated,
    onPrimary = Color.Black,
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = AutoTextSecondary
)

private val AutoLightColorScheme = lightColorScheme(
    primary = Color(0xFF007AFF),
    secondary = AutoGreen,
    tertiary = AutoOrange,
    error = AutoRed,
    background = Color(0xFFF1F5F9),
    surface = Color.White,
    surfaceVariant = Color(0xFFE2E8F0),
    onPrimary = Color.White,
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF475569)
)

@Composable
fun AutoCarTheme(
    darkTheme: Boolean = true,
    accentColor: Color = AutoCyan,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) {
        AutoDarkColorScheme.copy(primary = accentColor)
    } else {
        AutoLightColorScheme.copy(primary = accentColor)
    }
    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}
