package com.healthdiary.app.ui.chat

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.rememberMotionEnabled
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.MemberSkin

private data class BubbleTone(val accent: Color, val secondary: Color, val highlight: Color)

private fun bubbleTone(skin: MemberSkin, dark: Boolean): BubbleTone = when (skin) {
    MemberSkin.XIAOYI -> if (dark) {
        BubbleTone(Color(0xFF8AAEFF), Color(0xFFB3CDFF), Color(0xFFDCE8FF))
    } else {
        BubbleTone(Color(0xFF4B74F5), Color(0xFF7CA5FF), Color(0xFFFFFFFF))
    }
}

@Composable
internal fun SkinReplyBubble(
    skin: MemberSkin?,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    bubbleModifier: Modifier = Modifier,
    thinking: Boolean = false,
    content: @Composable () -> Unit
) {
    val effectiveSkin = skin ?: MemberSkin.XIAOYI
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val tone = bubbleTone(effectiveSkin, dark)
    val shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
    val base = colors.surface.copy(alpha = 1f)

    val startTint = when {
        highlighted -> if (dark) .26f else .16f
        thinking -> if (dark) .18f else .10f
        else -> if (dark) .13f else .065f
    }
    val endTint = when {
        highlighted -> if (dark) .14f else .08f
        else -> if (dark) .04f else .015f
    }
    val fillBrush = Brush.linearGradient(
        colors = listOf(
            lerp(base, tone.accent, startTint),
            lerp(base, tone.secondary, endTint),
            base
        )
    )
    val rimAlpha = when {
        highlighted -> if (dark) .72f else .62f
        thinking -> if (dark) .46f else .38f
        else -> if (dark) .32f else .24f
    }
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            tone.accent.copy(alpha = rimAlpha),
            tone.secondary.copy(alpha = rimAlpha * .55f),
            tone.accent.copy(alpha = rimAlpha * .88f)
        )
    )

    val motion = rememberMotionEnabled()
    val bobOffset = if (thinking && motion) {
        val transition = rememberInfiniteTransition(label = "replyPeekBob")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "replyPeekY"
        )
        -2.2f * value
    } else 0f

    val peekWidth = if (effectiveSkin == MemberSkin.XIAOYI) 42.dp else 38.dp
    val peekHeight = if (effectiveSkin == MemberSkin.XIAOYI) 31.dp else 33.dp
    val topReserve = if (effectiveSkin == MemberSkin.XIAOYI) 22.dp else 24.dp

    Box(modifier.widthIn(min = 84.dp)) {
        Box(
            Modifier
                .padding(top = topReserve)
                .widthIn(min = 84.dp)
                .clip(shape)
                .background(fillBrush)
                .drawBehind {
                    // Subtle inner top luminous glaze + tiny four-point sparkle near the top-left corner
                    val sparkleCenter = Offset(11.dp.toPx(), 10.dp.toPx())
                    val r = 2.6.dp.toPx()
                    val star = Path().apply {
                        moveTo(sparkleCenter.x, sparkleCenter.y - r)
                        quadraticTo(sparkleCenter.x, sparkleCenter.y, sparkleCenter.x + r, sparkleCenter.y)
                        quadraticTo(sparkleCenter.x, sparkleCenter.y, sparkleCenter.x, sparkleCenter.y + r)
                        quadraticTo(sparkleCenter.x, sparkleCenter.y, sparkleCenter.x - r, sparkleCenter.y)
                        quadraticTo(sparkleCenter.x, sparkleCenter.y, sparkleCenter.x, sparkleCenter.y - r)
                        close()
                    }
                    drawPath(star, tone.accent.copy(alpha = if (dark) .28f else .22f))
                }
                .border(if (highlighted || thinking) 1.5.dp else 1.15.dp, borderBrush, shape)
                .then(bubbleModifier)
                .padding(horizontal = 15.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            content()
        }
        Image(
            painter = painterResource(effectiveSkin.peek),
            contentDescription = effectiveSkin.label + if (thinking) " · 思考中" else " · 回复",
            contentScale = ContentScale.Fit,
            alignment = Alignment.BottomCenter,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 12.dp)
                .size(peekWidth, peekHeight)
                .graphicsLayer {
                    translationY = bobOffset.dp.toPx()
                }
        )
    }
}
