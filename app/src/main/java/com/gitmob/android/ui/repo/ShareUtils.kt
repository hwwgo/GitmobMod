package com.gitmob.android.ui.repo

import android.content.Context
import android.content.Intent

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
