package com.gitmob.android.feature.upload

import java.io.File

/**
 * 导入内容里的一条候选文件（ZIP 条目或文件夹里的文件）。
 *
 * @param name      相对「导入根」的路径，用于结构映射
 * @param localPath 本地可读文件；超限时为空
 */
internal data class ImportCandidate(
    val name: String,
    val localPath: String,
    val sizeBytes: Long,
    val tooLarge: Boolean = false,
)

/**
 * 生成上传计划的公共管线：ZIP 与文件夹都走这里。
 *
 * 步骤与原来 zip 的 analyze() 完全一致：
 * 结构映射 → 新增/覆盖/未变化/超限判定 → 补齐缺失项 → 计算镜像可用性与阈值。
 */
internal object ImportPlanBuilder {

    fun build(
        candidates: List<ImportCandidate>,
        targetDir: String,
        snapshot: RepoSnapshot,
        options: UploadOptions,
        source: ImportSource,
        /** zip 文件名或文件夹名，仅用于展示 */
        sourceName: String,
        /** 已被过滤掉的条目数（垃圾文件、不可读、未映射等） */
        skipped: Int,
        totalBytes: Long,
        extractionDir: String? = null,
    ): UploadPlan {
        require(candidates.isNotEmpty()) { "没有可导入的文件" }

        val choice = ImportMapper.chooseMapping(
            names = candidates.map { it.name },
            targetDir = targetDir,
            repoPaths = snapshot.files.keys,
            repoEmpty = snapshot.fileCount == 0,
        )

        var skip = skipped
        var matchedRepo = 0
        val entries = ArrayList<UploadEntry>(candidates.size)
        val planned = HashSet<String>(candidates.size)

        for (i in candidates.indices) {
            val repoPath = choice.paths[i]
            if (repoPath == null) { skip++; continue }
            if (!planned.add(repoPath)) { skip++; continue } // 同一仓库路径出现多次

            val candidate = candidates[i]
            val existing = snapshot.file(repoPath)
            // 命中数按「去重后的仓库路径」统计，直接在这里累加，省掉一趟独立遍历
            if (existing != null) matchedRepo++

            if (candidate.tooLarge || candidate.localPath.isEmpty()) {
                entries.add(tooLargeEntry(repoPath, candidate.sizeBytes, existing))
                continue
            }

            val localFile = File(candidate.localPath)
            if (!localFile.isFile) { skip++; continue }

            val status = when {
                existing == null -> UploadStatus.NEW
                GitBlob.sha1File(localFile) == existing.sha -> UploadStatus.UNCHANGED
                else -> UploadStatus.MODIFIED
            }
            entries.add(
                UploadEntry(
                    repoPath = repoPath,
                    localPath = localFile.absolutePath,
                    sizeBytes = candidate.sizeBytes,
                    oldSizeBytes = existing?.size ?: 0L,
                    status = status,
                    existingSha = existing?.sha,
                    mode = existing?.mode ?: "100644",
                    defaultChecked = when (status) {
                        UploadStatus.NEW -> true
                        UploadStatus.MODIFIED -> options.defaultOverwrite
                        else -> false
                    },
                )
            )
        }
        require(entries.isNotEmpty()) { "没有可导入的文件" }

        UploadPlanner.appendMissingEntries(entries, planned, snapshot, options.defaultMissing)

        val coveragePercent =
            if (snapshot.fileCount == 0) 100 else matchedRepo * 100 / snapshot.fileCount
        val matchPercent = choice.score
        val tooLargeCount = entries.count { it.status == UploadStatus.TOO_LARGE }
        val mirrorAvailable = snapshot.fileCount > 0 &&
            !snapshot.truncated &&
            coveragePercent >= options.mirrorThreshold &&
            tooLargeCount == 0
        val blockReason = when {
            snapshot.fileCount == 0 -> "仓库为空，无需镜像"
            snapshot.truncated -> "仓库文件过多，无法安全统计全部文件"
            tooLargeCount > 0 -> "存在 $tooLargeCount 个超限文件，镜像会删除它们，已禁用"
            coveragePercent < options.mirrorThreshold ->
                "内容只覆盖仓库 $coveragePercent% 的文件，低于阈值 ${options.mirrorThreshold}%"
            else -> null
        }

        return UploadPlan(
            entries = entries,
            repoFileCount = snapshot.fileCount,
            targetDir = targetDir,
            meta = ImportMeta(
                sourceName = sourceName,
                entryCount = candidates.size,
                strippedLevels = choice.levels,
                wrapper = choice.wrapper,
                matchPercent = matchPercent,
                coveragePercent = coveragePercent,
                lowConfidence = matchPercent < 60,
                truncatedTree = snapshot.truncated,
                skippedCount = skip,
                totalBytes = totalBytes,
            ),
            mirrorAvailable = mirrorAvailable,
            mirrorBlockReason = blockReason,
            extractionDir = extractionDir,
            source = source,
        )
    }

    /** 超限项只用于展示与提示，不参与上传 */
    private fun tooLargeEntry(repoPath: String, size: Long, existing: RepoFileInfo?) = UploadEntry(
        repoPath = repoPath,
        localPath = "",
        sizeBytes = size,
        oldSizeBytes = existing?.size ?: 0L,
        status = UploadStatus.TOO_LARGE,
        existingSha = existing?.sha,
        mode = existing?.mode ?: "100644",
        defaultChecked = false,
    )
}
