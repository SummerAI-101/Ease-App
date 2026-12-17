package com.healthdiary.app.ui.home


import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.EaseCompactText as Text
import com.healthdiary.app.ui.theme.OpenWallpaperRegion
import com.healthdiary.app.util.AgendaEntry
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format

/** Only the presentation changes; the same live values and callbacks feed this layout. */
@Composable
internal fun OpenHomeDashboard(
    state: LazyListState, date: String, loading: Boolean, needsProfile: Boolean,
    intake: Float, target: Float, gap: Float, weight: Float, initialWeight: Float,
    targetWeight: Float, water: Int, waterGoal: Int, agenda: List<AgendaEntry>,
    onDate: (String) -> Unit, onSetup: () -> Unit,
    onFood: () -> Unit, onWater: () -> Unit, onExercise: () -> Unit, onWeight: () -> Unit,
    onWeightDetail: () -> Unit, onWaterDetail: () -> Unit, onCalorieDetail: () -> Unit,
    onAgenda: () -> Unit, onAgendaEntry: (AgendaEntry) -> Unit,
    onAgendaToggle: (AgendaEntry) -> Unit, onChat: () -> Unit,
    actionClearance: androidx.compose.ui.unit.Dp, footer: @Composable () -> Unit, careMessage: String? = null,
    showAgenda: Boolean = true, showWeightProgress: Boolean = true,
    weightRecords: List<com.healthdiary.app.data.entity.BodyRecordEntity> = emptyList()
) {
    HomeScrollLayout(state, date, onDate, onChat, horizontalPadding = 22.dp) { topInset, dateStrip ->
    LazyColumn(state = state, modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset,
            bottom = actionClearance + 22.dp + com.healthdiary.app.ui.components.LocalBottomGlassOverlap.current),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = HomeDateItemKey) { dateStrip() }
        if (!loading && careMessage != null) item(key = "xiaoyi-care") {
            Column(Modifier.fillMaxWidth().clickable(onClick = onChat).padding(12.dp)) {
                Text("小易来找你啦", style = MaterialTheme.typography.titleSmall)
                Text(careMessage, style = MaterialTheme.typography.bodyMedium)
                Text("和小易说说 →", color = MaterialTheme.colorScheme.primary)
            }
        }
        if (!loading) item(key = "open-energy") {
            OpenWallpaperRegion {
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    when {
                        needsProfile -> {
                            Text("先了解你 · 再一起记录", style = MaterialTheme.typography.titleMedium)
                            Text("完善身体资料后 就能看到适合你的每日能量目标",
                                modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
                            TextButton(onSetup) { Text("完善个人资料 ›") }
                        }
                        else -> {
                            Column(Modifier.fillMaxWidth().clickable(onClick = onCalorieDetail)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (date == DateUtils.today()) "今天还可摄入" else "当天还可摄入",
                                        modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                }
                                val remaining = target - intake
                                FlowValue(Format.kcal(kotlin.math.abs(remaining)), "kcal", 44)
                                Text(if (remaining >= 0f) "按当前记录与目标计算" else "已超过目标摄入",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val progress = if (target > 0f) (intake / target).coerceIn(0f, 1f) else 0f
                                val shown = com.healthdiary.app.ui.components.rememberIntroFloatState(progress, date)
                                Box(Modifier.padding(vertical = 16.dp).fillMaxWidth().height(3.dp)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = .2f), CircleShape)) {
                                    // A zero intake must draw no filled segment.
                                    if (shown.value > 0f) Box(Modifier.fillMaxWidth(shown.value.coerceIn(0f, 1f)).fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.onSurface, CircleShape))
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OpenStat("已摄入", Format.kcal(intake), Modifier.weight(1f))
                                    OpenStat("目标摄入", Format.kcal(target), Modifier.weight(1f))
                                    OpenStat("实际缺口", Format.kcal(gap), Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!loading) item(key = "open-metrics") {
            Row(Modifier.fillMaxWidth()) {
                OpenWallpaperRegion(Modifier.weight(1f)) {
                    Column(Modifier.fillMaxWidth().clickable(onClick = onWeightDetail).padding(vertical = 10.dp)) {
                        Text("当前体重", style = MaterialTheme.typography.labelMedium)
                        FlowValue(if (weight > 0) Format.weight(weight) else "—", "kg", 28)
                        Text("查看体重变化", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(24.dp))
                OpenWallpaperRegion(Modifier.weight(1f)) {
                    Column(Modifier.fillMaxWidth().clickable(onClick = onWaterDetail).padding(vertical = 10.dp)) {
                        Text(if (date == DateUtils.today()) "今日饮水" else "当日饮水", style = MaterialTheme.typography.labelMedium)
                        FlowValue(water.toString(), "ml", 28)
                        Box(Modifier.fillMaxWidth().height(20.dp),contentAlignment=Alignment.Center) {
                            HomeMetricProgress(if (date == DateUtils.today()) "今日饮水" else "当日饮水",
                                if (waterGoal > 0) water.toFloat()/waterGoal else null)
                        }
                        Text("目标 $waterGoal ml", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (showWeightProgress && !loading && weight > 0f && initialWeight > 0 && targetWeight > 0) item(key = "open-weight-progress") {
            OpenWallpaperRegion { WeightProgressCard(initialWeight, weight, targetWeight, onClickCurrent = onWeightDetail, weightRecords = weightRecords) }
        }
        if (!loading) item(key = "open-footer") { footer() }
        if (showAgenda && !loading) homeAgenda(date, agenda, onAgenda, onAgendaEntry, onAgendaToggle)

    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowValue(value: String, unit: String, size: Int) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(top = 5.dp, bottom = 4.dp)) {
        Text(value, fontSize = size.sp, fontWeight = FontWeight.Medium)
        Text(unit, style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.Bottom).padding(bottom = 5.dp))
    }
}

@Composable
private fun OpenStat(label: String, value: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 19.sp, fontWeight = FontWeight.Medium)
    }
}
