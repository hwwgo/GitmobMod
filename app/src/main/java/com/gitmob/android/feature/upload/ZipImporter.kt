package com.gitmob.android.feature.upload

import android.content.Context
import java.io.File
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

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
                val name = ImportMapper.normalizeName(entry.name)
                if (name == null) { skipped++; continue }
                if (ImportMapper.isJunk(name)) { skipped++; continue }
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

            val entryByName = HashMap<String, ZipEntry>(cleaned.size)
            for (entry in opened.entries) {
                val n = ImportMapper.normalizeName(entry.name) ?: continue
                if (!entryByName.containsKey(n)) entryByName[n] = entry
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
                defaultOverwrite = defaultOverwrite,
                defaultMissing = defaultMissing,
                mirrorThreshold = mirrorThreshold,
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
