package com.gitmob.android.feature.upload

import java.io.File

/**
 * 非 zip 场景的上传计划：
 * - 每个本地文件与仓库树对比 → 新增 / 覆盖 / 未变化 / 超限
 * - 仓库中其余文件 → 缺失（清空仓库时会被删除）
 */
object UploadPlanner {

    fun planForFiles(
        localFiles: List<Pair<String, String>>, // (本地绝对路径, 仓库相对路径)
        targetDir: String,
        snapshot: RepoSnapshot,
        defaultOverwrite: Boolean,
    ): UploadPlan {
        require(localFiles.isNotEmpty()) { "没有选择任何文件" }
        val entries = ArrayList<UploadEntry>(localFiles.size)
        val planned = HashSet<String>(localFiles.size)

        for ((localPath, repoPath) in localFiles) {
            val file = File(localPath)
            if (!file.exists() || !file.isFile) continue
            planned.add(repoPath)
            val existing = snapshot.file(repoPath)
            val size = file.length()

            val status: UploadStatus
            var existingSha: String? = null
            if (size > UploadLimits.MAX_FILE_BYTES) {
                status = UploadStatus.TOO_LARGE
            } else if (existing == null) {
                status = UploadStatus.NEW
            } else {
                existingSha = existing.sha
                val same = runCatching { GitBlob.sha1File(file) == existing.sha }.getOrDefault(false)
                status = if (same) UploadStatus.UNCHANGED else UploadStatus.MODIFIED
            }

            entries.add(
                UploadEntry(
                    repoPath = repoPath,
                    localPath = localPath,
                    sizeBytes = size,
                    oldSizeBytes = existing?.size ?: 0L,
                    status = status,
                    existingSha = existingSha,
                    mode = existing?.mode ?: "100644",
                    defaultChecked = when (status) {
                        UploadStatus.NEW -> true
                        UploadStatus.MODIFIED -> defaultOverwrite
                        else -> false
                    },
                )
            )
        }

        require(entries.isNotEmpty()) { "选中的文件都不可读取" }

        appendMissingEntries(entries, planned, snapshot)

        val tooLargeCount = entries.count { it.status == UploadStatus.TOO_LARGE }
        return UploadPlan(
            entries = entries,
            repoFileCount = snapshot.fileCount,
            targetDir = targetDir,
            mirrorAvailable = snapshot.fileCount > 0 && !snapshot.truncated && tooLargeCount == 0,
            mirrorBlockReason = when {
                snapshot.fileCount == 0 -> "仓库为空，无需清空"
                snapshot.truncated -> "仓库文件过多，无法安全统计全部文件"
                tooLargeCount > 0 -> "存在 $tooLargeCount 个超限文件，清空仓库会删除它们，已禁用"
                else -> null
            },
            isZip = false,
        )
    }

    /**
     * 把仓库里未出现在本次计划中的文件补成 MISSING 记录（仅用于展示与删除）。
     * @param defaultChecked 是否默认勾选（勾选 = 从仓库删除），由设置项控制，默认关闭
     */
    fun appendMissingEntries(
        entries: MutableList<UploadEntry>,
        planned: Set<String>,
        snapshot: RepoSnapshot,
        defaultChecked: Boolean = false,
    ) {
        val missing = snapshot.files.keys
            .filter { it !in planned }
            .sorted()
        for (path in missing) {
            val info = snapshot.files.getValue(path)
            entries.add(
                UploadEntry(
                    repoPath = path,
                    localPath = "",
                    sizeBytes = info.size,
                    oldSizeBytes = info.size,
                    status = UploadStatus.MISSING,
                    existingSha = info.sha,
                    mode = info.mode,
                    defaultChecked = defaultChecked,
                )
            )
        }
    }
}
