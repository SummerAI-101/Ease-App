package com.healthdiary.app.ui.plan

import com.healthdiary.app.ui.components.EaseToolbarButton

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import androidx.compose.runtime.rememberCoroutineScope

import kotlinx.coroutines.launch
import java.time.LocalDate


@Composable
fun WeightOverviewScreen(container: AppContainer, navController: NavController) {
    val vm: WeightDetailViewModel = viewModel { WeightDetailViewModel(container) }
    val s by vm.state.collectAsStateWithLifecycle()
    val records by remember(container) { container.repository.bodyDao.observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    LaunchedEffect(records, s) { vm.load() }

    var range by rememberSaveable { mutableStateOf(WeightTrendRange.WEEK) }
    var recordOpen by remember { mutableStateOf(false) }
    /** 左滑露出删除条的那一条。**一次只允许开一行** */
    var revealedId by remember { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    val c = MaterialTheme.colorScheme

    val today = LocalDate.now()
    val from = range.startDate(today)
    val through = today.toString()
    val points = remember(records, from, through) {
        records.filter { it.date in (from ?: "0000-01-01")..through }
            .distinctBy { it.date }
            .map { it.date to it.weightKg }
            .sortedBy { it.first }
    }
    val recent = records.take(20)

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "体重变化",
        onBack = { navController.popBackStack() },
        listState = listState,
        actions = { EaseToolbarButton(EaseIcons.Flag, "修改目标", { navController.navigate(Routes.TARGET_WEIGHT) }) }
    ) { topInset ->
        Column(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                // 行距从 16 收到 12：这一页本来就是「一个主角 + 一串辅助」，
                // 16dp 的行距把折线图和下面那张数据表推得太开，中间空出一大片
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // ---- 当前体重：这一页唯一的主角 ----
            item {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        s.latestRecord?.let { "最近记录 · " + DateUtils.display(it.date, it.timeHhmm) } ?: "还没有记录",
                        color = c.onSurfaceVariant, style = MaterialTheme.typography.labelSmall
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        if (s.currentWeight > 0f) {
                            RollingNumber(
                                s.currentWeight.toDouble(), s.latestRecord?.id, { Format.weight(it.toFloat()) },
                                style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp, fontWeight = FontWeight.SemiBold)
                            )
                        } else Text("—", fontSize = 36.sp)
                        Text(" kg", color = c.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    if (s.ready) {
                        Text(
                            if (s.lost >= 0) "较初始体重减少 " + Format.weight(s.lost) + " kg"
                            else "较初始体重增加 " + Format.weight(-s.lost) + " kg",
                            color = if (s.lost > 0) c.primary else c.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(10.dp))

                    WeightTrendRangePicker(range, { range = it }, from ?: points.firstOrNull()?.first,
                        if (from != null) through else points.lastOrNull()?.first)
                    Spacer(Modifier.height(6.dp))

                    WeightLineChart(
                        points,
                        // ⚠️ 限高：图表是**佐证**不是主角。原来它按内容撑，
                        // 长区间时会吃掉大半屏，把「最近记录」挤到很下面
                        Modifier.fillMaxWidth().heightIn(max = 180.dp),
                        lineColor = c.primary,
                        emptyText = "这个时间段还没有体重记录"
                    )
                }
            }

            // ---- 起点 / 当前 / 目标：紧跟图表，中间不再垫大段空白 ----
            item {
                Row(Modifier.fillMaxWidth()) {
                    listOf("起点" to s.initialWeight, "当前" to s.currentWeight, "目标" to s.targetWeight)
                        .forEachIndexed { index, (label, value) ->
                            Column(
                                Modifier.weight(1f).then(
                                    if (index == 2) Modifier.clickable { navController.navigate(Routes.TARGET_WEIGHT) } else Modifier
                                ),
                                horizontalAlignment = when (index) {
                                    2 -> Alignment.End
                                    1 -> Alignment.CenterHorizontally
                                    else -> Alignment.Start
                                }
                            ) {
                                Text(
                                    if (value > 0f) Format.weight(value) else "—",
                                    fontSize = 18.sp,
                                    fontWeight = if (index == 1) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (index == 1) c.primary else c.onSurface
                                )
                                Text(label + " kg", fontSize = 10.sp, color = c.onSurfaceVariant)
                            }
                        }
                }
            }

            // ---- 最近记录：紧凑列表，左滑删除 + 撤销 ----
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("最近记录", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TextButton({ navController.navigate(Routes.BODY) }) { Text("管理记录", fontSize = 12.sp) }
                }
                if (recent.isEmpty()) {
                    Text(
                        "还没有记录 · 下面「记录体重」记一笔就行",
                        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant
                    )
                }
            }
            items(recent, key = { it.id }) { record ->
                SwipeRevealRow(
                    revealed = revealedId == record.id,
                    onReveal = { revealedId = record.id },
                    onClose = { revealedId = null },
                    onDelete = {
                        revealedId = null
                        // ⚠️ 走仓库：删除要同时写同步墓碑，否则这条会从云端复活
                        scope.launch {
                            container.repository.deleteBody(record)
                            EaseToast.showSuccess("已删除 " + DateUtils.display(record.date, record.timeHhmm)) {
                                // 撤销 = 原样写回。uid 跟着实体走，墓碑会被覆盖掉
                                scope.launch { container.repository.restoreBody(record) }
                            }
                        }
                    }
                ) {
                    DesignRow(
                        EaseIcons.MonitorWeight,
                        DateUtils.display(record.date, record.timeHhmm),
                        value = Format.weight(record.weightKg) + " kg"
                    ) { navController.navigate(Routes.BODY) }
                }
            }
            item {
                DesignRow(EaseIcons.CalendarToday, "身体数据日历", "查看体重、体脂和腰围") { navController.navigate(Routes.BODY) }
            }
        }

            // ---- 底部按钮：固定在最下面，让开系统导航栏 ----
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp)) {
                EasePrimaryButton("记录体重", { recordOpen = true }, Modifier.fillMaxWidth())
            }
        }
    }
    if (recordOpen) QuickWeightSheet(container, DateUtils.today()) { recordOpen = false; vm.load() }
}
