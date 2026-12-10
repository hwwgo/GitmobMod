@file:OptIn(ExperimentalMaterial3Api::class)

package com.gitmob.android.ui.repo

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import com.gitmob.android.api.*
import com.gitmob.android.ui.common.*
import com.gitmob.android.ui.theme.*
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun RepoRenameDialog(
    currentName: String,
    owner: String,
    c: GmColors,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(currentName) }
    val pattern = remember { Regex("[a-zA-Z0-9._-]+") }
    val isValid = name.isNotBlank() && name != currentName && name.matches(pattern)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgCard,
        title = { Text("重命名仓库", color = c.textPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "$owner / $currentName → $owner / $name",
                    fontSize = 12.sp,
                    color = c.textTertiary,
                    fontFamily = FontFamily.Monospace,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("新名称") },
                    supportingText = {
                        if (name.isNotBlank() && !name.matches(pattern)) {
                            Text("只允许字母、数字、点、连字符和下划线", color = RedColor, fontSize = 11.sp)
                        }
                    },
                    isError = name.isNotBlank() && !name.matches(pattern),
                    colors = gmFieldColors(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Coral,
                    disabledContainerColor = c.border,
                ),
            ) {
                Text("重命名")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = c.textSecondary) }
        },
    )
}

@Composable
fun RepoEditDialog(
    repo: GHRepo,
    c: GmColors,
    onConfirm: (String, String, List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var desc by remember { mutableStateOf(repo.description ?: "") }
    var website by remember { mutableStateOf(repo.homepage ?: "") }
    var topicsText by remember { mutableStateOf(repo.topics.joinToString(" ")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgCard,
        title = { Text("编辑仓库信息", color = c.textPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                RepoTextField(value = desc, onValueChange = { desc = it }, label = "About", maxLines = 3, c = c)
                RepoTextField(value = website, onValueChange = { website = it }, label = "Website", c = c)
                RepoTextField(value = topicsText, onValueChange = { topicsText = it }, label = "Topics（空格分隔）", c = c)
                Text(
                    "Topics 示例：kotlin android github",
                    fontSize = 11.sp,
                    color = c.textTertiary,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val topics = topicsText.split(" ").map { it.trim() }.filter { it.isNotEmpty() }
                    onConfirm(desc, website, topics)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Coral),
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = c.textSecondary) }
        },
    )
}

@Composable
fun RepoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    c: GmColors,
    maxLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        singleLine = maxLines == 1,
        maxLines = maxLines,
        modifier = Modifier.fillMaxWidth(),
        colors = gmFieldColors(withLabel = true),
    )
}

@Composable
fun RepoDeleteDialog(
    repoName: String,
    owner: String,
    c: GmColors,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    val fullName = "$owner/$repoName"
    val match = fullName

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgCard,
        icon = {
            Icon(Icons.Default.DeleteForever, null, tint = RedColor, modifier = Modifier.size(28.dp))
        },
        title = { Text("删除仓库", color = c.textPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "此操作将永久删除 $fullName，且无法恢复。",
                    fontSize = 12.sp,
                    color = c.textSecondary,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "点击右侧文字可复制仓库名：",
                        fontSize = 12.sp,
                        color = c.textTertiary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        repoName,
                        fontSize = 12.sp,
                        color = Coral,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .background(CoralDim, RoundedCornerShape(6.dp))
                            .clickable {
                                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                        as android.content.ClipboardManager
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("repoName", repoName))
                                input = repoName
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("请输入仓库名以确认删除", color = c.textTertiary) },
                    colors = gmFieldColors(accent = RedColor),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = input == repoName,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RedColor,
                    disabledContainerColor = c.border,
                ),
            ) { Text("我已知晓风险，确认删除") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = c.textSecondary) }
        },
    )
}

