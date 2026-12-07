package com.gitmob.android.feature.upload

/**
 * 上传计划的补充规则。
 *
 * 新增/覆盖/未变化/超限的判定在 [ImportPlanBuilder] 里（zip 与文件夹共用），
 * 这里只负责把仓库里「本次没有出现的文件」补成缺失项。
 */
object UploadPlanner {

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
