package com.healthdiary.app.ui.study

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.navigation.Routes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.StudyPlanEntity
import com.healthdiary.app.data.entity.StudyRecordEntity
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.EaseSegmentedTabs
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.StudyCategory
import com.healthdiary.app.util.StudyStats
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** 统计页的全部数字。**每一项都由记录现算**，没有存下来的汇总值 */
data class StudyStatsState(
    val loading: Boolean = true,
    val totals: StudyStats.Totals = StudyStats.Totals(0, 0, 0, 0),
    val streak: Int = 0,
    /** 今日达标 / 今日该做的项数。分母为 0 时这一格显示 0/0 */
    val todayDone: Int = 0,
    val todayTotal: Int = 0,
    /** 近 7 天逐日时长（缺的日子补 0） */
    val week: List<Pair<String, Int>> = emptyList(),
    val plans: List<StudyPlanEntity> = emptyList(),
    val records: List<StudyRecordEntity> = emptyList()
)

class StudyStatsViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.study
    private val today = DateUtils.today()

    val state: StateFlow<StudyStatsState> = combine(
        repo.allRecords(),
        repo.plans,
        // 连续天数只看一年多，不必扫全表
        repo.recordsByRange(DateUtils.addDays(today, -400), today)
    ) { all, plans, streakWindow ->
        val todayRecords = all.filter { it.date == today }
        val todayProgress = StudyStats.todayProgress(plans, todayRecords, today)
        StudyStatsState(
            loading = false,
            totals = StudyStats.totals(all, today),
            streak = StudyStats.streakDays(streakWindow, today),
            todayDone = todayProgress.count { it.done },
            todayTotal = todayProgress.size,
            week = StudyStats.dailySeries(all, DateUtils.addDays(today, -6), 7),
            plans = plans,
            records = all
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudyStatsState())
}

/**
 * 知行统计页：**统计 / 日历两个视图共用一个页面**。
 *
 * 首页被移走的东西全部落在这里（近 7 天图、底部小字、以及原来那三个数字）。
 * 原来的「学习统计」页（累计学习 / 分类分布 / 各计划累计）被这一页**替换**掉了。
 */
@Composable
fun StudyStatsScreen(container: AppContainer, navController: NavController) {
    val vm: StudyStatsViewModel = viewModel { StudyStatsViewModel(container) }
    val s by vm.state.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }

    StudyPageScaffold {
        StudyTopBar(
            title = stringResource(R.string.study_stats_title),
            onBack = { navController.popBackStack() }
        )
        Spacer(Modifier.height(10.dp))
        EaseSegmentedTabs(
            labels = listOf(
                stringResource(R.string.study_tab_stats),
                stringResource(R.string.study_tab_calendar)
            ),
            selectedIndex = tab,
            onSelect = { tab = it },
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(Modifier.height(12.dp))

        when (tab) {
            0 -> StatsTab(s) { category ->
                navController.navigate(Routes.studyRecords(category = category))
            }
            else -> CalendarTab(s, container)
        }
    }
}

// ---------------------------------------------------------------------------
// 统计
// ---------------------------------------------------------------------------

