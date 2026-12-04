package com.gitmob.android.feature.upload

import com.gitmob.android.api.ApiClient
import com.gitmob.android.api.GHCreateBlobRequest
import com.gitmob.android.api.GHCreateCommitRequest
import com.gitmob.android.api.GHCreateTreeRequest
import com.gitmob.android.api.GHTreeItem
import com.gitmob.android.api.GHUpdateRefRequest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

enum class UploadStage { BLOBS, TREE, COMMIT, REF }

/**
 * 上传执行器：blob（并发 5）→ tree → commit → 更新 ref。
 *
 * - 非镜像模式：base_tree = HEAD 的 tree，只包含变更文件，其余文件保持不变
 * - 镜像/清空模式：base_tree = null，tree 里列出要保留的全部文件，
 *   未被列出的仓库文件会在同一个 commit 中删除（原子、可回滚）
 *
 * 未变化文件直接复用仓库已有 blob sha，不产生任何上传请求。
 */
object UploadExecutor {

    data class Item(
        /** 仓库内相对路径 */
        val repoPath: String,
        /** 本地绝对路径；复用旧 blob 时可为空 */
        val localPath: String?,
        /** 非空表示直接复用仓库已有 blob（未变化文件，仅镜像模式需要） */
        val existingSha: String?,
        /** 文件 mode，覆盖时保留原 mode */
        val mode: String,
    )

    suspend fun execute(
        owner: String,
        repo: String,
        branch: String,
        parentSha: String,
        items: List<Item>,
        replaceAll: Boolean,
        message: String,
        /** 需要从仓库删除的路径（逐条勾选的「缺失」项）；镜像模式下由 replaceAll 统一处理，传空即可 */
        deletePaths: List<String> = emptyList(),
        onStage: (UploadStage, Int, Int, String) -> Unit,
    ): String {
        require(items.isNotEmpty() || deletePaths.isNotEmpty()) { "没有要上传的文件" }

        val total = items.size
        val completed = AtomicInteger(0)
        val blobShas = arrayOfNulls<String>(total)

        onStage(UploadStage.BLOBS, 0, total, "")
        coroutineScope {
            val semaphore = Semaphore(UploadLimits.MAX_PARALLEL_BLOBS)
            val jobs = items.mapIndexed { index, item ->
                val existing = item.existingSha
                if (existing != null) {
                    blobShas[index] = existing
                    onStage(UploadStage.BLOBS, completed.incrementAndGet(), total, "")
                    null
                } else {
                    async {
                        semaphore.withPermit {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                val localPath = item.localPath
                                    ?: throw IllegalStateException("缺少本地文件：${item.repoPath}")
                                val bytes = File(localPath).readBytes()
                                val encoded = android.util.Base64.encodeToString(
                                    bytes,
                                    android.util.Base64.NO_WRAP,
                                )
                                val blob = ApiClient.api.createBlob(
                                    owner, repo, GHCreateBlobRequest(encoded),
                                )
                                blobShas[index] = blob.sha
                                onStage(
                                    UploadStage.BLOBS,
                                    completed.incrementAndGet(),
                                    total,
                                    File(localPath).name,
                                )
                            }
                        }
                    }
                }
            }
            jobs.filterNotNull().forEach { it.await() }
        }

        // tree
        onStage(UploadStage.TREE, total, total, "")
        val treeItems = items.mapIndexed { index, item ->
            val sha = blobShas[index] ?: throw IllegalStateException("文件未生成 blob：${item.repoPath}")
            GHTreeItem(path = item.repoPath, mode = item.mode, sha = sha)
        }.toMutableList()
        // 逐条删除：base_tree 模式下给该路径显式 sha=null，GitHub 会把它从树里移除。
        // 镜像模式（replaceAll）下 base_tree 为 null，未勾选的路径自然消失，不能再用 null 项。
        if (!replaceAll && deletePaths.isNotEmpty()) {
            deletePaths.distinct().forEach { path ->
                treeItems.add(GHTreeItem(path = path, mode = "100644", type = "blob", delete = true))
            }
        }
        val baseTree = if (replaceAll) {
            null
        } else {
            ApiClient.api.getGitCommit(owner, repo, parentSha).tree.sha
        }
        val tree = ApiClient.api.createTree(
            owner, repo,
            GHCreateTreeRequest(tree = treeItems, baseTree = baseTree),
        )

        // commit
        onStage(UploadStage.COMMIT, total, total, "")
        val commit = ApiClient.api.createCommit(
            owner, repo,
            GHCreateCommitRequest(
                message = message,
                tree = tree.sha,
                parents = listOf(parentSha),
            ),
        )

        // ref
        onStage(UploadStage.REF, total, total, "")
        ApiClient.api.updateRef(
            owner, repo, branch,
            GHUpdateRefRequest(sha = commit.sha),
        )

        return commit.sha
    }
}
