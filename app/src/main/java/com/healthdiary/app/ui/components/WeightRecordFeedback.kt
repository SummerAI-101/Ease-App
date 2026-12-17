package com.healthdiary.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.icons.EaseIcons

/** 轻盈现代的体重保存反馈徽章（取代旧版小秤图案，随体重变化与保存态柔光弹出）。 */
@Composable
internal fun WeightRecordFeedback(weight: Float?, previous: Float?, saved: Boolean, date: String) {
    val response = weightRecordResponse(weight, previous, saved)
    val colors = MaterialTheme.colorScheme
    val accent by animateColorAsState(
        targetValue = when {
            saved -> Color(0xFF2FA36B)
            response.kind == WeightResponseKind.DOWN -> Color(0xFF2FA36B)
            response.kind == WeightResponseKind.UP -> Color(0xFFD96B52)
            else -> colors.primary
        },
        animationSpec = tween(200),
        label = "weightFeedbackColor"
    )
    val scale by animateFloatAsState(
        targetValue = if (saved) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMediumLow),
        label = "weightFeedbackScale"
    )
    Row(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(accent.copy(alpha = if (saved) 0.14f else 0.09f))
            .border(0.75.dp, accent.copy(alpha = if (saved) 0.34f else 0.22f), CircleShape)
            .padding(horizontal = 14.dp, vertical = 7.dp)
            .semantics {
                contentDescription = if (saved) "体重记录已保存" else "体重变化状态"
            },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (saved) {
            EaseIcon(EaseIcons.Check, null, Modifier.size(15.dp), tint = accent)
        }
        EaseText(
            response.caption,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = accent
        )
    }
}
