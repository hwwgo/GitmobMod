package com.gitmob.android.feature.upload

import java.io.File
import java.security.MessageDigest
import com.gitmob.android.api.ApiClient

/**
 * 导入内容里的一条候选文件（ZIP 条目、文件夹里的文件，或多选的一个文件）。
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

// ─── 结构识别：导入内容的相对路径 → 仓库内路径 ─────────────────────

/**
 * 结构识别：把「导入内容里的相对路径」映射成「仓库内的路径」。
 *
 * ZIP 与文件夹共用同一套判定——ZIP 只是把文件夹打了包，
 * 所以两边必须得出完全相同的映射结果，否则同一个目录换个入口就会
 * 出现「命中率不一样、覆盖判定不一样」的错位。
 */
internal object ImportMapper {

    /** 版本库内部目录与系统垃圾目录 */
    private val JUNK_DIR_SEGMENTS = setOf(".git", "__MACOSX")

    /** 系统垃圾文件 */
    private val JUNK_NAMES = setOf(".DS_Store", "Thumbs.db", "desktop.ini")

    /**
     * 一个候选映射。
     *
     * [paths] 与传入的 names 下标一一对齐（null = 该条被剥空了）。
     * 用数组而不是 Map：路径本身很长，按字符串再做一次哈希查找纯属浪费。
     */
    class MappingChoice(
        val levels: Int,
        val toTarget: Boolean,
        val paths: Array<String?>,
        /** 成功映射的条数 */
        val mappedCount: Int,
        /** 其中与仓库已有文件重合的条数 */
        val matched: Int,
        /** 被剥掉的顶层目录名 */
        val wrapper: String?,
    ) {
        val score: Int get() = if (mappedCount == 0) 0 else matched * 100 / mappedCount
    }

    /** zip 条目名的清洗：统一分隔符、去掉 ./ 与首尾斜杠、拒绝绝对路径与 .. */
    fun normalizeName(raw: String): String? {
        val unified = raw.replace('\\', '/')
        if (unified.startsWith('/')) return null
        if (unified.length >= 2 && unified[1] == ':') return null // C:/...
        var name = unified
        while (name.startsWith("./")) name = name.substring(2)
        name = name.trim('/')
        if (name.isEmpty()) return null
        val segments = name.split('/')
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) return null
        return name
    }

    /**
     * 是否为垃圾路径（.git / __MACOSX 目录，或 .DS_Store 等文件）。
     *
     * 逐段就地比对，不为每个条目 split 出一整个数组——上千个条目时这点分配很可观。
     */
    fun isJunk(name: String): Boolean {
        var start = 0
        while (true) {
            val slash = name.indexOf('/', start)
            val end = if (slash < 0) name.length else slash
            if (matchesAny(name, start, end, JUNK_DIR_SEGMENTS)) return true
            if (slash < 0) return matchesAny(name, start, end, JUNK_NAMES)
            start = slash + 1
        }
    }

    private fun matchesAny(name: String, start: Int, end: Int, candidates: Set<String>): Boolean {
        val len = end - start
        for (candidate in candidates) {
            if (candidate.length == len && name.startsWith(candidate, start)) return true
        }
        return false
    }

    /**
     * 枚举「剥 0/1/2 层顶层目录 × 仓库根/当前目录」的所有映射，
     * 取与仓库已有路径命中最多的那个；空仓库时按「只有一个顶层文件夹就剥掉」兜底。
     *
     * 每个名字只 split 一次（用于找公共前缀），剥离层级改用 substring，
     * 不重复构造中间列表。
     */
    fun chooseMapping(
        names: List<String>,
        targetDir: String,
        repoPaths: Set<String>,
        repoEmpty: Boolean,
    ): MappingChoice {
        val target = targetDir.trim('/')
        val count = names.size
        val segments = Array(count) { names[it].split('/') }

        var best: MappingChoice? = null
        for (levels in 0..2) {
            val wrapper = prefixAt(segments, levels) ?: continue
            // target 为空时两种基准等价，只算一次
            val bases = if (target.isEmpty()) 1 else 2
            for (b in 0 until bases) {
                val toTarget = b == 1
                val paths = arrayOfNulls<String>(count)
                var mapped = 0
                var matched = 0
                for (i in 0 until count) {
                    val rest = restAt(names[i], segments[i], levels) ?: continue
                    val repoPath = if (toTarget) "$target/$rest" else rest
                    paths[i] = repoPath
                    mapped++
                    if (repoPath in repoPaths) matched++
                }
                if (mapped == 0) continue
                val candidate = MappingChoice(
                    levels = levels,
                    toTarget = toTarget,
                    paths = paths,
                    mappedCount = mapped,
                    matched = matched,
                    wrapper = wrapper.ifEmpty { null },
                )
                if (best == null || isBetter(candidate, best)) best = candidate
            }
        }

        if (best == null || (best.matched == 0 && repoEmpty)) {
            val levels = if (prefixAt(segments, 1) != null) 1 else 0
            val wrapper = prefixAt(segments, levels).orEmpty()
            val paths = arrayOfNulls<String>(count)
            var mapped = 0
            for (i in 0 until count) {
                val rest = restAt(names[i], segments[i], levels) ?: continue
                paths[i] = if (target.isEmpty()) rest else "$target/$rest"
                mapped++
            }
            if (mapped > 0) {
                return MappingChoice(
                    levels = levels,
                    toTarget = true,
                    paths = paths,
                    mappedCount = mapped,
                    matched = 0,
                    wrapper = wrapper.ifEmpty { null },
                )
            }
        }
        return best ?: MappingChoice(0, true, arrayOfNulls(count), 0, 0, null)
    }

    private fun isBetter(a: MappingChoice, b: MappingChoice): Boolean {
        if (a.score != b.score) return a.score > b.score
        if (a.toTarget != b.toTarget) return a.toTarget // 优先当前目录
        return a.levels < b.levels
    }

    /** 所有名字的前 depth 段是否完全一致；depth=0 返回空串，不一致返回 null */
    private fun prefixAt(segments: Array<List<String>>, depth: Int): String? {
        if (depth == 0) return ""
        val first = segments[0]
        if (first.size <= depth) return null
        for (i in 1 until segments.size) {
            val s = segments[i]
            if (s.size <= depth) return null
            if (s[0] != first[0]) return null
            for (d in 1 until depth) if (s[d] != first[d]) return null
        }
        return if (depth == 1) first[0] else "${first[0]}/${first[1]}"
    }

    /** 剥掉 levels 层顶层目录后的相对路径；不够剥时返回 null */
    private fun restAt(name: String, segments: List<String>, levels: Int): String? {
        if (levels == 0) return name
        if (segments.size <= levels) return null
        var index = -1
        repeat(levels) { index = name.indexOf('/', index + 1) }
        return if (index < 0 || index + 1 >= name.length) null else name.substring(index + 1)
    }
}

