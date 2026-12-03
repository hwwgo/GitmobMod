package com.gitmob.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.gitmob.android.auth.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary          = Coral,
    onPrimary        = Color.White,
    primaryContainer = Color(0xFF3A2E8C),
    onPrimaryContainer = Color(0xFFE5DFFF),
    secondary        = Color(0xFF8B7CF6),
    onSecondary      = Color(0xFF1B1450),
    secondaryContainer = Color(0xFF2E2760),
    onSecondaryContainer = Color(0xFFE5DFFF),
    tertiary         = Color(0xFFB39DFF),
    onTertiary       = Color(0xFF2A1B6B),
    tertiaryContainer = Color(0xFF3B2E6B),
    onTertiaryContainer = Color(0xFFEDE7FF),
    background       = darkGmColors.bgDeep,
    onBackground     = darkGmColors.textPrimary,
    surface          = darkGmColors.bgCard,
    onSurface        = darkGmColors.textPrimary,
    surfaceVariant   = darkGmColors.bgItem,
    onSurfaceVariant = darkGmColors.textSecondary,
    surfaceTint      = Coral,
    surfaceBright    = Color(0xFF2B2640),
    surfaceDim       = Color(0xFF0B0914),
    surfaceContainerLowest = Color(0xFF0B0914),
    surfaceContainerLow    = Color(0xFF121020),
    surfaceContainer       = Color(0xFF1A1628),
    surfaceContainerHigh   = darkGmColors.bgItem,
    surfaceContainerHighest = darkGmColors.bgActive,
    inverseSurface   = Color(0xFFECE9F7),
    inverseOnSurface = Color(0xFF1B1826),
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
    primary          = Color(0xFF5B4BD6),
    onPrimary        = Color.White,
    primaryContainer = Color(0xFFE4DFFF),
    onPrimaryContainer = Color(0xFF1B1450),
    secondary        = Color(0xFF6C5CE7),
    onSecondary      = Color.White,
    secondaryContainer = Color(0xFFE4DFFF),
    onSecondaryContainer = Color(0xFF231A5C),
    tertiary         = Color(0xFF8B7CF6),
    onTertiary       = Color.White,
    tertiaryContainer = Color(0xFFEDE7FF),
    onTertiaryContainer = Color(0xFF231A5C),
    background       = lightGmColors.bgDeep,
    onBackground     = lightGmColors.textPrimary,
    surface          = lightGmColors.bgCard,
    onSurface        = lightGmColors.textPrimary,
    surfaceVariant   = lightGmColors.bgItem,
    onSurfaceVariant = lightGmColors.textSecondary,
    surfaceTint      = Color(0xFF5B4BD6),
    surfaceBright    = Color.White,
    surfaceDim       = Color(0xFFDDD6F0),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow    = lightGmColors.bgDeep,
    surfaceContainer       = lightGmColors.bgItem,
    surfaceContainerHigh   = lightGmColors.bgActive,
    surfaceContainerHighest = Color(0xFFE0D9F5),
    inverseSurface   = Color(0xFF2B2640),
    inverseOnSurface = Color(0xFFF3F0FF),
    inversePrimary   = Color(0xFFB9A8FF),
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
