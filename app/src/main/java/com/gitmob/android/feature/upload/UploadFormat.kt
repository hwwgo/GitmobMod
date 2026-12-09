package com.gitmob.android.feature.upload

/**
 * 文件大小的展示格式（上传 / 导入相关界面共用）。
 *
 * 面板、列表、汇总行原先各写了一份，统一收在这里，改一处即可全局生效。
 */
internal fun formatSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / 1024.0 / 1024.0)
    bytes >= 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
