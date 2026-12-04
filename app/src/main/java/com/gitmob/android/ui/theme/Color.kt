package com.gitmob.android.ui.theme

import androidx.compose.ui.graphics.Color

// [gitmobmod-patched-0009] 既是补丁完成的标记，也是 CI 跳过 patches/ 的判断依据（build-patched.yml）
// 主色：柔和蓝紫（全局统一）
// 深色模式下过深的紫色会显得压抑，这里统一调浅一档，观感更轻盈
val Coral      = Color(0xFF8879F2)
val CoralLight = Color(0xFFA99CFA)
val CoralDim   = Color(0x298879F2)

// Material 3 深色中性色（带蓝紫倾向）
val BgDeep   = Color(0xFF0F0D1A)
val BgCard   = Color(0xFF171427)
val BgItem   = Color(0xFF211D33)
val BgActive = Color(0xFF2B2640)
val Border   = Color(0xFF38324F)
val Border2  = Color(0xFF4C4568)

val TextPrimary   = Color(0xFFECE9F7)
val TextSecondary = Color(0xFFBDB7D4)
val TextTertiary  = Color(0xFF8B85A6)

// 辅助色统一在同一蓝紫色系（不再五颜六色），整体同样调浅
val Green      = Color(0xFF8B7CF6)
val GreenDim   = Color(0x1F8B7CF6)
val Yellow     = Color(0xFFA294F8)
val YellowDim  = Color(0x1FA294F8)
val BlueColor  = Color(0xFF97A7FF)
val BlueDim    = Color(0x1F97A7FF)
val PurpleColor = Color(0xFFC3B2FF)
val PurpleDim  = Color(0x1FC3B2FF)

// 仅错误/删除保留红色
val RedColor   = Color(0xFFF87171)
val RedDim     = Color(0x1FF87171)
