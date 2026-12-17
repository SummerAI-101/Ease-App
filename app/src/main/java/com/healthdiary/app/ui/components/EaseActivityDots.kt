package com.healthdiary.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
internal fun EaseActivityDots(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val phase = if (rememberMotionEnabled()) {
        rememberInfiniteTransition(label = "activity").animateFloat(
            0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "dots"
        )
    } else null
    Canvas(modifier.size(32.dp).progressSemantics()) {
        val unit = size.minDimension
        repeat(3) { i ->
            val lift = phase?.let {
                kotlin.math.sin((it.value - i * .16f) * 2 * Math.PI).toFloat().coerceAtLeast(0f)
            } ?: 0f
            drawCircle(color, unit * (.10f + .025f * lift),
                center + Offset((i - 1) * unit * .31f, 0f),
                alpha = if (phase == null) 1f else .28f + .72f * lift)
        }
    }
}

// Only delay the indicator, never the request or its result.
@Composable
internal fun showPending(active: Boolean): Boolean {
    if (!active) return false
    return produceState(false) {
        kotlinx.coroutines.delay(300)
        value = true
    }.value
}

@Composable
internal fun ActionActivity(label: String) {
    val ink = MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        EaseText(label, color = ink, maxLines = 1)
        EaseActivityDots(Modifier.size(16.dp), color = ink)
    }
}
