@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun ProfileHeightSheet(container: AppContainer, heightCm: Float, onDismiss: () -> Unit) {
    val body: BodyViewModel = viewModel { BodyViewModel(container.repository) }
    val recordsFlow = remember(container) { container.repository.heightDao.observeAll() }
    val history by recordsFlow.collectAsStateWithLifecycle(initialValue = null)
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    val today = DateUtils.today()
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var draft by rememberSaveable { mutableStateOf(heightCm.takeIf { it > 0f }?.toString()?.removeSuffix(".0").orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    val cm = draft.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f }
    val newestToday = history?.firstOrNull { it.date == today }
    val canRecord = history != null && cm != null && cm != newestToday?.heightCm && !saving
    val dismiss = { if (!saving) onDismiss() }

    AppBottomSheet(onDismiss = dismiss, scrollable = true) {
        SheetHeader("身高记录", dismiss)
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("当前身高", style = typography.titleSmall)
                Text(heightCm.takeIf { it > 0f }?.let { "${Format.num(it, 1)} cm" } ?: "未记录",
                    style = typography.titleLarge, color = colors.primary)
            }
            if (!readOnly) {
                ProfileNumericField("今日身高", draft, "cm", { draft = it }, Modifier.fillMaxWidth())
                EasePrimaryButton("保存今日身高",
                    modifier = Modifier.fillMaxWidth(), enabled = canRecord, onClick = {
                        val height = cm ?: return@EasePrimaryButton
                        focus.clearFocus()
                        saving = true
                        scope.launch {
                            try {
                                body.addHeight(today, height)
                                EaseToast.showSuccess("身高已记录")
                            } catch (cancel: CancellationException) {
                                throw cancel
                            } catch (_: Exception) {
                                EaseToast.showError("保存失败 请重试")
                            } finally {
                                saving = false
                            }
                        }
                    })
            }
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = .6f))
            Text("历史记录", style = typography.titleSmall)
            val recorded = history
            if (recorded != null && recorded.isEmpty()) {
                Text("暂无身高记录", style = typography.bodySmall, color = colors.onSurfaceVariant)
            }
            recorded.orEmpty().forEach { row ->
                val label = if (row.date.take(4) == today.take(4)) DateUtils.display(row.date) else row.date
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, style = typography.bodyMedium, color = colors.onSurfaceVariant)
                    Text("${Format.num(row.heightCm, 1)} cm", style = typography.bodyMedium)
                }
            }
        }
    }
}
