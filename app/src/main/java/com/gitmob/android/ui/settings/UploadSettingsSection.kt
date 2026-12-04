package com.gitmob.android.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gitmob.android.feature.upload.UploadSettings
import com.gitmob.android.ui.filepicker.FilePickerScreen
import com.gitmob.android.ui.filepicker.PickerMode
import com.gitmob.android.ui.theme.Coral
import com.gitmob.android.ui.theme.GmColors
import com.gitmob.android.ui.theme.Yellow

private val DANGER = Color(0xFFD32F2F)

/**
 * 设置 → 上传：
 * - 默认覆盖同名文件
 * - 默认勾选缺失文件（勾选即删除）
 * - 镜像覆盖率阈值（50-100%，默认 80%）
 */
@Composable
fun UploadSettingsSection(c: GmColors) {
    val context = LocalContext.current
    var overwrite by remember { mutableStateOf(UploadSettings.defaultOverwrite(context)) }
    var missingChecked by remember { mutableStateOf(UploadSettings.defaultMissing(context)) }
    var threshold by remember { mutableStateOf(UploadSettings.mirrorThreshold(context)) }
    var startDir by remember { mutableStateOf(UploadSettings.pickerStartDir(context)) }
    var showDirPicker by remember { mutableStateOf(false) }

    SLabel("上传", c)
    SCard(c) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SIconBox(
                color = Coral.copy(alpha = 0.15f),
                icon = Icons.Default.CloudUpload,
                tint = Coral,
            )
            Column(Modifier.weight(1f)) {
                Text("默认覆盖同名文件", fontSize = 15.sp, color = c.textPrimary)
                Text(
                    "ZIP 导入时重名文件默认勾选「覆盖」",
                    fontSize = 12.sp, color = c.textSecondary,
                )
            }
            Switch(
                checked = overwrite,
                onCheckedChange = {
                    overwrite = it
                    UploadSettings.setDefaultOverwrite(context, it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Coral,
                    uncheckedThumbColor = c.textTertiary,
                    uncheckedTrackColor = c.bgItem,
                ),
            )
        }

        SDivider(c)

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SIconBox(
                color = DANGER.copy(alpha = 0.15f),
                icon = Icons.Default.Delete,
                tint = DANGER,
            )
            Column(Modifier.weight(1f)) {
                Text("默认勾选缺失文件", fontSize = 15.sp, color = c.textPrimary)
                Text(
                    "ZIP 导入时，仓库多出来的文件默认勾选为「删除文件」",
                    fontSize = 12.sp, color = c.textSecondary,
                )
            }
            Switch(
                checked = missingChecked,
                onCheckedChange = {
                    missingChecked = it
                    UploadSettings.setDefaultMissing(context, it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = DANGER,
                    uncheckedThumbColor = c.textTertiary,
                    uncheckedTrackColor = c.bgItem,
                ),
            )
        }

        SDivider(c)

        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "镜像覆盖率阈值",
                    fontSize = 15.sp, color = c.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "$threshold%",
                    fontSize = 13.sp, color = Coral, fontWeight = FontWeight.SemiBold,
                )
            }
            Slider(
                value = threshold.toFloat(),
                onValueChange = { v ->
                    threshold = v.toInt()
                    UploadSettings.setMirrorThreshold(context, threshold)
                },
                valueRange = UploadSettings.MIN_THRESHOLD.toFloat()..UploadSettings.MAX_THRESHOLD.toFloat(),
                steps = 9,
                colors = SliderDefaults.colors(
                    thumbColor = Coral,
                    activeTrackColor = Coral,
                ),
            )
            Text(
                "zip 覆盖仓库文件低于该比例时，「与 zip 完全一致」开关会被禁用，防止误删",
                fontSize = 11.sp, color = c.textTertiary,
            )
        }

        SDivider(c)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showDirPicker = true }
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SIconBox(
                color = Yellow.copy(alpha = 0.15f),
                icon = Icons.Default.FolderOpen,
                tint = Yellow,
            )
            Column(Modifier.weight(1f)) {
                Text("文件选择默认目录", fontSize = 15.sp, color = c.textPrimary)
                Text(
                    startDir,
                    fontSize = 11.sp, color = c.textSecondary,
                    fontFamily = FontFamily.Monospace, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text("更改", fontSize = 12.sp, color = Coral, fontWeight = FontWeight.SemiBold)
        }
    }

    if (showDirPicker) {
        Dialog(
            onDismissRequest = { showDirPicker = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
            ),
        ) {
            FilePickerScreen(
                title = "选择文件选择器默认目录",
                mode = PickerMode.DIRECTORY,
                initialPath = startDir,
                rootEnabled = false,
                detectGitRepos = false,
                onConfirm = { dir, _ ->
                    UploadSettings.setPickerStartDir(context, dir)
                    startDir = dir
                    showDirPicker = false
                },
                onDismiss = { showDirPicker = false },
            )
        }
    }
}
