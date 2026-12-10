@file:OptIn(ExperimentalMaterial3Api::class)

package com.gitmob.android.feature.upload

import com.gitmob.android.util.formatSizeDecimal
import com.gitmob.android.ui.common.gmFieldColors
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitmob.android.ui.theme.Coral
import com.gitmob.android.ui.theme.GmColors
import com.gitmob.android.ui.theme.Green
import com.gitmob.android.ui.theme.Yellow

private val DANGER = Color(0xFFD32F2F)

/** 计划的全量状态计数（与勾选无关），一趟遍历得到 */
private data class PlanCounts(
    val new: Int,
    val modified: Int,
    val unchanged: Int,
    val missing: Int,
    val tooLarge: Int,
)

private fun countPlan(plan: UploadPlan): PlanCounts {
    var new = 0
    var modified = 0
    var unchanged = 0
    var missing = 0
    var tooLarge = 0
    for (entry in plan.entries) {
        when (entry.status) {
            UploadStatus.NEW -> new++
            UploadStatus.MODIFIED -> modified++
            UploadStatus.UNCHANGED -> unchanged++
            UploadStatus.MISSING -> missing++
            UploadStatus.TOO_LARGE -> tooLarge++
        }
    }
    return PlanCounts(new, modified, unchanged, missing, tooLarge)
}


/**
 * 上传确认面板（覆盖 / 新增 / 未变化 / 缺失 / 超限）。
 *
 * - 新增与覆盖默认勾选，未变化默认不勾选
 * - “与 zip / 文件夹完全一致（删除缺失文件）”开关 → replaceAll
 * - 只有点下最终确认（危险操作再确认一次）才会真的上传
 */
