package com.gitmob.android.feature.upload

import com.gitmob.android.api.ApiClient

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
