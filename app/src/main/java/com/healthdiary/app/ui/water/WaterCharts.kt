package com.healthdiary.app.ui.water

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.dao.DrinkShare
import com.healthdiary.app.ui.components.DrinkKind
import com.healthdiary.app.ui.components.DrinkVisuals
import com.healthdiary.app.ui.components.rememberChartValues
import com.healthdiary.app.ui.theme.AccentTarget
import com.healthdiary.app.ui.theme.CaffeineColor
import com.healthdiary.app.ui.theme.WaterColor
import com.healthdiary.app.util.Format

private val WaterShades = listOf(
    Color(0xFF2360A2), Color(0xFF75B9E8), Color(0xFF3C5A9F),
    Color(0xFFA1CAE9), Color(0xFF327DC0), Color(0xFF58A2D9)
)
private val MilkTeaShades = listOf(
    Color(0xFFB67537), Color(0xFFE4B776), Color(0xFF8E502E),
    Color(0xFFDAA352), Color(0xFFA16036), Color(0xFFF0C58B)
)
private val OtherDrinkShades = listOf(
    AccentTarget, Color(0xFF64449B), Color(0xFFB592DE), Color(0xFF874DAD),
    Color(0xFFCAADEC), Color(0xFF945BCA), Color(0xFFA368B5)
)

private val PlainWaterNames = setOf(
    "水", "温水", "热水", "冰水", "常温水", "凉水", "开水", "自来水", "过滤水", "直饮水", "泉水",
    "农夫山泉", "怡宝", "百岁山", "景田", "娃哈哈", "纯悦", "water"
)
private val PlainWaterLabels = listOf(
    "白开", "矿泉水", "纯净水", "饮用水", "天然水", "山泉水", "瓶装水", "桶装水", "蒸馏水",
    "mineral water", "spring water", "purified water", "drinking water", "bottled water"
)
private val DrinkVolumeSuffix = Regex("""\s*\d+(?:\.\d+)?\s*(?:ml|l|毫升|升)$""", RegexOption.IGNORE_CASE)
private val MilkTeaLabels = listOf("奶茶", "奶绿", "奶乌", "奶盖茶", "milk tea", "bubble tea", "boba")
private val MilkTeaAssets = setOf("assam_500", "chagee_boya", "mixue_jasmine_milk")

private fun usesWaterPalette(name: String): Boolean {
    val kind = DrinkVisuals.kindOf(name)
    if (kind != DrinkKind.WATER && kind != DrinkKind.OTHER) return false
    val label = name.trim().replace(DrinkVolumeSuffix, "").trim().lowercase()
    return label in PlainWaterNames || PlainWaterLabels.any { it in label }
}

private fun drinkSharePalette(name: String): List<Color> = when {
    usesWaterPalette(name) -> WaterShades
    MilkTeaLabels.any { name.contains(it, ignoreCase = true) } || drinkPreset(name)?.asset in MilkTeaAssets -> MilkTeaShades
    else -> OtherDrinkShades
}

/** 同类饮品使用同一色系，圆环和图例共用每种饮品的颜色。 */
internal fun drinkShareColors(names: Collection<String>): Map<String, Color> {
    val (water, namedDrinks) = names.toSortedSet().partition { it.trim() == "水" }
    return buildMap {
        water.forEach { put(it, WaterColor) }
        namedDrinks.groupBy(::drinkSharePalette).forEach { (palette, group) ->
            val shades = if (group.size <= palette.size) palette else {
                val darkest = palette.minBy { it.red + it.green + it.blue }
                val lightest = palette.maxBy { it.red + it.green + it.blue }
                List(group.size) { index -> lerp(darkest, lightest, index.toFloat() / group.lastIndex) }
            }
            group.forEachIndexed { index, name -> put(name, shades[index]) }
        }
    }
}

/**
 * 咖啡因摄入柱状图（mg/天）。
 *
 * 网格线**统一为虚线**——本项目图表里实线只留给基线，
 * 横向的网格/参考线一律 `onSurfaceVariant 55% + 8/8 虚线`（与 `CalorieBarChart`
 * 的目标线同一套数值）。以前实线虚线混用，同一张图里两种线语义上分不清。
 *
 * @param referenceMg 参考上限（默认 200mg），超出那根柱标成提示色
 */