@Composable
fun UploadReviewSheetV2(
    plan: UploadPlan,
    c: GmColors,
    onConfirm: (selected: List<UploadEntry>, replaceAll: Boolean, message: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val checked = remember(plan) {
        mutableStateMapOf<String, Boolean>().apply {
            plan.entries.forEach { entry ->
                // 只有超限文件不能选；「缺失」项也可以勾，勾上就表示删除文件
                put(entry.repoPath, entry.status != UploadStatus.TOO_LARGE && entry.defaultChecked)
            }
        }
    }
    var replaceAll by remember(plan) { mutableStateOf(false) }
    var showDangerConfirm by remember { mutableStateOf(false) }
    var message by remember(plan) { mutableStateOf(defaultCommitMessage(plan, UploadSummary())) }
    var messageEdited by remember(plan) { mutableStateOf(false) }

    // 头部 5 个计数原先各是一次全表遍历（plan.newCount / modifiedCount / …），
    // 两千个文件时每次重组要扫一万次；这里 remember(plan) 一趟算完
    val planCounts = remember(plan) { countPlan(plan) }

    val ordered = remember(plan) {
        plan.entries.sortedWith(
            compareBy(
                { statusOrder(it.status) },
                { it.repoPath }
            )
        )
    }
    // 勾选结果的所有统计一次算完：以前是 8 次独立遍历（filter/count/sumOf 各算一遍），
    // 上千个文件时每勾一下都要扫八遍；derivedStateOf 还保证只在勾选真变了才重算
    val stats by remember(plan) { derivedStateOf { computeStats(plan, checked, replaceAll) } }
    val selected = stats.selected
    val deleteCount = stats.deleteCount
    // 提交信息按「本次真正会发生的事」统计：
    // 新增 = 勾选的新文件；覆盖 = 勾选的已存在且内容不同；删除 = 镜像差额或手动勾选的缺失项
    val summary = UploadSummary(
        newCount = stats.newCount,
        overwriteCount = stats.overwriteCount,
        deleteCount = deleteCount,
    )
    // 还没手动改过提交信息时，让默认文案跟着勾选结果走（例如勾上删除后补上「删除 N」）
    LaunchedEffect(summary) {
        if (!messageEdited) message = defaultCommitMessage(plan, summary)
    }
    val uncheckedExisting = stats.uncheckedExisting

    // 全选只覆盖「上传类」条目：删除是破坏性操作，必须逐条勾选，不能被全选顺带勾上
    fun setAllUploadable(select: Boolean) {
        plan.entries.forEach { entry ->
            if (entry.status != UploadStatus.TOO_LARGE && entry.status != UploadStatus.MISSING) {
                checked[entry.repoPath] = select
            }
        }
    }

    fun applyReplaceAll(on: Boolean) {
        replaceAll = on
        plan.entries.forEach { entry ->
            if (entry.status != UploadStatus.TOO_LARGE) {
                checked[entry.repoPath] = if (on) true else entry.defaultChecked
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.bgCard,
        dragHandle = null,
        sheetGesturesEnabled = false,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = true,
            shouldDismissOnClickOutside = true,
        ),
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { it != SheetValue.Hidden },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f),
        ) {
            // ── 头部 ──────────────────────────────────────────────────────
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CloudUpload, null, tint = Coral, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "确认${plan.source.importPhrase}",
                        fontSize = 15.sp, color = c.textPrimary, fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // 顺序与文件列表一致：新增 → 覆盖 → 删除 → 无变化
                    SummaryChip("新增", planCounts.new, Green)
                    SummaryChip("覆盖", planCounts.modified, Coral)
                    if (planCounts.missing > 0) SummaryChip("缺失", planCounts.missing, DANGER)
                    if (planCounts.tooLarge > 0) SummaryChip("超限", planCounts.tooLarge, DANGER)
                    SummaryChip("未变化", planCounts.unchanged, c.textSecondary)
                }
                plan.meta?.let { zip ->
                    Spacer(Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.bgItem, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            buildString {
                                append(zip.sourceName)
                                if (plan.source.isSnapshot) {
                                    append(" · 命中 ${zip.matchPercent}%")
                                    if (zip.strippedLevels > 0 && zip.wrapper != null) {
                                        append(" · 已剥离 ${zip.strippedLevels} 层「${zip.wrapper}」")
                                    } else {
                                        append(" · 未剥离目录")
                                    }
                                } else {
                                    // 多选文件：路径由用户直接决定，只报告「已有/新增」两类
                                    append(" · 仓库已有 ${zip.matchedCount} 个、新增 ")
                                    append((zip.entryCount - zip.matchedCount).coerceAtLeast(0))
                                    append(" 个")
                                }
                                if (zip.skippedCount > 0) append(" · 已忽略 ${zip.skippedCount} 项")
                            },
                            fontSize = 10.sp, color = c.textTertiary,
                            fontFamily = FontFamily.Monospace,
                        )
                        if (zip.lowConfidence) {
                            Spacer(Modifier.height(6.dp))
                            WarningLine("结构与仓库差异较大（命中 ${zip.matchPercent}%），请逐条核对路径", c)
                        }
                        if (plan.source.isSnapshot && zip.truncatedTree) {
                            Spacer(Modifier.height(6.dp))
                            WarningLine("仓库文件过多，只比对了部分文件；镜像已禁用", c)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            setAllUploadable(!stats.allUploadableChecked)
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = stats.allUploadableChecked,
                        onCheckedChange = { v -> setAllUploadable(v) },
                        colors = CheckboxDefaults.colors(checkedColor = Coral),
                    )
                    Text("全选待上传", fontSize = 13.sp, color = c.textPrimary)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${selected.size}/${stats.selectableCount} 个  ${formatSizeDecimal(stats.selectedBytes)}",
                        fontSize = 10.sp, color = c.textTertiary,
                    )
                }
            }
            HorizontalDivider(color = c.border)

            // ── 文件列表 ──────────────────────────────────────────────────
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(ordered, key = { it.repoPath }) { entry ->
                    UploadEntryRow(
                        entry = entry,
                        checked = checked[entry.repoPath] == true,
                        replaceAll = replaceAll,
                        c = c,
                        onCheckedChange = { v -> checked[entry.repoPath] = v },
                    )
                }
            }
            HorizontalDivider(color = c.border)

            // ── 底部：镜像开关 + 提交信息 + 确认 ───────────────────────────
            Column(
                modifier = Modifier.padding(horizontal = 16.dp).padding(top = 10.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 镜像/清空只对「整份内容快照」（zip / 文件夹）有意义：
                // 多选文件只是往当前目录补几个文件，不涉及删除，因此不显示这一行
                if (plan.source.isSnapshot) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${plan.source.sameAsPhrase}（删除缺失文件）",
                                fontSize = 13.sp, color = c.textPrimary, fontWeight = FontWeight.Medium,
                            )
                            Text(
                                when {
                                    !plan.mirrorAvailable -> plan.mirrorBlockReason ?: "当前不可用"
                                    replaceAll -> "将删除 $deleteCount 个仓库文件（可在上方逐条取消）"
                                    else -> "只上传新增与覆盖的文件，其余保持不动"
                                },
                                fontSize = 10.sp,
                                color = if (replaceAll) DANGER else c.textTertiary,
                            )
                        }
                        Switch(
                            checked = replaceAll,
                            onCheckedChange = { on -> if (!on || plan.mirrorAvailable) applyReplaceAll(on) },
                            enabled = plan.mirrorAvailable,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = DANGER,
                                uncheckedThumbColor = c.textTertiary,
                                uncheckedTrackColor = c.bgItem,
                            ),
                        )
                    }
                }

                if (replaceAll) {
                    Text(
                        if (uncheckedExisting > 0) {
                            "注意：$uncheckedExisting 个未勾选的已存在文件会被删除"
                        } else {
                            "提交后仓库将只保留上方勾选的文件"
                        },
                        fontSize = 10.sp, color = if (uncheckedExisting > 0) Yellow else DANGER,
                    )
                } else if (stats.manualDeleteCount > 0) {
                    Text(
                        "勾选的 ${stats.manualDeleteCount} 个缺失文件会从仓库删除，删除可通过提交历史回滚",
                        fontSize = 10.sp, color = DANGER,
                    )
                }

                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it; messageEdited = it.isNotBlank() },
                    label = { Text("Commit 信息") },
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    colors = gmFieldColors(withLabel = true),
                )

                val onlyDeleting =
                    !replaceAll && stats.manualDeleteCount > 0 && stats.uploadCount == 0
                Button(
                    onClick = {
                        when {
                            stats.uploadCount == 0 && deleteCount == 0 -> Unit
                            replaceAll -> showDangerConfirm = true
                            else -> onConfirm(selected, false, message.ifBlank { defaultCommitMessage(plan, summary) })
                        }
                    },
                    enabled = stats.uploadCount > 0 || deleteCount > 0,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (replaceAll || onlyDeleting) DANGER else Coral,
                    ),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(
                        if (replaceAll || onlyDeleting) Icons.Default.Delete else Icons.Default.CloudUpload,
                        null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            replaceAll -> "镜像上传：保留 ${selected.size} 个，删除 $deleteCount 个"
                            stats.manualDeleteCount > 0 && stats.uploadCount > 0 ->
                                "上传 ${stats.uploadCount} 个、删除 ${stats.manualDeleteCount} 个"
                            stats.manualDeleteCount > 0 -> "删除 ${stats.manualDeleteCount} 个文件"
                            else -> "上传 ${stats.uploadCount} 个文件"
                        },
                        fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }

    if (showDangerConfirm) {
        AlertDialog(
            onDismissRequest = { showDangerConfirm = false },
            containerColor = c.bgCard,
            title = {
                Text(
                    "确认镜像导入？",
                    color = c.textPrimary, fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    "将从仓库删除 $deleteCount 个文件，并写入 ${selected.size} 个文件。\n" +
                        "操作会生成一个 commit，可在提交历史中回滚。",
                    fontSize = 12.sp, color = c.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDangerConfirm = false
                        onConfirm(selected, true, message.ifBlank { defaultCommitMessage(plan, summary) })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DANGER),
                ) { Text("确认删除并上传") }
            },
            dismissButton = {
                TextButton(onClick = { showDangerConfirm = false }) {
                    Text("取消", color = c.textSecondary)
                }
            },
        )
    }
}