@Composable
fun RepoVisibilityDialog(
    repo: GHRepo,
    c: GmColors,
    onConfirm: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var isPrivate by remember { mutableStateOf(repo.private) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgCard,
        icon = {
            Icon(Icons.Default.Lock, null, tint = c.textSecondary, modifier = Modifier.size(24.dp))
        },
        title = { Text("更改仓库可见性", color = c.textPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RadioButton(
                        selected = !isPrivate,
                        onClick = { isPrivate = false },
                        colors = RadioButtonDefaults.colors(selectedColor = BlueColor),
                    )
                    Column {
                        Text("公开仓库", fontSize = 13.sp, color = c.textPrimary)
                        Text("任何人都可以查看此仓库。", fontSize = 11.sp, color = c.textTertiary)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RadioButton(
                        selected = isPrivate,
                        onClick = { isPrivate = true },
                        colors = RadioButtonDefaults.colors(selectedColor = RedColor),
                    )
                    Column {
                        Text("私有仓库", fontSize = 13.sp, color = c.textPrimary)
                        Text("仅你和被授予权限的协作者可以访问。", fontSize = 11.sp, color = c.textTertiary)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(isPrivate) },
                colors = ButtonDefaults.buttonColors(containerColor = Coral),
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = c.textSecondary) }
        },
    )
}

@Composable
fun RepoTransferDialog(
    owner: String,
    repoName: String,
    userLogin: String,
    userAvatar: String,
    orgs: List<GHOrg>,
    c: GmColors,
    onConfirm: (String, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    // ── 构建统一候选列表：正确算法 ──────────────────────────────────────────
    // 全部潜在目标 = [当前用户] + [所有组织]
    // 排除当前仓库 owner（不论是用户名还是组织名）
    data class TransferTarget(val login: String, val avatarUrl: String?, val label: String)

    val transferTargets = remember(userLogin, orgs, owner) {
        buildList {
            if (userLogin.isNotBlank() && userLogin != owner) {
                add(TransferTarget(userLogin, userAvatar, "（你）"))
            }
            orgs.filter { it.login != owner }.forEach { org ->
                add(TransferTarget(org.login, org.avatarUrl, ""))
            }
        }
    }

    var selectedLogin by remember { mutableStateOf(transferTargets.firstOrNull()?.login.orEmpty()) }
    var keepName by remember { mutableStateOf(true) }
    var newName by remember { mutableStateOf(repoName) }
    var nameAvailable by remember { mutableStateOf<Boolean?>(null) }
    var checking by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgCard,
        icon = {
            Icon(Icons.Default.SwapHoriz, null, tint = BlueColor, modifier = Modifier.size(24.dp))
        },
        title = { Text("转移仓库", color = c.textPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.bgItem, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.Info, null, tint = c.textTertiary, modifier = Modifier.size(14.dp))
                    Text("当前归属：$owner / $repoName", fontSize = 12.sp, color = c.textSecondary)
                }

                if (transferTargets.isEmpty()) {
                    Text(
                        "没有可用的转移目标（当前仓库已在你的唯一命名空间下）",
                        fontSize = 12.sp, color = c.textTertiary,
                    )
                } else {
                    Text("选择新的所有者", fontSize = 12.sp, color = c.textSecondary)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        transferTargets.forEach { target ->
                            RepoTransferTargetRow(
                                login = target.login,
                                avatarUrl = target.avatarUrl,
                                selected = selectedLogin == target.login,
                                c = c,
                                onClick = { selectedLogin = target.login },
                                labelSuffix = target.label,
                            )
                        }
                    }
                }

                if (transferTargets.isNotEmpty()) {
                    Text("仓库名称", fontSize = 12.sp, color = c.textSecondary)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RadioButton(selected = keepName, onClick = { keepName = true }, colors = RadioButtonDefaults.colors(selectedColor = BlueColor))
                        Text("保留原名称（$repoName）", fontSize = 12.sp, color = c.textPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RadioButton(selected = !keepName, onClick = { keepName = false }, colors = RadioButtonDefaults.colors(selectedColor = Coral))
                        Text("在目标下重命名", fontSize = 12.sp, color = c.textPrimary)
                    }
                    if (!keepName) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it; nameAvailable = null },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("输入新的仓库名", color = c.textTertiary) },
                            colors = gmFieldColors(),
                            trailingIcon = {
                                when {
                                    checking -> CircularProgressIndicator(color = Coral, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    nameAvailable == true -> Icon(Icons.Default.CheckCircle, null, tint = Green, modifier = Modifier.size(16.dp))
                                    nameAvailable == false -> Icon(Icons.Default.Error, null, tint = RedColor, modifier = Modifier.size(16.dp))
                                }
                            },
                        )
                        Text("目标：$selectedLogin / ${newName.ifBlank { repoName }}", fontSize = 11.sp, color = c.textTertiary)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalName = if (keepName) null else newName.trim().ifBlank { null }
                    onConfirm(selectedLogin, finalName)
                },
                enabled = selectedLogin.isNotBlank() && (keepName || newName.isNotBlank() && nameAvailable != false),
                colors = ButtonDefaults.buttonColors(containerColor = BlueColor),
            ) { Text(if (selectedLogin.isNotBlank()) "确认转移到 $selectedLogin" else "确认转移") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = c.textSecondary) }
        },
    )
}