/**
 * 生成上传计划的公共管线：ZIP、文件夹、多选文件都走这里。
 *
 * 步骤完全一致：
 * 新增/覆盖/未变化/超限判定 → 补齐缺失项（仅整份快照）→ 计算镜像可用性与阈值。
 * 三个入口唯一的差别是「路径怎么映射」：
 * - ZIP / 文件夹：[ImportMapper.chooseMapping] 猜结构（剥 0/1/2 层顶层目录 × 根/当前目录）；
 * - 多选文件：[buildDirect] 直接按「当前目录 + 文件名」，不做任何猜测。
 */
internal object ImportPlanBuilder {

    /**
     * 路径布局：由结构识别产出，或多选文件直接拼出。
     *
     * @param paths        与 candidates 下标一一对齐（null = 该条被剥空）
     * @param snapshotWide 是否整份内容快照（决定是否补缺失项、是否开放镜像）
     */
    private class Layout(
        val paths: Array<String?>,
        val levels: Int,
        val wrapper: String?,
        val matchPercent: Int,
        val snapshotWide: Boolean,
    )

    /** ZIP / 文件夹：先做结构识别，再生成计划 */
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

        return assemble(
            candidates = candidates,
            targetDir = targetDir,
            snapshot = snapshot,
            options = options,
            source = source,
            sourceName = sourceName,
            skipped = skipped,
            totalBytes = totalBytes,
            extractionDir = extractionDir,
            layout = Layout(
                paths = choice.paths,
                levels = choice.levels,
                wrapper = choice.wrapper,
                matchPercent = choice.score,
                snapshotWide = true,
            ),
        )
    }

    /**
     * 多选文件：路径就是「当前目录 + 文件名」，与上传文件夹的路径口径一致，
     * 其余判定（新增 / 覆盖 / 未变化 / 超限 / 默认勾选）复用同一段代码。
     *
     * 不补缺失项、不开放镜像——用户只是往这个目录放几个文件，
     * 仓库里其余文件不该出现在对比框里，更不该被误删。
     */
    fun buildDirect(
        candidates: List<ImportCandidate>,
        targetDir: String,
        snapshot: RepoSnapshot,
        options: UploadOptions,
        sourceName: String,
        skipped: Int,
        totalBytes: Long,
    ): UploadPlan {
        require(candidates.isNotEmpty()) { "没有可上传的文件" }

        val target = targetDir.trim('/')
        val paths = Array<String?>(candidates.size) { i ->
            val name = candidates[i].name
            if (target.isEmpty()) name else "$target/$name"
        }
        val matched = paths.count { it != null && it in snapshot.files }
        val percent = if (paths.isEmpty()) 0 else matched * 100 / paths.size

        return assemble(
            candidates = candidates,
            targetDir = targetDir,
            snapshot = snapshot,
            options = options,
            source = ImportSource.FILES,
            sourceName = sourceName,
            skipped = skipped,
            totalBytes = totalBytes,
            extractionDir = null,
            layout = Layout(paths, levels = 0, wrapper = null, matchPercent = percent, snapshotWide = false),
        )
    }

    private fun assemble(
        candidates: List<ImportCandidate>,
        targetDir: String,
        snapshot: RepoSnapshot,
        options: UploadOptions,
        source: ImportSource,
        sourceName: String,
        skipped: Int,
        totalBytes: Long,
        extractionDir: String?,
        layout: Layout,
    ): UploadPlan {
        var skip = skipped
        var matchedRepo = 0
        val entries = ArrayList<UploadEntry>(candidates.size)
        val planned = HashSet<String>(candidates.size)

        for (i in candidates.indices) {
            val repoPath = layout.paths[i]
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

        // 只有整份内容快照才把「仓库有、本次没有」的文件列为缺失项
        if (layout.snapshotWide) {
            UploadPlanner.appendMissingEntries(entries, planned, snapshot, options.defaultMissing)
        }

        val coveragePercent =
            if (snapshot.fileCount == 0) 100 else matchedRepo * 100 / snapshot.fileCount
        val tooLargeCount = entries.count { it.status == UploadStatus.TOO_LARGE }
        val mirrorAvailable = layout.snapshotWide &&
            snapshot.fileCount > 0 &&
            !snapshot.truncated &&
            coveragePercent >= options.mirrorThreshold &&
            tooLargeCount == 0
        val blockReason = when {
            !layout.snapshotWide -> null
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
                strippedLevels = layout.levels,
                wrapper = layout.wrapper,
                matchPercent = layout.matchPercent,
                matchedCount = matchedRepo,
                coveragePercent = coveragePercent,
                lowConfidence = layout.snapshotWide && layout.matchPercent < 60,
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

// ─── 缺失项补齐 ───────────────────────────────────────────────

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

// ─── git blob SHA-1 ──────────────────────────────────────────

/**
 * 计算 git blob 的 SHA-1：sha1("blob " + 长度 + "\0" + 内容)
 *
 * 用它与仓库 tree 里已有 blob 的 sha 直接比对，无需下载远端内容，
 * 就能判断文件是否真的变化（未变化的文件不产生任何上传请求）。
 */
object GitBlob {

    private val HEX = "0123456789abcdef".toCharArray()

    fun sha1Bytes(bytes: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-1")
        md.update("blob ${bytes.size}".toByteArray(Charsets.UTF_8))
        md.update(0)
        md.update(bytes)
        return toHex(md.digest())
    }

    fun sha1File(file: File): String {
        val md = MessageDigest.getInstance("SHA-1")
        md.update("blob ${file.length()}".toByteArray(Charsets.UTF_8))
        md.update(0)
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (read > 0) md.update(buffer, 0, read)
            }
        }
        return toHex(md.digest())
    }

    private fun toHex(digest: ByteArray): String {
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xff
            sb.append(HEX[v ushr 4])
            sb.append(HEX[v and 0x0f])
        }
        return sb.toString()
    }
}

