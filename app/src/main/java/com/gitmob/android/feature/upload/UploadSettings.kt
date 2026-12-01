package com.gitmob.android.feature.upload

import android.content.Context

/**
 * 上传设置（SharedPreferences）。
 *
 * 只放两个可调项：
 * - 默认覆盖同名文件（非 zip 上传时，重名文件是否默认勾选）
 * - 镜像覆盖率阈值（zip 覆盖仓库文件低于该比例时禁用镜像，防止误删）
 */
object UploadSettings {

    private const val PREFS = "gitmob_upload_settings"
    private const val KEY_OVERWRITE = "default_overwrite"
    private const val KEY_THRESHOLD = "mirror_threshold"

    const val DEFAULT_THRESHOLD = 80
    const val MIN_THRESHOLD = 50
    const val MAX_THRESHOLD = 100

    fun defaultOverwrite(context: Context): Boolean =
        prefs(context).getBoolean(KEY_OVERWRITE, true)

    fun setDefaultOverwrite(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_OVERWRITE, value).apply()
    }

    fun mirrorThreshold(context: Context): Int =
        prefs(context).getInt(KEY_THRESHOLD, DEFAULT_THRESHOLD).coerceIn(MIN_THRESHOLD, MAX_THRESHOLD)

    fun setMirrorThreshold(context: Context, value: Int) {
        prefs(context).edit()
            .putInt(KEY_THRESHOLD, value.coerceIn(MIN_THRESHOLD, MAX_THRESHOLD))
            .apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
