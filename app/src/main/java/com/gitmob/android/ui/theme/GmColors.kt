package com.gitmob.android.ui.theme

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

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
