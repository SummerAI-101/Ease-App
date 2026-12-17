package com.healthdiary.app.ui.water

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.healthdiary.app.R
import com.healthdiary.app.data.dao.DrinkShare
import com.healthdiary.app.data.dao.WaterDailyTotal
import com.healthdiary.app.ui.components.DesignSegments
import com.healthdiary.app.ui.components.CalorieBarChart
import com.healthdiary.app.ui.components.EmptyArt
import com.healthdiary.app.ui.components.EmptyStateArt
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.fillRange
import com.healthdiary.app.util.Format

/** 咖啡因参考线：一杯美式约 120mg，这里取 200mg 作为「偏多」的视觉锚点 */
private const val CAFFEINE_REFERENCE_MG = 200

/**
 * 喝水模块的「统计」页。
 *
 * 三块：频率趋势 → 咖啡因 → 饮品占比。
 * **区间内一条记录都没有时整页只显示插画空态**——留三张空白图表比什么都不显示更糟，
 * 用户会以为图坏了。
 */
@Composable
fun WaterStatsTab(
    rangeDays: Int,
    onRangeChange: (Int) -> Unit,
    frequency: List<WaterDailyTotal>,
    dailyCaffeine: List<WaterDailyTotal>,
    shares: List<DrinkShare>,
    rangeCount: Int,
    enter: State<Float>,
    modifier: Modifier = Modifier
) {
    val emptyMessage = stringResource(R.string.water_stats_empty)
    val freqSeries = fillRange(rangeDays, frequency.associate { it.date to it.total })
    val caffeineSeries = fillRange(rangeDays, dailyCaffeine.associate { it.date to it.total })
    val totalMl = shares.sumOf { it.totalMl }
    val totalCaffeine = shares.sumOf { it.totalCaffeine }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = com.healthdiary.app.ui.components.LocalGlassHeaderTopInset.current.coerceAtLeast(4.dp), bottom = 24.dp + com.healthdiary.app.ui.components.LocalBottomGlassOverlap.current),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            DesignSegments(
                labels = listOf("近 7 天", "近 30 天"),
                selected = if (rangeDays == 7) 0 else 1,
                onSelect = { onRangeChange(if (it == 0) 7 else 30) },
                modifier = Modifier.padding(vertical = 2.dp).enterStagger(enter, index = 0, riseDp = 8.dp)
            )
        }

        if (rangeCount == 0) {
            item {
                SoftCard(modifier = Modifier.enterStagger(enter, index = 1, riseDp = 8.dp)) {
                    EmptyStateArt(
                        art = EmptyArt.CUP,
                        text = emptyMessage,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                }
            }
        } else {
            item {
                SoftCard(modifier = Modifier.enterStagger(enter, index = 1, riseDp = 8.dp)) {
                    SectionTitle("频率趋势", "近 $rangeDays 天 · 共 $rangeCount 次")
                    Spacer(Modifier.height(10.dp))
                    // target 传负数：CalorieBarChart 的守卫是 `target in 0f..maxValue`，
                    // 传 0f 会在基线处多画一条没意义的虚线
                    CalorieBarChart(
                        daily = freqSeries,
                        target = -1f,
                        grow = enter.value,
                        emptyMessage = emptyMessage,
                        animateChanges = true
                    )
                }
            }

            item {
                SoftCard(modifier = Modifier.enterStagger(enter, index = 2, riseDp = 8.dp)) {
                    SectionTitle("咖啡因", "合计 ${totalCaffeine} mg")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "只统计通过饮水记录摄入的咖啡因（咖啡、茶这类需要先在快捷卡片里设置含量）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    CaffeineBarChart(
                        daily = caffeineSeries,
                        referenceMg = CAFFEINE_REFERENCE_MG,
                        grow = enter.value
                    )
                }
            }

            item {
                SoftCard(modifier = Modifier.enterStagger(enter, index = 3, riseDp = 8.dp)) {
                    SectionTitle("饮品占比")
                    Spacer(Modifier.height(12.dp))
                    when {
                        // 只有一种饮品时，100% 的单色圆环什么都没说明——换成一张数字卡
                        shares.size == 1 -> SingleDrinkCard(
                            name = shares.first().drinkName,
                            totalMl = shares.first().totalMl,
                            caffeineMg = shares.first().totalCaffeine
                        )
                        else -> DrinkDonut(shares = shares, reveal = enter.value)
                    }
                }
            }
        }
    }
}

/** 单一饮品时的降级卡：不做圆环，只把「喝了多少」讲清楚 */
@Composable
private fun SingleDrinkCard(name: String, totalMl: Int, caffeineMg: Int) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Text(
            if (name == "水") "这段时间只喝了水" else "这段时间只喝了「${name}」",
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            RollingNumber(
                value = totalMl / 1000.0,
                identity = name,
                formatter = { Format.num(it.toFloat(), 1) },
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                " L · 合计 ${totalMl} ml",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (caffeineMg > 0) {
            Spacer(Modifier.height(4.dp))
            Text(
                "咖啡因合计 $caffeineMg mg",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "多记几种饮品后 · 这里会显示占比圆环",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        )
    }
}
