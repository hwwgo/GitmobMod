package com.gitmob.android.feature.upload

import java.io.File
import java.nio.file.Files
import android.content.Context
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** 由本地文件生成候选条目：超过单文件上限时清空 localPath（仅展示，不参与上传） */
private fun candidateOf(name: String, file: File): ImportCandidate {
    val size = file.length()
    val tooLarge = size > UploadLimits.MAX_FILE_BYTES
    return ImportCandidate(
        name = name,
        localPath = if (tooLarge) "" else file.absolutePath,
        sizeBytes = size,
        tooLarge = tooLarge,
    )
}

/**
 * 多选文件上传：与「上传文件夹」走同一套差异判定。
 *
 * 唯一的差别是路径映射——文件夹把顶层目录名拼回相对路径、再由结构识别猜测；
 * 多选文件的意图很明确，就是「放到当前目录」，因此直接映射为
 * `当前目录/文件名`，不参与剥层猜测，也不补缺失项。
 *
 * 新增 / 覆盖 / 未变化 / 超限的判定与默认勾选全部由 [ImportPlanBuilder.buildDirect]
 * 复用同一条管线，所以同名文件在这里同样可以勾选，不再显示成「文件重复」。
 */
object FileImporter {

    fun analyze(
        localPaths: List<String>,
        targetDir: String,
        snapshot: RepoSnapshot,
        options: UploadOptions,
    ): UploadPlan {
        val candidates = ArrayList<ImportCandidate>(localPaths.size)
        var skipped = 0
        var totalBytes = 0L

        for (localPath in localPaths) {
            val file = File(localPath)
            // 文件名仍过一遍清洗：拒绝绝对路径、.. 与系统垃圾文件
            val name = ImportMapper.normalizeName(file.name)
            if (name == null || ImportMapper.isJunk(name) || !file.isFile || !file.canRead()) {
                skipped++
                continue
            }
            val candidate = candidateOf(name, file)
            totalBytes += candidate.sizeBytes
            candidates.add(candidate)
        }

        require(candidates.isNotEmpty()) { "没有可上传的文件" }
        require(candidates.size <= UploadLimits.MAX_ENTRIES) {
            "文件过多（${candidates.size} 个），请分批上传"
        }

        return ImportPlanBuilder.buildDirect(
            candidates = candidates,
            targetDir = targetDir,
            snapshot = snapshot,
            options = options,
            sourceName = if (candidates.size == 1) candidates[0].name else "${candidates.size} 个文件",
            skipped = skipped,
            totalBytes = totalBytes,
        )
    }
}

// ─── 文件夹导入 ───────────────────────────────────────────────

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
        options: UploadOptions,
    ): UploadPlan {
        val root = File(folderPath)
        require(root.exists() && root.isDirectory) { "文件夹不存在：$folderPath" }

        // 顶层目录名参与映射：zip 里它是一层 wrapper，文件夹入口同样保留，
        // 这样「选 GitMob-Android-main 文件夹」与「上传它的 zip」结果相同。
        val rootName = root.name.takeIf { it.isNotBlank() } ?: "folder"

        val candidates = ArrayList<ImportCandidate>()
        var skipped = 0
        var totalBytes = 0L

        fun walk(dir: File, relativeDir: String) {
            val children = dir.listFiles() ?: return
            for (child in children) {
                val relative = if (relativeDir.isEmpty()) child.name else "$relativeDir/${child.name}"
                val name = "$rootName/$relative"
                // 垃圾目录（.git / __MACOSX）在这里整棵剪掉，垃圾文件同样跳过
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
                val candidate = candidateOf(name, child)
                totalBytes += candidate.sizeBytes
                candidates.add(candidate)
            }
        }
        walk(root, "")

        require(candidates.isNotEmpty()) { "文件夹里没有可上传的文件" }
        require(candidates.size <= UploadLimits.MAX_ENTRIES) {
            "文件夹文件过多（${candidates.size} 个），请分批上传"
        }
        require(totalBytes <= UploadLimits.MAX_EXTRACT_BYTES) {
            "文件夹内容过大（约 ${totalBytes / 1024 / 1024} MB，上限 " +
                "${UploadLimits.MAX_EXTRACT_BYTES / 1024 / 1024} MB），已中止"
        }

        return ImportPlanBuilder.build(
            candidates = candidates,
            targetDir = targetDir,
            snapshot = snapshot,
            options = options,
            source = ImportSource.FOLDER,
            sourceName = rootName,
            skipped = skipped,
            totalBytes = totalBytes,
        )
    }
}

// ─── ZIP 导入 ────────────────────────────────────────────────

/**
 * zip 导入：解压 + 交给公共管线生成上传计划。
 *
 * 结构识别、覆盖判定、缺失对比全部在 [ImportPlanBuilder] 里，
 * 与「上传文件夹」共用同一套逻辑——zip 只是把文件夹打了包，
 * 两个入口必须得到一致的结果。
 */
