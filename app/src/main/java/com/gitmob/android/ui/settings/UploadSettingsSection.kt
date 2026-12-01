package com.gitmob.android.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitmob.android.feature.upload.UploadSettings
import com.gitmob.android.ui.theme.Coral
import com.gitmob.android.ui.theme.GmColors

/**
 * 设置 → 上传：
 * - 默认覆盖同名文件
 * - 镜像覆盖率阈值（50-100%，默认 80%）
 */
@Composable
fun UploadSettingsSection(c: GmColors) {
    val context = LocalContext.current
    var overwrite by remember { mutableStateOf(UploadSettings.defaultOverwrite(context)) }
    var threshold by remember { mutableStateOf(UploadSettings.mirrorThreshold(context)) }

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
                    "上传时重名文件默认勾选「覆盖」",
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
    }
}
