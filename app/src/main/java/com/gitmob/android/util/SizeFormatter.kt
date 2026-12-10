package com.gitmob.android.util

/**
 * 文件大小的三种展示规格。
 *
 * 仓库文件列表、发行版产物、上传面板、文件选择器原先各写了一份换算逻辑，
 * 数值边界处理略有出入；统一到这里，调用方按视觉规格选用，不再各自实现。
 */

/** 整数单位：29MB / 453KB / 900B（仓库文件列表、发行版产物） */
fun formatSize(bytes: Long): String = when {
    bytes < 1024L -> "${bytes}B"
    bytes < 1024L * 1024 -> "${bytes / 1024}KB"
    bytes < 1024L * 1024 * 1024 -> "${bytes / 1024 / 1024}MB"
    else -> "${bytes / 1024 / 1024 / 1024}GB"
}

/** 一位小数：29.1 MB / 453.0 KB（上传面板的勾选汇总） */
fun formatSizeDecimal(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / 1024.0 / 1024.0)
    bytes >= 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

/** 两位小数、单字母单位：29.17M / 46.98K（文件选择器，与参考截图一致） */
fun formatSizeCompact(bytes: Long): String = when {
    bytes >= 1024L * 1024 -> String.format(java.util.Locale.US, "%.2fM", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format(java.util.Locale.US, "%.2fK", bytes / 1024.0)
    else -> "${bytes}B"
}
