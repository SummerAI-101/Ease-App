package com.healthdiary.app.ui.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.data.entity.ProfileEntity
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.DesignSegments
import com.healthdiary.app.ui.components.DesignDateField
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.PosterShare
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun BodyDataShareSheet(
    records: List<BodyRecordEntity>,
    deltaByDate: Map<String, Float>,
    heightCm: Float,
    profile: ProfileEntity?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val today = remember { LocalDate.now() }
    var start by remember { mutableStateOf(today.withDayOfMonth(1)) }
    var end by remember { mutableStateOf(today) }
    var view by remember { mutableIntStateOf(0) }
    var month by remember(start, end) { mutableStateOf(YearMonth.from(end)) }
    var chartEnd by remember(start, end) { mutableStateOf(end) }
    var sharing by remember { mutableStateOf(false) }
    val weights = remember(records, start, end) {
        records.associateBy { it.date }.values.mapNotNull { record ->
            val day = runCatching { LocalDate.parse(record.date) }.getOrNull()
            if (day == null || day < start || day > end ||
                !record.weightKg.isFinite() || record.weightKg <= 0f) null else day to record
        }.sortedBy { it.first }
    }
    val daysByWeight = remember(weights) { weights.associate { (date, record) -> date to record.weightKg } }
    val chartStart = maxOf(start, chartEnd.minusDays(89))
    val visibleStart = if (view == 0) chartStart else maxOf(start, month.atDay(1))
    val visibleEnd = if (view == 0) chartEnd else minOf(end, month.atEndOfMonth())
    val visibleWeights = remember(weights, visibleStart, visibleEnd) {
        weights.filter { it.first in visibleStart..visibleEnd }
    }
    val visibleRecords = remember(records, visibleStart, visibleEnd) {
        val dates = visibleStart.toString()..visibleEnd.toString()
        records.filter { it.date in dates }
    }
    val colors = MaterialTheme.colorScheme
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("分享身体数据", style = MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DesignDateField(start.toString(), { if (!sharing) {
                    start = LocalDate.parse(it)
                    end = maxOf(start, end)
                } }, Modifier.weight(1f), title = "开始日期")
                DesignDateField(end.toString(), { if (!sharing) {
                    end = LocalDate.parse(it)
                    start = minOf(start, end)
                } }, Modifier.weight(1f), title = "结束日期")
            }
            DesignSegments(listOf("趋势图", "日历"), view, { if (!sharing) view = it })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(enabled = !sharing && visibleStart > start, onClick = {
                    if (view == 0) chartEnd = chartStart.minusDays(1) else month = month.minusMonths(1)
                }) { Text(if (view == 0) "上一段" else "上个月") }
                TextButton(enabled = !sharing && visibleEnd < end, onClick = {
                    if (view == 0) {
                        val daysFromEnd = ChronoUnit.DAYS.between(chartEnd, end)
                        chartEnd = chartEnd.plusDays(if (daysFromEnd % 90 == 0L) 90L else daysFromEnd % 90)
                    } else month = month.plusMonths(1)
                }) { Text(if (view == 0) "下一段" else "下个月") }
            }
            Column(
                Modifier.fillMaxWidth().drawWithContent {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                }.clip(RoundedCornerShape(20.dp)).background(colors.surface)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("身体数据", style = MaterialTheme.typography.titleMedium)
                    Text("Ease", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                }
                Text(if (visibleStart == visibleEnd) "$visibleEnd" else "$visibleStart 至 $visibleEnd", color = colors.onSurfaceVariant)
                BodyShareMetrics(visibleWeights.lastOrNull()?.second?.weightKg, visibleRecords, heightCm, profile)
                if (visibleWeights.isEmpty()) {
                    Text("这段时间暂无体重记录", color = colors.onSurfaceVariant)
                }
                if (view == 1) BodyShareCalendar(month, daysByWeight, deltaByDate, today)
                else if (visibleWeights.isNotEmpty()) BodyShareTrend(visibleWeights, visibleStart, visibleEnd)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                com.healthdiary.app.ui.components.EaseSecondaryButton(
                    label = if (sharing) "处理中…" else "保存到相册",
                    onClick = {
                        sharing = true
                        scope.launch {
                            try {
                                val bitmap = runCatching { layer.toImageBitmap().asAndroidBitmap() }.getOrNull()
                                val saved = bitmap?.let {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            com.healthdiary.app.ui.collage.saveCollageToGallery(context, it)
                                        }
                                    } finally {
                                        it.recycle()
                                    }
                                } == true
                                if (saved) EaseToast.showSuccess("已保存到相册")
                                else EaseToast.showError("保存失败 请检查相册权限")
                            } finally {
                                sharing = false
                            }
                        }
                    },
                    enabled = visibleWeights.isNotEmpty() && !sharing,
                    modifier = Modifier.weight(1f)
                )
                EasePrimaryButton(
                    label = if (sharing) "正在生成…" else "系统分享",
                    onClick = {
                        sharing = true
                        scope.launch {
                            try {
                                val bitmap = runCatching { layer.toImageBitmap().asAndroidBitmap() }.getOrNull()
                                val file = bitmap?.let {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            PosterShare.writeToCache(context, it, "body_data")
                                        }
                                    } finally {
                                        it.recycle()
                                    }
                                }
                                if (file == null || !PosterShare.shareCached(context, file)) EaseToast.showError("分享图片失败")
                            } finally {
                                sharing = false
                            }
                        }
                    },
                    enabled = visibleWeights.isNotEmpty() && !sharing,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BodyShareMetrics(weight: Float?, records: List<BodyRecordEntity>, heightCm: Float, profile: ProfileEntity?) {
    val colors = MaterialTheme.colorScheme
    val height = heightCm.takeIf { it > 0f }
    val bmi = if (weight != null && height != null) weight / ((height / 100f) * (height / 100f)) else null
    val adult = profile?.takeIf { it.age >= 18 && it.gender in setOf("男", "女") }
    val bmiLevel = if (adult == null) null else BmiLevels.firstOrNull { bmi != null && it.matches(bmi) }
    val measuredFat = records.lastOrNull { it.bodyFatPct != null }?.bodyFatPct
    val estimate = if (measuredFat == null && bmi != null && adult != null) {
        Calculations.bodyFatPercentage(bmi, adult.age, adult.gender).takeIf { it in 0f..100f }
    } else null
    val waist = records.lastOrNull { it.waistCm != null }?.waistCm
    val chestRows = records.filter { it.chestCm != null }.asReversed().distinctBy { it.date }
    val chest = chestRows.firstOrNull()?.chestCm
    val chestChange = chest?.let { current -> chestRows.getOrNull(1)?.chestCm?.let { current - it } }
        ?.takeIf { kotlin.math.abs(it) >= .05f }
    val fatHigh = adult != null && measuredFat != null && measuredFat > if (adult.gender == "男") 25f else 30f
    val waistHigh = adult != null && waist != null && waist >= if (adult.gender == "男") 85f else 80f
    val metrics = listOf(
        BodyShareMetric("BMI", bmi, "", bmiLevel?.name, bmiLevel?.color),
        BodyShareMetric(if (estimate != null) "体脂率（估算）" else "体脂率", measuredFat ?: estimate, "%",
            if (fatHigh) "偏高" else null, if (fatHigh) colors.error else null),
        BodyShareMetric("腰围", waist, " cm", if (waistHigh) "偏高" else null, if (waistHigh) colors.error else null),
        BodyShareMetric("胸围", chest, " cm", chestChange?.let {
            (if (it > 0) "↑" else "↓") + Format.weight(kotlin.math.abs(it)) + " cm"
        }, chestChange?.let { colors.primary })
    )
    HorizontalDivider(color = colors.outlineVariant.copy(alpha = .55f))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("体重", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Text(weight?.let { "${Format.weight(it)} kg" } ?: "—", style = MaterialTheme.typography.headlineSmall)
            Text("身高  " + (height?.let { "${Format.weight(it)} cm" } ?: "—"),
                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        Column(Modifier.weight(1.65f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            metrics.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { metric ->
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(metric.label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            Text(metric.value?.let { Format.weight(it) + metric.unit } ?: "—",
                                style = MaterialTheme.typography.titleSmall, color = metric.color ?: colors.onSurface)
                            metric.status?.let { Text(it, style = MaterialTheme.typography.labelSmall,
                                color = metric.color ?: colors.onSurfaceVariant) }
                        }
                    }
                }
            }
        }
    }
    HorizontalDivider(color = colors.outlineVariant.copy(alpha = .55f))
}