@Composable
private fun UploadEntryRow(
    entry: UploadEntry,
    checked: Boolean,
    replaceAll: Boolean,
    c: GmColors,
    onCheckedChange: (Boolean) -> Unit,
) {
    // 缺失项也允许勾选 —— 勾上即删除文件
    val selectable = entry.status != UploadStatus.TOO_LARGE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selectable) c.bgItem else c.bgItem.copy(alpha = 0.45f),
                RoundedCornerShape(8.dp),
            )
            .clickable(enabled = selectable) { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Checkbox(
            checked = checked && selectable,
            onCheckedChange = if (selectable) { v -> onCheckedChange(v) } else null,
            // 勾选缺失项 = 删除，用红色勾选框提示破坏性
            colors = CheckboxDefaults.colors(
                checkedColor = if (entry.status == UploadStatus.MISSING) DANGER else Coral,
            ),
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                entry.repoPath.substringAfterLast('/'),
                fontSize = 13.sp,
                color = if (selectable) c.textPrimary else c.textTertiary,
                maxLines = 1,
            )
            Text(
                entry.repoPath,
                fontSize = 10.sp, color = c.textTertiary,
                fontFamily = FontFamily.Monospace, maxLines = 1,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(formatSizeDecimal(entry.sizeBytes), fontSize = 10.sp, color = c.textTertiary)
            Text(
                statusLabel(entry.status, replaceAll, checked),
                fontSize = 9.sp,
                color = if (entry.status == UploadStatus.MISSING && checked && !replaceAll) DANGER
                        else statusColor(entry.status),
            )
        }
    }
}

