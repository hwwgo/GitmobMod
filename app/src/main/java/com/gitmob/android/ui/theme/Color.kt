package com.gitmob.android.ui.theme

import androidx.compose.ui.graphics.Color

// [gitmobmod-patched-0009] 既是补丁完成的标记，也是 CI 跳过 patches/ 的判断依据（build-patched.yml）
// 主色：偏蓝的蓝紫（色相 ~222°，比 2.0 的 #8879F2 更蓝、紫味更少）
// 深色模式下过深的紫色会显得压抑，这里统一调浅一档，观感更轻盈
val Coral      = Color(0xFF6B93F5)
val CoralLight = Color(0xFFA3BDFA)
val CoralDim   = Color(0x296B93F5)

// Material 3 深色中性色（带蓝倾向）
val BgDeep   = Color(0xFF0B0F1A)
val BgCard   = Color(0xFF121725)
val BgItem   = Color(0xFF1A2133)
val BgActive = Color(0xFF232D45)
val Border   = Color(0xFF2C3849)
val Border2  = Color(0xFF3E4E66)

val TextPrimary   = Color(0xFFE9EEF9)
val TextSecondary = Color(0xFFB5C1D4)
val TextTertiary  = Color(0xFF8593A8)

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
