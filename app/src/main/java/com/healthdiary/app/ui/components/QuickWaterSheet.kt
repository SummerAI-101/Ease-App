package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.headingArt
import com.healthdiary.app.ui.theme.LocalMemberSkin
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.WaterLogEntity
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickWaterSheet(container: AppContainer, date: String, onClose: () -> Unit) {
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    val total by remember(container, date) { container.repository.waterDao.observeTotalByDate(date) }.collectAsStateWithLifecycle(initialValue = 0)
    var value by rememberSaveable(date) { mutableStateOf("250") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun close() { if (!saving) onClose() }
    AppBottomSheet(onDismiss = ::close, scrollable = true) {
        SheetHeaderWithAction("喝点水吧",
            art = LocalMemberSkin.current?.headingArt(Routes.WATER), action = null)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).imePadding()) {
            Text("$date · 已喝 $total ml", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(150, 250, 500).forEach { ml ->
                    FilterChip(selected = value == ml.toString(), onClick = { value = ml.toString(); error = null }, label = { Text("$ml ml") }, enabled = !saving, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(12.dp))
            AppTextField(value, { if (!saving) { value = it; error = null } }, "自定义水量", suffix = "ml", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(22.dp))
            EasePrimaryButton("保存记录", {
                if (container.readOnly.value) { showCannotEdit(); return@EasePrimaryButton }
                val ml = value.toIntOrNull()
                if (ml == null || ml !in 1..5000) { error = "请输入 1–5000 ml 的水量"; return@EasePrimaryButton }
                saving = true
                scope.launch {
                    try {
                        val record = WaterLogEntity(date = date, amountMl = ml, createdAt = System.currentTimeMillis())
                        val id = container.repository.waterDao.insert(record)
                        // The undo scope outlives this dismissing sheet; identify the exact record.
                        EaseToast.showSuccess("已记录 $ml ml", actionLabel = "撤销") {
                            container.undoWaterRecord(record.copy(id = id))
                        }
                        onClose()
                    } catch (_: Exception) { saving = false; error = "保存失败 · 请重试" }
                }
            }, Modifier.fillMaxWidth(), enabled = !saving)
            Spacer(Modifier.height(24.dp))
        }
    }
}
