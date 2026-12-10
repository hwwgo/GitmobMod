package com.gitmob.android.ui.repo

import androidx.compose.ui.graphics.Color
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import android.content.Context
import android.content.Intent

/**
 * 仓库相关界面共用的格式化工具。
 * 这些函数原先分散在各个 Screen 里重复实现，统一收在这里，改一处即可全局生效。
 */

private val shortDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private val longDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年MM月dd日 HH:mm")
private val BEIJING: ZoneId = ZoneId.of("Asia/Shanghai")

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

// ── README 折叠态纯文本预览 ─────────────────────────────────────────
// 正则提到文件级：折叠卡片每次重组都会调用，避免反复编译 Pattern
private val mdImage = Regex("!\\[[^\\]]*]\\([^)]*\\)")
private val mdLink = Regex("\\[([^\\]]*)]\\([^)]*\\)")
private val mdHeading = Regex("^\\s{0,3}#{1,6}\\s*")
private val mdBullet = Regex("^\\s*[-*+]\\s+")
private val mdQuote = Regex("^\\s*>\\s?")
private val mdFence = Regex("^\\s*(```|~~~).*$")

/**
 * 把 Markdown 压成适合折叠展示的纯文本（去掉图片/链接语法、标题井号、列表符号等）。
 * 只取前 12 个非空行，lineSequence 是惰性的，README 再长也只处理开头部分。
 */
internal fun readmePlainPreview(markdown: String): String = markdown
    .lineSequence()
    .map { raw ->
        var s = mdFence.replace(raw, "")
        s = mdImage.replace(s, "")
        s = mdLink.replace(s) { it.groupValues[1] }
        s = mdHeading.replace(s, "")
        s = mdBullet.replace(s, "· ")
        s = mdQuote.replace(s, "")
        s = s.replace("**", "").replace("__", "").replace("`", "")
        s.trim()
    }
    .filter { it.isNotEmpty() && !(it.startsWith("<") && it.endsWith(">")) }
    .take(12)
    .joinToString("\n")

// ─── 原 ShareUtils.kt ───────────────────────────────────────

/**
 * 统一的「纯文本分享」入口。
 * 原先每个详情页都手写一遍 ACTION_SEND + createChooser，这里收拢成一份。
 */
internal fun shareText(
    context: Context,
    text: String,
    subject: String,
    chooserTitle: String,
) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        putExtra(Intent.EXTRA_SUBJECT, subject)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
}
