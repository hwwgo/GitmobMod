package com.gitmob.android.ui.repo

import androidx.compose.ui.graphics.Color
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 仓库相关界面共用的格式化工具。
 * 这些函数原先分散在各个 Screen 里重复实现，统一收在这里，改一处即可全局生效。
 */

private val shortDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private val longDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年MM月dd日 HH:mm")
private val BEIJING: ZoneId = ZoneId.of("Asia/Shanghai")

/** 文件大小：29MB / 453KB / 900B */
internal fun formatSize(bytes: Long): String = when {
    bytes < 1024L -> "${bytes}B"
    bytes < 1024L * 1024 -> "${bytes / 1024}KB"
    bytes < 1024L * 1024 * 1024 -> "${bytes / 1024 / 1024}MB"
    else -> "${bytes / 1024 / 1024 / 1024}GB"
}

/** GitHub 时间转北京时间，固定「yyyy-MM-dd HH:mm」；解析失败时原样返回 */
internal fun repoFormatDate(iso: String): String = try {
    OffsetDateTime.parse(iso).atZoneSameInstant(BEIJING).format(shortDateFormatter)
} catch (_: Exception) {
    iso
}

/** 详情页时间：本地时区「yyyy年MM月dd日 HH:mm」；解析失败时原样返回 */
internal fun formatDate(dateStr: String): String = try {
    OffsetDateTime.parse(dateStr).atZoneSameInstant(ZoneId.systemDefault()).format(longDateFormatter)
} catch (_: Exception) {
    dateStr
}

/** 按感知亮度判断浅色，用于决定标签文字用黑还是白 */
internal fun isColorLight(color: Color): Boolean =
    0.299 * color.red + 0.587 * color.green + 0.114 * color.blue > 0.5
