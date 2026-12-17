package com.healthdiary.app.ui.stool

import androidx.compose.ui.res.stringResource
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.StoolRecordEntity
import com.healthdiary.app.data.entity.stoolColorOf
import com.healthdiary.app.data.entity.stoolShapeHint
import com.healthdiary.app.data.entity.stoolShapeOf
import com.healthdiary.app.ui.components.IconBadge
import com.healthdiary.app.ui.components.MonthCalendar
import com.healthdiary.app.ui.components.PageBottomTabs
import com.healthdiary.app.ui.components.PageTab
import com.healthdiary.app.ui.components.RecordTimeText
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.RecordSwipeRow
import com.healthdiary.app.ui.components.RecordSwipeState
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.icons.TabIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.AccentOk
import com.healthdiary.app.ui.theme.StoolBrown
import com.healthdiary.app.util.DateUtils

/**
 * 便便模块：**记录（日历）/ 方案** 两页，底部页内切换器。
 *
 * 主页是月历而不是「今天」页：这类记录一天可能只有一次、甚至几天一次，
 * 用日期切换条一天天翻很容易连着几天都是空的，月历一眼就能看出「哪几天有」。
 */
@Composable
fun StoolCalendarScreen(container: AppContainer, navController: NavController) {
    val vm: StoolCalendarViewModel = viewModel { StoolCalendarViewModel(container) }
    val monthAnchor by vm.monthAnchor.collectAsStateWithLifecycle()
    val dayCounts by vm.dayCounts.collectAsStateWithLifecycle()
    val selectedDate by vm.selectedDate.collectAsStateWithLifecycle()
    val selectedRecords by vm.selectedRecords.collectAsStateWithLifecycle()
    val gutAnalysis by vm.gutAnalysis.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) }

    // identity 同时含 tab 与 monthAnchor：切页或换月都重播入场，
    // 而记一条记录（数据变、两个键都不变）不会把整页重放一遍
    val enter = rememberEnterProgressState(identity = tab to monthAnchor)

    com.healthdiary.app.ui.components.SubPageGlassNestedScroll(
        title = stringResource(R.string.tool_stool),
        onBack = { navController.popBackStack() },
        resetKey = tab
    ) { topInset ->
        Column(Modifier.fillMaxSize().padding(top = topInset)) {
            com.healthdiary.app.ui.components.DesignSegments(listOf("记录", "方案"), tab, { tab = it }, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))

            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> StoolRecordTab(
                        monthAnchor = monthAnchor,
                        onMonthChange = vm::setMonth,
                        selectedDate = selectedDate,
                        onSelectDate = vm::toggleDate,
                        dayCounts = dayCounts,
                        records = selectedRecords,
                        onDelete = vm::delete,
                        onAddClick = {
                            navController.navigate(Routes.stoolAdd(selectedDate ?: DateUtils.today()))
                        },
                        enter = enter
                    )
                    else -> StoolPlanTab(
                        analysis = gutAnalysis,
                        onOpenAssessment = { navController.navigate(Routes.STOOL_GUT) },
                        enter = enter
                    )
                }
            }
        }
    }
}

@Composable
private fun StoolRecordTab(
    monthAnchor: String,
    onMonthChange: (String) -> Unit,
    selectedDate: String?,
    onSelectDate: (String) -> Unit,
    dayCounts: Map<String, Int>,
    records: List<StoolRecordEntity>,
    onDelete: (StoolRecordEntity) -> Unit,
    onAddClick: () -> Unit,
    enter: androidx.compose.runtime.State<Float>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
        // ⚠️ 日历、展开详情、按钮全部放在**同一个 item** 里：
        // 拆成三个 item 的话，LazyColumn 的 spacedBy 会在展开区上下各留一份固定间距，
        // 高度过渡看起来就是「先空一块再跳一下」
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Column(Modifier.fillMaxWidth().enterStagger(enter, index = 0, riseDp = 8.dp)) {
                    MonthCalendar(
                        monthAnchor = monthAnchor,
                        onMonthChange = onMonthChange,
                        selectedDate = selectedDate,
                        onSelectDate = onSelectDate,
                        hasRecord = { dayCounts.containsKey(it) },
                        accent = StoolBrown,
                        enter = enter
                    )
                }

                AnimatedVisibility(
                    visible = selectedDate != null,
                    // 高度过渡用 AnimatedVisibility 而不是 animateContentSize：
                    // 后者只动容器不动内容，文字会先按全高出现再被裁掉
                    enter = expandVertically(tween(200)) + fadeIn(tween(160)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
                ) {
                    Column {
                        Spacer(Modifier.height(14.dp))
                        Column(Modifier.fillMaxWidth()) {
                            SectionTitle(
                                title = selectedDate?.let { DateUtils.display(it) } ?: "",
                                trailing = "${records.size} 次"
                            )
                            Spacer(Modifier.height(8.dp))
                            if (records.isEmpty()) {
                                Text(
                                    "这天没有记录",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            } else {
                                val swipe = remember { RecordSwipeState() }
                                records.forEach { record ->
                                    androidx.compose.runtime.key(record.id) {
                                        RecordSwipeRow(record.id.toString(), swipe, { onDelete(record) }) {
                                            StoolRow(record)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onAddClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .enterStagger(enter, index = 1, riseDp = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StoolBrown,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        if (selectedDate != null) "记录 ${DateUtils.display(selectedDate)} 的便便"
                        else "记录便便"
                    )
                }
            }
        }
    }
}

@Composable
private fun StoolRow(record: StoolRecordEntity) {
    val color = stoolColorOf(record.colorCode)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(
            icon = StoolShapeIcons.of(record.shapeCode),
            accent = StoolBrown,
            size = 34.dp,
            corner = 10.dp,
            iconSize = 20.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "${stoolShapeOf(record.shapeCode)?.label ?: "—"} · 颜色 ${color?.label ?: "—"}",
                style = MaterialTheme.typography.bodyLarge
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                color?.let {
                    Box(
                        Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(it.color))
                    )
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    "便于 ${record.timeHhmm}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RecordTimeText(record.createdAt)
            }
            stoolShapeHint(record.shapeCode)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )
            }
        }
    }
}

/** 「方案」页：根据排便记录自动反映肠道健康测评（无记录则显示“无”） */
@Composable
private fun StoolPlanTab(
    analysis: GutHealthAnalysis?,
    onOpenAssessment: () -> Unit,
    enter: androidx.compose.runtime.State<Float>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SoftCard(
                onClick = onOpenAssessment,
                modifier = Modifier.enterStagger(enter, index = 0, riseDp = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(icon = TabIcons.LeafFilled, accent = AccentOk, size = 40.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("肠道健康测评", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (analysis == null) "记录排便后自动分析 · 暂无数据"
                            else "${analysis.levelLabel} · ${analysis.score} 分（${analysis.windowLabel} ${analysis.totalCount} 次）",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(
                                if (analysis == null) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                else AccentOk.copy(alpha = 0.14f)
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            if (analysis == null) "待记录" else "看报告",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (analysis == null) MaterialTheme.colorScheme.onSurfaceVariant else AccentOk,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        EaseIcons.KeyboardArrowRight,
                        null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
