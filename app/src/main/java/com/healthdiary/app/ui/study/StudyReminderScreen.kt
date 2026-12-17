package com.healthdiary.app.ui.study

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.healthdiary.app.HealthDiaryApp
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.StudyPlanEntity
import com.healthdiary.app.data.entity.StudyRemindType
import com.healthdiary.app.data.entity.StudyReminderEntity
import com.healthdiary.app.ui.components.AppChip
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.SheetChipGap
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.notify.StudyReminder
import com.healthdiary.app.ui.notify.syncStudyReminders
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StudyReminderViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.study

    val reminders: StateFlow<List<StudyReminderEntity>> =
        repo.reminders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val plans: StateFlow<List<StudyPlanEntity>> =
        repo.plans.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 保存 + **立刻重排闹钟**。两件事必须一起做，否则改了时间要等下次启动才生效 */
    fun save(reminder: StudyReminderEntity) {
        viewModelScope.launch {
            try {
                repo.saveReminder(reminder)
                resync()
                EaseToast.showSuccess(if (reminder.enabled == 1) "已开启提醒" else "已关闭提醒")
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (failure: Exception) { EaseToast.showError("提醒未能完整更新 · 请重试") }
        }
    }

    fun delete(reminder: StudyReminderEntity) {
        viewModelScope.launch {
            try { repo.deleteReminder(reminder); resync() }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (failure: Exception) { EaseToast.showError("删除失败 · 请重试") }
        }
    }

    private suspend fun resync() {
        val app = container.appContext as? HealthDiaryApp ?: return
        syncStudyReminders(container.appContext, app)
    }
}

/**
 * 学习提醒设置。
 *
 * 三块：每日提醒 / 目标未完成提醒 / 计划结束提醒。
 * 后两者是**有条件的**（现查库才决定发不发），界面上把条件写清楚。
 */
@Composable
fun StudyReminderScreen(container: AppContainer, navController: NavController) {
    val vm: StudyReminderViewModel = viewModel { StudyReminderViewModel(container) }
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val plans by vm.plans.collectAsStateWithLifecycle()
    val ctx = LocalContext.current

    var notifyGranted by remember { mutableStateOf(StudyReminder.hasNotifyPermission(ctx)) }
    val exact = remember { StudyReminder.hasExactPermission(ctx) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifyGranted = StudyReminder.hasNotifyPermission(ctx)
    }

    val daily = reminders.firstOrNull { it.type == StudyRemindType.DAILY }
    val pending = reminders.firstOrNull { it.type == StudyRemindType.PENDING_GOAL }
    val planEnds = reminders.filter { it.type == StudyRemindType.PLAN_END }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        SubTopBar("学习提醒", onBack = { navController.popBackStack() })
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 权限状态：**如实说明**，不用假提醒糊弄
            if (!notifyGranted) {
                item {
                    EaseCard(contentPadding = PaddingValues(16.dp)) {
                        Text("系统通知权限没开", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "通知权限关着的时候，到点不会弹出任何提醒。开一下才能真正收到。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }) { Text("去开启通知权限") }
                    }
                }
            }
            if (!exact) {
                item {
                    EaseCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            "提醒可能晚几分钟",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "这台设备没有给「精确闹钟」权限，系统会把提醒推迟到它认为合适的时机" +
                                "（通常几分钟内）。在系统设置 → 应用 → Ease → 闹钟与提醒里可以开。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                ReminderCard(
                    title = "每日提醒",
                    desc = "到点提醒你去学习。选每周哪几天生效，不选就是每天。",
                    enabled = daily?.enabled == 1,
                    time = daily?.timeHhmm ?: "20:00",
                    weekdays = daily?.weekdays.orEmpty(),
                    onToggle = { on ->
                        vm.save(
                            daily?.copy(enabled = if (on) 1 else 0)
                                ?: StudyReminderEntity(type = StudyRemindType.DAILY, timeHhmm = "20:00", enabled = 1)
                        )
                    },
                    onTimeChange = { t ->
                        vm.save(
                            daily?.copy(timeHhmm = t)
                                ?: StudyReminderEntity(type = StudyRemindType.DAILY, timeHhmm = t, enabled = 1)
                        )
                    },
                    onWeekdaysChange = { w ->
                        vm.save(
                            daily?.copy(weekdays = w, enabled = 1)
                                ?: StudyReminderEntity(type = StudyRemindType.DAILY, weekdays = w, enabled = 1)
                        )
                    }
                )
            }

            item {
                ReminderCard(
                    title = "今天没学够就提醒我",
                    desc = "只有当「今天实际学习时长 < 今天所有计划的目标之和」时才响。学够了不打扰。" +
                        "今天没有任何计划时不会响",
                    enabled = pending?.enabled == 1,
                    time = pending?.timeHhmm ?: "21:00",
                    weekdays = "",
                    showWeekdays = false,
                    onToggle = { on ->
                        vm.save(
                            pending?.copy(enabled = if (on) 1 else 0)
                                ?: StudyReminderEntity(type = StudyRemindType.PENDING_GOAL, timeHhmm = "21:00", enabled = 1)
                        )
                    },
                    onTimeChange = { t ->
                        vm.save(
                            pending?.copy(timeHhmm = t)
                                ?: StudyReminderEntity(type = StudyRemindType.PENDING_GOAL, timeHhmm = t, enabled = 1)
                        )
                    },
                    onWeekdaysChange = {}
                )
            }

            val endable = plans.filter { it.endDate.isNotBlank() }
            item {
                StudySectionLabel("计划结束提醒")
                Text(
                    "在计划结束的前一天 20:00 提醒一次，只给设了结束日期的计划。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (endable.isEmpty()) {
                item {
                    Text(
                        "还没有设结束日期的计划。新建计划时选一个结束日期，这里就能开提醒。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            } else {
                items(endable, key = { "pe-${it.id}" }) { p ->
                    val r = planEnds.firstOrNull { it.planId == p.id }
                    val on = r?.enabled == 1
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                vm.save(
                                    r?.copy(enabled = if (on) 0 else 1)
                                        ?: StudyReminderEntity(
                                            type = StudyRemindType.PLAN_END,
                                            timeHhmm = "20:00",
                                            planId = p.id,
                                            label = p.name,
                                            enabled = 1
                                        )
                                )
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                            Text(
                                "结束于 ${DateUtils.display(p.endDate)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = on, onCheckedChange = { value ->
                            vm.save(
                                r?.copy(enabled = if (value) 1 else 0)
                                    ?: StudyReminderEntity(
                                        type = StudyRemindType.PLAN_END,
                                        timeHhmm = "20:00",
                                        planId = p.id,
                                        label = p.name,
                                        enabled = 1
                                    )
                            )
                        })
                    }
                }
            }
        }
    }
}

