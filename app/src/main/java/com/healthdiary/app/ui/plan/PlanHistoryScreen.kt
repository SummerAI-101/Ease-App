@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.plan

import com.healthdiary.app.ui.components.EaseActivityDots
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.SheetHeader
import androidx.compose.material3.TextButton
import com.healthdiary.app.ui.navigation.navigateToRecordPage
import com.healthdiary.app.ui.navigation.Routes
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.AppChip
import com.healthdiary.app.ui.components.ChipStyle
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.WeightLineChart
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.theme.AccentOk
import com.healthdiary.app.ui.theme.AccentTarget
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.ui.components.CardTone

/**
 * 近 7 天执行。
 *
 * 这一页原来是一张「1596 kcal / 2769 kcal / 运动达标 7 天」的汇总卡 + 7 张逐日大卡，
 * 像一张数据报表——信息都在，但用户读不出「我这一周到底执行得怎么样」。
 * 现在按「先结论、后趋势、最后明细」重排：
 *
 * 1. 顶部总结卡：三个 `X / 7 天`（饮食执行 / 运动达标 / 记录完整）
 * 2. AI 本周小结：一句话，数据不足时如实说明
 * 3. 数据趋势：体重 / 摄入 / 运动 / 蛋白质 四档切换的折线图
 * 4. 本周概览：五个真实计算出来的数字
 * 5. 每日记录：紧凑列表（一天一行），点开才看详情
 */
@Composable
fun PlanHistoryScreen(container: AppContainer, navController: NavController) {
    val vm: PlanHistoryViewModel = viewModel { PlanHistoryViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val enter = rememberEnterProgressState(identity = Unit)
    val today = DateUtils.today()
    var summaryOpen by remember { mutableStateOf(false) }
    var overviewOpen by remember { mutableStateOf(false) }

    // 不需要在这里再调一次 vm.load()：ViewMoidel 作用域绑在导航条目上，
    // 每次进这一页都是新 VM、`init` 已经加载过一次。再调一次会并发跑两遍，
    // 而 AI 缓存是「先查后写」的，两遍都会看不见缓存 → 白发一次请求

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "近 7 天",
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        when {
            state.loading -> Unit

            state.days.isEmpty() -> Box(Modifier.fillMaxSize().padding(top = topInset), contentAlignment = Alignment.Center) {
                Text(
                    state.error ?: "档案填完后才有执行数据",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 24.dp + navBottom),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    DesignSection("这7天留下了什么")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        RateStat("有饮食记录", state.dietDays, state.days.size)
                        RateStat("有专项运动", state.days.count { it.exerciseCount > 0 }, state.days.size)
                        RateStat("有饮水记录", state.waterDays, state.days.size)
                    }
                }
                item { TrendCard(state, Modifier.enterStagger(enter, index = 1, riseDp = 8.dp)) }
                item {
                    DesignSection("每日执行")
                    state.days.asReversed().forEach { day ->
                        DesignRow(EaseIcons.CalendarToday, DateUtils.display(day.date),
                            "摄入 " + (if (day.intake > 0f) Format.kcal(day.intake) + " kcal" else "未记录") + " · 专项运动 " + Format.kcal(day.workoutKcal) + " kcal") {
                            com.healthdiary.app.ui.diet.DietNavigation.pendingDate.value = day.date
                            navController.navigateToRecordPage(Routes.DIET)
                        }
                    }
                    DesignRow(EaseIcons.AutoAwesome, "本周小结", if (state.aiBusy) "分析中" else "根据本周真实记录生成") { summaryOpen = true }
                    DesignRow(EaseIcons.BarChart, "本周数据", "摄入、蛋白质、运动与体重变化") { overviewOpen = true }
                }

                item {
                    Text(
                        "只统计「实际记录」的摄入与运动；当天规划的那份清单不会留存，所以这里看不到历史菜单。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.enterStagger(enter, index = 5, riseDp = 8.dp)
                    )
                }
            }
        }
    }
    if (summaryOpen) AppBottomSheet({ summaryOpen = false }, scrollable = true) {
        SheetHeader("本周小结", { summaryOpen = false })
        AiSummaryCard(state.aiSummary, state.aiBusy, state.hasAnyData, Modifier.padding(20.dp))
    }
    if (overviewOpen) AppBottomSheet({ overviewOpen = false }, scrollable = true) {
        SheetHeader("本周数据", { overviewOpen = false })
        Column(Modifier.padding(horizontal = 20.dp)) {
            OverviewRow("平均每日摄入", if (state.avgIntake > 0f) Format.kcal(state.avgIntake) + " kcal" else "—")
            OverviewRow("平均蛋白质", if (state.avgProtein > 0f) Format.grams(state.avgProtein) + " g" else "—")
            OverviewRow("运动总时长", Format.hm(state.exerciseMinutes))
            OverviewRow("专项运动次数", state.exerciseCount.toString() + " 次")
            OverviewRow("体重变化", state.weightChange?.let { Format.weight(it) + " kg" } ?: "—")
        }
    }

}

