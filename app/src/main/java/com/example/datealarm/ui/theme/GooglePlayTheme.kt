package com.example.datealarm.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// 大众点评风格极简克制配色：饱满点评橙 + 纯白卡片 + 干净中性浅灰底（无杂色）
val DianpingOrange = Color(0xFFFF6633)
val DianpingOrangeTint = Color(0xFFFFF0EB)
val DianpingOrangeDark = Color(0xFFCC3D00)
val NeutralBg = Color(0xFFF5F6F7)
val PureWhite = Color(0xFFFFFFFF)
val NeutralSurfaceVariant = Color(0xFFF0F1F3)
val NeutralBorder = Color(0xFFECEEF0)
val TextPrimary = Color(0xFF1A1A1A)
val TextSecondary = Color(0xFF75797E)
val StatusGreen = Color(0xFF16A34A)
val StatusGreenBg = Color(0xFFE8F7EE)
val StatusRed = Color(0xFFE53935)
val StatusRedBg = Color(0xFFFFEBEE)

private val PlayLightColors = lightColorScheme(
    primary = DianpingOrange,
    onPrimary = Color.White,
    primaryContainer = DianpingOrangeTint,
    onPrimaryContainer = DianpingOrangeDark,
    secondary = DianpingOrange,
    onSecondary = Color.White,
    secondaryContainer = DianpingOrangeTint,
    onSecondaryContainer = DianpingOrangeDark,
    background = NeutralBg,
    onBackground = TextPrimary,
    surface = PureWhite,
    onSurface = TextPrimary,
    surfaceVariant = NeutralSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = NeutralBorder,
    outlineVariant = NeutralBorder,
    error = StatusRed,
    errorContainer = StatusRedBg,
    onErrorContainer = StatusRed
)

private val PlayDarkColors = darkColorScheme(
    primary = Color(0xFFFF7A45),
    onPrimary = Color(0xFF4A1400),
    primaryContainer = Color(0xFF6E2200),
    onPrimaryContainer = Color(0xFFFFE5DB),
    secondary = Color(0xFF81C784),
    onSecondary = Color(0xFF0A2E12),
    secondaryContainer = Color(0xFF1B5E20),
    onSecondaryContainer = Color(0xFFE8F5E9),
    background = Color(0xFF141414),
    onBackground = Color(0xFFF2F2F2),
    surface = Color(0xFF1E1E1E),
    onSurface = Color(0xFFF2F2F2),
    surfaceVariant = Color(0xFF282828),
    onSurfaceVariant = Color(0xFFB0B3B8),
    outline = Color(0xFF333333),
    error = Color(0xFFEF9A9A),
    errorContainer = Color(0xFF7F1D1D)
)

@Composable
fun GooglePlayTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) PlayDarkColors else PlayLightColors,
        content = content
    )
}
