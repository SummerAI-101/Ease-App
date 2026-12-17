@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.recipes

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.*
import androidx.compose.ui.unit.sp
import androidx.compose.material3.TextButton
import com.healthdiary.app.ui.components.EaseLazyRow as LazyRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.mealplan.MealPlan
import com.healthdiary.app.data.mealplan.MealPlanDay
import com.healthdiary.app.data.mealplan.MealPlanMeal
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.components.MacroStackBar
import com.healthdiary.app.ui.components.MessageDialog
import kotlin.math.roundToInt
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.bottomFadeScrim
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealType
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.BottomContentPadding
import com.healthdiary.app.ui.components.EasePrimaryButton


/**
 * 食谱方案详情。
 *
 * 三段说明（适合谁 / 注意事项 / 怎么用）**直接从数据文件读**，不在代码里另写一份 ——
 * 其中「注意事项」里有必须原样呈现的医学提示（孕期、哺乳期、未成年人、慢性病、服药），
 * 在代码里复制一份迟早会和数据分叉。
 */
@Composable
fun MealPlanDetailScreen(
    container: AppContainer,
    navController: NavController,
    planId: String,
    initialDay: Int = 1
) {
    val vm: MealPlanViewModel = viewModel { MealPlanViewModel(container) }
    val personalPlans by vm.personalPlans.collectAsStateWithLifecycle()
    val plan = remember(planId, vm.catalog, personalPlans) {
        if (planId.startsWith("custom-")) personalPlans.firstOrNull { it.id == planId }
        else vm.findPlan(planId)
    }
    val routineBurn by vm.routineBurn.collectAsStateWithLifecycle()
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    val activePlanId by vm.activePlanId.collectAsStateWithLifecycle()
    val applied by vm.applied.collectAsStateWithLifecycle()
    val stopped by vm.stopped.collectAsStateWithLifecycle()

    var showSheet by remember { mutableStateOf(false) }
    var confirmReplace by remember { mutableStateOf(false) }
    var confirmStop by remember { mutableStateOf(false) }
    val notice by vm.error.collectAsStateWithLifecycle()
    var expandedDay by androidx.compose.runtime.saveable.rememberSaveable(planId, initialDay) { mutableStateOf(initialDay) }
    var instructionsOpen by remember { mutableStateOf(false) }
    var selectedMeal by remember { mutableStateOf<MealPlanMeal?>(null) }

    if (plan == null) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            SubTopBar("食谱", onBack = { navController.popBackStack() })
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("找不到这份方案", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    val kcalPerDay = plan.avgDaily.kcal.roundToInt()
    val weightEstimate = mealPlanWeightEstimate(routineBurn, plan.avgDaily.kcal, plan.daysCount)
    // 这一套就是当前进行中的那套。判据是 planId 相等而不是「有没有进行中的方案」——
    // 明明在用的是别的方案，这一页也得显示「使用这份食谱」（替换）。
    val inUse = activePlanId == plan.id

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(bottom = BottomContentPadding)
        ) {
            item { SubTopBar("食谱", onBack = { navController.popBackStack() }) }
            item { MealPlanBanner(plan, Modifier.padding(horizontal = 16.dp).fillMaxWidth(), weightEstimate = weightEstimate) }
            item { MetaBlock(plan) }
            if (weightEstimate != null) item {
                Text("体重变化按日常消耗和食谱热量差粗估 实际变化因人而异",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item { DesignRow(EaseIcons.Info, "方案说明与注意事项", plan.suitableFor, modifier = Modifier.padding(horizontal = 20.dp)) { instructionsOpen = true } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(plan.dayList, key = { it.day }) { day ->
                        EaseFilterChip(selected = expandedDay == day.day, onClick = { expandedDay = day.day }, label = { Text("第" + day.day + "天") })
                    }
                }
            }
            item {
                val day = plan.dayList.firstOrNull { it.day == expandedDay } ?: plan.dayList.firstOrNull()
                if (day != null) Column(Modifier.padding(horizontal = 20.dp)) {
                    val shown = day
                    Text(shown.title, style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                    plan.stages.firstOrNull { shown.day in it.start..it.end }?.let {
                        Text("${it.title} · 第${it.start}～${it.end}天", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary)
                    }
                    Text(shown.focus, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 8.dp))
                    Text("当天约 ${Format.kcal(shown.totals.kcal)} kcal · 蛋白质 ${Format.num(shown.totals.protein, 1)}g",
                        style = MaterialTheme.typography.labelMedium)
                    DesignSection("当天四餐")
                    shown.meals.forEach { meal ->
                        DesignRow(EaseIcons.Restaurant, MealType.label(meal.type) + " · ${meal.timeMinutes}分钟", meal.name + " · " + meal.scene, Format.kcal(meal.kcal) + " kcal") { selectedMeal = meal }
                    }
                    Text("明日准备", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
                    Text(shown.prep, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp))
                }
            }

        }

        // 底部固定区：按钮 + 免责小字。
        // ⚠️ 2026-10-08：底从 `colorScheme.background`（一块和页面渐变对不上的实色）换成
        // **页面背景最底部那一档**，于是它和页面底同色、边界消失；列表从下面透上来的问题
        // 交给顶上的 `bottomFadeScrim` —— 内容先化开，再也没碰到这一栏。
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(LocalEaseTokens.current.pageBottomColor)
                .bottomFadeScrim()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            if (inUse) {
                // 正在用的就是这一套：主按钮换成「退出」。
                //
                OutlinedButton(
                    onClick = { confirmStop = true },
                    enabled = !readOnly,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(25.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("不再使用这份食谱", style = MaterialTheme.typography.titleSmall)
                }
            } else {
                EasePrimaryButton(
                    onClick = {
                        if (activePlanId != null && activePlanId != plan.id) confirmReplace = true
                        else showSheet = true
                    },
                    enabled = !readOnly,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("使用这份食谱", style = MaterialTheme.typography.titleSmall)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                MEAL_PLAN_DISCLAIMER,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 停止使用**不跳走**——按钮会当场变回「使用这份食谱」，留在原页正好让用户看到这个变化
        LaunchedEffect(stopped) {
            stopped?.let {
                EaseToast.showSuccess("已不再使用「$it」")
                vm.clearStopped()
            }
        }
    }

    if (instructionsOpen) AppBottomSheet(onDismiss = { instructionsOpen = false }, scrollable = true) {
        SheetHeader("方案说明与注意事项", { instructionsOpen = false })
        ExplainBlock(plan)
    }
    selectedMeal?.let { meal -> AppBottomSheet(onDismiss = { selectedMeal = null }, scrollable = true) {
        SheetHeader(MealType.label(meal.type) + " · 做法与份量", { selectedMeal = null })
        Column(Modifier.padding(horizontal = 20.dp)) { MealBlock(meal) }
    } }

    if (showSheet) {
        MealPlanApplySheet(
            plan = plan,
            kcalPerDay = kcalPerDay,
            onDismiss = { showSheet = false },
            onConfirm = { startDate ->
                showSheet = false
                vm.apply(plan, startDate)
            }
        )
    }

    if (confirmStop) {
        ConfirmDialog(
            title = "不再使用这份食谱？",
            message = "减脂计划会恢复原来的热量目标和餐次建议",
            confirmText = "不再使用",
            danger = true,
            onConfirm = {
                confirmStop = false
                vm.stopUsing(plan)
            },
            onDismiss = { confirmStop = false }
        )
    }

    if (confirmReplace) {
        // ⚠️ 消息里**不要写 markdown 的 `**`**：ConfirmDialog 的正文是裸 Text，
        // 星号会原样显示出来（这里原来就写着 `**未吃的**`，用户看到的是字面的星号）。
        ConfirmDialog(
            title = "替换进行中的食谱？",
            message = "减脂计划里的热量目标和餐次建议会改用新食谱",
            confirmText = "替换",
            onConfirm = { confirmReplace = false; showSheet = true },
            onDismiss = { confirmReplace = false }
        )
    }

    notice?.let {
        MessageDialog(title = "食谱未更新", message = it, onDismiss = vm::clearError)
    }

    applied?.let { name ->
        MessageDialog(
            title = "已套用",
            message = "「$name」已更新到减脂计划的「今天的饮食」。",
            onDismiss = { vm.clearApplied(); navController.popBackStack() }
        )
    }
}

@Composable
private fun MetaBlock(plan: MealPlan) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        // 占比取自方案声明的 avgDaily（蛋白/碳水/脂肪的**热量**占比）
        MacroStackBar(
            proteinG = plan.avgDaily.protein,
            carbG = plan.avgDaily.carb,
            fatG = plan.avgDaily.fat,
            height = 8.dp
        )
        Spacer(Modifier.height(6.dp))
        val macroStyle = com.healthdiary.app.ui.components.measuredTextStyle("蛋白质 碳水 脂肪 100%",
            MaterialTheme.typography.labelSmall, fontSize = 11.sp, lineHeight = 18.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("蛋白质" to plan.avgDaily.proteinPct, "碳水" to plan.avgDaily.carbPct, "脂肪" to plan.avgDaily.fatPct).forEach { (name, pct) ->
                com.healthdiary.app.ui.components.EaseText("$name $pct%", style = macroStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    modifier = Modifier.weight(1f).alignByBaseline())
            }
        }
    }
}

/** 三段说明 + 免责声明 */
@Composable
private fun ExplainBlock(plan: MealPlan) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        ExplainSection("方案特点", listOf(plan.summary))
        ExplainSection("适合谁", listOf(plan.suitableFor))
        ExplainSection("分阶段计划", plan.stages.map { "第${it.start}～${it.end}天 · ${it.title}：${it.description}" })
        ExplainSection("采购与准备", plan.shoppingList)
        ExplainSection("注意事项", plan.cautions)
        ExplainSection("怎么用", listOf(
            "启用期间，减脂计划和每日评估会使用当天食谱的菜品、份量和热量。",
            "在饮食页按实际吃过的份量记录食物、用油和调味料。"
        ))
        val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
        if (plan.sources.isNotEmpty()) Text("编写参考", style = MaterialTheme.typography.titleSmall)
        plan.sources.forEach { source ->
            TextButton(onClick = { if (source.url.startsWith("https://")) uriHandler.openUri(source.url) }) {
                Text(source.title, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ExplainSection(title: String, lines: List<String>) {
    if (lines.isEmpty()) return
    Column(Modifier.padding(bottom = 14.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        lines.filter { it.isNotBlank() }.forEach { line ->
            Row(Modifier.padding(bottom = 4.dp)) {
                Text("·", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.size(6.dp))
                Text(
                    line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** 一天：点标题展开四餐 */
@Composable
private fun DayRow(
    day: MealPlanDay,
    scaled: MealPlanDay?,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val shown = scaled ?: day
    SoftCard(tone = CardTone.Blue, 
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "第 ${day.day} 天",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                "共 ${Format.kcal(scaled?.totals?.kcal ?: day.totals.kcal)} kcal",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(6.dp))
            // 箭头转 180°，不用「收起 ▲ / 展开 ▼」两个字符硬切
            val rot by animateFloatAsState(if (expanded) 180f else 0f, tween(220), label = "dayArrow")
            Icon(
                EaseIcons.ExpandMore,
                if (expanded) "收起" else "展开",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = rot }
            )
        }

        // 展开用 AnimatedVisibility(expandVertically)，**不是** animateContentSize ——
        // 后者只动容器尺寸、不动内容，文字会以全高瞬间出现再被裁掉
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(240)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
            label = "dayBody"
        ) {
            Column {
                Spacer(Modifier.height(8.dp))
                shown.meals.forEach { meal -> MealBlock(meal) }
            }
        }
    }
}

@Composable
private fun MealBlock(meal: MealPlanMeal) {
    Column(Modifier.padding(bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${MealType.label(meal.type)} · ${meal.name}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                "${Format.kcal(meal.kcal)} kcal",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(3.dp))
        meal.items.forEach { item ->
            Row(Modifier.fillMaxWidth()) {
                Text(
                    item.food,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${Format.grams(item.grams)}g",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("${meal.scene} · 约${meal.timeMinutes}分钟", style = MaterialTheme.typography.labelMedium)
        ExplainSection(if (meal.scene == "在家做") "具体做法" else "点餐与搭配方法",
            meal.steps.mapIndexed { index, text -> "${index + 1}. $text" })
        ExplainSection("替换建议", meal.swaps)
        if (meal.note.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                meal.note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}
