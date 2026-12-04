package com.gitmob.android.ui.repo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import com.gitmob.android.api.*
import com.gitmob.android.ui.common.*
import com.gitmob.android.ui.theme.*
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Notifications

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchSheet(
    state: RepoDetailState,
    vm: RepoDetailViewModel,
    onDismiss: () -> Unit,
) {
    val c = LocalGmColors.current

    /**
     * GitHub REST API PUT /repos/{owner}/{repo}/subscription 仅支持两个字段：
     *   subscribed（bool）和 ignored（bool），无法设置细粒度事件类型。
     *
     * 三档对应规则：
     *   subscription == null → PARTICIPATING（未设置，GitHub 默认）
     *   ignored == true      → IGNORE
     *   subscribed == true   → ALL_ACTIVITY
     */
    val currentMode: WatchMode = when {
        state.subscription == null      -> WatchMode.PARTICIPATING
        state.subscription.ignored      -> WatchMode.IGNORE
        state.subscription.subscribed   -> WatchMode.ALL_ACTIVITY
        else                            -> WatchMode.PARTICIPATING
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.bgCard,
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.border) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // 标题栏
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("订阅通知", fontSize = 16.sp, color = c.textPrimary,
                    fontWeight = FontWeight.SemiBold)
                if (state.subscriptionLoading)
                    CircularProgressIndicator(modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp, color = Coral)
            }
            GmDivider()
            Spacer(Modifier.height(4.dp))

            WatchOptionRow(
                icon     = Icons.Default.NotificationsNone,
                title    = "参与后 @提及",
                desc     = "仅在参与或被提及时收到通知",
                selected = currentMode == WatchMode.PARTICIPATING,
                c        = c,
                onClick  = { vm.setWatchMode(WatchMode.PARTICIPATING); onDismiss() },
            )
            WatchOptionRow(
                icon     = Icons.Default.Notifications,
                title    = "所有活动",
                desc     = "接收该仓库的所有通知",
                selected = currentMode == WatchMode.ALL_ACTIVITY,
                c        = c,
                onClick  = { vm.setWatchMode(WatchMode.ALL_ACTIVITY); onDismiss() },
            )
            WatchOptionRow(
                icon     = Icons.Default.NotificationsOff,
                title    = "忽略",
                desc     = "永不收到该仓库的通知（除非被 @提及）",
                selected = currentMode == WatchMode.IGNORE,
                c        = c,
                onClick  = { vm.setWatchMode(WatchMode.IGNORE); onDismiss() },
            )

            Spacer(Modifier.height(8.dp))
            Text(
                "通知粒度设置请前往 GitHub 网页版进行配置",
                fontSize = 11.sp,
                color = c.textTertiary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 订阅选项行（圆圈单选 + 图标 + 标题 + 描述） */
@Composable
fun WatchOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String,
    selected: Boolean,
    c: GmColors,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(
            selected = selected, onClick = null,
            colors   = RadioButtonDefaults.colors(selectedColor = Coral),
        )
        Icon(icon, null,
            tint = if (selected) Coral else c.textSecondary,
            modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = c.textPrimary, fontWeight = FontWeight.Medium)
            Text(desc,  fontSize = 12.sp, color = c.textSecondary)
        }
        if (selected)
            Icon(Icons.Default.Check, null, tint = Coral, modifier = Modifier.size(18.dp))
    }
}
