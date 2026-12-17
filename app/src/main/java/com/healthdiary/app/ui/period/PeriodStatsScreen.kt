package com.healthdiary.app.ui.period

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.EmptyArt
import com.healthdiary.app.ui.components.EmptyStateArt
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.privacy.PrivacyGate
import com.healthdiary.app.ui.privacy.PrivacyScope
import com.healthdiary.app.ui.theme.PeriodCoral
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.period.PeriodPredictor
import com.healthdiary.app.util.period.PeriodTrend
import com.healthdiary.app.util.period.PeriodSpan

/** 趋势 → 文案 */
private fun trendLabel(trend: PeriodTrend): String = when (trend) {
    PeriodTrend.LENGTHENING -> "最近几个月周期在变长"
    PeriodTrend.SHORTENING -> "最近几个月周期在变短"
    PeriodTrend.STABLE -> "最近几个月周期比较稳定"
    PeriodTrend.UNKNOWN -> "还看不出趋势"
}

private fun trendHint(trend: PeriodTrend): String = when (trend) {
    PeriodTrend.LENGTHENING, PeriodTrend.SHORTENING ->
        "拿最近 3 个周期的平均长度和更早的比，差 ${PeriodPredictor.TREND_THRESHOLD_DAYS.toInt()} 天以上才算变化。"
    PeriodTrend.STABLE -> "最近 3 个周期和更早的相比，平均长度变化在 ${PeriodPredictor.TREND_THRESHOLD_DAYS.toInt()} 天以内。"
    PeriodTrend.UNKNOWN -> "至少需要 ${PeriodPredictor.TREND_MIN_CYCLES} 个完整周期才谈得上趋势。"
}

/**
 * 周期记录的统计**页内 Tab**（与「记录」并列，见 `PeriodContent` 的 `PageBottomTabs`）。
 *
 * 结构沿用亲密/喝水统计页：关键数字 → 趋势 → 分项。没有任何记录时整页只显示插画空态。
 *
 * 这里**不再自己套 PrivacyGate 与 SubTopBar**：它现在是主页的一个 tab，
 * 门与顶栏都由外层 [PeriodCalendarScreen] 统一提供。
 * 冷启动直达本页的情况因此也不存在了——整个模块只有一条路由。
 */
@Composable
fun PeriodStatsTab(container: AppContainer) {
    val vm: PeriodStatsViewModel = viewModel { PeriodStatsViewModel(container) }
    val ui by vm.uiState.collectAsStateWithLifecycle()
    val enter = rememberEnterProgressState(identity = Unit)

    val stats = ui.stats

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
            if (stats == null || stats.spans.isEmpty()) {
                item {
                    SoftCard {
                        EmptyStateArt(
                            art = EmptyArt.MOON,
                            text = "还没有经期记录",
                            accent = PeriodCoral,
                            modifier = Modifier.padding(vertical = 20.dp)
                        )
                    }
                }
            } else {
                item {
                    SoftCard(modifier = Modifier.enterStagger(enter, index = 0, riseDp = 8.dp)) {
                        SectionTitle("平均周期与经期")
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            BigStat(
                                label = "平均周期",
                                value = stats.avgCycleDays,
                                suffix = "天",
                                identity = "cycle"
                            )
                            BigStat(
                                label = "平均经期",
                                value = stats.avgPeriodDays,
                                suffix = "天",
                                identity = "period"
                            )
                        }
                        if (stats.insufficient) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "完整周期还不到 ${PeriodPredictor.MIN_INTERVALS} 个，这两个数字会随记录继续变化。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (stats.irregular) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "已排除 ${stats.excludedCycles} 个明显异常的周期" +
                                    "（参与平均的是 ${stats.retainedCycles} 个）。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    SoftCard(modifier = Modifier.enterStagger(enter, index = 1, riseDp = 8.dp)) {
                        SectionTitle("趋势")
                        Spacer(Modifier.height(8.dp))
                        Text(
                            trendLabel(ui.trend),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            trendHint(ui.trend),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (ui.symptomFrequencies.isNotEmpty()) {
                    item {
                        SoftCard(modifier = Modifier.enterStagger(enter, index = 2, riseDp = 8.dp)) {
                            SectionTitle("症状出现频率", "按周期统计")
                            Spacer(Modifier.height(10.dp))
                            ui.symptomFrequencies.forEach { freq ->
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        freq.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        "${freq.percent}%",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PeriodCoral
                                    )
                                    Text(
                                        "  (${freq.cyclesWithSymptom}/${freq.totalCycles} 次)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "分母是「有几次经期」，不是天数——说的是多少次经期里出现过这个症状。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    SoftCard(modifier = Modifier.enterStagger(enter, index = 3, riseDp = 8.dp)) {
                        SectionTitle("最近几次经期")
                        Spacer(Modifier.height(10.dp))
                        ui.recentSpans.forEach { span -> SpanRow(span) }
                    }
                }
            }
    }
}

@Composable
private fun BigStat(label: String, value: Int, suffix: String, identity: Any) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            RollingNumber(
                value = value.toDouble(),
                identity = identity,
                formatter = { it.toInt().toString() },
                style = MaterialTheme.typography.headlineSmall,
                color = PeriodCoral
            )
            Text(
                " $suffix",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SpanRow(span: PeriodSpan) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            DateUtils.display(span.start),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Text(
            "持续 ${span.days} 天",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
