package com.healthdiary.app.ui.stool

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.icons.TabIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.AccentOk
import com.healthdiary.app.ui.theme.StoolBrown
import com.healthdiary.app.util.DateUtils
import java.util.Locale

/**
 * 肠道健康测评页：
 * 直接根据排便记录自动反映肠道状态，无需手动填写问卷；没有任何记录时显示「无」。
 */
@Composable
fun GutAssessmentScreen(container: AppContainer, navController: NavController) {
    val vm: GutAssessmentViewModel = viewModel { GutAssessmentViewModel(container) }
    val analysis by vm.analysis.collectAsStateWithLifecycle()
    val enter = rememberEnterProgressState(identity = analysis != null)
    val listState = rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    val errorColor = MaterialTheme.colorScheme.error

    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "肠道健康测评",
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 24.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val report = analysis
            if (report == null) {
                item {
                    SoftCard(modifier = Modifier.enterStagger(enter, index = 0, riseDp = 8.dp)) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(AccentOk.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(TabIcons.LeafFilled, null, Modifier.size(26.dp), tint = AccentOk)
                            }
                            Text(
                                "记录后自动生成测评",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "无需手动答题。当你记下排便的形态、颜色与时间后，这里会自动为你梳理近 30 天的肠道状态。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                            ) {
                                listOf("形态分布", "颜色观察", "排便节律").forEach { dim ->
                                    Box(
                                        Modifier
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                            .padding(horizontal = 11.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            dim,
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            EasePrimaryButton(
                                label = "去记录一次便便",
                                onClick = { navController.navigate(Routes.stoolAdd(DateUtils.today())) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            } else {
                val badgeColor = when {
                    report.alertColorLabels.isNotEmpty() -> errorColor
                    report.score >= 80 -> AccentOk
                    report.score >= 60 -> StoolBrown
                    else -> Color(0xFFD97706)
                }

                item {
                    SoftCard(modifier = Modifier.enterStagger(enter, index = 0, riseDp = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "${report.score}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    report.levelLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "${report.windowLabel} · 共 ${report.totalCount} 次记录（${report.recordedDays} 天）",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            report.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                item {
                    SoftCard(modifier = Modifier.enterStagger(enter, index = 1, riseDp = 8.dp)) {
                        SectionTitle("形态分布", "布里斯托 1–7 型")
                        Spacer(Modifier.height(10.dp))
                        GutMetricBar(
                            label = "理想形态（3–4 型）",
                            valueText = "${report.idealShapeCount} 次 · ${report.idealShapePercent}%",
                            progress = report.idealShapePercent / 100f,
                            color = AccentOk
                        )
                        Spacer(Modifier.height(10.dp))
                        GutMetricBar(
                            label = "偏硬（1–2 型）",
                            valueText = "${report.hardShapeCount} 次 · ${report.hardShapePercent}%",
                            progress = report.hardShapePercent / 100f,
                            color = StoolBrown
                        )
                        Spacer(Modifier.height(10.dp))
                        GutMetricBar(
                            label = "偏软 / 偏稀（5–7 型）",
                            valueText = "${report.looseShapeCount} 次 · ${report.looseShapePercent}%",
                            progress = report.looseShapePercent / 100f,
                            color = Color(0xFFD97706)
                        )
                    }
                }

                item {
                    SoftCard(modifier = Modifier.enterStagger(enter, index = 2, riseDp = 8.dp)) {
                        SectionTitle("颜色与频次")
                        Spacer(Modifier.height(10.dp))
                        GutMetricBar(
                            label = "常见正常颜色（棕系）",
                            valueText = "${report.normalColorCount} 次 · ${report.normalColorPercent}%",
                            progress = report.normalColorPercent / 100f,
                            color = AccentOk
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "平均频率",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "约 ${String.format(Locale.ROOT, "%.1f", report.avgPerWeek)} 次 / 周",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (report.alertColorLabels.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.08f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(EaseIcons.Info, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                Text(
                                    "记录中出现过 ${report.alertColorLabels.joinToString("、")} 色，建议持续留意",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                item {
                    SoftCard(modifier = Modifier.enterStagger(enter, index = 3, riseDp = 8.dp)) {
                        SectionTitle("日常建议")
                        Spacer(Modifier.height(8.dp))
                        Text(
                            report.advice,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "测评结果由本机排便记录自动推算，仅供日常参考，不构成医疗建议。若出现持续腹痛、便血或体重明显下降，请及时就医。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GutMetricBar(label: String, valueText: String, progress: Float, color: Color) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(valueText, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = color,
            trackColor = color.copy(alpha = 0.14f)
        )
    }
}
