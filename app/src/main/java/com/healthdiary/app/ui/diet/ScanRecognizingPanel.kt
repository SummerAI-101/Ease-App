package com.healthdiary.app.ui.diet

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.rememberMotionEnabled
import com.healthdiary.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.sin

private val scanPrompts = listOf(
    "小易正在辨认画面里的菜品…",
    "正在结合餐具比例估算份量克数…",
    "正在核对三大营养素与热量明细…"
)

@Composable
internal fun ScanRecognizingPanel(reading: Boolean, retryNotice: String?, modelLabel: String = "") {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalEaseTokens.current
    val dark = LocalDarkTheme.current
    val motion = rememberMotionEnabled()
    var elapsed by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            elapsed++
        }
    }
    val loop = if (motion) rememberInfiniteTransition(label = "scanWorkingMotion") else null
    val phase = loop?.animateFloat(0f, 6.2831855f, infiniteRepeatable(tween(1500, easing = LinearEasing)), label = "wavePhase")
    val shimmer = loop?.animateFloat(0f, 1f, infiniteRepeatable(tween(1450, easing = LinearEasing)), label = "shimmerShift")
    val card = RoundedCornerShape(20.dp)
    val panel = Modifier.fillMaxWidth().clip(card).background(tokens.cardFill)
        .border(.75.dp, tokens.cardBorder, card)
    val headline = when {
        retryNotice != null -> retryNotice
        reading -> "正在读取并准备图片…"
        else -> scanPrompts[(elapsed / 3) % scanPrompts.size]
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(panel.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(38.dp).background(colors.primary.copy(alpha = .12f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(20.dp)) {
                        val bar = 2.8.dp.toPx()
                        repeat(5) { i ->
                            val pulse = .5f + .5f * sin((phase?.value ?: 0f) + i * .95f)
                            val h = size.height * (.28f + .60f * pulse)
                            drawRoundRect(colors.primary, Offset(i * (size.width - bar) / 4, (size.height - h) / 2),
                                Size(bar, h), CornerRadius(bar))
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AnimatedContent(headline, label = "scanWorkingHeadline") { line ->
                        Text(line, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    val model = modelLabel.takeIf { it.isNotBlank() && it != "跟随设置" }?.let { "$it · " }.orEmpty()
                    Text(model + "正在分析中 ${elapsed}s", style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Canvas(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(colors.primary.copy(.12f))) {
                val x = ((shimmer?.value ?: .5f) * 1.7f - .35f) * size.width
                drawRect(Brush.horizontalGradient(listOf(Color.Transparent, colors.primary, Color.Transparent),
                    x - size.width * .35f, x + size.width * .35f))
            }
        }
        val base = colors.onSurface.copy(if (dark) .08f else .06f)
        val light = colors.primary.copy(if (dark) .22f else .14f)
        val x = -280f + (shimmer?.value ?: .5f) * 860f
        val brush = Brush.linearGradient(listOf(base, light, base), Offset(x, 0f), Offset(x + 280f, 120f))
        Column(panel.padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.size(136.dp, 17.dp).background(brush, CircleShape))
            Spacer(Modifier.size(92.dp, 28.dp).background(brush, RoundedCornerShape(10.dp)))
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("碳水" to CarbColor, "蛋白质" to ProteinColor, "脂肪" to FatColor).forEach { (name, tint) ->
                    Column(Modifier.weight(1f).background(colors.onSurface.copy(.05f), RoundedCornerShape(14.dp))
                        .padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.size(6.dp).background(tint, CircleShape))
                            Text(name, color = colors.onSurfaceVariant, fontSize = 11.sp)
                        }
                        Spacer(Modifier.size(44.dp, 12.dp).background(brush, CircleShape))
                    }
                }
            }
        }
    }
}
