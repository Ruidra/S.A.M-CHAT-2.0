package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand & WhatsApp-inspired S.A.M-CHAT colors
val SamAccent = Color(0xFF00A884)
val SamAccentDark = Color(0xFF008069)
val SamUnreadGreen = Color(0xFF25D366)
val SamTickBlue = Color(0xFF53BDEB)
val SamDanger = Color(0xFFEA0038)

@Immutable
data class SamColors(
    val accent: Color,
    val accentDark: Color,
    val topBarContainer: Color,
    val topBarContent: Color,
    val topBarSubContent: Color,
    val background: Color,
    val panel: Color,
    val panelSecondary: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val divider: Color,
    val hover: Color,
    val active: Color,
    val bubbleOut: Color,
    val bubbleIn: Color,
    val chatBackground: Color,
    val tickRead: Color,
    val tickDefault: Color,
    val danger: Color,
    val unreadBadge: Color,
    val chipActiveBg: Color,
    val chipActiveText: Color,
    val fabIcon: Color,
    val systemPillBg: Color,
    val systemPillText: Color,
    val wallpaperStroke: Color,
    val isDark: Boolean,
)

val LightSamColors = SamColors(
    accent = SamAccent,
    accentDark = SamAccentDark,
    topBarContainer = SamAccentDark,
    topBarContent = Color.White,
    topBarSubContent = Color(0xFFD9FDD3),
    background = Color(0xFFD1D7DB),
    panel = Color(0xFFFFFFFF),
    panelSecondary = Color(0xFFF0F2F5),
    textPrimary = Color(0xFF111B21),
    textMuted = Color(0xFF667781),
    divider = Color(0xFFE9EDEF),
    hover = Color(0xFFF5F6F6),
    active = Color(0xFFF0F2F5),
    bubbleOut = Color(0xFFD9FDD3),
    bubbleIn = Color(0xFFFFFFFF),
    chatBackground = Color(0xFFEFEAE2),
    tickRead = SamTickBlue,
    tickDefault = Color(0xFF667781),
    danger = SamDanger,
    unreadBadge = SamUnreadGreen,
    chipActiveBg = Color(0xFFD9FDD3),
    chipActiveText = Color(0xFF025144),
    fabIcon = Color.White,
    systemPillBg = Color(0xD9FFFFFF),
    systemPillText = Color(0xFF54656F),
    wallpaperStroke = Color(0x0E000000),
    isDark = false,
)

val DarkSamColors = SamColors(
    accent = SamAccent,
    accentDark = SamAccentDark,
    topBarContainer = Color(0xFF202C33),
    topBarContent = Color(0xFFE9EDEF),
    topBarSubContent = Color(0xFF8696A0),
    background = Color(0xFF0C1317),
    panel = Color(0xFF111B21),
    panelSecondary = Color(0xFF202C33),
    textPrimary = Color(0xFFE9EDEF),
    textMuted = Color(0xFF8696A0),
    divider = Color(0xFF222D34),
    hover = Color(0xFF202C33),
    active = Color(0xFF2A3942),
    bubbleOut = Color(0xFF005C4B),
    bubbleIn = Color(0xFF202C33),
    chatBackground = Color(0xFF0B141A),
    tickRead = SamTickBlue,
    tickDefault = Color(0xFF8696A0),
    danger = Color(0xFFFF4D6D),
    unreadBadge = SamAccent,
    chipActiveBg = Color(0xFF103629),
    chipActiveText = Color(0xFF21C063),
    fabIcon = Color(0xFF0B141A),
    systemPillBg = Color(0xD9182229),
    systemPillText = Color(0xFF8696A0),
    wallpaperStroke = Color(0x0BFFFFFF),
    isDark = true,
)

val LocalSamColors = staticCompositionLocalOf { LightSamColors }

private val AvatarPalette = listOf(
    Color(0xFF1F8F6A),
    Color(0xFF2F6FB3),
    Color(0xFFC96A2B),
    Color(0xFF7A5CC7),
    Color(0xFFB24B63),
    Color(0xFF4F7A2F),
    Color(0xFF0F8A8A),
    Color(0xFF8A5A2B),
)

fun avatarColorFor(name: String): Color {
    val sum = name.ifEmpty { "U" }.sumOf { it.code }
    return AvatarPalette[sum % AvatarPalette.size]
}
