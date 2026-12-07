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

    data class MappingChoice(
        /** 剥掉的顶层目录层数（0/1/2） */
        val levels: Int,
        /** 是否映射到「当前目录」而不是仓库根 */
        val toTarget: Boolean,
        /** 导入内路径 → 仓库路径 */
        val mapping: Map<String, String>,
        val matched: Int,
        val score: Int,
        /** 被剥掉的顶层目录名 */
        val wrapper: String?,
    )

    /** zip 条目名的清洗：统一分隔符、去掉 ./ 与首尾斜杠、拒绝绝对路径与 .. */
    fun normalizeName(raw: String): String? {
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

    fun isJunk(name: String): Boolean {
        val segments = name.split('/')
        if (segments.any { it in JUNK_DIR_SEGMENTS }) return true
        return segments.last() in JUNK_NAMES
    }

    /**
     * 枚举「剥 0/1/2 层顶层目录 × 仓库根/当前目录」的所有映射，
     * 取与仓库已有路径命中最多的那个；空仓库时按「只有一个顶层文件夹就剥掉」兜底。
     */
    fun chooseMapping(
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
}