@Composable
private fun StatsTab(s: StudyStatsState, onRecords: (String) -> Unit) {
    val p = studyPalette()
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 28.dp)) {
        item {
            Text("本周专注", fontSize = 11.sp, color = p.textTertiary)
            Row(verticalAlignment = Alignment.Bottom) {
                RollingNumber(s.totals.week.toDouble(), identity = "study-week", formatter = { it.toInt().toString() }, style = MaterialTheme.typography.headlineLarge, color = p.accent)
                Text(" 分钟", fontSize = 11.sp, modifier = Modifier.padding(bottom = 5.dp))
            }
            Text("连续学习 " + s.streak + " 天 · 今日完成 " + s.todayDone + "/" + s.todayTotal + " 项", fontSize = 10.sp, color = p.textTertiary, modifier = Modifier.padding(top = 10.dp))
        }
        item { DesignSection("近7天") }
        item { if (s.week.all { it.second == 0 }) Text(stringResource(R.string.study_chart_empty), fontSize = 12.sp, color = p.textTertiary) else StudyWeekChart(s.week, DateUtils.today()) }
        item { DesignSection("学习分类") }
        val start = DateUtils.addDays(DateUtils.today(), -6)
        val grouped = s.records.filter { it.date >= start && it.date <= DateUtils.today() }.groupBy { it.category.ifBlank { StudyCategory.UNCATEGORIZED } }.toSortedMap()
        if (grouped.isEmpty()) item { Text("记下一段学习后 · 这里会展示分类积累", fontSize = 11.sp, color = p.textTertiary) }
        // 点一行 = 钻取到该分类的记录（不再是「点谁都进全部记录」那个假入口）
        grouped.forEach { (category, records) -> item(key = "category:" + category) { DesignRow(EaseIcons.MenuBook, category, records.sumOf { it.minutes }.toString() + " 分钟 · " + records.size + " 次") { onRecords(category) } } }
        item { StudyLocalOnlyFooter() }
    }
}

@Composable
private fun StudyStatCell(label: String, value: String, modifier: Modifier = Modifier) {
    val p = studyPalette()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = p.textPrimary,
            maxLines = 1
        )
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 12.sp, color = p.textTertiary, maxLines = 1)
    }
}

/** 三个数之间的竖细线。比行间分隔线更淡，只做视觉分隔 */
@Composable
private fun StudyStatDivider() {
    val p = studyPalette()
    Box(Modifier.width(0.5.dp).height(28.dp).background(p.divider))
}

/**
 * 近 7 天柱状图：**不引图表库**，就是一排等宽矩形。
 *
 * - 标签是**星期**（不是日期），今天那一列整体走 accent 色；
 * - 高度按这一周的最大值归一，**最大值为 0 时全部按 0 画**（不除零、不编数据）；
 * - 没有记录的那天只留一条 2dp 细线，读起来是「这天没学」而不是「学了很少」；
 * - 只有**今天**在柱子上方显示数值。
 */
