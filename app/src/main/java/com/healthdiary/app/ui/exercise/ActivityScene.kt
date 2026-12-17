package com.healthdiary.app.ui.exercise

import com.healthdiary.app.ui.components.EaseText as Text

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.EaseActionButton
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.ActivityGreenLight
import com.healthdiary.app.ui.theme.ActivityGreenDark
import com.healthdiary.app.ui.theme.ActivityPurpleLight
import com.healthdiary.app.ui.theme.ActivityPurpleDark
import com.healthdiary.app.util.Format

/** 进度条高度。规格 5–7dp */
private val BarHeight = 8.dp

/** Activity totals shared by the exercise page and the daily plan. */
@Composable
internal fun ActivityScene(
    kcal: Float,
    minutes: Float,
    /** `null` = 当天没有步数记录；有记录但确实是 0 步时传 0 */
    steps: Int?,
    dailyKcal: Float,
    onAdd: () -> Unit,
    onDaily: () -> Unit,
    goals: List<Int>,
    onGoals: () -> Unit,
    canRecord: Boolean = true,
    showDailySummary: Boolean = true,
    ringsDate: String? = null,
    ringsCompact: Boolean = false,
    onRingsCompactChange: (Boolean) -> Unit = {}
) {
    val c = MaterialTheme.colorScheme
    val dark = com.healthdiary.app.ui.theme.LocalCustomWallpaper.current?.dark ?: LocalDarkTheme.current
    val minuteInk = if (com.healthdiary.app.ui.theme.LocalCustomWallpaper.current != null) c.onSurface else if (dark) ActivityGreenDark else ActivityGreenLight
    val stepInk = if (com.healthdiary.app.ui.theme.LocalCustomWallpaper.current != null) c.onSurface else if (dark) ActivityPurpleDark else ActivityPurpleLight

    Column(Modifier.fillMaxWidth()) {

        // ---------- 第一部分：标题 + 三列数据 ----------
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "活动概览",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f)
            )
            EaseActionButton("调整目标", EaseIcons.Target, onGoals)
        }
        Spacer(Modifier.height(10.dp))

        if (ringsDate != null) {
            ActivityRingOverview(ringsDate, listOf(
                ActivityRingMetric("运动消耗", kcal, goals.getOrElse(0) { 0 }, "kcal", c.primary),
                ActivityRingMetric("运动时长", minutes, goals.getOrElse(1) { 0 }, "分钟", minuteInk),
                ActivityRingMetric("今日步数", steps?.toFloat(), goals.getOrElse(2) { 0 }, "步", stepInk)
            ), dark, onDaily.takeIf { canRecord }, ringsCompact, onRingsCompactChange)
        } else {
            MetricBar(
                label = "运动消耗",
                value = kcal,
                goal = goals.getOrNull(0) ?: 0,
                unit = "kcal",
                ink = c.primary,
                // 步数缺失时这一项仍然照常显示（消耗/时长是专项运动，和步数无关）
                valueText = null,
                onSetGoal = onGoals
            )
            Spacer(Modifier.height(10.dp))
            MetricBar(
                label = "运动时长",
                value = minutes,
                goal = goals.getOrNull(1) ?: 0,
                unit = "分钟",
                ink = minuteInk,
                valueText = null,
                onSetGoal = onGoals
            )
            Spacer(Modifier.height(10.dp))
            MetricBar(
                label = "今日步数",
                value = (steps ?: 0).toFloat(),
                goal = goals.getOrNull(2) ?: 0,
                unit = "步",
                ink = stepInk,
                // 没有步数记录时不给「0 / 目标」这种假数据，直接写「暂无记录」
                valueText = if (steps == null) "暂无记录" else null,
                onSetGoal = onGoals, onValueClick = onDaily
            )

        }

        EaseActionButton("记录运动", EaseIcons.DirectionsRun, onAdd, Modifier.align(Alignment.CenterHorizontally),
            enabled = canRecord, showLabel = true)

        if (showDailySummary) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "日常活动 " + Format.kcal(dailyKcal) + " kcal · 已含在当天总消耗里",
                    fontSize = 11.sp, color = c.onSurfaceVariant, modifier = Modifier.weight(1f)
                )
                EaseActionButton("记步数", EaseIcons.StepCount, onDaily, enabled = canRecord)
            }
        }
    }
}

/**
 * 一项指标：上面一行「标签 …… 多少 / 目标多少」，下面一条进度条。
 *
 * - **有目标** → 进度 = 真实值 ÷ 目标，超额时在右边补一个真实百分比（**不截断数值**，
 *   只把进度条的填充限制在 100%）；
 * - **没设目标** → 进度条是中性的空轨道，右侧给「设置目标」入口，不画假百分比；
 * - [valueText] 非空时直接用它（步数缺失的「暂无记录」），此时同样不画进度。
 */
@Composable
private fun MetricBar(
    label: String,
    value: Float,
    goal: Int,
    unit: String,
    ink: Color,
    valueText: String?,
    onSetGoal: () -> Unit,
    onValueClick: (() -> Unit)? = null
) {
    val c = MaterialTheme.colorScheme
    val hasGoal = goal > 0
    val missing = valueText != null
    // 平滑跟随：改一笔记录、切一天，条是「走」过去的而不是跳过去的（规格 250–400ms）
    val ratio by animateFloatAsState(
        targetValue = if (hasGoal && !missing) (value / goal).coerceIn(0f, 1f) else 0f,
        animationSpec = tween(320),
        label = "metricBar"
    )
    val pct = if (hasGoal && !missing) value / goal * 100f else 0f

    Column(Modifier.fillMaxWidth().then(if(onValueClick != null) Modifier.clickable(onClick = onValueClick) else Modifier)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 12.sp, color = c.onSurface, modifier = Modifier.weight(1f))
            if (missing) {
                Text(valueText!!, fontSize = 12.sp, color = c.outline)
            } else if (hasGoal) {
                Text(
                    Format.num(value, 0) + " / " + goal + " " + unit,
                    fontSize = 12.sp,
                    color = c.onSurfaceVariant
                )
                // 超额才补百分比：没超额时「245 / 200」已经说清楚了，
                // 再加一个 122% 是多余的；超额时它才是那条被截断的进度条之外的信息
                if (pct > 100f) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        Format.num(pct, 0) + "%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = ink
                    )
                }
            } else {
                Text(
                    Format.num(value, 0) + " " + unit,
                    fontSize = 12.sp,
                    color = c.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "设置目标",
                    fontSize = 12.sp,
                    color = c.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onSetGoal
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        if (hasGoal && !missing) {
            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier.fillMaxWidth().height(BarHeight),
                color = ink,
                trackColor = ink.copy(alpha = if (LocalDarkTheme.current) .20f else .14f),
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
        } else {
            // 中性未设定态：一条空轨道，**不画任何填充**——0% 的填充会被读成「一点没做」
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(BarHeight)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(c.onSurface.copy(alpha = if (LocalDarkTheme.current) .14f else .08f))
            )
        }
    }
}
