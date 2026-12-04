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