@Composable
fun CaffeineBarChart(
    daily: List<Pair<String, Float>>,
    modifier: Modifier = Modifier,
    referenceMg: Int = 200,
    grow: Float = 1f
) {
    val bar = CaffeineColor
    val over = MaterialTheme.colorScheme.error
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val textMeasurer = rememberTextMeasurer()

    // 纵轴按实际数据取高；参考线一起算进去，否则 200mg 的线经常画在图外面
    val maxValue = (daily.maxOfOrNull { it.second } ?: 0f)
        .coerceAtLeast(referenceMg.toFloat())
        .coerceAtLeast(1f)

    Column(modifier.fillMaxWidth()) {
        if (daily.isEmpty() || daily.all { it.second <= 0f }) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "本时段没有含咖啡因的饮品",
                    style = MaterialTheme.typography.bodyLarge,
                    color = onSurfaceVariant
                )
            }
        } else {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                val topPad = 18.dp.toPx()
                val bottomPad = 18.dp.toPx()
                val chartH = size.height - topPad - bottomPad
                val baseline = topPad + chartH
                val n = daily.size
                val slotW = size.width / n
                val barW = (slotW * 0.62f).coerceIn(3.dp.toPx(), 20.dp.toPx())
                fun yAt(v: Float): Float = baseline - chartH * (v / maxValue).coerceIn(0f, 1f)

                // ---- 网格：三条虚线（统一虚线，不用实线）----
                listOf(0.25f, 0.5f, 0.75f).forEach { f ->
                    val y = baseline - chartH * f
                    drawLine(
                        color = onSurfaceVariant.copy(alpha = 0.18f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                    )
                }

                // 基线是唯一一条实线
                drawLine(surfaceVariant, Offset(0f, baseline), Offset(size.width, baseline), 1.dp.toPx())

                daily.forEachIndexed { i, (_, mg) ->
                    if (mg > 0f && grow > 0.001f) {
                        val h = ((baseline - yAt(mg)) * grow.coerceIn(0f, 1f))
                            .coerceAtLeast(2.dp.toPx())
                        drawRoundRect(
                            color = if (mg > referenceMg) over else bar,
                            topLeft = Offset(i * slotW + (slotW - barW) / 2f, baseline - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(2.dp.toPx())
                        )
                    }
                }

                // ---- 参考上限：与网格同为虚线，但用主题色 + 右侧标签区分 ----
                val refY = yAt(referenceMg.toFloat())
                drawLine(
                    color = bar.copy(alpha = 0.85f),
                    start = Offset(0f, refY),
                    end = Offset(size.width, refY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                )
                val layout = textMeasurer.measure(
                    AnnotatedString("参考 ${referenceMg}mg"),
                    style = TextStyle(fontSize = 9.sp, color = bar)
                )
                drawText(
                    layout,
                    topLeft = Offset(
                        size.width - layout.size.width,
                        (refY - layout.size.height - 2.dp.toPx()).coerceAtLeast(0f)
                    )
                )

                // 30 天全标会糊，隔 5 天标一个（首尾一定标）
                val step = if (n <= 7) 1 else 5
                daily.forEachIndexed { i, (date, _) ->
                    if (i % step == 0 || i == n - 1) {
                        val l = textMeasurer.measure(
                            AnnotatedString(date.substring(5).replace('-', '/')),
                            style = TextStyle(fontSize = 9.sp, color = onSurfaceVariant)
                        )
                        val x = (i * slotW + (slotW - l.size.width) / 2f)
                            .coerceIn(0f, (size.width - l.size.width).coerceAtLeast(0f))
                        drawText(l, topLeft = Offset(x, baseline + 4.dp.toPx()))
                    }
                }
            }
        }
    }
}

/**
 * 各饮品份量占比圆环（几何与 `MacroPieChart` 完全一致：116dp / 18dp 描边 / -90° 起）。
 *
 * ⚠️ **调用方要先保证饮品数 ≥ 2**：只有一种饮品时 100% 单色圆环没有任何信息量，
 * 应该换成一张数字卡（见 `WaterStatsTab`）。
 *
 * @param reveal 0→1 的扫描进度，由页面入场时间轴驱动
 */
@Composable
fun DrinkDonut(
    shares: List<DrinkShare>,
    modifier: Modifier = Modifier,
    reveal: Float = 1f
) {
    val variant = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface

    val totalMl = shares.sumOf { it.totalMl }.coerceAtLeast(1)
    val amounts = remember(shares) { shares.associate { it.drinkName to it.totalMl.toFloat() } }
    val colors = remember(amounts.keys) { drinkShareColors(amounts.keys) }
    val displayed = rememberChartValues(amounts, animateMembership = true)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(116.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 18.dp.toPx()
                drawCircle(color = variant, style = Stroke(width = stroke))
                if (reveal <= 0.02f) return@Canvas
                val frame = displayed.value
                val order = frame.keys.sorted()
                val total = order.sumOf { (frame[it] ?: 0f).toDouble() }.toFloat().coerceAtLeast(1f)
                var start = -90f
                order.forEach { name ->
                    val full = (frame[name] ?: 0f) / total * 360f
                    if (full > .1f) {
                        drawArc(
                            color = colors[name] ?: drinkSharePalette(name).first(),
                            startAngle = start,
                            sweepAngle = full * reveal.coerceIn(0f, 1f),
                            useCenter = false,
                            topLeft = Offset(stroke / 2, stroke / 2),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        start += full
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    Format.num(displayed.value.let { frame ->
                        frame.keys.sumOf { (frame[it] ?: 0f).toDouble() }.toFloat() / 1000f
                    }, 1),
                    style = MaterialTheme.typography.titleLarge,
                    color = onSurface
                )
                Text("总饮水 L", style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            shares.forEach { s ->
                val pct = (s.totalMl.toFloat() / totalMl * 100).toInt()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(colors.getValue(s.drinkName))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(s.drinkName, style = MaterialTheme.typography.labelMedium, color = onSurfaceVariant)
                    Spacer(Modifier.width(14.dp))
                    Text("${s.totalMl}ml", style = MaterialTheme.typography.labelMedium, color = onSurface)
                    Spacer(Modifier.width(6.dp))
                    Text("${pct}%", style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                }
            }
        }
    }
}
