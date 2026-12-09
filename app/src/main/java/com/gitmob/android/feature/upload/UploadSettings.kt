package com.gitmob.android.feature.upload

import android.content.Context
import android.os.Environment
import java.io.File

/**
 * 上传设置（SharedPreferences）。
 *
 * 可调项：
 * - 默认覆盖同名文件（zip 导入时，重名文件是否默认勾选）
 * - 默认勾选缺失文件（zip 导入时，仓库多出来的文件是否默认勾选为删除）
 * - 镜像覆盖率阈值（zip 覆盖仓库文件低于该比例时禁用镜像，防止误删）
 * - 文件选择器默认打开的目录
 */
object UploadSettings {

    private const val PREFS = "gitmob_upload_settings"
    private const val KEY_OVERWRITE = "default_overwrite"
    private const val KEY_MISSING = "default_missing"
    private const val KEY_THRESHOLD = "mirror_threshold"
    private const val KEY_PICKER_DIR = "picker_start_dir"

    const val DEFAULT_THRESHOLD = 80
    const val MIN_THRESHOLD = 50
    const val MAX_THRESHOLD = 100

    fun defaultOverwrite(context: Context): Boolean =
        prefs(context).getBoolean(KEY_OVERWRITE, true)

    fun setDefaultOverwrite(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_OVERWRITE, value).apply()
    }

    /** 缺失文件默认是否勾选（勾选 = 从仓库删除），默认关闭，避免误删 */
    fun defaultMissing(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MISSING, false)

    fun setDefaultMissing(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_MISSING, value).apply()
    }

    fun mirrorThreshold(context: Context): Int =
        prefs(context).getInt(KEY_THRESHOLD, DEFAULT_THRESHOLD).coerceIn(MIN_THRESHOLD, MAX_THRESHOLD)

    /** 三个导入相关设置的快照，供 zip / 文件夹导入一次性取用 */
    fun options(context: Context) = UploadOptions(
        defaultOverwrite = defaultOverwrite(context),
        defaultMissing = defaultMissing(context),
        mirrorThreshold = mirrorThreshold(context),
    )

    fun setMirrorThreshold(context: Context, value: Int) {
        prefs(context).edit()
            .putInt(KEY_THRESHOLD, value.coerceIn(MIN_THRESHOLD, MAX_THRESHOLD))
            .apply()
    }

    /** 用户自定义的文件选择器起始目录；未设置或目录已不存在时回退到内部存储根目录 */
    fun pickerStartDir(context: Context): String {
        val saved = prefs(context).getString(KEY_PICKER_DIR, "").orEmpty()
        if (saved.isNotBlank()) {
            val dir = File(saved)
            if (dir.isDirectory) return saved
        }
        return Environment.getExternalStorageDirectory().absolutePath
    }

    fun setPickerStartDir(context: Context, path: String) {
        prefs(context).edit().putString(KEY_PICKER_DIR, path).apply()
    }

    fun hasCustomPickerDir(context: Context): Boolean =
        prefs(context).getString(KEY_PICKER_DIR, "").orEmpty().isNotBlank()

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