// ─── 仓库快照（HEAD / tree / 文件表）─────────────────────────────

/** 仓库中一个已跟踪文件的信息 */
data class RepoFileInfo(
    val path: String,
    val sha: String,
    val size: Long,
    val mode: String,
)

/**
 * 仓库当前分支的只读快照（文件路径 → blob sha / size / mode）。
 *
 * 通过 Git Data API 一次性拿到递归树：
 *   GET git/refs/heads/{branch} → HEAD
 *   GET git/commits/{HEAD}      → tree sha
 *   GET git/trees/{tree}?recursive=1
 */
class RepoSnapshot(
    val headSha: String,
    val treeSha: String,
    val files: Map<String, RepoFileInfo>,
    val truncated: Boolean,
) {
    val fileCount: Int get() = files.size

    fun file(path: String): RepoFileInfo? = files[path]
}

object RepoSnapshotLoader {

    suspend fun load(owner: String, repo: String, branch: String): RepoSnapshot {
        val headSha = try {
            ApiClient.api.getRef(owner, repo, branch).obj.sha
        } catch (e: retrofit2.HttpException) {
            // 空仓库：分支不存在（409），返回空快照
            if (e.code() == 409) {
                return RepoSnapshot("", "", emptyMap(), false)
            }
            throw e
        }
        val commit = ApiClient.api.getGitCommit(owner, repo, headSha)
        val treeSha = commit.tree.sha
        val tree = ApiClient.api.getGitTree(owner, repo, treeSha, recursive = 1)
        val map = LinkedHashMap<String, RepoFileInfo>(tree.tree.size)
        for (entry in tree.tree) {
            if (entry.type == "blob") {
                map[entry.path] = RepoFileInfo(
                    path = entry.path,
                    sha = entry.sha,
                    size = entry.size,
                    mode = entry.mode,
                )
            }
        }
        return RepoSnapshot(headSha, treeSha, map, tree.truncated)
    }
}
