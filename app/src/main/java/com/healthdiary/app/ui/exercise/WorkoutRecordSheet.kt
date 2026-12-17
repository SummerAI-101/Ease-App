@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.exercise

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.ui.theme.InputFieldShape

@Composable
internal fun WorkoutRecordSheet(record: ExerciseRecordEntity, onSave: (String, Float, Float, Float?, (Boolean) -> Unit) -> Unit,
                                onDismiss: () -> Unit) {
    var name by remember(record.id) { mutableStateOf(record.exerciseName) }
    var minutes by remember(record.id) { mutableStateOf(Format.num(record.minutes, 1)) }
    var kcal by remember(record.id) { mutableStateOf(Format.kcal(record.kcal)) }
    var distance by remember(record.id) { mutableStateOf(record.distanceKm?.toBigDecimal()?.stripTrailingZeros()?.toPlainString().orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    val duration = minutes.toFloatOrNull()
    val energy = kcal.toFloatOrNull()
    val km = distance.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f }
    val valid = name.isNotBlank() && duration != null && duration.isFinite() && duration > 0f &&
        energy != null && energy.isFinite() && energy >= 0f && (distance.isBlank() || km != null)
    AppBottomSheet(onDismiss = { if (!saving) onDismiss() }, scrollable = true) {
        SheetHeader("编辑专项运动", { if (!saving) onDismiss() })
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(DateUtils.display(record.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(name, { name = it }, label = { Text("运动名称") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = easeFieldColors(), shape = InputFieldShape)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(minutes, { minutes = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("时长 · 分钟") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = easeFieldColors(), shape = InputFieldShape)
                OutlinedTextField(kcal, { kcal = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("消耗 · kcal") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = easeFieldColors(), shape = InputFieldShape)
            }
            AppTextField(distance, { distance = it.filter { c -> c.isDigit() || c == '.' } }, "距离（选填）",
                Modifier.fillMaxWidth(), suffix = "公里", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Text("按实际情况修改 · 保存后更新当天统计", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            EasePrimaryButton("保存修改", {
                if (valid && !saving) {
                    saving = true
                    onSave(name, duration!!, energy!!, km) { ok ->
                        saving = false
                        if (ok) { EaseToast.showSuccess("已更新运动记录"); onDismiss() }
                        else EaseToast.showError("保存失败 · 填写内容已保留")
                    }
                }
            }, Modifier.fillMaxWidth(), enabled = valid && !saving)
        }
    }
}
