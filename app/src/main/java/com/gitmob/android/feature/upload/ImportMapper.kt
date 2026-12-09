package com.gitmob.android.feature.upload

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