@Composable
private fun StudyWeekChart(series: List<Pair<String, Int>>, today: String) {
    val p = studyPalette()
    val max = series.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    val enter = com.healthdiary.app.ui.components.rememberEnterProgressState(series)

    Row(
        Modifier.fillMaxWidth().height(132.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        series.forEach { (date, minutes) ->
            val isToday = date == today
            Column(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                if (isToday) {
                    Text(
                        "$minutes",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = p.accent,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(if (minutes == 0) 2.dp else (10f + 64f * minutes / max * enter.value).dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(
                            when {
                                minutes == 0 -> p.track
                                isToday -> p.accent
                                else -> p.accent.copy(alpha = 0.28f)
                            }
                        )
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    // 星期几。走 DateUtils 的本地化名称，不写死七个常量
                    DateUtils.weekdayName(DateUtils.dayOfWeek(date)).take(1),
                    fontSize = 11.sp,
                    fontWeight = if (isToday) FontWeight.Medium else FontWeight.Normal,
                    color = if (isToday) p.accent else p.textTertiary,
                    maxLines = 1
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 日历
// ---------------------------------------------------------------------------

/**
 * 学习日历。
 *
 * 自绘一个 7 列网格（不引第三方日历）：只需要「按月切换 + 每天一个深浅标记 + 点开看明细」，
 * 这三件事一百行就够，而现成的日历组件要适配它的 API 和主题反而更贵。
 *
 * 日期一律走 `DateUtils`（`yyyy-MM-dd`、本机时区），所以不会出现「记录落到隔壁那天」。
 */
@Composable
private fun CalendarTab(s: StudyStatsState, container: AppContainer) {
    val recordVm: StudyRecordViewModel = viewModel { StudyRecordViewModel(container) }
    val categories by recordVm.categories.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<StudyRecordEntity?>(null) }
    var month by remember { mutableStateOf(DateUtils.today().substring(0, 7) + "-01") }
    var picked by remember { mutableStateOf(DateUtils.today()) }

    val monthDates = remember(s.records, month) {
        val days = DateUtils.daysInMonth(month)
        (0 until days).map { DateUtils.addDays(month, it) }
    }
    val byDate = remember(s.records) { StudyStats.minutesByDate(s.records) }
    // 顺序按库里的原样（`allRecords` 已经按日期 + id 排过），不再自己排一遍
    val pickedRecords = s.records.filter { it.date == picked }

    val sep = stringResource(R.string.study_list_sep)

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            com.healthdiary.app.ui.components.MonthCalendarFrame(
                monthAnchor = month,
                onMonthChange = { month = it },
                latestMonth = DateUtils.startOfMonth(DateUtils.today()),
                onJumpToday = { picked = DateUtils.today() }
            ) { activeMonth ->
                val activeDays = DateUtils.daysInMonth(activeMonth)
                val activeDates = (0 until activeDays).map { DateUtils.addDays(activeMonth, it) }
                val lead = DateUtils.dayOfWeek(activeDates.first()) - 1
                val cells = List(lead) { null } + activeDates
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    cells.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            week.forEach { d ->
                                DayCell(
                                    date = d,
                                    minutes = d?.let { byDate[it] ?: 0 } ?: 0,
                                    max = byDate.values.maxOrNull() ?: 0,
                                    selected = d == picked,
                                    onPick = { if (d != null) picked = d },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        item {
            Column {
                Text(
                    DateUtils.fullDate(picked) +
                        if (picked == DateUtils.today()) {
                            stringResource(R.string.study_calendar_today_suffix)
                        } else "",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = studyPalette().textPrimary
                )
                Spacer(Modifier.height(6.dp))
                if (pickedRecords.isEmpty()) {
                    Text(
                        stringResource(R.string.study_calendar_empty),
                        fontSize = 12.sp,
                        color = studyPalette().textTertiary
                    )
                } else {
                    val cats = pickedRecords
                        .map { it.category.ifBlank { stringResource(R.string.study_uncategorized) } }
                        .distinct()
                    Text(
                        stringResource(
                            R.string.study_calendar_summary,
                            studyMinutes(pickedRecords.sumOf { it.minutes }),
                            pickedRecords.size,
                            cats.joinToString(sep)
                        ),
                        fontSize = 12.sp,
                        color = studyPalette().textSecondary
                    )
                }
            }
        }

        if (pickedRecords.isNotEmpty()) {
            item {
                StudyListCard {
                    pickedRecords.forEachIndexed { index, r ->
                        if (index > 0) StudyRowDivider()
                        // 日期已经在上面那张卡的标题里了，行里不再重复
                        DesignRow(EaseIcons.MenuBook, r.content, r.category, r.minutes.toString() + " 分钟") { editing = r }
                    }
                }
            }
        }

        item { StudyLocalOnlyFooter() }
    }
    editing?.let { record -> StudyRecordSheet(initial = record, plans = s.plans, categories = categories,
        onSave = recordVm::save, onDelete = recordVm::delete, onDismiss = { editing = null }) }

}

/** 日历里的一格：当天有记录就按活跃度给一层深浅（低饱和，不做成热力图） */
@Composable
private fun DayCell(
    date: String?,
    minutes: Int,
    max: Int,
    selected: Boolean,
    onPick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = studyPalette()
    val today = DateUtils.today()
    Box(
        modifier
            .height(40.dp)
            .padding(2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    date == null -> Color.Transparent
                    selected -> p.accent.copy(alpha = 0.14f)
                    minutes > 0 -> p.accent.copy(
                        alpha = 0.10f + 0.22f * (minutes.toFloat() / max.coerceAtLeast(1))
                    )
                    else -> Color.Transparent
                }
            )
            .clickable(enabled = date != null, onClick = onPick),
        contentAlignment = Alignment.Center
    ) {
        if (date != null) {
            Text(
                (date.takeLast(2).toIntOrNull() ?: 0).toString(),
                fontSize = 13.sp,
                color = when {
                    date == today -> p.accent
                    minutes > 0 -> p.textPrimary
                    else -> p.textTertiary
                },
                fontWeight = if (date == today) FontWeight.Medium else FontWeight.Normal
            )
        }
    }
}
