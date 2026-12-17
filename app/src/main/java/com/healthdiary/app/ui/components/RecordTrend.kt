package com.healthdiary.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp

/** Actual ordered observations; a missing interval never becomes a fabricated sample. */
@Composable
fun RecordTrend(values: List<Float>, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f)
    val motion = rememberMotionEnabled()
    val phase = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(values, motion) {
        phase.snapTo(if (motion) 0f else 1f)
        if (values.isNotEmpty() && motion) phase.animateTo(1f, tween(450))
    }
    if (values.isEmpty()) {
        Box(modifier.fillMaxWidth().height(100.dp)) {
            Text("记录后这里会显示变化", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    Canvas(modifier.fillMaxWidth().height(110.dp).clipToBounds()) {
        val pad = 10.dp.toPx()
        val min = values.minOrNull() ?: 0f
        val max = values.maxOrNull() ?: min
        val span = (max - min).takeIf { it > 0f } ?: 1f
        repeat(3) { i ->
            val y = pad + (size.height - 2 * pad) * i / 2
            drawLine(track, Offset(pad, y), Offset(size.width - pad, y), 1.dp.toPx())
        }
        val path = Path()
        values.forEachIndexed { i, value ->
            val x = pad + (size.width - 2 * pad) * i / (values.size - 1).coerceAtLeast(1)
            val y = if (max == min) size.height / 2 else size.height - pad - (value - min) / span * (size.height - 2 * pad)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            if (values.size == 1) drawCircle(color, 3.dp.toPx(), Offset(x, y))
        }
        clipRect(right = size.width * phase.value) {
            drawPath(path, color, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}