object ZipImporter {

    private data class RawEntry(val name: String, val size: Long)

    private data class OpenedZip(val zip: ZipFile, val entries: List<ZipEntry>)

    // ─── 入口 ─────────────────────────────────────────────────────────────────

    fun analyze(
        context: Context,
        zipPath: String,
        targetDir: String,
        snapshot: RepoSnapshot,
        options: UploadOptions,
    ): UploadPlan {
        val file = File(zipPath)
        require(file.exists() && file.isFile) { "压缩包不存在：$zipPath" }
        cleanupStale(context)

        val opened = openZip(file)
        val extractionDir = File(context.cacheDir, "zip_import/${System.currentTimeMillis()}")
        var success = false
        try {
            // 清洗与建索引合并成一趟：每个条目名只清洗一次
            val cleaned = ArrayList<RawEntry>()
            val entryByName = HashMap<String, ZipEntry>(opened.entries.size)
            var skipped = 0
            var totalBytes = 0L
            for (entry in opened.entries) {
                if (entry.isDirectory) continue
                val name = ImportMapper.normalizeName(entry.name)
                if (name == null || ImportMapper.isJunk(name)) { skipped++; continue }
                cleaned.add(RawEntry(name, entry.size))
                totalBytes += if (entry.size > 0) entry.size else 0L
                if (!entryByName.containsKey(name)) entryByName[name] = entry
            }
            require(cleaned.isNotEmpty()) { "压缩包里没有可导入的文件" }
            require(cleaned.size <= UploadLimits.MAX_ENTRIES) {
                "压缩包文件过多（${cleaned.size} 个），请分批导入"
            }
            require(totalBytes <= UploadLimits.MAX_EXTRACT_BYTES) {
                "压缩包解压后过大（约 ${totalBytes / 1024 / 1024} MB），已中止"
            }

            extractionDir.mkdirs()
            val candidates = ArrayList<ImportCandidate>(cleaned.size)
            var extractIndex = 0
            var extractedBytes = 0L

            for (raw in cleaned) {
                // 头部声明的体积就超限：没必要解压，直接标记为超限项
                if (raw.size > UploadLimits.MAX_FILE_BYTES) {
                    candidates.add(ImportCandidate(raw.name, "", raw.size, tooLarge = true))
                    continue
                }
                val zipEntry = entryByName[raw.name]
                if (zipEntry == null) { skipped++; continue }
                val localFile = File(extractionDir, "e_$extractIndex")
                extractIndex++
                opened.zip.getInputStream(zipEntry).use { input ->
                    localFile.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
                }

                val size = localFile.length()
                if (size > UploadLimits.MAX_FILE_BYTES) {
                    runCatching { localFile.delete() }
                    candidates.add(ImportCandidate(raw.name, "", size, tooLarge = true))
                    continue
                }
                extractedBytes += size
                require(extractedBytes <= UploadLimits.MAX_EXTRACT_BYTES) {
                    "压缩包解压后过大（超过 ${UploadLimits.MAX_EXTRACT_BYTES / 1024 / 1024} MB），已中止"
                }
                candidates.add(ImportCandidate(raw.name, localFile.absolutePath, size))
            }

            val plan = ImportPlanBuilder.build(
                candidates = candidates,
                targetDir = targetDir,
                snapshot = snapshot,
                options = options,
                source = ImportSource.ZIP,
                sourceName = file.name,
                skipped = skipped,
                totalBytes = totalBytes,
                extractionDir = extractionDir.absolutePath,
            )
            success = true
            return plan
        } finally {
            runCatching { opened.zip.close() }
            if (!success) {
                runCatching { extractionDir.deleteRecursively() }
            }
        }
    }

    // ─── zip 打开（UTF-8 / GBK）───────────────────────────────────────────────

    private fun openZip(file: File): OpenedZip {
        var lastError: Exception? = null
        for (charset in listOf(Charsets.UTF_8, Charset.forName("GBK"))) {
            try {
                val zip = ZipFile(file, charset)
                val entries = zip.entries().toList()
                val broken = charset == Charsets.UTF_8 && entries.any { it.name.contains('\uFFFD') }
                if (!broken) return OpenedZip(zip, entries)
                runCatching { zip.close() }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw IllegalStateException("无法读取压缩包（可能已加密或编码不受支持）", lastError)
    }

    // ─── 清理 ─────────────────────────────────────────────────────────────────

    fun cleanup(plan: UploadPlan?) {
        val dir = plan?.extractionDir ?: return
        runCatching { File(dir).deleteRecursively() }
    }

    fun cleanupStale(context: Context) {
        val root = File(context.cacheDir, "zip_import")
        if (!root.exists()) return
        val cutoff = System.currentTimeMillis() - 24L * 60 * 60 * 1000
        root.listFiles()?.forEach { dir ->
            if (dir.lastModified() < cutoff) runCatching { dir.deleteRecursively() }
        }
    }
}
