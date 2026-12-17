package com.healthdiary.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format

/**
 * 统一明细表的「一行」：行=日期，列=各项指标。
 * 数据报表与每周周报等时间维度都复用同一呈现，保证风格一致。
 */
data class ReportDayRow(
    val date: String,
    val intake: Float,      // 摄入 kcal
    val exercise: Float,    // 运动 kcal
    val gap: Float,         // 缺口 kcal（日总消耗 TDEE − 摄入；**不含运动**，见 Calculations.dailyGap）
    val weightKg: Float?,   // 当天体重
    val waterMl: Int,       // 喝水 ml
    val expense: Double,    // 开销 ¥（饮食价格 + 手动记账）
    // 收入 ¥：与 expense 同表并列，**不给默认值**——漏填要变成编译错误，
    // 而不是静默显示 0 让用户以为那天没收入
    val income: Double,
    val sleepMinutes: Int   // 夜间+小睡总时长
)

private val DateColW = 92.dp
private val MetricColW = 96.dp

private data class ColumnSpec(val name: String, val unit: String)

private val COLUMNS = listOf(
    ColumnSpec("摄入", "kcal"),
    ColumnSpec("运动", "kcal"),
    ColumnSpec("缺口", "kcal"),
    ColumnSpec("体重", "kg"),
    ColumnSpec("喝水", "L"),
    ColumnSpec("开销", "¥"),
    ColumnSpec("收入", "¥"),
    ColumnSpec("睡眠", "")
)

/**
 * 统一明细表格：左上固定「日期」列，右侧各指标列共享横向滚动（表头 + 每行对齐）。
 * 空指标显示 “—”。调用方自行决定包裹卡片与空态文案。
 */
@Composable
fun DailyMetricTable(rows: List<ReportDayRow>) {
    val hScroll = rememberScrollState()
    val variant = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.fillMaxWidth()) {
        // 表头
        Row(Modifier.padding(bottom = 4.dp)) {
            Box(Modifier.width(DateColW), contentAlignment = Alignment.Center) {
                Text("日期", style = MaterialTheme.typography.labelMedium, color = variant)
            }
            Row(
                Modifier.horizontalScroll(hScroll),
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                COLUMNS.forEach { col ->
                    Column(Modifier.width(MetricColW), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(col.name, style = MaterialTheme.typography.labelMedium, color = variant)
                        if (col.unit.isNotEmpty()) {
                            Text(col.unit, style = MaterialTheme.typography.labelSmall, color = variant)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant)) { }

        // 数据行（行=日期）
        rows.forEach { row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(DateColW), contentAlignment = Alignment.Center) {
                    Text(
                        DateUtils.display(row.date),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    Modifier.horizontalScroll(hScroll),
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    MetricCell(Format.kcal(row.intake).takeIf { row.intake > 0f } ?: "—")
                    MetricCell(Format.kcal(row.exercise).takeIf { row.exercise > 0f } ?: "—")
                    MetricCell(
                        Format.kcal(row.gap).takeIf { row.gap != 0f } ?: "—",
                        tint = when {
                            row.gap > 0f -> MaterialTheme.colorScheme.primary
                            row.gap < 0f -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    MetricCell(row.weightKg?.let { Format.weight(it) } ?: "—")
                    MetricCell((row.waterMl / 1000f).let { if (row.waterMl > 0) Format.num(it, 1) else "—" })
                    MetricCell(row.expense.let { if (it > 0.0) "¥${Format.money(it)}" else "—" })
                    MetricCell(
                        row.income.let { if (it > 0.0) "+¥${Format.money(it)}" else "—" },
                        tint = if (row.income > 0.0) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MetricCell(row.sleepMinutes.let { if (it > 0) Format.hm(it) else "—" })
                }
            }
        }
    }
}

@Composable
private fun MetricCell(
    text: String,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Box(Modifier.width(MetricColW), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1)
    }
}
