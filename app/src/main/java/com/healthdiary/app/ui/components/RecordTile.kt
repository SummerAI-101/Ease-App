package com.healthdiary.app.ui.components
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
@Composable
fun Modifier.optionArrival(index: Int): Modifier {
    val enabled = rememberMotionEnabled()
    val phase = remember { Animatable(if (enabled) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (enabled) {
            delay(index.coerceIn(0, 5) * 15L)
            phase.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
        }
    }
    return graphicsLayer {
        alpha = phase.value
        translationY = (1f - phase.value) * 22.dp.toPx()
        scaleX = .97f + .03f * phase.value
        scaleY = scaleX
    }
}
@Composable
fun RecordTile(icon: EaseGlyph, title: String, subtitle: String, onClick: () -> Unit,
               modifier: Modifier = Modifier, featured: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .975f else 1f, spring(dampingRatio = .8f), label = "recordPress")
    Row(modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(RoundedCornerShape(if (featured) 26.dp else 22.dp))
        .background(com.healthdiary.app.ui.theme.LocalEaseTokens.current.overlay.tile)
        .border(1.dp, if (featured) c.primary.copy(alpha = .2f) else c.outlineVariant.copy(alpha = .5f), RoundedCornerShape(if (featured) 26.dp else 22.dp))
        .clickable(interactionSource = interactions, indication = null, onClick = onClick)
        .padding(horizontal = 18.dp, vertical = if (featured) 22.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(if (featured) 56.dp else 44.dp).clip(RoundedCornerShape(16.dp))
            .background(if (featured) c.primary else c.surface), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (featured) c.onPrimary else c.primary, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = if (featured) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        Icon(com.healthdiary.app.ui.icons.EaseIcons.KeyboardArrowRight, null, tint = c.primary, modifier = Modifier.size(20.dp))
    }
}
