package com.gitmob.android.ui.theme

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/** 动态主题色系——随浅/深模式切换，通过 LocalGmColors 提供给所有屏幕（蓝紫 Material 3） */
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
    bgDeep      = Color(0xFF0F0D1A),
    bgCard      = Color(0xFF171427),
    bgItem      = Color(0xFF211D33),
    bgActive    = Color(0xFF2B2640),
    border      = Color(0xFF38324F),
    border2     = Color(0xFF4C4568),
    textPrimary   = Color(0xFFECE9F7),
    textSecondary = Color(0xFFBDB7D4),
    textTertiary  = Color(0xFF8B85A6),
    isDark        = true,
)

val lightGmColors = GmColors(
    bgDeep      = Color(0xFFF7F5FE),
    bgCard      = Color(0xFFFFFFFF),
    bgItem      = Color(0xFFF1EDFC),
    bgActive    = Color(0xFFE7E1F8),
    border      = Color(0xFFDDD6F0),
    border2     = Color(0xFFC6BEE0),
    textPrimary   = Color(0xFF1B1826),
    textSecondary = Color(0xFF4B4562),
    textTertiary  = Color(0xFF7A7492),
    isDark        = false,
)

val LocalGmColors = compositionLocalOf { darkGmColors }