@Composable
private fun WarningLine(text: String, c: GmColors) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Warning, null, tint = Yellow, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, fontSize = 10.sp, color = Yellow)
    }
}

private fun statusOrder(status: UploadStatus): Int = when (status) {
    UploadStatus.NEW -> 0        // 新增：最上面
    UploadStatus.MODIFIED -> 1   // 覆盖：第二
    UploadStatus.MISSING -> 2    // 删除/缺失：第三
    UploadStatus.TOO_LARGE -> 3  // 超限：需要关注，但排在删除之后
    UploadStatus.UNCHANGED -> 4  // 无变化：最底下
}

private fun statusLabel(status: UploadStatus, replaceAll: Boolean, checked: Boolean = false): String = when (status) {
    UploadStatus.NEW -> "新增"
    UploadStatus.MODIFIED -> "覆盖"
    UploadStatus.UNCHANGED -> "未变化"
    // 勾选缺失项 = 删除文件；镜像模式下一律显示「将删除」
    UploadStatus.MISSING -> when {
        replaceAll -> "将删除"
        checked -> "删除文件"
        else -> "缺失"
    }
    UploadStatus.TOO_LARGE -> "超限"
}

private fun statusColor(status: UploadStatus): Color = when (status) {
    UploadStatus.NEW -> Green
    UploadStatus.MODIFIED -> Coral
    UploadStatus.UNCHANGED -> Color(0xFF8A8F9C)
    UploadStatus.MISSING -> DANGER
    UploadStatus.TOO_LARGE -> DANGER
}

/**
 * 面板上所有依赖勾选状态的统计值，一趟遍历算完。
 *
 * @param selected 已勾选且可选的条目（顺序与 plan.entries 一致）
 * @param selectableCount 可选条目总数（不含超限）
 * @param selectedExisting 已勾选且仓库里已存在的条目数（覆盖 + 未变化）
 * @param uploadCount 真正会被写入的条目数（新增 + 覆盖，未变化不产生提交）
 * @param manualDeleteCount 逐条勾选的缺失项数量
 * @param deleteCount 本次提交会删掉的仓库文件数（镜像差额 或 手动勾选的缺失项）
 * @param allUploadableChecked 「上传类」条目是否全被勾选（全选框状态）
 * @param uncheckedExisting 镜像模式下未勾选的已存在文件数（会被删除）
 * @param selectedBytes 已勾选且需要写入的字节数（不含缺失项）
 */
