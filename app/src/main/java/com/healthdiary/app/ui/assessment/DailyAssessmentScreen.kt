@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.assessment

import com.healthdiary.app.data.nutrition.RecordedNutrition
import com.healthdiary.app.data.nutrition.focus
import androidx.compose.ui.Alignment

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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.icons.EaseIcons
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.LocalCardTone
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.DailyAdvice
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.isWorkout

/** 每日评估：饮食推荐、运动推荐与当日执行反馈（仅参考，不参与任何计算） */
@Composable
fun DailyAssessmentScreen(container: AppContainer, navController: NavController) {
    val vm: DailyAssessmentViewModel = viewModel { DailyAssessmentViewModel(container) }
    val metrics by vm.metrics.collectAsStateWithLifecycle()
    val foods by vm.todayFoods.collectAsStateWithLifecycle()
    val exercises by vm.todayExercises.collectAsStateWithLifecycle()
    val diet by vm.dailyDiet.collectAsStateWithLifecycle()
    val deficit by vm.deficitTarget.collectAsStateWithLifecycle()
    val activityGoals by container.settingsStore.activityGoals.collectAsStateWithLifecycle(initialValue = emptyList())

    val intake = foods.sumOf { it.kcal.toDouble() }.toFloat()
    val proteinG = foods.sumOf { it.protein.toDouble() }.toFloat()
    // ⚠️ 只算**真锻炼**：日常记录不算运动（和首页「今日评估」、运动页同一个口径）。
    // 这里以前没有 filter，走了 8000 步就会被算成「今天运动过了」
    val exerciseKcal = exercises.filter { it.isWorkout }.sumOf { it.kcal.toDouble() }.toFloat()

    val target = diet?.targetKcal ?: 0f
    val weight = metrics.weightKg.takeIf { it > 0f } ?: 60f
    val workoutGoal = (activityGoals.firstOrNull() ?: 0).toFloat()
    val exerciseTarget = workoutGoal.takeIf { it > 0f } ?: DailyAdvice.exerciseTargetKcal(deficit)
    val suggestion = DailyAdvice.exerciseRecommendation(weight, exerciseTarget, exerciseKcal)
    val evaluation = DailyAdvice.evaluate(
        intake = intake,
        target = target,
        proteinG = proteinG,
        proteinTarget = diet?.macroGoals?.protein ?: 0f,
        exerciseKcal = exerciseKcal,
        exerciseTargetKcal = exerciseTarget
    )
    val waterTotal by vm.waterTotal.collectAsStateWithLifecycle()
    val waterGoal by container.settingsStore.waterGoalMl.collectAsStateWithLifecycle(initialValue = null)
    var detailsOpen by remember { mutableStateOf(false) }
    val today = DateUtils.today()

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "每日评估",
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 24.dp + navBottom)
        ) {
            item { Text("用真实记录看看执行情况 不给每一餐贴好坏标签", fontSize = 11.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item { DesignSection("今天做到了什么") }
            item { AssessmentProgress("饮食", intake, target, "kcal") }
            item { AssessmentProgress("专项运动", exerciseKcal, workoutGoal, "kcal") }
            item { AssessmentProgress("饮水", waterTotal?.toFloat() ?: 0f, waterGoal?.toFloat() ?: 0f, "ml") }
            item { DesignSection("接下来可以轻松一点") }
            item { DesignNotice("今天的小结", evaluation.overall) }
            item { DesignRow(EaseIcons.CalendarToday, "改一改今天的安排", "先做你现在能做到的事") { navController.navigate(Routes.AGENDA) } }
            item { DesignRow(EaseIcons.FitnessCenter, "查看运动计划", "建议与实际消耗分开") { navController.navigate(Routes.todayExercise(today)) } }
            item { DesignRow(EaseIcons.Restaurant, "详细建议与评估", "四餐、蛋白质与运动参考") { detailsOpen = true } }
        }

    }
    if (detailsOpen) AppBottomSheet(onDismiss = { detailsOpen = false }) {
        SheetHeader("详细建议与评估", { detailsOpen = false })
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(Modifier.fillMaxWidth()) {
                    SectionTitle("今天的记录")
                    Spacer(Modifier.height(10.dp))
                    listOf(
                        Triple("饮食", if (foods.isEmpty()) "尚未记录" else Format.kcal(intake) + " kcal · " + foods.size + "项", Routes.DIET),
                        Triple("运动", if (exerciseKcal <= 0f) "尚未记录专项运动" else Format.kcal(exerciseKcal) + " kcal", Routes.EXERCISE),
                        Triple("蛋白质", Format.grams(proteinG) + " g", Routes.DIET)
                    ).forEach { (label, value, route) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            TextButton(onClick = { navController.navigate(route) { launchSingleTop = true } }) { Text(value, style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                    Text("先看已记录的事实 · 再参考下方建议", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                SoftCard {
                    SectionTitle("今日饮食建议")
                    Spacer(Modifier.height(8.dp))
                    val recommendation = diet
                    if (recommendation == null) Unit else if (recommendation.meals.isEmpty()) {
                        Text(
                            "完善个人档案后查看饮食建议",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val recipe = recommendation.recipe
                        recipe?.let {
                            Text(it.title, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                        }
                        Text("全天热量目标 ${Format.kcal(target)} kcal",
                            style = MaterialTheme.typography.labelMedium, color = LocalCardTone.current.accentNow)
                        Spacer(Modifier.height(6.dp))
                        recommendation.meals.forEach { meal ->
                            Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text("${meal.label} · ${meal.time}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                    Text("${meal.kcal} kcal", style = MaterialTheme.typography.labelSmall,
                                        color = LocalCardTone.current.accentNow)
                                }
                                meal.dishName?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                                Text(meal.suggestion, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = {
                                detailsOpen = false
                                navController.navigate(Routes.PLAN)
                            }) { Text("改今日安排", style = MaterialTheme.typography.labelMedium) }
                            if (recipe != null) TextButton(onClick = {
                                detailsOpen = false
                                navController.navigate(Routes.mealPlanDetail(recipe.id, recipe.dayIndex))
                            }) { Text("查看食谱", style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
            }

            item {
                SoftCard {
                    SectionTitle("今日运动建议")
                    Spacer(Modifier.height(8.dp))
                    if (suggestion == null) {
                        Text(
                            "今日运动量已达标（约 ${Format.kcal(exerciseTarget)} kcal），继续保持",
                            style = MaterialTheme.typography.bodyLarge,
                            color = LocalCardTone.current.accentNow
                        )
                    } else {
                        Text(
                            "建议 ${suggestion.exercise} ${suggestion.minutes} 分钟（约 ${Format.kcal(suggestion.kcal)} kcal）",
                            style = MaterialTheme.typography.bodyLarge,
                            color = LocalCardTone.current.accentNow
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "今日已运动 ${Format.kcal(exerciseKcal)} kcal，运动参考量约 ${Format.kcal(exerciseTarget)} kcal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                SoftCard {
                    SectionTitle("今日执行评估")
                    Spacer(Modifier.height(10.dp))
                    Text("饮食执行", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { evaluation.dietProgress },
                        modifier = Modifier.fillMaxWidth(),
                        // 2026-10-02：进度条走当前 tone 的 accent（本页 Blue），
                        // 不再吃 M3 默认的 primary（#3D6FE0）——同一页里条和数字必须同色
                        color = LocalCardTone.current.accentNow
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${Format.kcal(intake)} / ${Format.kcal(target)} kcal",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    FeedbackLine("饮食", evaluation.dietFeedback)
                    evaluation.proteinFeedback?.let { FeedbackLine("蛋白", it) }
                    if (foods.isNotEmpty()) FeedbackLine("营养搭配", RecordedNutrition.total(foods).focus().periodAdvice)
                    FeedbackLine("运动", evaluation.exerciseFeedback)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "小结：${evaluation.overall}",
                        style = MaterialTheme.typography.titleSmall,
                        color = LocalCardTone.current.accentNow
                    )
                }
            }

            item {
                SoftCard {
                    Text(
                        "执行评估按当天的实际饮食和运动记录计算。",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

}

@Composable
private fun FeedbackLine(label: String, text: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = LocalCardTone.current.accentNow)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AssessmentProgress(title: String, value: Float, goal: Float, unit: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, fontSize = 12.sp)
            Text(Format.num(value, 0) + if (goal > 0f) " / " + Format.num(goal, 0) + " " + unit else " " + unit + " · 未设目标", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (goal > 0f) {
            val progress = rememberIntroFloatState((value / goal).coerceIn(0f, 1f), identity = title)
            LinearProgressIndicator(progress = { progress.value }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(5.dp))
        }
    }
}