/** 总结卡里的一格「X / 7 天」 */
@Composable
private fun RateStat(label: String, hit: Int, total: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "$hit",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                // 过半就算「做得不错」，给个绿；不达标不给红——这一页不该出现负面色
                color = if (total > 0 && hit * 2 >= total) AccentOk
                else MaterialTheme.colorScheme.onSurface
            )
            Text(
                " / $total 天",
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

/**
 * 🤖 AI 本周小结。
 *
 * [text] 为 null 且 [hasData] 为 false 时说明记录太少，直接给「继续记录」的话术——
 * 让模型对着 0 天数据写总结，它只会编。
 */
@Composable
private fun AiSummaryCard(
    text: String?,
    busy: Boolean,
    hasData: Boolean,
    modifier: Modifier = Modifier
) {
    SoftCard(modifier = modifier, tone = CardTone.Blue) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                EaseIcons.AutoAwesome,
                null,
                tint = AccentTarget,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text("AI 本周小结", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (busy) {
                EaseActivityDots(modifier = Modifier.size(14.dp),
                    color = AccentTarget)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text ?: if (hasData) "正在生成…" else "目前记录不足，还需要继续记录几天后才能生成更完整的趋势分析。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (hasData && text != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                "AI 生成 · 仅供参考",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

/** 可切换的四个趋势指标 */
private enum class Trend(val label: String) {
    WEIGHT("体重"), INTAKE("摄入"), EXERCISE("运动"), PROTEIN("蛋白质")
}

/**
 * 📈 数据趋势。
 *
 * 纵轴由 [WeightLineChart] 按实际数据算（含上下 10% 余量），**没有任何写死的范围**；
 * 四个指标的折线各用各的语义色，一眼能分清现在切到了哪个。
 */
@Composable
private fun TrendCard(state: PlanHistoryUiState, modifier: Modifier = Modifier) {
    var trend by remember { mutableStateOf(Trend.WEIGHT) }

    // ⚠️ 摄入/运动/蛋白质**要滤掉 0 的那几天**：这里的 0 是「那天没记录」，
    // 不是「那天没吃」。画成折线就是一根掉到底的线，看着像「那天没吃东西」——
    // 这是「缺失」被当成「零」的经典误导。体重那边本来就是 null 过滤，同理。
    val points: List<Pair<String, Float>> = when (trend) {
        Trend.WEIGHT -> state.days.filter { it.weightKg != null }
            .map { it.date to it.weightKg!! }
        Trend.INTAKE -> state.days.filter { it.intake > 0f }.map { it.date to it.intake }
        Trend.EXERCISE -> state.days.filter { it.exerciseKcal > 0f }.map { it.date to it.exerciseKcal }
        Trend.PROTEIN -> state.days.filter { it.intake > 0f }.map { it.date to it.proteinG }
    }

    SoftCard(tone = CardTone.Blue, modifier = modifier) {
        DesignSection("数据趋势")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Trend.values().forEach { t ->
                AppChip(
                    label = t.label,
                    selected = trend == t,
                    onClick = { trend = t },
                    style = ChipStyle.Soft
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        WeightLineChart(
            points = points,
            // 横轴标满 7 天：这一页本来就是「看趋势」，只标首尾等于把中间的节奏藏起来
            xTickCount = 7,
            valueFormatter = when (trend) {
                Trend.WEIGHT -> { v -> Format.weight(v) }
                Trend.PROTEIN -> { v -> Format.grams(v) }
                else -> { v -> Format.kcal(v) }
            },
            emptyText = when (trend) {
                Trend.WEIGHT -> "这 7 天还没有体重记录"
                Trend.EXERCISE -> "这 7 天还没有运动记录"
                else -> "这 7 天还没有饮食记录"
            },
            singleText = { v ->
                when (trend) {
                    Trend.WEIGHT -> "当前体重 ${Format.weight(v)} kg"
                    Trend.PROTEIN -> "当日蛋白 ${Format.grams(v)} g"
                    Trend.EXERCISE -> "当日运动 ${Format.kcal(v)} kcal"
                    Trend.INTAKE -> "当日摄入 ${Format.kcal(v)} kcal"
                }
            }
        )
    }
}

@Composable
private fun OverviewRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(value, style = MaterialTheme.typography.titleSmall, color = valueColor)
    }
}

/**
 * 每日记录的一行：**一天一行**，不再是原来那样一天一张大卡。
 *
 * 点一行才展开当天的摄入进度/蛋白/运动/体重的完整明细——
 * 7 天全展开会把这一页撑成三屏，而用户多数时候只是扫一眼哪天断了。
 */
@Composable
private fun DayRow(
    day: PlanHistoryDay,
    target: Float,
    proteinTarget: Float,
    exerciseTarget: Float,
    isToday: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    val over = target > 0f && day.intake > target * 1.1f
    val intakeColor = when {
        day.intake <= 0f -> MaterialTheme.colorScheme.onSurfaceVariant
        over -> MaterialTheme.colorScheme.error
        target > 0f && day.intake >= target * 0.9f -> AccentOk
        else -> MaterialTheme.colorScheme.primary
    }
    // ✓ 表示「那天有真正的锻炼」，不是「有热量」——步数记录不该让这一格亮起来
    val exerciseDone = day.exerciseCount > 0

    Column(
        Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(vertical = 9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                DateUtils.display(day.date) + " " + DateUtils.weekdayShort(day.date),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isToday) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                if (day.intake > 0f) "${Format.kcal(day.intake)} kcal" else "— kcal",
                style = MaterialTheme.typography.titleSmall,
                color = intakeColor
            )
            Spacer(Modifier.width(10.dp))
            // 运动达标用 ✓，没动就是一条短横线；不用红叉，这一页不该出现负面色
            if (exerciseDone) {
                Icon(
                    EaseIcons.Check,
                    "已运动",
                    tint = AccentOk,
                    modifier = Modifier.size(15.dp)
                )
            } else {
                Text(
                    "—",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            Spacer(Modifier.width(8.dp))
            day.weightKg?.let {
                Text(
                    "${Format.weight(it)} kg",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(6.dp))
            }
            Icon(
                EaseIcons.KeyboardArrowRight,
                if (expanded) "收起" else "展开",
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { rotationZ = if (expanded) 90f else 0f }
            )
        }

        if (expanded) {
            Spacer(Modifier.height(8.dp))
            Column(Modifier.padding(start = 12.dp)) {
                if (target > 0f) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        if (day.intakePct > 0f) {
                            Box(
                                Modifier
                                    .fillMaxWidth(day.intakePct.coerceAtMost(1f))
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(intakeColor)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    "目标摄入 ${Format.kcal(target)} kcal ｜ 蛋白 ${Format.grams(day.proteinG)}g" +
                        if (proteinTarget > 0f) " / ${Format.grams(proteinTarget)}g" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    when {
                        day.exerciseCount > 0 ->
                            "运动 ${day.exerciseCount} 次 · ${Format.kcal(day.workoutKcal)} kcal · " +
                                Format.hm(day.exerciseMinutes) +
                                if (exerciseTarget > 0f) "（目标 ${Format.kcal(exerciseTarget)} kcal）" else ""
                        // 有热量但没锻炼 = 那天只有步数记录。如实说清楚，
                        // 不然用户会以为「我明明走了 9000 步，怎么算没运动」
                        day.exerciseKcal > 0f -> "没有锻炼记录（当天只有步数，已计入热量消耗）"
                        else -> "当天没有运动记录"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
