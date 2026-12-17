package com.healthdiary.app.ui.profile

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.rememberChartValues
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.DailyEnergy
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private enum class HealthTrend(val title: String, val unit: String, val bars: Boolean, val decimals: Int = 0) {
    WEIGHT("体重", "kg", false, 1),
    INTAKE("热量摄入", "kcal", true),
    ACTIVITY("活动消耗", "kcal", true),
    STEPS("步数", "步", true),
    WATER("饮水", "ml", true)
}

private data class TrendPoint(val day: String, val value: Float)
private data class TrendSeries(val points: List<TrendPoint>?, val goal: Float? = null)
private const val HistoryStart = "0001-01-01"
private const val RecentDays = 7L
private const val DefaultFullDays = 21f
private const val MinZoomDays = 5f

@Composable
internal fun HealthTrendsScreen(container: AppContainer, navController: NavController) {
    val repo = container.repository
    val today = DateUtils.today()
    val profile by remember(repo) { repo.profileDao.observe() }.collectAsStateWithLifecycle(initialValue = null)
    val weights by remember(repo, today) {
        repo.bodyDao.observeAll().map { records ->
            records.asSequence().filter { it.date <= today && it.weightKg.isFinite() && it.weightKg > 0f }
                .distinctBy { it.date }.map { TrendPoint(it.date, it.weightKg) }.toList().asReversed()
        }.flowOn(Dispatchers.Default)
    }.collectAsStateWithLifecycle(initialValue = null)
    val foods by remember(repo, today) {
        repo.foodRecordDao.observeDailyIntake(HistoryStart, today)
            .map { totals -> totals.mapNotNull { row -> row.kcal.toFloat().takeIf(Float::isFinite)?.let { TrendPoint(row.date, it) } } }
    }.collectAsStateWithLifecycle(initialValue = null)
    val movement by remember(repo, today) {
        repo.exerciseDao.observeByRange(HistoryStart, today).map { records ->
            records.groupBy { it.date }.map { (date, day) -> DailyEnergy.fromRecords(date, 0f, 1, 0, 0f, day) }
        }.flowOn(Dispatchers.Default)
    }.collectAsStateWithLifecycle(initialValue = null)
    val water by remember(repo, today) {
        repo.waterDao.observeTotalsByRange(HistoryStart, today)
            .map { totals -> totals.map { TrendPoint(it.date, it.total.toFloat()) } }
    }.collectAsStateWithLifecycle(initialValue = null)
    val energy by remember(container, today) { container.energy.observe(today) }.collectAsStateWithLifecycle(initialValue = null)
    val waterGoal by container.settingsStore.waterGoalMl.collectAsStateWithLifecycle(initialValue = 0)
    val activityGoals by container.settingsStore.activityGoals.collectAsStateWithLifecycle(initialValue = emptyList())

    val activityPoints = remember(movement) {
        movement?.mapNotNull { entry ->
            val measured = if (entry.dailyFromRecord) entry.dailyActivityKcal else entry.workoutKcal
            measured.takeIf { it.isFinite() && it > 0f }?.let { TrendPoint(entry.date, it) }
        }
    }
    val stepPoints = remember(movement) {
        movement?.mapNotNull { entry -> entry.steps.takeIf { it > 0 }?.let { TrendPoint(entry.date, it.toFloat()) } }
    }
    val series = mapOf(
        HealthTrend.WEIGHT to TrendSeries(weights, profile?.targetWeightKg),
        HealthTrend.INTAKE to TrendSeries(foods, energy?.takeIf { it.ready }?.targetIntake),
        HealthTrend.ACTIVITY to TrendSeries(activityPoints),
        HealthTrend.STEPS to TrendSeries(stepPoints, activityGoals.getOrNull(2)?.toFloat()),
        HealthTrend.WATER to TrendSeries(water, waterGoal.toFloat())
    )

    val context = LocalContext.current
    val activity = remember(context) { context.hostActivity() }
    val overviewScroll = rememberLazyListState()
    var expandedMetric by rememberSaveable { mutableStateOf<String?>(null) }
    var priorOrientation by rememberSaveable { mutableStateOf<Int?>(null) }
    val expanded = expandedMetric?.let(HealthTrend::valueOf)
    fun closeExpanded() {
        val prior = priorOrientation
        priorOrientation = null
        expandedMetric = null
        if (prior != null) activity?.requestedOrientation = prior
    }
    LaunchedEffect(activity, expanded) {
        if (expanded != null) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
    DisposableEffect(activity) {
        onDispose {
            if (activity != null && !activity.isChangingConfigurations) {
                priorOrientation?.let { activity.requestedOrientation = it }
            }
        }
    }
    BackHandler(enabled = expanded != null, onBack = ::closeExpanded)
    val todayDate = LocalDate.parse(today)
    if (expanded != null) {
        FullTrendChart(expanded, series.getValue(expanded), todayDate, ::closeExpanded)
    } else {
        val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
        com.healthdiary.app.ui.components.SubPageGlassScroll(
            title = "健康趋势",
            onBack = { navController.popBackStack() },
            listState = overviewScroll
        ) { topInset ->
            LazyColumn(
                state = overviewScroll,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 17.dp, end = 17.dp, top = topInset, bottom = 18.dp + navBottom),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(HealthTrend.entries, key = { it.name }) { metric ->
                    RecentTrendCard(metric, series.getValue(metric), todayDate) {
                        priorOrientation = activity?.requestedOrientation
                        expandedMetric = metric.name
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentTrendCard(metric: HealthTrend, series: TrendSeries, today: LocalDate, onExpand: () -> Unit) {
    val start = today.minusDays(RecentDays - 1).toString()
    val end = today.toString()
    val points = remember(series.points, start) { series.points?.filter { it.day >= start }.orEmpty() }
    var selectedDay by rememberSaveable(metric.name) { mutableStateOf<String?>(null) }
    val focused = points.firstOrNull { it.day == selectedDay } ?: points.lastOrNull()
    val goal = series.goal.validGoal()
    val colors = MaterialTheme.colorScheme
    EaseCard(contentPadding = PaddingValues(start = 15.dp, end = 12.dp, top = 6.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                metric.title,
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(colors.primary.copy(alpha = .08f))
                    .clickable(onClick = onExpand)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(EaseIcons.FullscreenDiagonal, "横屏查看全部${metric.title}记录", Modifier.size(14.dp), tint = colors.primary)
                Text("横屏缩放", style = MaterialTheme.typography.labelSmall, color = colors.primary, fontWeight = FontWeight.Medium)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                focused?.let {
                    val value = "${Format.num(it.value, metric.decimals)} ${metric.unit}"
                    if (it.day == selectedDay) "${DateUtils.display(it.day)} · $value" else "最新 $value"
                } ?: "近 7 天",
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = colors.onSurfaceVariant
            )
            if (goal != null) Text(
                "目标 ${Format.num(goal, metric.decimals)} ${metric.unit}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
        if (points.isEmpty()) {
            TrendEmpty(if (series.points == null) "正在读取记录…" else "近 7 天暂无记录", Modifier.height(122.dp))
        } else {
            HealthTrendPlot(
                metric, points, goal, focused?.day, start, end, { selectedDay = it },
                Modifier.height(122.dp), sourcePoints = points, showMidTicks = false
            )
        }
    }
}

/**
 * 横屏全屏健康趋势图：
 * - 双指捏合缩小（zoom < 1）即可流畅拉远视野查看更多天数的长期趋势，双指张开放大（zoom > 1）查看近几天细节
 * - 缩放以双指中心为锚点，不漂移；单指左右滑动平移历史日期
 * - 顶栏提供 7天 / 30天 / 90天 / 全部 快捷档位与窗口均值/变化实时反馈
 */
@Composable
private fun FullTrendChart(metric: HealthTrend, series: TrendSeries, today: LocalDate, onClose: () -> Unit) {
    val all = series.points
    val latest = all?.lastOrNull()?.day?.epochDay() ?: today.toEpochDay()
    val earliest = all?.firstOrNull()?.day?.epochDay() ?: latest
    val totalRange = (latest - earliest).coerceAtLeast(1L).toFloat()
    val maxZoomDays = maxOf(totalRange, DefaultFullDays)
    val minZoomDays = minOf(MinZoomDays, maxZoomDays)

    // Visible time span in days (pinch-in decreases zoom -> increases visibleSpanDays to see MORE days!)
    var visibleSpanDays by rememberSaveable(metric.name) {
        mutableFloatStateOf(minOf(DefaultFullDays, maxZoomDays).coerceAtLeast(minZoomDays))
    }
    var daysBack by rememberSaveable(metric.name) { mutableFloatStateOf(0f) }
    var selectedDay by rememberSaveable(metric.name) { mutableStateOf<String?>(null) }
    var plotWidth by remember { mutableIntStateOf(0) }

    val clampedSpan = visibleSpanDays.coerceIn(minZoomDays, maxZoomDays)
    val visibleDaysLong = clampedSpan.roundToLong().coerceAtLeast(1L)
    val maxDaysBack = (totalRange - clampedSpan).coerceAtLeast(0f)
    val clampedBack = daysBack.coerceIn(0f, maxDaysBack)

    val endDay = latest - clampedBack.roundToLong()
    val startDay = (endDay - visibleDaysLong).coerceAtMost(endDay)
    val start = LocalDate.ofEpochDay(startDay).toString()
    val end = LocalDate.ofEpochDay(endDay).toString()
    val points = remember(all, start, end) { all?.filter { it.day in start..end }.orEmpty() }
    val focus = points.lastOrNull { it.day == selectedDay } ?: points.lastOrNull()
    val goal = series.goal.validGoal()
    val colors = MaterialTheme.colorScheme

    val windowSummary = remember(points, metric) {
        if (points.isEmpty()) null
        else if (!metric.bars && points.size >= 2) {
            val diff = points.last().value - points.first().value
            val sign = if (diff > 0.05f) "+" else if (diff < -0.05f) "−" else ""
            "窗口变化 $sign${Format.num(abs(diff), metric.decimals)} ${metric.unit}"
        } else {
            val avg = points.map { it.value.toDouble() }.average().toFloat()
            "窗口日均 ${Format.num(avg, metric.decimals)} ${metric.unit}"
        }
    }

    val currentTotalRange by rememberUpdatedState(totalRange)
    val currentMaxZoom by rememberUpdatedState(maxZoomDays)
    val currentMinZoom by rememberUpdatedState(minZoomDays)

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
        // Landscape top toolbar: Title + Focused point + Quick span pills + Close
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(metric.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (focus != null) {
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = .10f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "${DateUtils.display(focus.day)} · ${Format.num(focus.value, metric.decimals)} ${metric.unit}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            // Quick-zoom presets (also reflect current pinch zoom)
            val presets = listOf(
                "7天" to 7f,
                "30天" to 30f,
                "90天" to 90f,
                "全部" to maxZoomDays
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                presets.forEach { (label, targetSpan) ->
                    val clampedTarget = targetSpan.coerceIn(minZoomDays, maxZoomDays)
                    val isNear = abs(clampedSpan - clampedTarget) <= (clampedTarget * 0.12f).coerceAtLeast(1.5f)
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(if (isNear) colors.primary else colors.surfaceVariant.copy(alpha = .6f))
                            .clickable {
                                visibleSpanDays = clampedTarget
                                daysBack = daysBack.coerceIn(0f, (totalRange - clampedTarget).coerceAtLeast(0f))
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isNear) colors.onPrimary else colors.onSurfaceVariant,
                            fontWeight = if (isNear) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                Icon(EaseIcons.Close, "退出全屏")
            }
        }

        // Interactive pinch-to-zoom & pan plot container
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { plotWidth = it.width }
                .pointerInput(metric.name) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val widthPx = plotWidth.coerceAtLeast(1).toFloat()
                        val oldSpan = visibleSpanDays.coerceIn(currentMinZoom, currentMaxZoom)
                        val newSpan = if (zoom != 1f && zoom.isFinite() && zoom > 0f) {
                            (oldSpan / zoom).coerceIn(currentMinZoom, currentMaxZoom)
                        } else oldSpan

                        // Keep the day under pinch centroid anchored while zooming
                        val anchorFraction = (centroid.x / widthPx).coerceIn(0f, 1f)
                        val oldMaxBack = (currentTotalRange - oldSpan).coerceAtLeast(0f)
                        val newMaxBack = (currentTotalRange - newSpan).coerceAtLeast(0f)
                        val oldBack = daysBack.coerceIn(0f, oldMaxBack)

                        // Panning right (positive pan.x) reveals earlier history (increases daysBack)
                        val panDays = pan.x / (widthPx / newSpan.coerceAtLeast(1f))
                        val zoomShift = (1f - anchorFraction) * (oldSpan - newSpan)
                        visibleSpanDays = newSpan
                        daysBack = (oldBack + zoomShift + panDays).coerceIn(0f, newMaxBack)
                    }
                }
        ) {
            if (points.isEmpty()) {
                Column(Modifier.fillMaxSize()) {
                    TrendEmpty(
                        if (all == null) "正在读取记录…"
                        else if (all.isEmpty()) "还没有${metric.title}记录"
                        else "这段日期暂无记录（双指捏合缩小可查看更多天数）",
                        Modifier.weight(1f)
                    )
                    if (!all.isNullOrEmpty()) TrendDates(start, end, showMidTicks = true)
                }
            } else {
                HealthTrendPlot(
                    metric = metric,
                    points = points,
                    goal = goal,
                    focusedDay = focus?.day,
                    start = start,
                    end = end,
                    onDay = { selectedDay = it },
                    modifier = Modifier.fillMaxSize(),
                    sourcePoints = all.orEmpty(),
                    showMidTicks = true
                )
            }
        }

        // Compact informative footer bar
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "双指捏合缩放天数（当前 ${clampedSpan.roundToInt() + 1} 天） · 左右滑动翻看历史",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (windowSummary != null) {
                    Text(
                        windowSummary,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (goal != null) {
                    Text(
                        "目标 ${Format.num(goal, metric.decimals)} ${metric.unit}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendEmpty(label: String, modifier: Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun Float?.validGoal() = this?.takeIf { it.isFinite() && it > 0f }
private fun String.epochDay(): Long? = runCatching { LocalDate.parse(this).toEpochDay() }.getOrNull()

private tailrec fun Context.hostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.hostActivity()
    else -> null
}

@Composable
private fun HealthTrendPlot(
    metric: HealthTrend,
    points: List<TrendPoint>,
    goal: Float?,
    focusedDay: String?,
    start: String,
    end: String,
    onDay: (String) -> Unit,
    modifier: Modifier,
    sourcePoints: List<TrendPoint>,
    showMidTicks: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val displayed = rememberChartValues(
        remember(sourcePoints) { sourcePoints.associate { it.day to it.value } },
        animateMembership = metric.bars
    )
    val positions = remember(points, start, end) {
        val first = checkNotNull(start.epochDay())
        val span = checkNotNull(end.epochDay()) - first
        points.mapIndexed { index, point ->
            val day = point.day.epochDay()
            when {
                span == 0L -> .5f
                day != null -> ((day - first).toFloat() / span).coerceIn(0f, 1f)
                points.size == 1 -> .5f
                else -> index.toFloat() / (points.size - 1)
            }
        }
    }
    val (min, max) = remember(points, metric, goal) {
        val dataMin = points.minOf { it.value }
        val dataMax = points.maxOf { it.value }
        val buffer = ((dataMax - dataMin) * .14f).coerceAtLeast(.5f)
        if (metric.bars) 0f to (maxOf(dataMax, goal ?: 0f) * 1.08f).coerceAtLeast(1f)
        else (dataMin - buffer) to (dataMax + buffer)
    }
    val grid = colors.outlineVariant.copy(alpha = .45f)
    val ink = colors.primary
    val selectedIndex = points.indexOfLast { it.day == focusedDay }
    val select = rememberEnterProgressState(focusedDay, durationMs = 190, animateOnEnter = true)
    val pickDay by rememberUpdatedState(onDay)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.width(46.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                (0..4).forEach { tick ->
                    Text(
                        Format.num(max - (max - min) * tick / 4, metric.decimals),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            val gesture = Modifier.pointerInput(points, positions) {
                detectTapGestures { tap ->
                    val inset = 7.dp.toPx()
                    val usable = (size.width - inset * 2).coerceAtLeast(1f)
                    positions.indices.minByOrNull { abs(inset + positions[it] * usable - tap.x) }
                        ?.let { pickDay(points[it].day) }
                }
            }
            Canvas(
                Modifier.weight(1f).fillMaxHeight().semantics {
                    contentDescription = "${metric.title}趋势，${points.size}天有记录"
                    points.getOrNull(selectedIndex)?.let {
                        stateDescription = "${DateUtils.display(it.day)} · ${Format.num(it.value, metric.decimals)} ${metric.unit}"
                    }
                }.then(gesture)
            ) {
                val inset = 7.dp.toPx()
                val usable = (size.width - inset * 2).coerceAtLeast(1f)
                val top = 8.dp.toPx()
                val bottom = (size.height - top).coerceAtLeast(top)
                fun y(value: Float) = bottom - (value - min) / (max - min) * (bottom - top)
                val frame = displayed.value
                fun pointY(index: Int) = y((frame[points[index].day] ?: points[index].value).coerceIn(min, max))
                fun x(index: Int) = inset + positions[index] * usable
                val selection = select.value

                (0..4).forEach { i ->
                    val line = top + (bottom - top) * i / 4f
                    drawLine(grid, Offset(0f, line), Offset(size.width, line), 0.8.dp.toPx())
                }
                if (goal != null && goal in min..max) {
                    drawLine(
                        colors.onSurfaceVariant.copy(alpha = .55f),
                        Offset(0f, y(goal)),
                        Offset(size.width, y(goal)),
                        1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
                    )
                }
                if (metric.bars) {
                    val width = (usable / points.size.coerceAtLeast(1) * .60f).coerceIn(2.dp.toPx(), 16.dp.toPx())
                    for (i in points.indices) {
                        val height = (bottom - pointY(i)).coerceAtLeast(2.dp.toPx())
                        val isSel = i == selectedIndex
                        drawRoundRect(
                            ink.copy(alpha = if (isSel) 0.95f else 0.58f),
                            Offset(x(i) - width / 2, bottom - height),
                            Size(width, height),
                            CornerRadius(3.dp.toPx())
                        )
                    }
                } else {
                    // Soft area gradient under curve + smooth stroke
                    if (points.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(x(0), pointY(0))
                            for (i in 1 until points.size) lineTo(x(i), pointY(i))
                        }
                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(x(points.lastIndex), bottom)
                            lineTo(x(0), bottom)
                            close()
                        }
                        drawPath(
                            fillPath,
                            brush = Brush.verticalGradient(
                                listOf(ink.copy(alpha = .20f), ink.copy(alpha = .01f)),
                                startY = top,
                                endY = bottom
                            )
                        )
                        drawPath(
                            linePath,
                            color = ink,
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                    if (points.size <= 45) {
                        points.indices.forEach { i ->
                            drawCircle(ink, 2.6.dp.toPx(), Offset(x(i), pointY(i)))
                        }
                    }
                    if (selectedIndex >= 0) {
                        val mark = Offset(x(selectedIndex), pointY(selectedIndex))
                        drawCircle(ink.copy(alpha = .22f), 9.dp.toPx(), mark)
                        drawCircle(ink, 5.dp.toPx(), mark)
                        drawCircle(colors.surface, 2.4.dp.toPx(), mark)
                    }
                }
                if (selectedIndex >= 0) {
                    val mark = Offset(x(selectedIndex), pointY(selectedIndex))
                    drawLine(
                        ink.copy(alpha = .22f + .16f * selection),
                        Offset(mark.x, top),
                        Offset(mark.x, bottom),
                        1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
                    )
                }
            }
        }
        TrendDates(start, end, showMidTicks = showMidTicks)
    }
}

@Composable
private fun TrendDates(start: String, end: String, showMidTicks: Boolean = false) {
    val labels = remember(start, end, showMidTicks) {
        val s = start.epochDay()
        val e = end.epochDay()
        if (!showMidTicks || s == null || e == null || e - s < 6L) {
            listOf(start, end).distinct()
        } else {
            listOf(
                start,
                LocalDate.ofEpochDay(s + (e - s) / 3).toString(),
                LocalDate.ofEpochDay(s + (e - s) * 2 / 3).toString(),
                end
            ).distinct()
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 52.dp),
        horizontalArrangement = if (labels.size == 1) Arrangement.Center else Arrangement.SpaceBetween
    ) {
        labels.forEach { day ->
            Text(
                if (start.take(4) == end.take(4)) DateUtils.display(day) else day,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
