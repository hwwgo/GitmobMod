package com.gitmob.android.ui.repos

import androidx.compose.runtime.Immutable
import com.gitmob.android.api.GHRepo
import com.gitmob.android.util.LanguageEntry
import java.time.OffsetDateTime

enum class RepoTypeFilter(val displayName: String) {
    ALL("所有"), ARCHIVED("已存档"), FORK("分支"), MIRROR("镜像"),
    PRIVATE("私人"), PUBLIC("公共"), SOURCE("源"), TEMPLATE("模板");
    companion object { fun fromDisplayName(n: String) = values().find { it.displayName == n } }
}

enum class RepoSortBy(val displayName: String) {
    PUSHED_DESC("最近推送"), PUSHED_ASC("最近推送最少"),
    CREATED_DESC("最新"), CREATED_ASC("最早"),
    NAME_DESC("名称降序"), NAME_ASC("名称升序"),
    STARS_DESC("最多星标"), STARS_ASC("最少星标");
    companion object { fun fromDisplayName(n: String) = values().find { it.displayName == n } }
}

/**
 * 远程仓库筛选状态
 * languageFilter：存储 LanguageEntry（name 用于显示，id 用于 Search API）
 * 当 languageFilter 不为 null 时，ViewModel 切换到 Search API 模式
 */
@Immutable
data class RepoFilterState(
    val typeFilter: RepoTypeFilter = RepoTypeFilter.ALL,
    val sortBy: RepoSortBy = RepoSortBy.PUSHED_DESC,
    val languageFilter: LanguageEntry? = null,
)

/**
 * 仓库列表本地排序（仅在无语言筛选时使用；有语言筛选时已通过 Search API 获取结果）
 * 注意：有 languageFilter 时调用方不再调用此函数，直接展示 Search API 结果
 */
// 排序 key 预先算好一次再比较：直接在比较器里 parseDateTime/lowercase，
// 一千个仓库会调用上万次（O(n log n)），是列表排序卡顿的主因。
private fun List<GHRepo>.sortedByTime(timeOf: (GHRepo) -> String?, descending: Boolean): List<GHRepo> {
    val keyed = map { parseDateTime(timeOf(it)) to it }
    val cmp = if (descending)
        compareByDescending<Pair<OffsetDateTime, GHRepo>> { it.first }.thenBy { it.second.name }
    else
        compareBy<Pair<OffsetDateTime, GHRepo>> { it.first }.thenBy { it.second.name }
    return keyed.sortedWith(cmp).map { it.second }
}

private fun List<GHRepo>.sortedByName(descending: Boolean): List<GHRepo> {
    val keyed = map { it.name.lowercase() to it }
    val cmp = if (descending) compareByDescending<Pair<String, GHRepo>> { it.first }
              else compareBy<Pair<String, GHRepo>> { it.first }
    return keyed.sortedWith(cmp).map { it.second }
}

private fun List<GHRepo>.sortedByStars(descending: Boolean): List<GHRepo> {
    val keyed = map { Triple(it.stars, parseDateTime(it.pushedAt), it) }
    val cmp = if (descending)
        compareByDescending<Triple<Int, OffsetDateTime, GHRepo>> { it.first }.thenByDescending { it.second }
    else
        compareBy<Triple<Int, OffsetDateTime, GHRepo>> { it.first }.thenByDescending { it.second }
    return keyed.sortedWith(cmp).map { it.third }
}

fun sortRepos(repos: List<GHRepo>, sortBy: RepoSortBy): List<GHRepo> = when (sortBy) {
    RepoSortBy.PUSHED_DESC  -> repos.sortedByTime({ it.pushedAt }, descending = true)
    RepoSortBy.PUSHED_ASC   -> repos.sortedByTime({ it.pushedAt }, descending = false)
    RepoSortBy.CREATED_DESC -> repos.sortedByTime({ it.createdAt }, descending = true)
    RepoSortBy.CREATED_ASC  -> repos.sortedByTime({ it.createdAt }, descending = false)
    RepoSortBy.NAME_DESC    -> repos.sortedByName(descending = true)
    RepoSortBy.NAME_ASC     -> repos.sortedByName(descending = false)
    RepoSortBy.STARS_DESC   -> repos.sortedByStars(descending = true)
    RepoSortBy.STARS_ASC    -> repos.sortedByStars(descending = false)
}

fun filterAndSortRepos(
    repos: List<GHRepo>,
    filterState: RepoFilterState,
): List<GHRepo> {
    // 有语言筛选时 repos 已经是 Search API 结果（VM 层保证），无需本地语言过滤
    var result = repos

    result = when (filterState.typeFilter) {
        RepoTypeFilter.ALL      -> result
        RepoTypeFilter.ARCHIVED -> result.filter { it.archived }
        RepoTypeFilter.FORK     -> result.filter { it.fork }
        RepoTypeFilter.MIRROR   -> result.filter { it.mirrorUrl != null }
        RepoTypeFilter.PRIVATE  -> result.filter { it.private }
        RepoTypeFilter.PUBLIC   -> result.filter { !it.private }
        RepoTypeFilter.SOURCE   -> result.filter { !it.fork }
        RepoTypeFilter.TEMPLATE -> result.filter { it.isTemplate }
    }

    return sortRepos(result, filterState.sortBy)
}

fun hasAnyRepoFiltersApplied(filterState: RepoFilterState): Boolean =
    filterState.typeFilter != RepoTypeFilter.ALL ||
    filterState.sortBy != RepoSortBy.PUSHED_DESC ||
    filterState.languageFilter != null

fun extractLanguagesFromRepos(repos: List<GHRepo>): Set<String> =
    repos.mapNotNull { it.language }.toSet()

private fun parseDateTime(s: String?): OffsetDateTime =
    try { s?.let { OffsetDateTime.parse(it) } ?: OffsetDateTime.MIN } catch (_: Exception) { OffsetDateTime.MIN }
