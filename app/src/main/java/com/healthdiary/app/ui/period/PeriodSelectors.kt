package com.healthdiary.app.ui.period

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import com.healthdiary.app.data.entity.PeriodColorOptions
import com.healthdiary.app.data.entity.PeriodCrampOptions
import com.healthdiary.app.data.entity.PeriodFlowOptions
import com.healthdiary.app.data.entity.PeriodMoodOptions
import com.healthdiary.app.ui.components.CharacterFace
import com.healthdiary.app.ui.components.Expression
import com.healthdiary.app.data.entity.PeriodSymptomEntity
import com.healthdiary.app.ui.components.AppChip
import com.healthdiary.app.ui.components.SelectorTile
import com.healthdiary.app.ui.theme.PeriodCoral
import com.healthdiary.app.ui.theme.PeriodCoralSoft
import com.healthdiary.app.ui.theme.PeriodFertile
import com.healthdiary.app.ui.theme.PeriodOvulation

/** 小节标题，与亲密/睡眠的选项组同一版式 */
@Composable
private fun SectionLabel(text: String, accent: Color) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = accent
    )
}

/**
 * 经量分档：**几颗血滴 = 第几档**（轻 1 / 中 2 / 重 3）。
 *
 * 用「图标数量」而不是文字档位，是因为一行扫过去就能比出轻重，
 * 不必逐个读「轻度 / 中度 / 重度」。三档的图标行高度固定，所以三个格子天然等高。
 */
@Composable
fun FlowSelector(
    selectedCode: String,
    onSelect: (String) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        SectionLabel("经量", accent)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PeriodFlowOptions.forEach { option ->
                val selected = option.code == selectedCode
                SelectorTile(
                    selected = selected,
                    accent = accent,
                    onClick = { onSelect(option.code) },
                    modifier = Modifier.weight(1f)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(option.drops) {
                            Icon(
                                EaseIcons.WaterDrop,
                                contentDescription = null,
                                tint = if (selected) accent
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        option.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) accent
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * 心情：emoji 单选，**可以取消**（再点一次已选中的那个即清空）。
 *
 * 需求里心情是「可选」项，所以必须能给出一条「我什么都不想填」的路径；
 * 单选组默认一旦选了就取消不掉，那种设计会逼用户随便选一个。
 */
@Composable
fun MoodRow(
    selectedCode: String?,
    onSelect: (String?) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        SectionLabel("心情（可选）", accent)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PeriodMoodOptions.forEach { option ->
                val selected = option.code == selectedCode
                SelectorTile(
                    selected = selected,
                    accent = accent,
                    // 点已选中的那个 = 取消（心情是可选项，得留一条清空的路）
                    onClick = { onSelect(if (selected) null else option.code) },
                    modifier = Modifier.weight(1f)
                ) {
                    CharacterFace(when (option.code) {
                        "happy" -> Expression.Laugh
                        "calm" -> Expression.Calm
                        "low" -> Expression.Sad
                        "irritable" -> Expression.Angry
                        else -> Expression.Sleepy
                    }, Modifier.size(if (selected) 40.dp else 35.dp))
                    Spacer(Modifier.height(2.dp))
                    Text(
                        option.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) accent
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * 经血颜色：色点 + 文字的横向选项。
 *
 * 色点**必须带一圈浅灰描边**：鲜红/深红/暗棕三个是相邻色系，
 * 在深色主题下不用描边会糊成一片（同 `StoolSwatchStroke` 的教训）。
 * 与其它单选组一致，再点一次已选中的即清空。
 */
@Composable
fun ColorSelector(
    selectedCode: String,
    onSelect: (String) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        SectionLabel("颜色（可选）", accent)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PeriodColorOptions.forEach { option ->
                val selected = option.code == selectedCode
                SelectorTile(
                    selected = selected,
                    accent = accent,
                    onClick = { onSelect(if (selected) "" else option.code) },
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color(option.color))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        option.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) accent
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * 痛经程度。
 *
 * 比「症状」里的「痛经」标签多一个**「无」**：这样「我特意填了：这次不痛」
 * 和「我根本没填」在统计里能分开——混在一起的话，「痛经发生率」会被
 * 大量「没填」稀释成一个没有意义的数字。
 */
@Composable
fun CrampSelector(
    selectedCode: String,
    onSelect: (String) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        SectionLabel("痛经（可选）", accent)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PeriodCrampOptions.forEach { option ->
                val selected = option.code == selectedCode
                SelectorTile(
                    selected = selected,
                    accent = accent,
                    onClick = { onSelect(if (selected) "" else option.code) },
                    modifier = Modifier.weight(1f)
                ) {
                    CharacterFace(when (option.code) {
                        "none" -> Expression.Smile
                        "mild" -> Expression.Calm
                        "moderate" -> Expression.Sad
                        else -> Expression.Tears
                    }, Modifier.size(36.dp))
                    Spacer(Modifier.height(2.dp))
                    Text(
                        option.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) accent
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * 症状多选标签。
 *
 * 用 `FlowRow` 而不是 `Row(horizontalScroll)`：项目里的症状数会随用户自建一路涨，
 * 横滑的话最后一个标签永远藏在屏幕外，用户不知道还有没有（同 `RecommendPrefsScreen` 的取舍）。
 *
 * 用 [AppChip] 而不是自绘：选中态与圆角跟设置页、记账分类弹窗是同一套语言。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SymptomChipRow(
    symptoms: List<PeriodSymptomEntity>,
    selectedIds: Set<Long>,
    onToggle: (Long) -> Unit,
    onManage: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        SectionLabel("症状（可选 · 多选）", PeriodCoral)
        Spacer(Modifier.height(10.dp))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            symptoms.forEach { symptom ->
                AppChip(
                    label = symptom.name,
                    selected = symptom.id in selectedIds,
                    onClick = { onToggle(symptom.id) }
                )
            }
            // 管理入口放在最后：加自定义症状 / 删掉自己加过的
            AppChip(
                label = "自定义",
                selected = false,
                onClick = onManage,
                trailing = {
                    Icon(
                        EaseIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }
            )
        }
    }
}

/**
 * 日历图例：**四色**。
 *
 * 不给图例的话，日历上那几种标记就是自说自话。有预测时四项都要有——
 * 尤其「排卵日」与「易孕期」必须分开列：排卵日落在易孕期**之内**，
 * 只写「易孕期」会让那个更深的圆点显得像渲染错误。
 *
 * **刻意不做进 `MonthCalendar`**：那是全站共享组件，不该知道
 * 「实心 = 经期 / 虚线 = 预测 / 淡紫 = 易孕期」这套业务语义。
 * 由本页自己摆在日历下面，共享组件的改动面就只是「多接一个 markFor」。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodLegend(
    showPrediction: Boolean,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LegendItem("经期") {
            Box(Modifier.size(11.dp).clip(CircleShape).background(PeriodCoral))
        }
        if (showPrediction) {
            LegendItem("预测经期") {
                // 和日历格上一样是虚线，只是画成圆（图例里小方块看不出是虚线）
                Box(
                    Modifier
                        .size(11.dp)
                        .drawBehind {
                            drawCircle(
                                color = PeriodCoralSoft,
                                style = Stroke(
                                    width = 1.5.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f))
                                )
                            )
                        }
                )
            }
            LegendItem("易孕期") {
                Box(Modifier.size(11.dp).clip(CircleShape).background(PeriodFertile))
            }
            LegendItem("排卵日") {
                Box(Modifier.size(11.dp).clip(CircleShape).background(PeriodOvulation))
            }
        }
    }
}

@Composable
private fun LegendItem(label: String, sample: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        sample()
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
