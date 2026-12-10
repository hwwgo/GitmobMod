package com.gitmob.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.gitmob.android.auth.ThemeMode
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf

/** 动态主题色系——随浅/深模式切换，通过 LocalGmColors 提供给所有屏幕（偏蓝的蓝紫 Material 3） */
@Stable
data class GmColors(
    val bgDeep: Color,
    val bgCard: Color,
    val bgItem: Color,
    val bgActive: Color,
    val border: Color,
    val border2: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val isDark: Boolean,
)

val darkGmColors = GmColors(
    bgDeep      = Color(0xFF0B0F1A),
    bgCard      = Color(0xFF121725),
    bgItem      = Color(0xFF1A2133),
    bgActive    = Color(0xFF232D45),
    border      = Color(0xFF2C3849),
    border2     = Color(0xFF3E4E66),
    textPrimary   = Color(0xFFE9EEF9),
    textSecondary = Color(0xFFB5C1D4),
    textTertiary  = Color(0xFF8593A8),
    isDark        = true,
)

val lightGmColors = GmColors(
    bgDeep      = Color(0xFFF5F8FE),
    bgCard      = Color(0xFFFFFFFF),
    bgItem      = Color(0xFFEDF3FC),
    bgActive    = Color(0xFFE2EAF8),
    border      = Color(0xFFD7E1EF),
    border2     = Color(0xFFC0CDE2),
    textPrimary   = Color(0xFF151A24),
    textSecondary = Color(0xFF46536A),
    textTertiary  = Color(0xFF74839B),
    isDark        = false,
)

val LocalGmColors = compositionLocalOf { darkGmColors }

// ─── 原 Color.kt ───────────────────────────────────────

// 主色：偏蓝的蓝紫（色相 ~222°，比 2.0 的 #8879F2 更蓝、紫味更少）
// 深色模式下过深的紫色会显得压抑，这里统一调浅一档，观感更轻盈
val Coral      = Color(0xFF6B93F5)
val CoralDim   = Color(0x296B93F5)

// 中性色（BgDeep/BgCard/border/text* 等）统一由 theme/GmColors.kt 的 GmColors 提供，
// 支持浅色模式随 LocalGmColors 切换，这里不再重复定义。

// 辅助色统一在同一蓝色系（不再五颜六色），整体同样调浅
val Green      = Color(0xFF74C0F0)
val GreenDim   = Color(0x1F74C0F0)
val Yellow     = Color(0xFFA5C2FA)
val YellowDim  = Color(0x1FA5C2FA)
val BlueColor  = Color(0xFF8FCCFF)
val BlueDim    = Color(0x1F8FCCFF)
val PurpleColor = Color(0xFFC6D6FF)
val PurpleDim  = Color(0x1FC6D6FF)

// 仅错误/删除保留红色
val RedColor   = Color(0xFFF87171)
val RedDim     = Color(0x1FF87171)

private val DarkColorScheme = darkColorScheme(
    primary          = Coral,
    onPrimary        = Color.White,
    primaryContainer = Color(0xFF24417F),
    onPrimaryContainer = Color(0xFFE3EDFF),
    secondary        = Color(0xFFA3BDFA),
    onSecondary      = Color(0xFF0B1E3D),
    secondaryContainer = Color(0xFF27395C),
    onSecondaryContainer = Color(0xFFDDE8FF),
    tertiary         = Color(0xFFBBD4FF),
    onTertiary       = Color(0xFF0A2240),
    tertiaryContainer = Color(0xFF2E4A72),
    onTertiaryContainer = Color(0xFFE2EEFF),
    background       = darkGmColors.bgDeep,
    onBackground     = darkGmColors.textPrimary,
    surface          = darkGmColors.bgCard,
    onSurface        = darkGmColors.textPrimary,
    surfaceVariant   = darkGmColors.bgItem,
    onSurfaceVariant = darkGmColors.textSecondary,
    surfaceTint      = Coral,
    surfaceBright    = Color(0xFF232D45),
    surfaceDim       = Color(0xFF070A12),
    surfaceContainerLowest = Color(0xFF070A12),
    surfaceContainerLow    = Color(0xFF0E1422),
    surfaceContainer       = Color(0xFF151B2A),
    surfaceContainerHigh   = darkGmColors.bgItem,
    surfaceContainerHighest = darkGmColors.bgActive,
    inverseSurface   = Color(0xFFE9EEF9),
    inverseOnSurface = Color(0xFF161C2A),
    inversePrimary   = Coral,
    error            = Color(0xFFF2B8B5),
    onError          = Color(0xFF601410),
    errorContainer   = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    outline          = darkGmColors.textTertiary,
    outlineVariant   = darkGmColors.border,
    scrim            = Color.Black,
)

private val LightColorScheme = lightColorScheme(
    primary          = Color(0xFF2F6BE0),
    onPrimary        = Color.White,
    primaryContainer = Color(0xFFDCE8FF),
    onPrimaryContainer = Color(0xFF06224F),
    secondary        = Color(0xFF3E77E6),
    onSecondary      = Color.White,
    secondaryContainer = Color(0xFFDCE8FF),
    onSecondaryContainer = Color(0xFF0B2A57),
    tertiary         = Color(0xFF6B93F5),
    onTertiary       = Color.White,
    tertiaryContainer = Color(0xFFE6EFFF),
    onTertiaryContainer = Color(0xFF0B2A57),
    background       = lightGmColors.bgDeep,
    onBackground     = lightGmColors.textPrimary,
    surface          = lightGmColors.bgCard,
    onSurface        = lightGmColors.textPrimary,
    surfaceVariant   = lightGmColors.bgItem,
    onSurfaceVariant = lightGmColors.textSecondary,
    surfaceTint      = Color(0xFF2F6BE0),
    surfaceBright    = Color.White,
    surfaceDim       = Color(0xFFD9E2F2),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow    = lightGmColors.bgDeep,
    surfaceContainer       = lightGmColors.bgItem,
    surfaceContainerHigh   = lightGmColors.bgActive,
    surfaceContainerHighest = Color(0xFFDCE6F7),
    inverseSurface   = Color(0xFF232D45),
    inverseOnSurface = Color(0xFFF0F5FF),
    inversePrimary   = Color(0xFFA3BDFA),
    error            = Color(0xFFB3261E),
    onError          = Color.White,
    errorContainer   = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    outline          = lightGmColors.textTertiary,
    outlineVariant   = lightGmColors.border,
    scrim            = Color.Black,
)

@Composable
fun GitMobTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.LIGHT  -> false
        ThemeMode.DARK   -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val gmColors = if (useDark) darkGmColors else lightGmColors

    // 全局圆角：统一按钮、弹窗、底部面板、卡片的观感
    val gmShapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

    CompositionLocalProvider(LocalGmColors provides gmColors) {
        MaterialTheme(
            colorScheme = if (useDark) DarkColorScheme else LightColorScheme,
            typography  = Typography,
            shapes      = gmShapes,
        ) {
            Surface(
                color = gmColors.bgDeep,
                contentColor = gmColors.textPrimary,
                content = content,
            )
        }
    }
}

// ─── 原 Type.kt ───────────────────────────────────────

val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
    ),
)