@Composable
fun RepoTransferTargetRow(
    login: String,
    avatarUrl: String?,
    selected: Boolean,
    c: GmColors,
    onClick: () -> Unit,
    labelSuffix: String,
) {
    val bg = if (selected) CoralDim else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        coil3.compose.AsyncImage(
            model = avatarUrl,
            contentDescription = null,
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(c.bgItem),
        )
        Text(
            login + labelSuffix,
            fontSize = 13.sp,
            color = if (selected) Coral else c.textPrimary,
        )
        if (selected) {
            Spacer(Modifier.weight(1f))
            Icon(Icons.Default.Check, null, tint = Coral, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun RepoArchiveDialog(
    repoName: String,
    owner: String,
    isArchived: Boolean,
    c: GmColors,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgCard,
        icon = {
            Icon(
                if (isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                null,
                tint = if (isArchived) Coral else BlueColor,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                if (isArchived) "取消归档仓库" else "归档仓库",
                color = c.textPrimary,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (isArchived)
                        "取消归档 $owner/$repoName 后，你可以再次编辑仓库、接受拉取请求和打开议题。"
                    else
                        "归档 $owner/$repoName 后，仓库将变为只读，你无法编辑仓库、接受拉取请求或打开议题。",
                    fontSize = 12.sp,
                    color = c.textSecondary,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isArchived) Coral else BlueColor,
                ),
            ) {
                Text(if (isArchived) "取消归档" else "归档")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = c.textSecondary)
            }
        },
    )
}

/**
 * 获取运行时间或状态文本 - 已完成显示时长，未完成显示状态
 */

// ─── 原 UploadComponents.kt ───────────────────────────────────────

// ─── UploadSourceSheet ────────────────────────────────────────────────────────
/**
 * 第一步弹窗：选择 文件 / 文件夹 / 仓库 ZIP 包
 *
 * 三个入口走同一套导入管线（新增 / 覆盖 / 超限，缺失与镜像仅对整份内容快照）。
 */
@Composable
fun UploadSourceSheet(
    repoPath: String,
    c: GmColors,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onPickZip: () -> Unit,
    onDismiss: () -> Unit,
) {
    val consumeAllVerticalScroll = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                available.copy(x = 0f)

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                available.copy(x = 0f)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.bgCard,
        dragHandle = null,
        sheetGesturesEnabled = false,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = true,
            shouldDismissOnClickOutside = true
        ),
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { it != SheetValue.Hidden }
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 20.dp, bottom = 28.dp)
                .nestedScroll(consumeAllVerticalScroll),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.size(38.dp).background(CoralDim, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Upload, null, tint = Coral, modifier = Modifier.size(19.dp)) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("上传", fontSize = 18.sp, color = c.textPrimary, fontWeight = FontWeight.Bold)
                    Text("选择上传方式", fontSize = 11.sp, color = c.textTertiary)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, "关闭", tint = c.textSecondary, modifier = Modifier.size(20.dp))
                }
            }

            val displayPath = if (repoPath.isEmpty()) "仓库根目录" else repoPath
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.bgItem, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Folder, null, tint = Yellow, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "目标：$displayPath",
                    fontSize = 11.sp, color = c.textSecondary,
                    fontFamily = FontFamily.Monospace, maxLines = 1,
                )
            }

            Spacer(Modifier.height(2.dp))

            UploadOptionRow(Icons.AutoMirrored.Filled.InsertDriveFile, Coral, "选择文件", "多选文件，新增/覆盖与文件夹一致", c, onPickFiles)
            UploadOptionRow(Icons.Default.Folder, Yellow, "选择文件夹", "保留目录结构，与 ZIP 走同一套差异检查", c, onPickFolder)
            UploadOptionRow(Icons.Default.Archive, Green, "上传仓库 ZIP 包", "自动识别目录结构，差异导入 / 覆盖", c, onPickZip)

            Text(
                "三个入口使用同一套判定：同名文件显示为「覆盖」并可勾选；整份内容导入时还可删除缺失文件、镜像清空。",
                fontSize = 10.sp, color = c.textTertiary, lineHeight = 14.sp,
            )
        }
    }
}

