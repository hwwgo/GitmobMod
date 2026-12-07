package com.gitmob.android.feature.upload

import java.io.File

/**
 * 导入内容里的一条候选文件（ZIP 条目或文件夹里的文件）。
 *
 * @param name     相对「导入根」的路径，用于结构映射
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
        defaultOverwrite: Boolean,
        defaultMissing: Boolean,
        mirrorThreshold: Int,
        source: ImportSource,
        sourceName: String,
        /** 已被过滤掉的条目数（垃圾文件、不可读、未映射等） */
        skipped: Int,
        totalBytes: Long,
        extractionDir: String? = null,
    ): UploadPlan {
        require(candidates.isNotEmpty()) { "没有可导入的文件" }

        val names = candidates.map { it.name }
        val repoPaths = snapshot.files.keys
        val choice = ImportMapper.chooseMapping(names, targetDir, repoPaths, snapshot.fileCount == 0)

        // 统计命中与覆盖
        val matchedRepo = HashSet<String>()
        for (name in names) {
            val repoPath = choice.mapping[name] ?: continue
            if (repoPaths.contains(repoPath)) matchedRepo.add(repoPath)
        }
        val matchPercent = if (choice.mapping.isEmpty()) 0 else choice.matched * 100 / choice.mapping.size
        val coveragePercent = if (snapshot.fileCount == 0) 100 else matchedRepo.size * 100 / snapshot.fileCount

        var skip = skipped
        val entries = ArrayList<UploadEntry>(candidates.size)
        val planned = HashSet<String>(candidates.size)

        for (candidate in candidates) {
            val repoPath = choice.mapping[candidate.name]
            if (repoPath == null) { skip++; continue }
            if (!planned.add(repoPath)) { skip++; continue } // 同一仓库路径出现多次

            val existing = snapshot.file(repoPath)
            val size = candidate.sizeBytes
            if (candidate.tooLarge || candidate.localPath.isEmpty()) {
                entries.add(
                    UploadEntry(
                        repoPath = repoPath,
                        localPath = "",
                        sizeBytes = size,
                        oldSizeBytes = existing?.size ?: 0L,
                        status = UploadStatus.TOO_LARGE,
                        existingSha = existing?.sha,
                        mode = existing?.mode ?: "100644",
                        defaultChecked = false,
                    )
                )
                continue
            }

            val localFile = File(candidate.localPath)
            if (!localFile.exists() || !localFile.isFile) { skip++; continue }

            val status = when {
                existing == null -> UploadStatus.NEW
                GitBlob.sha1File(localFile) == existing.sha -> UploadStatus.UNCHANGED
                else -> UploadStatus.MODIFIED
            }
            entries.add(
                UploadEntry(
                    repoPath = repoPath,
                    localPath = localFile.absolutePath,
                    sizeBytes = size,
                    oldSizeBytes = existing?.size ?: 0L,
                    status = status,
                    existingSha = existing?.sha,
                    mode = existing?.mode ?: "100644",
                    defaultChecked = when (status) {
                        UploadStatus.NEW -> true
                        UploadStatus.MODIFIED -> defaultOverwrite
                        else -> false
                    },
                )
            )
        }
        require(entries.isNotEmpty()) { "没有可导入的文件" }

        UploadPlanner.appendMissingEntries(entries, planned, snapshot, defaultMissing)

        val tooLargeCount = entries.count { it.status == UploadStatus.TOO_LARGE }
        val mirrorAvailable = snapshot.fileCount > 0 &&
            !snapshot.truncated &&
            coveragePercent >= mirrorThreshold &&
            tooLargeCount == 0
        val blockReason = when {
            snapshot.fileCount == 0 -> "仓库为空，无需镜像"
            snapshot.truncated -> "仓库文件过多，无法安全统计全部文件"
            tooLargeCount > 0 -> "存在 $tooLargeCount 个超限文件，镜像会删除它们，已禁用"
            coveragePercent < mirrorThreshold ->
                "内容只覆盖仓库 $coveragePercent% 的文件，低于阈值 $mirrorThreshold%"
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
}
