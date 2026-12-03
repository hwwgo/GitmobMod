package com.gitmob.android.ui.theme

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/** 动态主题色系——随浅/深模式切换，通过 LocalGmColors 提供给所有屏幕（Material 3 中性色） */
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
    bgDeep      = Color(0xFF141218),
    bgCard      = Color(0xFF1D1B20),
    bgItem      = Color(0xFF25232A),
    bgActive    = Color(0xFF302E36),
    border      = Color(0xFF36343B),
    border2     = Color(0xFF49454F),
    textPrimary   = Color(0xFFE6E1E5),
    textSecondary = Color(0xFFCAC4D0),
    textTertiary  = Color(0xFF938F99),
    isDark        = true,
)

val lightGmColors = GmColors(
    bgDeep      = Color(0xFFF7F2FA),
    bgCard      = Color(0xFFFFFBFE),
    bgItem      = Color(0xFFF3EDF7),
    bgActive    = Color(0xFFECE6F0),
    border      = Color(0xFFDED8E1),
    border2     = Color(0xFFCAC4D0),
    textPrimary   = Color(0xFF1C1B1F),
    textSecondary = Color(0xFF49454F),
    textTertiary  = Color(0xFF79747E),
    isDark        = false,
)

val LocalGmColors = compositionLocalOf { darkGmColors }
