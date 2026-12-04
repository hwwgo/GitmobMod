@file:OptIn(ExperimentalMaterial3Api::class)

package com.gitmob.android.ui.repo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gitmob.android.feature.upload.RepoSnapshot
import com.gitmob.android.feature.upload.RepoSnapshotLoader
import com.gitmob.android.ui.theme.Coral
import com.gitmob.android.ui.theme.GmColors
import com.gitmob.android.ui.theme.Yellow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 复制 / 移动仓库内的单个文件。
 *
 * - 目标目录：从仓库当前分支的递归树里扫出来，根目录始终在列表第一位
 * - 也可以直接填一个新目录，tree 提交时会自动创建缺失的层级
 * - 目标路径已存在同名文件时按钮禁用，避免静默覆盖
 */
@Composable
fun FileCopyMoveDialog(
    c: GmColors,
    owner: String,
    repo: String,
    branch: String,
    filePath: String,
    move: Boolean,
    onConfirm: (targetPath: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val actionName = if (move) "移动" else "复制"
    var snapshot by remember(filePath) { mutableStateOf<RepoSnapshot?>(null) }
    var loading by remember(filePath) { mutableStateOf(true) }
    var loadError by remember(filePath) { mutableStateOf<String?>(null) }
    var selectedDir by remember(filePath) { mutableStateOf(filePath.substringBeforeLast('/', "")) }
    var newFolder by remember(filePath) { mutableStateOf("") }
    var fileName by remember(filePath) { mutableStateOf(filePath.substringAfterLast('/')) }

    LaunchedEffect(filePath, branch) {
        loading = true
        loadError = null
        runCatching {
            withContext(Dispatchers.IO) { RepoSnapshotLoader.load(owner, repo, branch) }
        }.onSuccess { snapshot = it }
            .onFailure { loadError = it.message ?: "读取仓库目录失败" }
        loading = false
    }

    // 从文件路径反推目录：a/b/c.txt → a、a/b
    val dirs = remember(snapshot) {
        val set = LinkedHashSet<String>()
        set.add("")
        snapshot?.files?.keys?.forEach { path ->
            var i = path.indexOf('/')
            while (i > 0) {
                set.add(path.substring(0, i))
                i = path.indexOf('/', i + 1)
            }
        }
        listOf("") + set.filter { it.isNotEmpty() }.sorted()
    }

    val typedDir = newFolder.trim().trim('/')
    val targetDir = typedDir.ifEmpty { selectedDir }
    val name = fileName.trim()
    val targetPath = if (targetDir.isEmpty()) name else "$targetDir/$name"
    val exists = snapshot?.files?.containsKey(targetPath) == true
    val samePath = targetPath == filePath
    val invalidName = name.isEmpty() || name.contains('/') || name == "." || name == ".."
    val canConfirm = !loading && loadError == null && !invalidName && !samePath && !exists

    val hint = when {
        loadError != null -> loadError!!
        invalidName -> "文件名不能为空，也不能包含 /"
        samePath -> "与当前位置相同"
        exists -> "目标位置已存在同名文件"
        else -> null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .background(c.bgCard, RoundedCornerShape(16.dp))
                .border(1.dp, c.border, RoundedCornerShape(16.dp))
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (move) Icons.AutoMirrored.Filled.DriveFileMove else Icons.Default.ContentCopy,
                    null,
                    tint = Coral,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("${actionName}文件", fontSize = 15.sp, color = c.textPrimary, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                filePath,
                fontSize = 11.sp, color = c.textTertiary,
                fontFamily = FontFamily.Monospace,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(12.dp))

            // ── 目标目录 ──────────────────────────────────────────────────
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("目标文件夹", fontSize = 12.sp, color = c.textSecondary)
                Spacer(Modifier.weight(1f))
                Text(
                    if (typedDir.isEmpty()) "从列表选择" else "使用新建路径",
                    fontSize = 10.sp, color = c.textTertiary,
                )
            }
            Spacer(Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 190.dp)
                    .background(c.bgItem, RoundedCornerShape(10.dp)),
            ) {
                when {
                    loading -> Box(Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Coral, strokeWidth = 2.dp)
                    }
                    loadError != null -> Box(
                        Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(loadError!!, fontSize = 11.sp, color = Yellow)
                    }
                    else -> LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
                        items(dirs, key = { "dir#$it" }) { dir ->
                            val active = typedDir.isEmpty() && dir == selectedDir
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedDir = dir
                                        newFolder = ""
                                    }
                                    .background(if (active) Coral.copy(alpha = 0.12f) else Color.Transparent)
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    if (dir.isEmpty()) Icons.Default.FolderOpen else Icons.Default.Folder,
                                    null,
                                    tint = if (active) Coral else Yellow,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    if (dir.isEmpty()) "仓库根目录 /" else "$dir/",
                                    fontSize = 12.sp,
                                    color = if (active) Coral else c.textPrimary,
                                    fontFamily = if (dir.isEmpty()) FontFamily.Default else FontFamily.Monospace,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = newFolder,
                onValueChange = { newFolder = it },
                label = { Text("或新建文件夹（留空则用上面的选择）") },
                placeholder = { Text("例如 docs/archive", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors(c),
            )

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                label = { Text("文件名") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors(c),
            )

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = c.border)
            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.FolderOpen, null, tint = c.textTertiary, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    targetPath.ifEmpty { "—" },
                    fontSize = 11.sp,
                    color = if (canConfirm) c.textSecondary else Yellow,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            hint?.let {
                Spacer(Modifier.height(4.dp))
                Text(it, fontSize = 10.sp, color = Yellow)
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) { Text("取消", color = c.textSecondary, fontSize = 13.sp) }
                Button(
                    onClick = { onConfirm(targetPath) },
                    enabled = canConfirm,
                    modifier = Modifier.weight(1.4f).height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Coral),
                ) {
                    Icon(
                        if (move) Icons.AutoMirrored.Filled.DriveFileMove else Icons.Default.ContentCopy,
                        null, modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("${actionName}到此处", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun fieldColors(c: GmColors) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Coral,
    unfocusedBorderColor = c.border,
    focusedTextColor = c.textPrimary,
    unfocusedTextColor = c.textPrimary,
    focusedContainerColor = c.bgItem,
    unfocusedContainerColor = c.bgItem,
    focusedLabelColor = Coral,
    unfocusedLabelColor = c.textTertiary,
    focusedPlaceholderColor = c.textTertiary,
    unfocusedPlaceholderColor = c.textTertiary,
)
