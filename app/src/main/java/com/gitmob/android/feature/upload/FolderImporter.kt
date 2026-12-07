package com.gitmob.android.feature.upload

import java.io.File
import java.nio.file.Files

/**
 * 文件夹导入：与 zip 导入走完全相同的管线。
 *
 * 做法是先把所选文件夹的顶层目录名拼回相对路径（等价于「把这个文件夹打成 zip」），
 * 再交给 [ImportPlanBuilder]——所以结构识别、覆盖/新增判定、缺失对比、
 * 镜像阈值、默认勾选设置，两个入口的结果必然一致。
 *
 * 唯一的差别：不需要解压，本地文件本身就是上传源。
 */
object FolderImporter {

    fun analyze(
        folderPath: String,
        targetDir: String,
        snapshot: RepoSnapshot,
        defaultOverwrite: Boolean,
        defaultMissing: Boolean,
        mirrorThreshold: Int,
    ): UploadPlan {
        val root = File(folderPath)
        require(root.exists() && root.isDirectory) { "文件夹不存在：$folderPath" }

        // 顶层目录名参与映射：zip 里它是一层 wrapper，文件夹入口同样保留，
        // 这样「选 GitMob-Android-main 文件夹」与「上传它的 zip」结果相同。
        val rootName = root.name.takeIf { it.isNotBlank() } ?: "folder"

        val candidates = ArrayList<ImportCandidate>()
        var skipped = 0

        fun walk(dir: File, relativeDir: String) {
            val children = dir.listFiles() ?: return
            for (child in children.sortedWith(compareBy({ it.isFile }, { it.name }))) {
                val relative = if (relativeDir.isEmpty()) child.name else "$relativeDir/${child.name}"
                val name = "$rootName/$relative"
                if (ImportMapper.isJunk(name)) { skipped++; continue }
                // 符号链接不跟随，避免环与越界
                if (runCatching { Files.isSymbolicLink(child.toPath()) }.getOrDefault(false)) {
                    skipped++
                    continue
                }
                if (child.isDirectory) {
                    walk(child, relative)
                    continue
                }
                if (!child.isFile || !child.canRead()) { skipped++; continue }
                val size = child.length()
                val tooLarge = size > UploadLimits.MAX_FILE_BYTES
                candidates.add(
                    ImportCandidate(
                        name = name,
                        localPath = if (tooLarge) "" else child.absolutePath,
                        sizeBytes = size,
                        tooLarge = tooLarge,
                    )
                )
            }
        }
        walk(root, "")

        require(candidates.isNotEmpty()) { "文件夹里没有可上传的文件" }
        require(candidates.size <= UploadLimits.MAX_ENTRIES) {
            "文件夹文件过多（${candidates.size} 个），请分批上传"
        }
        val totalBytes = candidates.sumOf { it.sizeBytes }
        require(totalBytes <= UploadLimits.MAX_EXTRACT_BYTES) {
            "文件夹内容过大（约 ${totalBytes / 1024 / 1024} MB，上限 " +
                "${UploadLimits.MAX_EXTRACT_BYTES / 1024 / 1024} MB），已中止"
        }

        return ImportPlanBuilder.build(
            candidates = candidates,
            targetDir = targetDir,
            snapshot = snapshot,
            defaultOverwrite = defaultOverwrite,
            defaultMissing = defaultMissing,
            mirrorThreshold = mirrorThreshold,
            source = ImportSource.FOLDER,
            sourceName = rootName,
            skipped = skipped,
            totalBytes = totalBytes,
        )
    }
}
