package com.healthdiary.app.ui.water

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import com.healthdiary.app.data.entity.DrinkShortcutEntity
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.Stepper
import com.healthdiary.app.ui.components.EaseAlertDialog

/**
 * 设置 / 编辑一个饮品槽位。
 *
 * @param slot 已有的槽位（编辑）或 null（新建）
 * @param slotNumber 快捷项标识
 */
@Composable
fun DrinkSlotSetupDialog(
    slot: DrinkShortcutEntity?,
    slotNumber: Int,
    onSave: (name: String, volumeMl: Int, caffeineMg: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(slot?.name ?: "") }
    var volume by remember { mutableStateOf((slot?.volumeMl ?: 250).toFloat()) }
    var caffeine by remember { mutableStateOf((slot?.caffeineMg ?: 0).toFloat()) }

    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (slot == null) "设置饮品快捷记录" else "编辑「${slot.name}」") },
        text = {
            Column {
                Text("选择饮品 也可以自行填写", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(8.dp))
                com.healthdiary.app.ui.components.EaseLazyRow(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                    flingBehavior = com.healthdiary.app.ui.components.rememberQuickFlingBehavior()) {
                    items(drinkPresets.size) { index ->
                        val preset = drinkPresets[index]
                        Column(Modifier.width(80.dp).clickable { name = preset.name; volume = preset.volumeMl.toFloat(); caffeine = 0f }
                            .padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            DrinkBottleArt(preset.name, Modifier.height(82.dp).width(60.dp))
                            Text(preset.name, style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
                AppTextField(
                    value = name,
                    onValueChange = { v -> name = v.take(24) },
                    placeholder = "饮品名称 · 如 咖啡 / 奶茶",
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "一份的容量",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Stepper(
                    value = volume,
                    onValueChange = { volume = it },
                    step = 50f,
                    min = 50f,
                    max = 2000f,
                    suffix = " ml"
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "一份的咖啡因",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Stepper(
                    value = caffeine,
                    onValueChange = { caffeine = it },
                    step = 10f,
                    min = 0f,
                    max = 500f,
                    suffix = " mg"
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "容量和咖啡因可按实际杯型或包装调整。咖啡因未填写时不计入统计。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    name.ifBlank { "饮品" },
                    volume.toInt(),
                    caffeine.toInt()
                )
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/** 长按已配置卡片弹出的菜单：编辑配置 / 清空该槽位 */
@Composable
fun DrinkSlotMenuDialog(
    slot: DrinkShortcutEntity,
    onEdit: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(slot.name) },
        text = {
            Column {
                Text(
                    "一份 ${slot.volumeMl} ml" +
                        if (slot.caffeineMg > 0) " · 咖啡因 ${slot.caffeineMg} mg" else " · 咖啡因未填写或为 0",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onEdit) { Text("编辑配置") }
                    Spacer(Modifier.width(4.dp))
                    // 预置槽位（水）不给「清空」：清掉之后这个模块连一杯水都记不了，
                    // 那不是用户想要的「空着」，只是把自己锁在门外
                    if (!slot.isPreset) {
                        TextButton(onClick = onClear) { Text("清空该槽位") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}
