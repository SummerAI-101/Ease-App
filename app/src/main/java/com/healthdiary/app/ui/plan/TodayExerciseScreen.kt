package com.healthdiary.app.ui.plan
import com.healthdiary.app.ui.navigation.navigateToRecordPage
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.isDailyActivity
import com.healthdiary.app.util.isWorkout
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.exercise.ExerciseViewModel
import com.healthdiary.app.ui.exercise.WorkoutRecordSheet
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.exercise.navigateToExercisePlan
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.TodayPlanEntry

/**
 * 今日运动详情：首页「今日运动计划」那张卡点进来。
 *
 * **数据逻辑一个字都没动**：条目与勾选都走 [com.healthdiary.app.util.TodayExercisePlan]，
 * 和首页那张卡、运动页的计划卡是同一份 Room 数据、同一个副作用函数。
 * 所以这里勾一下，返回首页立刻就是勾上的；反过来也一样。
 *
 * 这一页只做展示 + 勾选 + 一个「管理运动计划」的入口，**不做计划的增删改**——
 * 那是运动页的事（首页保持简洁，编辑归各自的页）。
 */
@Composable
fun TodayExerciseScreen(container: AppContainer, navController: NavController, date: String) {
    val vm: TodayExerciseViewModel = viewModel { TodayExerciseViewModel(container, date) }
    val recordVm: ExerciseViewModel = viewModel { ExerciseViewModel(container) }
    var editingRecord by remember { mutableStateOf<ExerciseRecordEntity?>(null) }
    val workoutSwipe = remember(date) { com.healthdiary.app.ui.components.RecordSwipeState() }
    val entries by vm.entries.collectAsStateWithLifecycle()
    val targetKcal by vm.targetKcal.collectAsStateWithLifecycle()
    val dailyRecordsFlow = androidx.compose.runtime.remember(container, date) { container.repository.exerciseDao.observeByDate(date) }
    val dayRecords by dailyRecordsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val goals by container.settingsStore.activityGoals.collectAsStateWithLifecycle(initialValue = listOf(0, 0, 0))
    var showGoals by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val goalScope = androidx.compose.runtime.rememberCoroutineScope()

    val doneCount = entries.count { it.done }
    val doneKcal = entries.filter { it.done }.sumOf { it.kcal.toDouble() }.toFloat()
    val totalKcal = entries.sumOf { it.kcal.toDouble() }.toFloat()
    val isToday = date == DateUtils.today()

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = if (isToday) "今日运动" else "当日运动",
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 28.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { UnifiedDateBar(date, { navController.navigate(Routes.todayExercise(it)) { popUpTo(navController.currentDestination?.id ?: 0) { inclusive = true } } }) }
            // ---- 完成情况 ----
            item {
                val workouts = dayRecords.filter { it.isWorkout }
                val daily = dayRecords.filter { it.isDailyActivity }
                com.healthdiary.app.ui.exercise.ActivityScene(
                    workouts.sumOf { it.kcal.toDouble() }.toFloat(), workouts.sumOf { it.minutes.toDouble() }.toFloat(),
                    // 没有「日常」记录时传 null，界面显示「暂无记录」而不是伪造的 0 步
                    daily.sumOf { it.steps }.takeIf { daily.isNotEmpty() }, daily.sumOf { it.kcal.toDouble() }.toFloat(),
                    onAdd = {
                        com.healthdiary.app.ui.exercise.ExerciseNavigation.pendingDate.value = date
                        com.healthdiary.app.ui.navigation.AddButtonState.set(true)
                        navController.navigateToRecordPage(Routes.EXERCISE)
                    }, onDaily = {
                        com.healthdiary.app.ui.exercise.ExerciseNavigation.pendingDate.value = date
                        navController.navigateToRecordPage(Routes.EXERCISE)
                    }, goals = goals, onGoals = { showGoals = true })
            }
            item {
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("安排 " + doneCount + "/" + entries.size + " 项", style = MaterialTheme.typography.labelMedium)
                    Text("计划预计 " + Format.kcal(totalKcal) + " kcal", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // ---- 计划条目 ----
            item {
                Column {
                    SectionTitle("今天的安排", trailing = if (entries.isEmpty()) null else "勾选即记入消耗")
                    Spacer(Modifier.height(6.dp))
                    if (entries.isEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    EaseIcons.FitnessCenter,
                                    null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("今天还没有运动安排", style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "运动计划统一在运动页管理，去那里用「系统推荐」生成一份",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        entries.forEachIndexed { i, e ->
                            if (i > 0) {
                                HorizontalDivider(
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                            EntryRow(e) { vm.toggle(e, !e.done) }
                        }
                    }
                }
            }

            item { DesignSection("已经完成") }
            val workouts = dayRecords.filter { it.isWorkout }
            if (workouts.isEmpty()) item { Text("当天还没有专项运动记录", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            workouts.forEach { record -> item(key = "workout:" + record.id) {
                com.healthdiary.app.ui.components.RecordSwipeRow(record.uid, workoutSwipe, { recordVm.deleteRecord(record) }) {
                    DesignRow(EaseIcons.FitnessCenter, record.exerciseName, Format.num(record.minutes, 0) + " 分钟 · " + Format.kcal(record.kcal) + " kcal") { editingRecord = record }
                }
            } }
            item { DesignRow(EaseIcons.Flag, "管理运动计划", "新增、修改与停用计划") { navController.navigateToExercisePlan() } }
            item { DesignRow(EaseIcons.Add, "手动记一笔运动", "按实际情况填写时长与消耗") {
                com.healthdiary.app.ui.exercise.ExerciseNavigation.pendingDate.value = date
                com.healthdiary.app.ui.navigation.AddButtonState.set(true)
                navController.navigateToRecordPage(Routes.EXERCISE)
            } }

        }
    }
    editingRecord?.let { record -> WorkoutRecordSheet(record, onDismiss = { editingRecord = null },
        onSave = { name, minutes, kcal, distanceKm, callback -> recordVm.updateWorkout(record, name, minutes, kcal, distanceKm, callback) }) }
    if (showGoals) com.healthdiary.app.ui.exercise.ActivityGoalsSheet(goals, onDismiss = { showGoals = false }) { values ->
        goalScope.launch { container.settingsStore.setActivityGoals(values) }; showGoals = false
    }

}

@Composable
private fun BigStat(label: String, value: String, unit: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = color
            )
            Spacer(Modifier.width(2.dp))
            Text(
                unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
        )
    }
}

/** 和首页那张卡的行长得一样：勾选 + 名称 + 所属计划 + 时长 + 消耗 */
@Composable
private fun EntryRow(entry: TodayPlanEntry, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = entry.done, onCheckedChange = { onToggle() })
        Spacer(Modifier.width(4.dp))
        Column(Modifier.weight(1f)) {
            Text(
                entry.exerciseName,
                style = MaterialTheme.typography.bodyLarge,
                color = if (entry.done) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (entry.done) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (entry.planName.isNotBlank()) {
                Text(
                    entry.planName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            "${Format.num(entry.minutes, 0)} 分钟",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(10.dp))
        Text(
            "${Format.kcal(entry.kcal)} kcal",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
