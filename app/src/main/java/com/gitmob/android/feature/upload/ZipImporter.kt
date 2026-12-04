package com.gitmob.android.feature.upload

import android.content.Context
import java.io.File
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * zip 导入：结构识别 + 解压 + 生成上传计划。
 *
 * 识别思路：
 * 1) 读取条目并做最小安全过滤（.git、__MACOSX、.DS_Store 等，不可配置）
 * 2) 枚举剥离 0/1/2 层顶层目录（AI 打包常见的“总文件夹”）
 * 3) 每个候选按“仓库根”和“当前目录”两种基准映射路径，计算命中率
 * 4) 取命中率最高的映射；单层总文件夹名字不同时，等价于“看第二层目录”
 * 5) 与仓库 tree 的 blob sha 比对 → 新增 / 覆盖 / 未变化
 * 6) 解压到 cacheDir，交给上传面板确认
 */
object ZipImporter {

    /** 最小安全过滤：版本库内部文件与系统垃圾文件 */
    private val JUNK_DIR_SEGMENTS = setOf(".git", "__MACOSX")
    private val JUNK_NAMES = setOf(".DS_Store", "Thumbs.db", "desktop.ini")

    private data class RawEntry(val name: String, val size: Long)

    private data class OpenedZip(val zip: ZipFile, val entries: List<ZipEntry>)

    private data class MappingChoice(
        val levels: Int,
        val toTarget: Boolean,
        val mapping: Map<String, String>,
        val matched: Int,
        val score: Int,
        val wrapper: String?,
    )

    // ─── 入口 ─────────────────────────────────────────────────────────────────