/** 一张提醒卡：开关 + 时间 + （可选）每周哪几天 */
@Composable
private fun ReminderCard(
    title: String,
    desc: String,
    enabled: Boolean,
    time: String,
    weekdays: String,
    onToggle: (Boolean) -> Unit,
    onTimeChange: (String) -> Unit,
    onWeekdaysChange: (String) -> Unit,
    showWeekdays: Boolean = true
) {
    // 时间输入：本地 state，失焦/回车才写库（每敲一个字符就写一次会把库打爆）
    var timeText by remember(time) { mutableStateOf(time) }

    EaseCard(contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text(
                    desc,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        if (enabled) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = SheetChipGap) {
                AppTextField(
                    value = timeText,
                    onValueChange = { timeText = it.take(5) },
                    placeholder = "20:00",
                    suffix = "提醒",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(120.dp)
                )
                TextButton(onClick = {
                    val t = normalizeTime(timeText)
                    if (t != null) { timeText = t; onTimeChange(t) } else {
                        EaseToast.showError("时间格式像 20:30 这样")
                    }
                }) { Text("保存时间") }
            }
            if (showWeekdays) {
                Spacer(Modifier.height(8.dp))
                val picked = com.healthdiary.app.util.StudyStats.parseWeekdays(weekdays)
                Row(horizontalArrangement = SheetChipGap) {
                    (1..7).forEach { d ->
                        AppChip(
                            listOf("一", "二", "三", "四", "五", "六", "日")[d - 1],
                            d in picked,
                            compact = true,
                            onClick = {
                                val next = if (d in picked) picked - d else picked + d
                                onWeekdaysChange(next.sorted().joinToString(","))
                            }
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    if (picked.isEmpty()) "每天都提醒" else "只在选中的几天提醒",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

/** 「20:3」这类输入补成 `20:30`；不认识就返回 null（调用方提示，不静默改成默认值） */
private fun normalizeTime(raw: String): String? {
    val parts = raw.trim().split(':')
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return "%02d:%02d".format(h, m)
}
