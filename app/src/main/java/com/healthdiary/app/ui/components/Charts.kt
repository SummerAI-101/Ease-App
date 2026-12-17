package com.healthdiary.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.theme.CarbColor
import com.healthdiary.app.ui.theme.IntakeTrack
import com.healthdiary.app.ui.theme.IntakeTrackDark
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.FatColor
import com.healthdiary.app.ui.theme.ProteinColor
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class MacroSegment(val name: String, val grams: Float, val kcal: Float, val color: Color)

/** 三大营养素热量占比环形饼图（按蛋白/碳水/脂肪热量贡献） */
@Composable
fun MacroPieChart(
    proteinG: Float,
    carbG: Float,
    fatG: Float,
    modifier: Modifier = Modifier
) {
    val proteinKcal = proteinG * 4f
    val carbKcal = carbG * 4f
    val fatKcal = fatG * 9f
    val total = proteinKcal + carbKcal + fatKcal
    val variant = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface

    val segments = listOf(
        MacroSegment("蛋白质", proteinG, proteinKcal, ProteinColor),
        MacroSegment("碳水", carbG, carbKcal, CarbColor),
        MacroSegment("脂肪", fatG, fatKcal, FatColor)
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(116.dp), contentAlignment = Alignment.Center) {
            if (total <= 0f) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(color = variant)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("暂无", style = MaterialTheme.typography.titleMedium, color = onSurfaceVariant)
                    Text("数据", style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                }
            } else {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 18.dp.toPx()
                    var start = -90f
                    drawCircle(
                        color = variant,
                        style = Stroke(width = stroke)
                    )
                    segments.forEach { (_, _, kcal, color) ->
                        if (kcal > 0f) {
                            val sweep = kcal / total * 360f
                            drawArc(
                                color = color,
                                startAngle = start,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(stroke / 2, stroke / 2),
                                size = Size(size.width - stroke, size.height - stroke),
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            start += sweep
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(Format.kcal(total), style = MaterialTheme.typography.titleLarge, color = onSurface)
                    Text("总热量 kcal", style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.width(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            segments.forEach { (name, grams, kcal, color) ->
                val pct = if (total > 0f) (kcal / total * 100).toInt() else 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(name, style = MaterialTheme.typography.labelMedium, color = onSurfaceVariant)
                    Spacer(Modifier.width(14.dp))
                    Text("${Format.grams(grams)}g", style = MaterialTheme.typography.labelMedium, color = onSurface)
                    Spacer(Modifier.width(6.dp))
                    Text("$pct%", style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * 折线图上的一段日期区间背景条（如「这几天在经期」）。
 *
 * ⚠️ [from] / [to] 必须是 `yyyy-MM-dd`，且 [WeightLineChart] 的 `points` 的日期标签
 * 也必须是同一格式——区间是靠**字符串比较**定位到数据点下标的。
 */
data class ChartBand(val from: String, val to: String, val color: Color)

/**
 * 折线图：points 为（日期标签, 数值）升序。
 *
 * 名字里的 Weight 是历史原因（最初只画体重），数据层一直是通用的
 * `List<Pair<String, Float>>`。计划页的「数据趋势」要切四个指标，所以补了四个
 * **都带默认值**的参数——旧的两个调用方（周报、报表）零改动，
 * 这也是本文件对 [CalorieBarChart.grow]、[ProgressRing.reveal] 一贯的做法。
 *
 * @param valueFormatter 纵轴刻度与空态文案用的格式化（体重 1 位小数 / 热量取整 / 蛋白取整）
 * @param emptyText      完全没有数据时显示的文案
 * @param singleText     只有一个点时显示的文案
 * @param lineColor      折线颜色（四个指标各配各的语义色）
 * @param xTickCount     横轴显示几个日期刻度。默认 2 = 只标首尾（旧行为）；
 *                       传 7 会在 Canvas 内把每一天都标出来，并做防溢出裁剪
 * @param bands          要叠在曲线下的日期区间背景条（周期记录用它标出经期那几天）。
 *                       默认空 = 一条都不画，旧调用方零改动、零额外绘制
 * @param animateDraw    true 时折线**从左往右画出来**（约 700ms），数据点跟着笔尖依次亮起。
 *                       默认 false = 一次画完，和以前完全一样。周报、报表、计划页那几处
 *                       不传，所以它们在列表里滚动时不会有任何一次多余的动画
 * @param interactive    true 时数据点**可点**：按下就近选中、按住左右拖动可以连续擦看，
 *                       选中的点会画一条竖线、放大成光环，并在上方浮出「日期 · 数值」气泡。
 *                       再点同一个点取消选中。默认 false = 完全不挂手势，也不画选中态
 */
@Composable
fun WeightLineChart(
    points: List<Pair<String, Float>>,
    modifier: Modifier = Modifier,
    valueFormatter: (Float) -> String = { Format.weight(it) },
    emptyText: String = "暂无体重记录",
    singleText: (Float) -> String = { "当前体重 ${Format.weight(it)} kg" },
    lineColor: Color = MaterialTheme.colorScheme.primary,
    xTickCount: Int = 2,
    bands: List<ChartBand> = emptyList(),
    rangeIdentity: Any? = null,
    interactive: Boolean = false,
    unit: String = ""
) {
    val primary = lineColor
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current
    // 气泡用反色底：无论曲线是什么颜色、下面垫的是哪套主题，白字压深底都读得清
    val bubbleBg = MaterialTheme.colorScheme.inverseSurface
    val bubbleFg = MaterialTheme.colorScheme.inverseOnSurface
    var selectedDay by rememberSaveable { mutableStateOf<String?>(null) }
    val window = rememberEnterProgressState(rangeIdentity, 200, animateOnEnter = rangeIdentity != null)
    val latest = points.lastOrNull()
    val latestHighlight = rememberEnterProgressState(latest, 260, animateOnEnter = rangeIdentity != null)
    val displayValues = rememberChartValues(remember(points) { points.toMap() })

    Column(modifier) {
        if (points.size <= 1) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (points.isEmpty()) emptyText else singleText(points.first().second),
                    style = MaterialTheme.typography.bodyLarge,
                    color = onSurfaceVariant
                )
            }
        } else {
            val minW = points.minOf { it.second }
            val maxW = points.maxOf { it.second }
            // 上下各留 10% 余量：线贴着顶/底画会被裁掉，点也点不准。
            // 全平的数据（range=0）给一个最小跨度，否则所有点会叠在一条线上
            val span = (maxW - minW).coerceAtLeast(0.5f)
            val lo = minW - span * 0.1f
            val hi = maxW + span * 0.1f
            val range = hi - lo

            // ⚠️ x 轴是按**下标**映射的（xAt(i) = left + stepX * i），不是按日期线性，
            // 而 points 只含**有记录的那些天**。所以日期区间必须先落成下标区间才能画。
            //
            // 这里只依赖 points 与 bands，与画布尺寸无关，所以在 Canvas **外面**算一次。
            val bandRanges: List<Pair<IntRange, Color>> = remember(points, bands) {
                bands.mapNotNull { band ->
                    val fromIdx = points.indexOfFirst { it.first >= band.from }
                    val toIdx = points.indexOfLast { it.first <= band.to }
                    // 区间内一个数据点都没有（或首尾颠倒）→ 整条跳过。
                    // 硬画会得到一个零宽矩形，反而在图上留一道莫名其妙的竖线
                    if (fromIdx < 0 || toIdx < 0 || fromIdx > toIdx) null
                    else (fromIdx..toIdx) to band.color
                }
            }

            val dates = remember(points) { points.map { it.first } }
            val selected = dates.indexOfFirst { it == selectedDay }
            val hitMod = if (interactive) Modifier.semantics {
                contentDescription = "体重趋势图"
                points.getOrNull(selected)?.let { (day, value) ->
                    stateDescription = "${DateUtils.display(day)} · ${valueFormatter(value)}$unit"
                }
                customActions = listOf(
                    CustomAccessibilityAction("查看前一条") {
                        dates.getOrNull(if (selected < 0) dates.lastIndex else selected - 1)?.let { selectedDay = it } != null
                    },
                    CustomAccessibilityAction("查看后一条") {
                        dates.getOrNull(selected + 1)?.let { selectedDay = it } != null
                    }
                )
            }.pointerInput(dates) {
                awaitEachGesture {
                    val n0 = points.size
                    if (n0 <= 1) return@awaitEachGesture
                    val leftPx = 38.dp.toPx()
                    val chartW = size.width - leftPx - 14.dp.toPx()
                    fun pick(x: Float): Int = nearestPointIndex(x, leftPx, chartW, n0)

                    val down = awaitFirstDown(requireUnconsumed = false)
                    val tapped = dates[pick(down.position.x)]
                    val same = tapped == selectedDay
                    if (!same) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedDay = tapped
                    var moved = false
                    var pressed = true
                    while (pressed) {
                        val e = awaitPointerEvent()
                        val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                        pressed = ch.pressed
                        if (pressed) {
                            // ⚠️ 刻意**不 consume**。这张图外面套着 verticalScroll，
                            // 一旦吃掉事件，「手指落在图上时整个面板就滚不动了」——
                            // 而它占满整宽、170dp 高，那块区域会变成死区。
                            // 横向擦看本来就不会被竖向滚动接走，所以两者不打架
                            if (moved || (ch.position - down.position).getDistance() > 8.dp.toPx()) {
                                moved = true
                                val nextDay = dates[pick(ch.position.x)]
                                if (nextDay != selectedDay) {
                                    selectedDay = nextDay
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    }
                    // 原地再点同一个点 = 取消选中。只有「没划动过」才算点，
                    // 否则擦看完松手会被顺手取消掉
                    if (!moved && same) selectedDay = null
                }
            } else Modifier

            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .then(hitMod)
            ) {
                // deferred read：动画推进只重画这一层，不触发重组
                val opacity = .55f + .45f * window.value
                val values = displayValues.value
                val padTop = 14.dp.toPx()
                // 横轴刻度画在 Canvas 里，所以底部要留出文字的高度
                val padBottom = if (xTickCount > 2) 20.dp.toPx() else 8.dp.toPx()
                val left = 38.dp.toPx()
                val right = 14.dp.toPx()
                val chartH = size.height - padTop - padBottom
                val chartW = size.width - left - right

                listOf(0f, 0.5f, 1f).forEach { t ->
                    val y = padTop + chartH * (1f - t)
                    drawLine(
                        color = surfaceVariant,
                        start = Offset(left, y),
                        end = Offset(size.width - right, y),
                        strokeWidth = 1.dp.toPx()
                    )
                    val value = lo + range * t
                    val layout = textMeasurer.measure(
                        AnnotatedString(valueFormatter(value)),
                        style = TextStyle(fontSize = 10.sp, color = onSurfaceVariant)
                    )
                    drawText(layout, topLeft = Offset(0f, y - layout.size.height / 2f))
                }

                val n = points.size
                val stepX = if (n > 1) chartW / (n - 1) else 0f
                fun xAt(i: Int): Float = left + stepX * i
                fun yAt(v: Float): Float = padTop + chartH * (1f - (v - lo) / range)
                fun pointY(i: Int): Float = yAt((values[dates[i]] ?: points[i].second).coerceIn(lo, hi))

                // 区间背景条。**必须画在折线之前**，否则会盖住线和数据点。
                // bands 为空时这个循环一次都不进，旧调用方的绘制与改动前完全一致
                bandRanges.forEach { (range, bandColor) ->
                    val x1 = xAt(range.first)
                    val x2 = xAt(range.last)
                    val rawW = x2 - x1
                    // 数据点稀疏时（月报那种）一段 5 天的经期可能只对上一个点，
                    // 宽度为 0 在图上就什么都看不见，兜一个最小可见宽度并居中
                    val w = rawW.coerceAtLeast(4.dp.toPx())
                    drawRect(
                        color = bandColor,
                        topLeft = Offset(x1 - (w - rawW) / 2f, padTop),
                        size = Size(w, chartH)
                    )
                }

                val path = Path()
                for (i in points.indices) {
                    if (i == 0) path.moveTo(xAt(i), pointY(i)) else path.lineTo(xAt(i), pointY(i))
                }
                val areaPath = Path().apply {
                    addPath(path)
                    lineTo(xAt(n - 1), padTop + chartH)
                    lineTo(xAt(0), padTop + chartH)
                    close()
                }
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        0f to primary.copy(alpha = 0.14f * opacity),
                        1f to Color.Transparent,
                        startY = padTop,
                        endY = padTop + chartH
                    )
                )
                val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(path, color = primary.copy(alpha = opacity), style = stroke)
                val highlight = 1f - latestHighlight.value
                if (highlight > 0f) {
                    drawCircle(primary.copy(alpha = .22f * highlight), (7f + 4f * (1f - highlight)).dp.toPx(),
                        Offset(xAt(n - 1), pointY(n - 1)))
                }
                for (i in points.indices) {
                    val c = Offset(xAt(i), pointY(i))
                    val r = 3.5.dp.toPx()
                    drawCircle(color = Color.White.copy(alpha = opacity), radius = r, center = c)
                    drawCircle(
                        color = primary.copy(alpha = opacity), radius = r, center = c,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }

                // 选中态：竖线 + 光环 + 气泡。画在折线和数据点之后、横轴刻度之前
                if (selected in 0 until n) {
                    val sx = xAt(selected)
                    val sy = pointY(selected)
                    drawLine(
                        color = primary.copy(alpha = .35f),
                        start = Offset(sx, padTop), end = Offset(sx, padTop + chartH),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawCircle(color = primary.copy(alpha = .16f), radius = 9.dp.toPx(), center = Offset(sx, sy))
                    drawCircle(color = Color.White, radius = 4.dp.toPx(), center = Offset(sx, sy))
                    drawCircle(
                        color = primary, radius = 4.dp.toPx(), center = Offset(sx, sy),
                        style = Stroke(width = 2.dp.toPx())
                    )

                    val layout = textMeasurer.measure(
                        AnnotatedString(
                            shortDateLabel(points[selected].first) + " · " +
                                valueFormatter(points[selected].second) + unit
                        ),
                        style = TextStyle(fontSize = 11.sp, color = bubbleFg)
                    )
                    val bw = layout.size.width + 18.dp.toPx()
                    val bh = layout.size.height + 10.dp.toPx()
                    val bx = (sx - bw / 2f).coerceIn(0f, (size.width - bw).coerceAtLeast(0f))
                    // 点靠顶就把气泡翻到下面，靠底就翻到上面，别让它跑出画布
                    val above = sy - bh - 12.dp.toPx() >= 0f
                    val by = (if (above) sy - bh - 12.dp.toPx() else sy + 12.dp.toPx())
                        .coerceIn(0f, (size.height - bh).coerceAtLeast(0f))
                    drawRoundRect(
                        color = bubbleBg,
                        topLeft = Offset(bx, by),
                        size = Size(bw, bh),
                        cornerRadius = CornerRadius(bh / 2f)
                    )
                    drawText(
                        layout,
                        topLeft = Offset(bx + (bw - layout.size.width) / 2f, by + (bh - layout.size.height) / 2f)
                    )
                }

                // 横轴：xTickCount > 2 时每一天都标出来。
                // 刻度画在 Canvas 内而不是下面套一个 Row，是为了能拿到实际文字宽度做防溢出裁剪——
                // 7 个「9/18」在窄屏上会互相叠。同一个做法已经在 CalorieBarChart 里验证过
                if (xTickCount > 2) {
                    val style = TextStyle(fontSize = 9.sp, color = onSurfaceVariant)
                    points.forEachIndexed { i, (label, _) ->
                        val layout = textMeasurer.measure(AnnotatedString(shortDateLabel(label)), style = style)
                        val x = (xAt(i) - layout.size.width / 2f)
                            .coerceIn(0f, size.width - layout.size.width)
                        drawText(layout, topLeft = Offset(x, size.height - layout.size.height))
                    }
                }
            }
            if (xTickCount <= 2) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(points.first().first, style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                    Text(points.last().first, style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * `yyyy-MM-dd` → `9/18`。月份去掉前导零，7 个刻度挤在一行时才放得下。
 * 不是这个格式就原样返回（这个函数只在「横轴要标满」时才被调用）。
 */
internal fun shortDateLabel(label: String): String {
    val parts = label.split('-')
    if (parts.size < 3) return label
    val m = parts[1].trimStart('0').ifEmpty { parts[1] }
    val d = parts[2].trimStart('0').ifEmpty { parts[2] }
    return "$m/$d"
}

/**
 * 折线图的**命中判定**：把触点的横坐标换成最近的数据点下标。
 *
 * 抽成纯函数是为了能单测——真机手势没法用 adb 驱动（`input motionevent` 分次调用
 * 不共享手势会话），而「减左边距 → 除步长 → 四舍五入 → 夹到合法范围」正是最容易
 * 写错的一段：左边距少减一次，整条图的选中就整体偏一格，而且看起来「还挺像对的」。
 *
 * @param leftPx     左边距（纵轴文字占掉的那 38dp）
 * @param chartWidth 曲线实际可用的宽度（总宽 − 左右边距）
 */
internal fun nearestPointIndex(x: Float, leftPx: Float, chartWidth: Float, count: Int): Int {
    if (count <= 1) return 0
    val step = chartWidth / (count - 1)
    // 宽度还没量出来（第一帧 size=0）或边距比总宽还大时，步长会是 0 或负数
    if (step <= 0f) return 0
    return ((x - leftPx) / step).roundToInt().coerceIn(0, count - 1)
}

/** 每日热量柱状图：柱高 = 当日摄入，超过建议目标的那根标红；支持点按与横向滑动查看明细 */
@Composable
fun CalorieBarChart(
    daily: List<Pair<String, Float>>,
    target: Float,
    modifier: Modifier = Modifier,
    /** 0→1 的柱子生长进度；调用方用共享时间轴驱动，默认 1f = 不生长（旧调用方零影响） */
    grow: Float = 1f,
    /**
     * 柱色。默认主色——热量图、喝水频率图、亲密记录频率图用的是同一个几何，
     * 但各自的语义色不同，所以留一个带默认值的口子（旧调用方不受影响）。
     */
    barColor: Color = MaterialTheme.colorScheme.primary,
    emptyMessage: String = "本时段暂无饮食记录",
    animateChanges: Boolean = false,
    interactive: Boolean = false,
    unit: String = " kcal"
) {
    val primary = barColor
    val over = Color(0xFFE57A66)
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val bubbleBg = MaterialTheme.colorScheme.inverseSurface
    val bubbleFg = MaterialTheme.colorScheme.inverseOnSurface
    val textMeasurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current
    val displayed = if (animateChanges) rememberChartValues(remember(daily) { daily.toMap() }) else null
    var selectedDate by rememberSaveable { mutableStateOf<String?>(null) }
    val dates = remember(daily) { daily.map { it.first } }
    val selectedIdx = if (interactive) dates.indexOfFirst { it == selectedDate } else -1

    // 纵轴按**实际数据**取高，不把 target 算进去：目标远高于实际时柱子会被压成一条线，什么也看不出来。
    // 目标线画不下（超出上限）就不画，卡片标题那边还有「目标 xxxx」兜底。
    val maxValue = (daily.maxOfOrNull { it.second } ?: 0f).coerceAtLeast(1f)

    Column(modifier.fillMaxWidth()) {
        if (daily.isEmpty() || daily.all { it.second <= 0f }) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(170.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(emptyMessage, style = MaterialTheme.typography.bodyLarge, color = onSurfaceVariant)
            }
        } else {
            val hitMod = if (interactive) Modifier.semantics {
                contentDescription = "热量柱状图"
                daily.getOrNull(selectedIdx)?.let { (day, kcal) ->
                    stateDescription = "${shortDateLabel(day)} · ${Format.kcal(kcal)}$unit"
                }
                customActions = listOf(
                    CustomAccessibilityAction("查看前一天") {
                        dates.getOrNull(if (selectedIdx < 0) dates.lastIndex else selectedIdx - 1)?.let { selectedDate = it } != null
                    },
                    CustomAccessibilityAction("查看后一天") {
                        dates.getOrNull(selectedIdx + 1)?.let { selectedDate = it } != null
                    }
                )
            }.pointerInput(dates) {
                awaitEachGesture {
                    val count = dates.size
                    if (count == 0) return@awaitEachGesture
                    fun pick(x: Float): Int =
                        ((x / size.width.coerceAtLeast(1)) * count).toInt().coerceIn(0, count - 1)
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val tapped = dates[pick(down.position.x)]
                    val same = tapped == selectedDate
                    if (!same) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedDate = tapped
                    var moved = false
                    var pressed = true
                    while (pressed) {
                        val e = awaitPointerEvent()
                        val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                        pressed = ch.pressed
                        if (pressed) {
                            if (moved || (ch.position - down.position).getDistance() > 8.dp.toPx()) {
                                moved = true
                                val nextDate = dates[pick(ch.position.x)]
                                if (nextDate != selectedDate) {
                                    selectedDate = nextDate
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    }
                    if (!moved && same) selectedDate = null
                }
            } else Modifier

            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(if (interactive) 182.dp else 170.dp)
                    .then(hitMod)
            ) {
                val topPad = if (interactive) 30.dp.toPx() else 18.dp.toPx()
                val bottomPad = 18.dp.toPx()
                val chartH = size.height - topPad - bottomPad
                val baseline = topPad + chartH
                val n = daily.size
                val slotW = size.width / n
                val barW = (slotW * 0.62f).coerceIn(3.dp.toPx(), 20.dp.toPx())
                fun yAt(v: Float): Float = baseline - chartH * (v / maxValue).coerceIn(0f, 1f)

                drawLine(surfaceVariant, Offset(0f, baseline), Offset(size.width, baseline), 1.dp.toPx())

                val values = displayed?.value
                if (selectedIdx in 0 until n) {
                    val cx = selectedIdx * slotW + slotW * 0.5f
                    drawLine(
                        color = primary.copy(alpha = 0.25f),
                        start = Offset(cx, topPad * 0.85f),
                        end = Offset(cx, baseline),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                daily.forEachIndexed { i, (day, targetValue) ->
                    val kcal = values?.get(day) ?: targetValue
                    if (kcal > 0f && grow > 0.001f) {
                        val h = ((baseline - yAt(kcal)) * grow.coerceIn(0f, 1f))
                            .coerceAtLeast(2.dp.toPx())
                        val baseBarColor = if (target > 0f && kcal > target) over else primary
                        val barAlpha = if (selectedIdx < 0 || selectedIdx == i) 1f else 0.36f
                        val bx = i * slotW + (slotW - barW) / 2f
                        drawRoundRect(
                            color = baseBarColor.copy(alpha = barAlpha),
                            topLeft = Offset(bx, baseline - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(6.dp.toPx())
                        )
                    }
                }

                if (target in 0f..maxValue) {
                    val y = yAt(target)
                    drawLine(
                        color = onSurfaceVariant.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                    )
                    if (selectedIdx < 0) {
                        val layout = textMeasurer.measure(
                            AnnotatedString("目标 ${Format.kcal(target)}"),
                            style = TextStyle(fontSize = 9.sp, color = onSurfaceVariant)
                        )
                        drawText(
                            layout,
                            topLeft = Offset(
                                size.width - layout.size.width,
                                (y - layout.size.height - 2.dp.toPx()).coerceAtLeast(0f)
                            )
                        )
                    }
                }

                if (selectedIdx in 0 until n) {
                    val (day, rawVal) = daily[selectedIdx]
                    val cx = selectedIdx * slotW + slotW * 0.5f
                    val statusTag = when {
                        rawVal <= 0f -> "无记录"
                        target > 0f && rawVal > target -> "超标"
                        target > 0f -> "达标"
                        else -> ""
                    }
                    val labelText = buildString {
                        append(shortDateLabel(day))
                        append(" · ")
                        if (rawVal <= 0f) append("无记录")
                        else {
                            append(Format.kcal(rawVal))
                            append(unit)
                            if (statusTag.isNotEmpty()) {
                                append(" · ")
                                append(statusTag)
                            }
                        }
                    }
                    val layout = textMeasurer.measure(
                        AnnotatedString(labelText),
                        style = TextStyle(fontSize = 11.sp, color = bubbleFg)
                    )
                    val bw = layout.size.width + 18.dp.toPx()
                    val bh = layout.size.height + 10.dp.toPx()
                    val bx = (cx - bw / 2f).coerceIn(0f, (size.width - bw).coerceAtLeast(0f))
                    val barTopY = if (rawVal > 0f) yAt(rawVal) else baseline - 12.dp.toPx()
                    val by = (barTopY - bh - 8.dp.toPx()).coerceIn(0f, (baseline - bh - 6.dp.toPx()).coerceAtLeast(0f))
                    drawRoundRect(
                        color = bubbleBg,
                        topLeft = Offset(bx, by),
                        size = Size(bw, bh),
                        cornerRadius = CornerRadius(bh / 2f)
                    )
                    drawText(
                        layout,
                        topLeft = Offset(bx + (bw - layout.size.width) / 2f, by + (bh - layout.size.height) / 2f)
                    )
                }

                val step = when {
                    n <= 7 -> 1
                    n <= 30 -> 5
                    else -> 15
                }
                daily.forEachIndexed { i, (date, _) ->
                    if (i % step == 0 || i == n - 1 || i == selectedIdx) {
                        val isActive = i == selectedIdx
                        val layout = textMeasurer.measure(
                            AnnotatedString(date.substring(5).replace('-', '/')),
                            style = TextStyle(
                                fontSize = 9.sp,
                                color = if (isActive) primary else onSurfaceVariant
                            )
                        )
                        val x = (i * slotW + (slotW - layout.size.width) / 2f)
                            .coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
                        drawText(layout, topLeft = Offset(x, baseline + 4.dp.toPx()))
                    }
                }
            }
        }
    }
}

/**
 * 把「只有有记录的那几天」补齐成**连续 N 天**（没有记录的天补 0）。
 *
 * 直接画 `GROUP BY date` 的查询结果是不行的：那天没记录就不会有一行，
 * 柱子之间的横轴间距会悄悄变成不均匀，7 天档看着像 5 天。
 */
fun fillRange(days: Int, byDate: Map<String, Int>): List<Pair<String, Float>> {
    val today = DateUtils.today()
    val start = DateUtils.addDays(today, -(days - 1))
    return (0 until days).map { i ->
        val d = DateUtils.addDays(start, i)
        d to (byDate[d] ?: 0).toFloat()
    }
}

/** 空态点环的点数。固定值、不随环大小变，大环小环看起来才是同一套语言 */
private const val DOT_COUNT = 24

/** 点半径相对于实线环线宽的比例：让点环的视觉密度和原来那圈虚线接近 */
private const val DOT_RADIUS_RATIO = 0.28f

/** 呼吸最低透明度（最高固定是 1f） */
private const val EMPTY_BREATHE_MIN = 0.6f

/**
 * 呼吸**单程**时长：1250ms 去 + 1250ms 回 = 2.5 秒一个完整来回。
 * 想整体放慢/加快只改这一个数。
 */
private const val EMPTY_BREATHE_MS = 1250

/**
 * 环形进度（首页摄入/目标）。
 *
 * 新增几个带默认值的参数，旧调用方零影响：
 * - [reveal]：0→1 的扫描进度，用来做「进场时弧从零扫出来」。默认 1f = 不扫描。
 * - [strokeWidth]：小尺寸环（如计划页 64dp）需要细一点的描边。
 * - [empty]：空状态。底环改画成一圈浅色点环（浅蓝→浅紫、带呼吸），并且**不再画进度弧**——
 *   一整圈实心灰底配中心一个「0」，看着像坏了或者加载失败；一圈会呼吸的点至少表明
 *   这是「等着被填」的状态，而不是一个已经定格的 0。
 *
 * 传 [State] 进来读也可以——调用方在 `Canvas`/`graphicsLayer` 里读是 deferred read，
 * 不会触发重组。
 */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    ringColor: Color = MaterialTheme.colorScheme.primary,
    reveal: Float = 1f,
    strokeWidth: Dp = 10.dp,
    empty: Boolean = false,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    // 空态点环的配色：浅蓝 → 浅紫。两端都往白里调过一档，落在纸白卡面上是
    // 「淡淡的彩色」而不是两道实心彩条（暗色模式下往白调同样是提亮，所以两边都成立）。
    val dotBlue = lerp(MaterialTheme.colorScheme.primary, Color.White, 0.30f)
    val dotPurple = lerp(Color(0xFF9C7BDD), Color.White, 0.18f)

    // ⚠️ 这个无限动画**只在空态建**。非空态也挂一个的话，首页即使没有空环，
    // 也永远有个 transition 在逐帧推状态、把帧时钟一直占着（白耗电）。
    val breathe: State<Float>? = if (empty) {
        val transition = rememberInfiniteTransition(label = "emptyRingBreathe")
        transition.animateFloat(
            initialValue = EMPTY_BREATHE_MIN,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(EMPTY_BREATHE_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "emptyRingAlpha"
        )
    } else {
        null
    }

    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = strokeWidth.toPx()
            if (empty) {
                val radius = (size.minDimension - stroke) / 2f
                if (radius <= 0f) return@Canvas
                val center = Offset(size.width / 2f, size.height / 2f)
                // 整圈渐变交给 sweep：首尾都落在浅蓝上，绕回起点时不会出现一道硬接缝。
                // 也可以逐点自己 lerp，但那样 0 号和最后一个点之间会「啪」地断色。
                val ringBrush = Brush.sweepGradient(
                    0f to dotBlue,
                    0.5f to dotPurple,
                    1f to dotBlue,
                    center = center
                )
                // 呼吸值在 draw lambda 里读 = deferred read，每帧只失效绘制、不触发重组
                val alpha = breathe?.value ?: 1f
                val dotRadius = stroke * DOT_RADIUS_RATIO
                repeat(DOT_COUNT) { i ->
                    val angle = i * 2.0 * PI / DOT_COUNT - PI / 2.0   // 从 12 点开始铺
                    drawCircle(
                        brush = ringBrush,
                        radius = dotRadius,
                        center = Offset(
                            center.x + radius * cos(angle).toFloat(),
                            center.y + radius * sin(angle).toFloat()
                        ),
                        alpha = alpha
                    )
                }
                return@Canvas
            }
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = trackColor, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                topLeft = Offset(inset, inset), size = arcSize, style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            val p = progress.coerceIn(0f, 1f)
            // reveal 的守卫不能省：sweep 为 0 时配上 Round 端点在部分 API level 上
            // 仍会画出一个点，看起来像起始位置多了个多余的圆点。
            if (p > 0f && reveal > 0.001f) {
                drawArc(
                    color = ringColor, startAngle = -90f,
                    sweepAngle = 360f * p * reveal.coerceIn(0f, 1f), useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize, style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        content()
    }
}

/**
 * 三大营养素占比横条。
 *
 * [progress] 0→1 时三段**从左到右依次展开**（每段比前一段晚 0.1 的窗口），
 * 而不是三段同时长出来。自绘 Canvas 而不是 Row+weight：weight 是相对值，
 * 后段长大时前段会被挤窄，看着像「往回缩」；自绘可以各段只从自己的左边缘生长。
 */
@Composable
fun MacroStackBar(
    proteinG: Float,
    carbG: Float,
    fatG: Float,
    modifier: Modifier = Modifier,
    progress: Float = 1f,
    /**
     * 条子的高度。默认 12dp（首页原来那一版）。
     * 想让它更「细」就传小一点——首页新版传 6dp，作为主力指标下面的一条附注。
     * 圆角跟着高度走（高度的一半），这样无论多薄两端都是正圆的。
     */
    height: Dp = 12.dp
) {
    val total = proteinG + carbG + fatG
    val segs = listOf(proteinG to ProteinColor, carbG to CarbColor, fatG to FatColor)
    // ⚠️ 主题色必须提到 Canvas 外面读：draw lambda 是 `DrawScope.() -> Unit` 不是 @Composable，
    // 在里面读 `MaterialTheme.colorScheme` 编译不过。
    val emptyTrackColor = MaterialTheme.colorScheme.surfaceVariant
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
    ) {
        // 总量为 0 时画一条浅灰空轨道，而不是整条不画。
        // 整条消失会让卡片凭空少一块——上一行还是虚线环，下一行就断了一截，
        // 看着像布局塌了而不是「还没吃」。圆角由外层的 clip 负责，这里铺满就行。
        if (total <= 0f) {
            drawRect(emptyTrackColor)
            return@Canvas
        }
        var x = 0f
        segs.forEachIndexed { i, (g, color) ->
            val w = size.width * (g / total)
            val local = ((progress - i * 0.1f) / 0.7f).coerceIn(0f, 1f)
            val draw = w * easeOutCubic(local)
            if (draw > 0f) {
                drawRect(color = color, topLeft = Offset(x, 0f), size = Size(draw, size.height))
            }
            x += w
        }
    }
}

/**
 * 深色模式下的营养素色：往白里提一点。
 *
 * 原色是按浅色卡底选的，直接放到深底上会「发闷」——饱和度够但明度不够，细条尤其明显。
 * 提 20% 是肉眼刚好能看出「亮了一档」又不发灰的量。
 */
private fun macroColorIn(base: Color, dark: Boolean): Color =
    if (dark) lerp(base, Color.White, 0.20f) else base

/**
 * 三大营养素的**紧凑版**：一行三列，每列 = 圆点 + 名称 + 克数（挤在同一行）+ 下面一条细进度条。
 *
 * 和 [MacroProgressRows] 的关系：那个是「一栏一条、每栏占两行」的宽松版，三栏加起来 100dp 以上；
 * 这个把三栏并成一行、每栏只占一行半，总共约 24dp。**内容完全一样**
 * （条长都是 克数 ÷ 目标），只是排布更密。
 */
@Composable
fun MacroMiniRows(
    proteinG: Float,
    carbG: Float,
    fatG: Float,
    proteinGoal: Float,
    carbGoal: Float,
    fatGoal: Float,
    modifier: Modifier = Modifier,
    /** 0→1：入场进度（跟着主卡一起长出来） */
    progress: Float = 1f,
    barHeight: Dp = 6.dp,
    /** 摄入为 0：所有条子走灰色空轨 */
    empty: Boolean = false
) {
    val dark = LocalDarkTheme.current
    val track = if (dark) IntakeTrackDark else IntakeTrack
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MacroMiniCell("蛋白质", proteinG, proteinGoal, ProteinColor, dark, track, progress, barHeight, empty, Modifier.weight(1f))
        MacroMiniCell("碳水", carbG, carbGoal, CarbColor, dark, track, progress, barHeight, empty, Modifier.weight(1f))
        MacroMiniCell("脂肪", fatG, fatGoal, FatColor, dark, track, progress, barHeight, empty, Modifier.weight(1f))
    }
}

@Composable
private fun MacroMiniCell(
    name: String,
    grams: Float,
    goal: Float,
    baseColor: Color,
    dark: Boolean,
    track: Color,
    progress: Float,
    barHeight: Dp,
    empty: Boolean,
    modifier: Modifier
) {
    val color = macroColorIn(baseColor, dark)
    val raw = if (goal > 0f && !empty) (grams / goal).coerceIn(0f, 1f) else 0f
    val frac by animateFloatAsState(
        targetValue = raw,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "mini_$name"
    )
    val shown = frac * progress

    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(4.dp))
            Text(
                name,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
                // 三列各约 100dp，名称和克数挤一行。窄屏上宁可把名称略掉，也不让它换行把卡片顶高
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(3.dp))
            Text(
                if (goal > 0f) "${Format.grams(grams)}/${Format.grams(goal)}g" else "${Format.grams(grams)}g",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(barHeight / 2))
                .background(track)
        ) {
            if (shown > 0f) {
                Box(
                    Modifier
                        .fillMaxWidth(shown)
                        .height(barHeight)
                        .clip(RoundedCornerShape(barHeight / 2))
                        .background(color)
                )
            }
        }
    }
}

/** 图例：颜色点 + 名称 + 数值 */
@Composable
fun MacroLegend(
    proteinG: Float,
    carbG: Float,
    fatG: Float,
    modifier: Modifier = Modifier
) {
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(
            Triple("蛋白质", proteinG, ProteinColor),
            Triple("碳水", carbG, CarbColor),
            Triple("脂肪", fatG, FatColor)
        ).forEach { (name, g, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(4.dp))
                Text("$name ${Format.grams(g)}g", style = MaterialTheme.typography.labelMedium, color = onSurfaceVariant)
            }
        }
    }
}