    fun analyze(
        context: Context,
        zipPath: String,
        targetDir: String,
        snapshot: RepoSnapshot,
        defaultOverwrite: Boolean,
        defaultMissing: Boolean,
        mirrorThreshold: Int,
    ): UploadPlan {
        val file = File(zipPath)
        require(file.exists() && file.isFile) { "压缩包不存在：$zipPath" }
        cleanupStale(context)

        val opened = openZip(file)
        val extractionDir = File(context.cacheDir, "zip_import/${System.currentTimeMillis()}")
        var success = false
        try {
            val cleaned = ArrayList<RawEntry>()
            var skipped = 0
            for (entry in opened.entries) {
                if (entry.isDirectory) continue
                val name = normalizeName(entry.name)
                if (name == null) { skipped++; continue }
                if (isJunk(name)) { skipped++; continue }
                cleaned.add(RawEntry(name, entry.size))
            }
            require(cleaned.isNotEmpty()) { "压缩包里没有可导入的文件" }
            require(cleaned.size <= UploadLimits.MAX_ENTRIES) {
                "压缩包文件过多（${cleaned.size} 个），请分批导入"
            }
            val totalBytes = cleaned.sumOf { if (it.size > 0) it.size else 0L }
            require(totalBytes <= UploadLimits.MAX_EXTRACT_BYTES) {
                "压缩包解压后过大（约 ${totalBytes / 1024 / 1024} MB），已中止"
            }

            val names = cleaned.map { it.name }
            val repoPaths = snapshot.files.keys
            val choice = chooseMapping(names, targetDir, repoPaths, snapshot.fileCount == 0)

            // 统计命中与覆盖
            val matchedRepo = HashSet<String>()
            for (name in names) {
                val repoPath = choice.mapping[name] ?: continue
                if (repoPaths.contains(repoPath)) matchedRepo.add(repoPath)
            }
            val matchPercent = if (choice.mapping.isEmpty()) 0 else choice.matched * 100 / choice.mapping.size
            val coveragePercent = if (snapshot.fileCount == 0) 100 else matchedRepo.size * 100 / snapshot.fileCount

            val entryByName = HashMap<String, ZipEntry>(names.size)
            for (entry in opened.entries) {
                val n = normalizeName(entry.name) ?: continue
                if (!entryByName.containsKey(n)) entryByName[n] = entry
            }

            extractionDir.mkdirs()
            val entries = ArrayList<UploadEntry>(cleaned.size)
            val planned = HashSet<String>(cleaned.size)
            var extractIndex = 0
            var extractedBytes = 0L

            for (raw in cleaned) {
                val repoPath = choice.mapping[raw.name]
                if (repoPath == null) { skipped++; continue }
                if (!planned.add(repoPath)) { skipped++; continue } // zip 内重复路径

                val existing = snapshot.file(repoPath)
                if (raw.size > UploadLimits.MAX_FILE_BYTES) {
                    entries.add(
                        UploadEntry(
                            repoPath = repoPath,
                            localPath = "",
                            sizeBytes = raw.size,
                            oldSizeBytes = existing?.size ?: 0L,
                            status = UploadStatus.TOO_LARGE,
                            existingSha = existing?.sha,
                            mode = existing?.mode ?: "100644",
                            defaultChecked = false,
                        )
                    )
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
                extractedBytes += size
                require(extractedBytes <= UploadLimits.MAX_EXTRACT_BYTES) {
                    "压缩包解压后过大（超过 ${UploadLimits.MAX_EXTRACT_BYTES / 1024 / 1024} MB），已中止"
                }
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
            require(entries.isNotEmpty()) { "压缩包里没有可导入的文件" }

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
                    "压缩包只覆盖仓库 ${coveragePercent}% 的文件，低于阈值 ${mirrorThreshold}%"
                else -> null
            }

            success = true
            return UploadPlan(
                entries = entries,
                repoFileCount = snapshot.fileCount,
                targetDir = targetDir,
                zip = ZipMeta(
                    fileName = file.name,
                    entryCount = cleaned.size,
                    strippedLevels = choice.levels,
                    wrapper = choice.wrapper,
                    matchPercent = matchPercent,
                    coveragePercent = coveragePercent,
                    lowConfidence = matchPercent < 60,
                    truncatedTree = snapshot.truncated,
                    skippedCount = skipped,
                    totalBytes = totalBytes,
                ),
                mirrorAvailable = mirrorAvailable,
                mirrorBlockReason = blockReason,
                extractionDir = extractionDir.absolutePath,
                isZip = true,
            )
        } finally {
            runCatching { opened.zip.close() }
            if (!success) {
                runCatching { extractionDir.deleteRecursively() }
            }
        }
    }

    // ─── 结构映射 ─────────────────────────────────────────────────────────────

    private fun chooseMapping(
        names: List<String>,
        targetDir: String,
        repoPaths: Set<String>,
        repoEmpty: Boolean,
    ): MappingChoice {
        val target = targetDir.trim('/')
        var best: MappingChoice? = null

        for (levels in 0..2) {
            val prefix = if (levels == 0) "" else commonPrefix(names, levels) ?: continue
            val bases = if (target.isEmpty()) listOf(false) else listOf(false, true)
            for (toTarget in bases) {
                val mapping = HashMap<String, String>(names.size)
                var matched = 0
                for (name in names) {
                    val rest = dropPrefix(name, levels)
                    if (rest.isEmpty()) continue
                    val repoPath = when {
                        !toTarget -> rest
                        target.isEmpty() -> rest
                        else -> "$target/$rest"
                    }
                    mapping[name] = repoPath
                    if (repoPaths.contains(repoPath)) matched++
                }
                if (mapping.isEmpty()) continue
                val score = matched * 100 / mapping.size
                val candidate = MappingChoice(
                    levels = levels,
                    toTarget = toTarget,
                    mapping = mapping,
                    matched = matched,
                    score = score,
                    wrapper = prefix.ifEmpty { null },
                )
                if (best == null || isBetter(candidate, best)) best = candidate
            }
        }

        // 空仓库或完全无命中：按“只有一个顶层文件夹就剥掉”兜底（正是用户描述的规则）
        if (best == null || (best.matched == 0 && repoEmpty)) {
            val levels = if (commonPrefix(names, 1) != null) 1 else 0
            val prefix = if (levels == 0) "" else (commonPrefix(names, levels) ?: "")
            val mapping = HashMap<String, String>(names.size)
            for (name in names) {
                val rest = dropPrefix(name, levels)
                if (rest.isEmpty()) continue
                mapping[name] = if (target.isEmpty()) rest else "$target/$rest"
            }
            if (mapping.isNotEmpty()) {
                return MappingChoice(
                    levels = levels,
                    toTarget = true,
                    mapping = mapping,
                    matched = 0,
                    score = 0,
                    wrapper = prefix.ifEmpty { null },
                )
            }
        }
        return best ?: MappingChoice(0, true, emptyMap(), 0, 0, null)
    }

    private fun isBetter(a: MappingChoice, b: MappingChoice): Boolean {
        if (a.score != b.score) return a.score > b.score
        if (a.toTarget != b.toTarget) return a.toTarget // 优先当前目录
        return a.levels < b.levels
    }

    private fun commonPrefix(names: List<String>, depth: Int): String? {
        if (names.isEmpty()) return null
        val first = names[0].split('/')
        if (first.size <= depth) return null
        val prefix = first.take(depth)
        for (name in names) {
            val segments = name.split('/')
            if (segments.size <= depth) return null
            if (segments.take(depth) != prefix) return null
        }
        return prefix.joinToString("/")
    }

    private fun dropPrefix(name: String, depth: Int): String {
        if (depth == 0) return name
        val segments = name.split('/')
        if (segments.size <= depth) return ""
        return segments.drop(depth).joinToString("/")
    }

    // ─── 条目清洗 ─────────────────────────────────────────────────────────────

    private fun normalizeName(raw: String): String? {
        val unified = raw.replace('\\', '/')
        if (unified.startsWith("/")) return null
        if (unified.length >= 2 && unified[1] == ':') return null // C:/...
        var name = unified
        while (name.startsWith("./")) name = name.substring(2)
        name = name.trim('/')
        if (name.isEmpty()) return null
        val segments = name.split('/')
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) return null
        return name
    }

    private fun isJunk(name: String): Boolean {
        val segments = name.split('/')
        if (segments.any { it in JUNK_DIR_SEGMENTS }) return true
        val baseName = segments.last()
        return baseName in JUNK_NAMES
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
