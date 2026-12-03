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
    primaryContainer = Color(0xFF4A2A22),
    onPrimaryContainer = Color(0xFFFFDAD2),
    secondary        = BlueColor,
    onSecondary      = Color(0xFF002B4D),
    secondaryContainer = Color(0xFF25344A),
    onSecondaryContainer = Color(0xFFD6E4FF),
    tertiary         = PurpleColor,
    onTertiary       = Color(0xFF2A1B45),
    tertiaryContainer = Color(0xFF3B2D52),
    onTertiaryContainer = Color(0xFFEADDFF),
    background       = darkGmColors.bgDeep,
    onBackground     = darkGmColors.textPrimary,
    surface          = darkGmColors.bgCard,
    onSurface        = darkGmColors.textPrimary,
    surfaceVariant   = darkGmColors.bgItem,
    onSurfaceVariant = darkGmColors.textSecondary,
    surfaceTint      = Coral,
    surfaceBright    = Color(0xFF3A383F),
    surfaceDim       = darkGmColors.bgDeep,
    surfaceContainerLowest = Color(0xFF0F0D13),
    surfaceContainerLow    = Color(0xFF1A171E),
    surfaceContainer       = Color(0xFF1E1B21),
    surfaceContainerHigh   = darkGmColors.bgItem,
    surfaceContainerHighest = darkGmColors.bgActive,
    inverseSurface   = Color(0xFFE6E1E5),
    inverseOnSurface = Color(0xFF322F35),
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
    primary          = Coral,
    onPrimary        = Color.White,
    primaryContainer = Color(0xFFFFDAD2),
    onPrimaryContainer = Color(0xFF3B0A02),
    secondary        = Color(0xFF1B5FA8),
    onSecondary      = Color.White,
    secondaryContainer = Color(0xFFD6E4FF),
    onSecondaryContainer = Color(0xFF001B3D),
    tertiary         = Color(0xFF6B4E9E),
    onTertiary       = Color.White,
    tertiaryContainer = Color(0xFFEADDFF),
    onTertiaryContainer = Color(0xFF21005D),
    background       = lightGmColors.bgDeep,
    onBackground     = lightGmColors.textPrimary,
    surface          = lightGmColors.bgCard,
    onSurface        = lightGmColors.textPrimary,
    surfaceVariant   = lightGmColors.bgItem,
    onSurfaceVariant = lightGmColors.textSecondary,
    surfaceTint      = Coral,
    surfaceBright    = Color(0xFFFFFBFE),
    surfaceDim       = Color(0xFFDED8E1),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow    = lightGmColors.bgDeep,
    surfaceContainer       = lightGmColors.bgItem,
    surfaceContainerHigh   = lightGmColors.bgActive,
    surfaceContainerHighest = Color(0xFFE6E0E9),
    inverseSurface   = Color(0xFF313033),
    inverseOnSurface = Color(0xFFF4EFF4),
    inversePrimary   = Coral,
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
