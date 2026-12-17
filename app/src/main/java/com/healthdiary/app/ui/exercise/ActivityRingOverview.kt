package com.healthdiary.app.ui.exercise

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.Motion
import com.healthdiary.app.ui.components.rememberIntroFloatState
import com.healthdiary.app.ui.components.rememberMotionEnabled
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.Format
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal data class ActivityRingMetric(
    val label: String,
    val value: Float?,
    val goal: Int,
    val unit: String,
    val color: Color
) {
    val progress: Float get() = if (value != null && value.isFinite() && goal > 0) {
        (value / goal).coerceIn(0f, 1f)
    } else 0f
}

@Composable
internal fun ActivityRingOverview(
    date: String,
    metrics: List<ActivityRingMetric>,
    dark: Boolean,
    onSteps: (() -> Unit)?,
    compact: Boolean,
    onCompactChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val motion = rememberMotionEnabled()
    val values = metrics.mapIndexed { index, metric ->
        rememberIntroFloatState(metric.value?.takeIf(Float::isFinite)?.coerceAtLeast(0f) ?: 0f,
            date, animateOnEnter = true,
            intro = tween(540, delayMillis = 75 * index, easing = FastOutSlowInEasing),
            retarget = tween(250, easing = FastOutSlowInEasing))
    }
    val completions = metrics.mapIndexed { index, metric ->
        key(date, index) {
            val glow = remember { Animatable(0f) }
            var previous by remember { mutableFloatStateOf(metric.progress) }
            LaunchedEffect(metric.progress, metric.goal, motion) {
                val reached = previous < 1f && metric.progress >= 1f
                previous = metric.progress
                glow.snapTo(0f)
                if (reached && motion) {
                    snapshotFlow { values[index].value >= metric.goal }.first { it }
                    glow.snapTo(1f)
                    glow.animateTo(0f, tween(440))
                }
            }
            glow.asState()
        }
    }
    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.fillMaxWidth().clip(shape).background(colors.surfaceVariant.copy(alpha = .32f))
        .then(if (motion) Modifier.animateContentSize(Motion.ExpandVert) else Modifier)) {
        if (compact) {
            Row(Modifier.fillMaxWidth().padding(start = 10.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                ActivityArcs(metrics, values, completions, dark, Modifier.size(43.dp, 37.dp))
                ActivityRingValues(metrics, values, compact = true, onSteps, Modifier.weight(1f))
                ActivityRingSizeButton(true) { onCompactChange(false) }
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(start = 9.dp, end = 9.dp, top = 15.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ActivityArcs(metrics, values, completions, dark, Modifier.width(176.dp).aspectRatio(1.17f))
                    Box(Modifier.align(Alignment.TopEnd)) { ActivityRingSizeButton(false) { onCompactChange(true) } }
                }
                ActivityRingValues(metrics, values, compact = false, onSteps, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ActivityArcs(
    metrics: List<ActivityRingMetric>, values: List<State<Float>>, completions: List<State<Float>>,
    dark: Boolean, modifier: Modifier
) {
    val neutral = MaterialTheme.colorScheme.onSurface
    Canvas(modifier.semantics { contentDescription = "运动三环" }) {
        val diameter = minOf(size.width, size.height * 1.17f)
        val center = Offset(size.width / 2f, diameter * .49f)
        val stroke = Stroke(diameter * .085f, cap = StrokeCap.Round)
        val start = 142f
        val sweep = 256f
        for ((index, metric) in metrics.withIndex()) {
            val radius = diameter * (.435f - .12f * index)
            val topLeft = center - Offset(radius, radius)
            val bounds = Size(2f * radius, 2f * radius)
            val hasData = metric.value != null && metric.goal > 0
            val track = if (hasData) metric.color.copy(alpha = if (dark) .20f else .14f)
                else neutral.copy(alpha = if (dark) .14f else .08f)
            drawArc(track, start, sweep, false, topLeft, bounds, style = stroke)
            val filled = if (hasData) (values[index].value / metric.goal).coerceIn(0f, 1f) else 0f
            if (filled <= 0f) continue
            val angle = sweep * filled
            val highlighted = lerp(metric.color, Color.White, if (dark) .36f else .23f)
            val brush = Brush.sweepGradient(
                0f to metric.color,
                (angle / 360f * .78f) to metric.color,
                (angle / 360f) to highlighted,
                1f to metric.color,
                center = center
            )
            rotate(start, center) {
                drawArc(brush, 0f, angle, false, topLeft, bounds, style = stroke)
            }
            val radians = (start + angle) * PI / 180.0
            val tip = center + Offset(cos(radians).toFloat() * radius, sin(radians).toFloat() * radius)
            val glow = completions[index].value
            if (glow > 0f) drawCircle(metric.color.copy(alpha = .26f * glow),
                stroke.width * (.55f + .25f * (1f - glow)), tip)
            drawCircle(highlighted, stroke.width * .28f, tip)
        }
    }
}

@Composable
private fun ActivityRingValues(
    metrics: List<ActivityRingMetric>, values: List<State<Float>>,
    compact: Boolean, onSteps: (() -> Unit)?, modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        metrics.forEachIndexed { index, metric ->
            val onClick = onSteps.takeIf { index == 2 }
            val action = if (onClick != null) Modifier.clip(RoundedCornerShape(9.dp))
                .clickable(onClickLabel = "记录步数", onClick = onClick) else Modifier
            Column(Modifier.weight(1f).then(action).padding(vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!compact) Box(Modifier.size(6.dp).background(metric.color, CircleShape))
                    Text(metric.label, style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2)
                }
                val value = metric.value?.takeIf(Float::isFinite)?.let { Format.kcalGrouped(values[index].value) }
                Text(value ?: "暂无记录",
                    style = if (value == null) MaterialTheme.typography.labelMedium
                        else if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    color = if (value == null) colors.onSurfaceVariant else colors.onSurface,
                    textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                if (!compact) {
                    val units = metric.goal.takeIf { it > 0 }?.let { "/ ${Format.kcalGrouped(it.toFloat())} ${metric.unit}" } ?: metric.unit
                    Text(units, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun ActivityRingSizeButton(compact: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(39.dp)) {
        Icon(if (compact) EaseIcons.ExpandMore else EaseIcons.KeyboardArrowUp,
            if (compact) "展开三环" else "收起三环", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
