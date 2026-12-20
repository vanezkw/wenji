package com.example.datealarm.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =========================================================================
// 闻记 (Wenji) Design System 2.1 · 精简 18 色令牌
// =========================================================================
// 品牌活力橙 (4)
val BrandPrimary = Color(0xFFFF5C28)
val BrandPrimaryDark = Color(0xFFC83B0E)
val BrandPrimaryTint = Color(0xFFFFF1EB)
val BrandPrimaryBorder = Color(0xFFFFD0BF)

// 画布、表面与边框 (4)
val SurfaceBg = Color(0xFFF6F7F9)
val SurfaceCard = Color(0xFFFFFFFF)
val SurfaceVariant = Color(0xFFEEF0F3)
val BorderDefault = Color(0xFFE6E8EC)

// 文字层级 (4)
val TextPrimary = Color(0xFF18191C)
val TextSecondary = Color(0xFF686D76)
val TextTertiary = Color(0xFF999FA8)
val TextOnPrimary = Color(0xFFFFFFFF)

// 语义状态 (6)
val StatusSuccess = Color(0xFF16A34A)
val StatusSuccessBg = Color(0xFFE9F8EF)
val StatusDanger = Color(0xFFE53935)
val StatusDangerBg = Color(0xFFFFECEC)
val StatusWarning = Color(0xFFD97706)
val StatusWarningBg = Color(0xFFFEF3C7)

// 7 级标准圆角令牌 (Wenji Layout)
object WenjiRadius {
    val Xs = 6.dp
    val Sm = 10.dp
    val Md = 14.dp
    val Lg = 18.dp
    val Xl = 24.dp
    val Xxl = 28.dp
    val Pill = 999.dp
}

// =========================================================================
// 精简 7 级字号 · 11 套排版样式 (64 / 24 / 20 / 16 / 14 / 12 / 11 sp)
// =========================================================================
object WenjiTextStyles {
    val DisplayClock = TextStyle(fontSize = 64.sp, lineHeight = 72.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
    val PageTitle = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
    val ModalTitle = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp)
    val CardTitle = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
    val BodyBold = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
    val BodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
    val BodyRegular = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal)
    val CaptionBold = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold)
    val CaptionMedium = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium)
    val CaptionRegular = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal)
    val LabelBadge = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium)
}

private val WenjiTypography = Typography(
    displayLarge = WenjiTextStyles.DisplayClock,
    headlineSmall = WenjiTextStyles.PageTitle,
    titleLarge = WenjiTextStyles.ModalTitle,
    titleMedium = WenjiTextStyles.CardTitle,
    titleSmall = WenjiTextStyles.BodyBold,
    bodyLarge = WenjiTextStyles.BodyMedium,
    bodyMedium = WenjiTextStyles.BodyRegular,
    bodySmall = WenjiTextStyles.CaptionRegular,
    labelLarge = WenjiTextStyles.CaptionBold,
    labelMedium = WenjiTextStyles.CaptionMedium,
    labelSmall = WenjiTextStyles.LabelBadge
)

private val WenjiLightColors = lightColorScheme(
    primary = BrandPrimary,
    onPrimary = TextOnPrimary,
    primaryContainer = BrandPrimaryTint,
    onPrimaryContainer = BrandPrimaryDark,
    secondary = StatusSuccess,
    onSecondary = TextOnPrimary,
    secondaryContainer = StatusSuccessBg,
    onSecondaryContainer = StatusSuccess,
    tertiary = StatusWarning,
    onTertiary = TextOnPrimary,
    tertiaryContainer = StatusWarningBg,
    onTertiaryContainer = StatusWarning,
    background = SurfaceBg,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = BorderDefault,
    outlineVariant = BorderDefault,
    error = StatusDanger,
    onError = TextOnPrimary,
    errorContainer = StatusDangerBg,
    onErrorContainer = StatusDanger
)

private val WenjiDarkColors = darkColorScheme(
    primary = Color(0xFFFF7A45),
    onPrimary = Color(0xFF4A1400),
    primaryContainer = Color(0xFF5A1F08),
    onPrimaryContainer = Color(0xFFFFE5DB),
    secondary = Color(0xFF4ADE80),
    onSecondary = Color(0xFF0A2E12),
    secondaryContainer = Color(0xFF14532D),
    onSecondaryContainer = Color(0xFFE9F8EF),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = Color(0xFF78350F),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF141518),
    onBackground = Color(0xFFF2F3F5),
    surface = Color(0xFF1E2024),
    onSurface = Color(0xFFF2F3F5),
    surfaceVariant = Color(0xFF282B30),
    onSurfaceVariant = Color(0xFFA0A5AE),
    outline = Color(0xFF343840),
    error = Color(0xFFF87171),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFFECEC)
)

@Composable
fun GooglePlayTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) WenjiDarkColors else WenjiLightColors,
        typography = WenjiTypography,
        content = content
    )
}