private data class BodyShareMetric(val label: String, val value: Float?, val unit: String,
    val status: String? = null, val color: Color? = null)

@Composable
private fun BodyShareTrend(weights: List<Pair<LocalDate, BodyRecordEntity>>, start: LocalDate, end: LocalDate) {
    val colors = MaterialTheme.colorScheme
    val low = weights.minOf { it.second.weightKg }
    val high = weights.maxOf { it.second.weightKg }
    val step = maxOf((high - low) / 2, 0.5f)
    val middle = (low + high) / 2
    val days = ChronoUnit.DAYS.between(start, end)
    val style = MaterialTheme.typography.labelSmall
    Text("体重（kg）", style = style, color = colors.onSurfaceVariant)
    Row(Modifier.fillMaxWidth()) {
        Column(Modifier.height(148.dp).width(40.dp), verticalArrangement = Arrangement.SpaceBetween) {
            for (value in listOf(middle + step, middle, middle - step)) {
                Text(Format.weight(value), style = style, color = colors.onSurfaceVariant)
            }
        }
        Canvas(Modifier.weight(1f).height(148.dp).padding(top = 6.dp, bottom = 6.dp, end = 4.dp)) {
            for (index in 0..2) {
                val y = size.height * index / 2
                drawLine(if (index == 2) colors.outline else colors.outlineVariant, Offset(0f, y), Offset(size.width, y))
            }
            drawLine(colors.outline, Offset.Zero, Offset(0f, size.height))
            val points = weights.map { (date, record) ->
                val x = if (days == 0L) 0.5f else ChronoUnit.DAYS.between(start, date).toFloat() / days
                val y = (middle + step - record.weightKg) / (step * 2f)
                Offset(size.width * x, size.height * y)
            }
            points.zipWithNext().forEach { (a, b) -> drawLine(colors.primary, a, b, 1.5.dp.toPx()) }
            points.forEach { drawCircle(colors.primary, (if (points.size > 30) 1.dp else 2.dp).toPx(), it) }
        }
    }
    val ticks = if (days >= 7) listOf(start, start.plusDays(days / 2), end) else listOf(start, end).distinct()
    Row(Modifier.fillMaxWidth().padding(start = 40.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        ticks.forEach { Text("${it.monthValue}/${it.dayOfMonth}", style = style, color = colors.onSurfaceVariant) }
    }
    Text("时间", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = style, color = colors.onSurfaceVariant)
}

@Composable
private fun BodyShareCalendar(month: YearMonth, weights: Map<LocalDate, Float>, deltas: Map<String, Float>, today: LocalDate) {
    val colors = MaterialTheme.colorScheme
    val first = month.atDay(1)
    val leading = first.dayOfWeek.value - 1
    Text("体重日历（kg）", style = MaterialTheme.typography.labelLarge)
    Row(Modifier.fillMaxWidth()) {
        listOf("一", "二", "三", "四", "五", "六", "日").forEach {
            Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
        }
    }
    for (week in 0 until (leading + month.lengthOfMonth() + 6) / 7) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (weekday in 0..6) {
                val day = week * 7 + weekday - leading + 1
                val date = day.takeIf { it in 1..month.lengthOfMonth() }?.let(month::atDay)
                val weight = weights[date]
                BodyCalendarCell(Modifier.weight(1f), date?.dayOfMonth, weight,
                    if (weight == null) null else deltas[date.toString()], selected = false,
                    isToday = date == today, inPeriod = false)
            }
        }
    }
}