@Composable
private fun UploadOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    title: String,
    desc: String,
    c: GmColors,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.bgItem, RoundedCornerShape(12.dp))
            .border(1.dp, c.border.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(38.dp).background(tint.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = c.textPrimary, fontWeight = FontWeight.SemiBold)
            Text(desc, fontSize = 11.sp, color = c.textTertiary)
        }
        Icon(Icons.Default.ChevronRight, null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
    }
}

// ─── UploadProgressDialog ─────────────────────────────────────────────────────
/**
 * 上传进度弹窗（不可被用户手动关闭，等待完成/失败）
 */
@Composable
fun UploadProgressDialog(
    phase: UploadPhase,
    blobProgress: Int,
    blobTotal: Int,
    currentFile: String,
    errorMsg: String?,
    c: GmColors,
    onDone: () -> Unit,     // 成功后点"完成"
    onRetry: () -> Unit,    // 失败后点"重试"（关闭弹窗，让用户重新触发）
) {
    Dialog(
        onDismissRequest = {},   // 禁止点外部关闭
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.bgCard, RoundedCornerShape(16.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (phase) {
                UploadPhase.DONE -> {
                    Icon(Icons.Default.CheckCircle, null, tint = Green, modifier = Modifier.size(48.dp))
                    Text("上传成功", fontSize = 16.sp, color = c.textPrimary, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (blobTotal > 0) "共提交 $blobTotal 个文件" else "仓库文件已更新",
                        fontSize = 13.sp, color = c.textSecondary,
                    )
                    Button(
                        onClick = onDone,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Coral),
                    ) { Text("完成") }
                }
                UploadPhase.ERROR -> {
                    Icon(Icons.Default.ErrorOutline, null, tint = Color(0xFFD32F2F), modifier = Modifier.size(48.dp))
                    Text("上传失败", fontSize = 16.sp, color = c.textPrimary, fontWeight = FontWeight.SemiBold)
                    Text(errorMsg ?: "未知错误", fontSize = 12.sp, color = c.textSecondary)
                    Button(
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                    ) { Text("关闭") }
                }
                else -> {
                    CircularProgressIndicator(color = Coral, modifier = Modifier.size(48.dp), strokeWidth = 3.dp)
                    val phaseText = when (phase) {
                        UploadPhase.BLOBS  -> if (blobTotal > 0) "正在上传文件 ($blobProgress/$blobTotal)" else "正在准备..."
                        UploadPhase.TREE   -> "正在构建目录树..."
                        UploadPhase.COMMIT -> "正在创建 commit..."
                        UploadPhase.REF    -> "正在更新分支..."
                        else               -> "处理中..."
                    }
                    Text(phaseText, fontSize = 14.sp, color = c.textPrimary, fontWeight = FontWeight.Medium)
                    if (phase == UploadPhase.BLOBS && blobTotal > 0) {
                        LinearProgressIndicator(
                            progress = { blobProgress.toFloat() / blobTotal.coerceAtLeast(1) },
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                            color = Coral,
                            trackColor = c.border,
                        )
                    }
                    if (currentFile.isNotBlank()) {
                        Text(currentFile, fontSize = 11.sp, color = c.textTertiary,
                            fontFamily = FontFamily.Monospace, maxLines = 1)
                    }
                    Text("请勿退出页面", fontSize = 11.sp, color = c.textTertiary)
                }
            }
        }
    }
}
