package com.gitmob.android.feature.upload

import android.content.Context
import android.os.Environment
import java.io.File

/**
 * GitMob 上传增强：数据模型
 *
 * 说明：
 * - 该包只做“上传计划 + 执行”，不修改原有 UploadComponents.kt。
 * - 所有网络调用都复用 ApiClient.api / ApiClient.okHttpClient。
 */

/**
 * 本次导入的来源。
 *
 * 三个入口共用同一套差异比对（新增 / 覆盖 / 未变化 / 超限判定），
 * 区别只有两点：
 * - 「文件从哪读」：zip 解压、文件夹遍历、多选文件直读；
 * - 是否为「整份内容快照」：zip / 文件夹代表一份完整内容，才做结构识别、
 *   缺失对比与镜像清空；多选文件只是往当前目录补几个文件，不涉及删除。
 */
enum class ImportSource(
    /** 「导入 zip」「导入文件夹」「上传文件」 */
    val importPhrase: String,
    /** 「与 zip 完全一致」「与文件夹完全一致」 */
    val sameAsPhrase: String,
    /** 是否代表整份内容快照（决定是否补缺失项、是否开放镜像） */
    val isSnapshot: Boolean,
) {
    ZIP("导入 zip", "与 zip 完全一致", true),
    FOLDER("导入文件夹", "与文件夹完全一致", true),
    FILES("上传文件", "与仓库完全一致", false),
}

/** 单个文件在本次上传计划中的状态 */
enum class UploadStatus {
    /** 仓库里没有 → 新增 */
    NEW,

    /** 仓库里有且内容不同 → 覆盖 */
    MODIFIED,

    /** 仓库里有且内容相同 → 不产生 blob（镜像模式下用于保留该文件） */
    UNCHANGED,

    /** 仓库里有、压缩包里没有 → 镜像模式下会被删除 */
    MISSING,

    /** 超过单文件上限 */
    TOO_LARGE,
}

/** 上传计划中的一条文件记录 */
data class UploadEntry(
    /** 仓库内相对路径，例如 "docs/a.md" */
    val repoPath: String,
    /** 本地绝对路径；MISSING / TOO_LARGE 可能为空 */
    val localPath: String = "",
    /** 新文件大小 */
    val sizeBytes: Long = 0L,
    /** 仓库中旧文件大小 */
    val oldSizeBytes: Long = 0L,
    val status: UploadStatus = UploadStatus.NEW,
    /** 仓库中已有文件的 blob sha（未变化时直接复用，避免重复上传） */
    val existingSha: String? = null,
    /** 文件 mode，覆盖时保留仓库原有 mode（如 gradlew 的 100755） */
    val mode: String = "100644",
    /** 进入面板时是否默认勾选 */
    val defaultChecked: Boolean = true,
)

/** 导入结构识别结果（zip / 文件夹共用），用于展示与阈值判断 */
data class ImportMeta(
    /** zip 文件名或文件夹名 */
    val sourceName: String = "",
    val entryCount: Int = 0,
    /** 自动剥掉的顶层目录层数（0/1/2） */
    val strippedLevels: Int = 0,
    /** 被剥掉的顶层目录名，例如 "GitMob-Android-main" */
    val wrapper: String? = null,
    /** zip 与仓库的路径命中率（0-100） */
    val matchPercent: Int = 0,
    /** 其中与仓库已有文件重合的条数（多选文件入口用于显示「N 个仓库已有」） */
    val matchedCount: Int = 0,
    /** zip 覆盖了仓库多少比例的文件（0-100），用于镜像阈值 */
    val coveragePercent: Int = 0,
    /** 命中率过低，提示用户核对路径 */
    val lowConfidence: Boolean = false,
    /** 仓库树过大被 GitHub 截断 */
    val truncatedTree: Boolean = false,
    /** 被过滤掉的文件数（.git、__MACOSX 等） */
    val skippedCount: Int = 0,
    val totalBytes: Long = 0L,
)

/** 一次上传的完整计划 */
data class UploadPlan(
    val entries: List<UploadEntry>,
    /** 仓库当前已跟踪的文件总数 */
    val repoFileCount: Int,
    /** 上传目标目录（仓库内相对路径，根目录为空串） */
    val targetDir: String,
    val meta: ImportMeta? = null,
    /** 是否允许“镜像 / 清空仓库” */
    val mirrorAvailable: Boolean = false,
    /** 不允许时的原因 */
    val mirrorBlockReason: String? = null,
    /** zip 解压临时目录，上传结束或取消后清理 */
    val extractionDir: String? = null,
    /** 导入来源：zip / 文件夹 */
    val source: ImportSource,
)

/**
 * 一次导入要用到的设置快照。
 *
 * 三个值总是同时用到，打包传参比在各处逐个读取、逐个形参更省事，
 * 也保证同一次导入里三者的取值来自同一时刻。
 */
data class UploadOptions(
    /** 覆盖同名文件是否默认勾选 */
    val defaultOverwrite: Boolean = true,
    /** 缺失文件是否默认勾选（勾选 = 删除） */
    val defaultMissing: Boolean = false,
    /** 镜像所需的最低覆盖率（%） */
    val mirrorThreshold: Int = UploadSettings.DEFAULT_THRESHOLD,
)

/** 上传相关的硬性限制 */
object UploadLimits {
    /** 单文件上限：与官方上传面板保持一致（30MB） */
    const val MAX_FILE_BYTES = 30L * 1024 * 1024

    /** zip 解压后总大小上限 */
    const val MAX_EXTRACT_BYTES = 200L * 1024 * 1024

    /** zip 条目数上限 */
    const val MAX_ENTRIES = 2000

    /** 并发创建 blob 的数量 */
    const val MAX_PARALLEL_BLOBS = 5

    /** 仓库树条目上限（GitHub trees API 约 10 万条 / 7MB 响应） */
    const val TREE_WARN_SIZE = 90_000
}

// ─── 上传设置 ────────────────────────────────────────────────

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
