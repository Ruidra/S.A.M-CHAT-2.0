package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

enum class ThemeMode {
    AUTO, LIGHT, DARK
}

private val LightColorScheme = lightColorScheme(
    primary = SamAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9FDD3),
    onPrimaryContainer = Color(0xFF025144),
    secondary = SamAccentDark,
    onSecondary = Color.White,
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111B21),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111B21),
    surfaceVariant = Color(0xFFF0F2F5),
    onSurfaceVariant = Color(0xFF667781),
    outline = Color(0xFFE9EDEF),
    error = SamDanger,
    onError = Color.White,
)

private val DarkColorScheme = darkColorScheme(
    primary = SamAccent,
    onPrimary = Color(0xFF0B141A),
    primaryContainer = Color(0xFF103629),
    onPrimaryContainer = Color(0xFF21C063),
    secondary = SamAccentDark,
    onSecondary = Color.White,
    background = Color(0xFF111B21),
    onBackground = Color(0xFFE9EDEF),
    surface = Color(0xFF111B21),
    onSurface = Color(0xFFE9EDEF),
    surfaceVariant = Color(0xFF202C33),
    onSurfaceVariant = Color(0xFF8696A0),
    outline = Color(0xFF222D34),
    error = Color(0xFFFF4D6D),
    onError = Color.Black,
)

@Composable
fun SamChatTheme(
    themeMode: ThemeMode = ThemeMode.AUTO,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.AUTO -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val samColors = if (isDark) DarkSamColors else LightSamColors
    val m3Scheme = if (isDark) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalSamColors provides samColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = Typography,
            content = content,
        )
    }
}
