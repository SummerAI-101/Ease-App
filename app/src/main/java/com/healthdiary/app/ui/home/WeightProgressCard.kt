package com.healthdiary.app.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.healthdiary.app.R
import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.components.EaseCompactText as Text
import com.healthdiary.app.ui.components.EtaState
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.cardTitleColor
import com.healthdiary.app.ui.components.rememberIntroFloatState
import com.healthdiary.app.ui.components.weightProgress
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlin.math.abs
import kotlin.math.ceil

/** Compact horizontal weight journey bar with milestones and estimated remaining weeks. */
@Composable
fun WeightProgressCard(
    initialWeight: Float,
    currentWeight: Float,
    targetWeight: Float,
    modifier: Modifier = Modifier,
    onClickCurrent: (() -> Unit)? = null,
    weightRecords: List<BodyRecordEntity> = emptyList(),
    referenceDate: String = DateUtils.today(),
    showProgress: Boolean = true
) {
    val hasData = initialWeight > 0f && currentWeight > 0f && targetWeight > 0f
    val progress = if (hasData) weightProgress(initialWeight, currentWeight, targetWeight) else 0f
    val delta = if (hasData) initialWeight - currentWeight else 0f
    val remaining = if (!hasData) 0f else if (targetWeight <= initialWeight)
        (currentWeight - targetWeight).coerceAtLeast(0f) else (targetWeight - currentWeight).coerceAtLeast(0f)
    val eta = remember(weightRecords, currentWeight, targetWeight, referenceDate) {
        homeWeightEta(weightRecords, targetWeight, currentWeight, referenceDate)
    }
    val colors = MaterialTheme.colorScheme
    SoftCard(
        modifier = modifier,
        tone = CardTone.Green,
        onClick = onClickCurrent,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp)
    ) {
        val accent = HomeWidgetId.WEIGHT_PROGRESS.accent(com.healthdiary.app.ui.theme.LocalDarkTheme.current)
        val showGoal = hasData && showProgress
        if (!showGoal) {
            Text(
                stringResource(R.string.home_current_weight_value, Format.weight(currentWeight)),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface
            )
            return@SoftCard
        }
        val shown by rememberIntroFloatState(
            progress, Unit, intro = tween(680, easing = FastOutSlowInEasing),
            retarget = tween(360), animateOnEnter = true
        )
        val pctLabel = if (shown >= 0.9995f) "100%" else Format.num(shown.coerceIn(0f, 1f) * 100f, 0) + "%"
        val deltaBadge = when {
            delta > 0.05f -> "已减 ${Format.weight(delta)} kg · $pctLabel"
            delta < -0.05f -> "较初始 +${Format.weight(abs(delta))} kg"
            else -> "已完成 $pctLabel"
        }

        // Row 1: 标题 + 紧凑减重徽章 + 目标
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                stringResource(R.string.weight_progress),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = cardTitleColor()
            )
            Text(
                deltaBadge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent.copy(alpha = 0.10f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
            Spacer(Modifier.weight(1f))
            Text(
                "目标 ${Format.weight(targetWeight)} kg",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(10.dp))

        // Row 2: 精致横向里程碑轨迹条（替代原本占 96dp 的重复大圆环）
        val surfaceColor = colors.surface
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .semantics {
                    contentDescription = "减重目标已完成 ${Format.num(progress * 100f, 1)}%"
                }
        ) {
            val stroke = 6.dp.toPx()
            val inset = stroke * 0.5f
            val y = size.height * 0.5f
            val trackW = (size.width - inset * 2f).coerceAtLeast(1f)
            val frac = shown.coerceIn(0f, 1f)

            drawLine(
                color = accent.copy(alpha = 0.14f),
                start = Offset(inset, y),
                end = Offset(size.width - inset, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            if (frac > 0.005f) {
                drawLine(
                    color = accent,
                    start = Offset(inset, y),
                    end = Offset(inset + trackW * frac, y),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
            // 25% / 50% / 75% 阶段刻度小点
            listOf(0.25f, 0.50f, 0.75f).forEach { mark ->
                val mx = inset + trackW * mark
                val reached = frac >= mark
                drawCircle(
                    color = if (reached) surfaceColor.copy(alpha = 0.85f) else accent.copy(alpha = 0.25f),
                    radius = 1.6.dp.toPx(),
                    center = Offset(mx, y)
                )
            }
            // 当前位置轻柔高光节点
            val tipX = inset + trackW * frac
            drawCircle(color = accent, radius = 5.dp.toPx(), center = Offset(tipX, y))
            drawCircle(color = surfaceColor, radius = 2.2.dp.toPx(), center = Offset(tipX, y))
        }

        Spacer(Modifier.height(8.dp))

        // Row 3: 简洁一行底标（起点→当前 | 距目标 / 预计周期）
        val rightSummary = when {
            progress >= 1f -> "目标已达成"
            eta is EtaState.Ok && eta.days < 3650 -> "还差 ${Format.weight(remaining)} kg · 约 ${ceil(eta.days / 7.0).toInt().coerceAtLeast(1)} 周"
            else -> "距目标 ${Format.weight(remaining)} kg"
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "${Format.weight(initialWeight)} → ${Format.weight(currentWeight)} kg",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
            Text(
                rightSummary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface.copy(alpha = 0.82f)
            )
        }
    }
}