private data class SheetStats(
    val selected: List<UploadEntry>,
    val selectableCount: Int,
    val selectedExisting: Int,
    val uploadCount: Int,
    val manualDeleteCount: Int,
    val deleteCount: Int,
    val newCount: Int,
    val overwriteCount: Int,
    val allUploadableChecked: Boolean,
    val uncheckedExisting: Int,
    val selectedBytes: Long,
)

private fun computeStats(
    plan: UploadPlan,
    checked: Map<String, Boolean>,
    replaceAll: Boolean,
): SheetStats {
    val selected = ArrayList<UploadEntry>()
    var selectableCount = 0
    var selectedExisting = 0
    var uploadCount = 0
    var manualDeleteCount = 0
    var newCount = 0
    var overwriteCount = 0
    var uncheckedExisting = 0
    var uploadableCount = 0
    var uploadableChecked = 0
    var selectedBytes = 0L

    for (entry in plan.entries) {
        if (entry.status == UploadStatus.TOO_LARGE) continue
        selectableCount++
        val isChecked = checked[entry.repoPath] == true
        val isMissing = entry.status == UploadStatus.MISSING
        // 全选框只管「上传类」条目，删除必须逐条勾选
        if (!isMissing) {
            uploadableCount++
            if (isChecked) uploadableChecked++
        } else if (isChecked && !replaceAll) {
            manualDeleteCount++
        }
        if (!isChecked) {
            if (entry.status == UploadStatus.MODIFIED || entry.status == UploadStatus.UNCHANGED) {
                uncheckedExisting++
            }
            continue
        }
        selected.add(entry)
        when (entry.status) {
            UploadStatus.NEW -> { uploadCount++; newCount++ }
            UploadStatus.MODIFIED -> { uploadCount++; overwriteCount++; selectedExisting++ }
            UploadStatus.UNCHANGED -> selectedExisting++
            UploadStatus.MISSING, UploadStatus.TOO_LARGE -> Unit
        }
        if (!isMissing) selectedBytes += entry.sizeBytes
    }

    return SheetStats(
        selected = selected,
        selectableCount = selectableCount,
        selectedExisting = selectedExisting,
        uploadCount = uploadCount,
        manualDeleteCount = manualDeleteCount,
        deleteCount = if (replaceAll) {
            (plan.repoFileCount - selectedExisting).coerceAtLeast(0)
        } else {
            manualDeleteCount
        },
        newCount = newCount,
        overwriteCount = overwriteCount,
        allUploadableChecked = uploadableCount > 0 && uploadableCount == uploadableChecked,
        uncheckedExisting = if (replaceAll) uncheckedExisting else 0,
        selectedBytes = selectedBytes,
    )
}

/**
 * 本次提交实际会发生的变更（按勾选结果统计，而不是按 zip 的全量差异）。
 */
private data class UploadSummary(
    val newCount: Int = 0,
    val overwriteCount: Int = 0,
    val deleteCount: Int = 0,
)

private fun defaultCommitMessage(plan: UploadPlan, summary: UploadSummary): String {
    val detail = buildList {
        if (summary.newCount > 0) add("新增 ${summary.newCount} 个")
        if (summary.overwriteCount > 0) add("覆盖 ${summary.overwriteCount} 个")
        if (summary.deleteCount > 0) add("删除 ${summary.deleteCount} 个")
    }
    val head = plan.source.importPhrase
    return if (detail.isEmpty()) head else "$head（${detail.joinToString("，")}）"
}

@Composable
private fun SummaryChip(label: String, count: Int, color: Color) {
    Row(
        modifier = Modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 10.sp, color = color)
        Spacer(Modifier.width(4.dp))
        Text("$count", fontSize = 10.sp, color = color, fontWeight = FontWeight.SemiBold)
    }
}