package com.healthdiary.app.ui.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.healthdiary.app.R
import com.healthdiary.app.ui.components.rememberMotionEnabled
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
internal fun HomeXiaoyiGreeting(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.tool_chat)
    val motionEnabled = rememberMotionEnabled()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val hitArea = Modifier
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
    val colors = MaterialTheme.colorScheme
    val bounce = if (motionEnabled) rememberInfiniteTransition(label = "xiaoyiGreeting").animateFloat(
        0f, 1f, infiniteRepeatable(tween(if (pressed) 650 else 1720, easing = LinearEasing)), label = "xiaoyiChatDots"
    ) else null
    Box(modifier.size(82.dp, 54.dp).then(hitArea), contentAlignment = Alignment.CenterEnd) {
        GreetingSpeechDots(colors.surface, colors.primary, bounce?.value ?: 0f,
            Modifier.align(Alignment.TopStart).offset(2.dp, 6.dp).size(29.dp, 18.dp))
        val art = Modifier.size(52.dp)
        if (motionEnabled) {
            XiaoyiWave(pressed, art)
        } else {
            Image(painterResource(R.drawable.home_xiaoyi_wave), null, art)
        }
    }
}

@Composable
private fun GreetingSpeechDots(
    surface: androidx.compose.ui.graphics.Color,
    primary: androidx.compose.ui.graphics.Color,
    phase: Float,
    modifier: Modifier
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val bubble = Path().apply {
            moveTo(w * .48f, h * .02f)
            cubicTo(w * .84f, -h * .03f, w * 1.08f, h * .23f, w * .96f, h * .62f)
            cubicTo(w * .91f, h * .80f, w * .81f, h * .96f, w * .66f, h * .93f)
            cubicTo(w * .26f, h * 1.08f, -w * .04f, h * .87f, w * .02f, h * .51f)
            cubicTo(w * .05f, h * .22f, w * .23f, h * .06f, w * .48f, h * .02f)
            close()
        }
        drawPath(bubble, surface.copy(alpha = .68f))
        drawPath(bubble, primary.copy(alpha = .24f), style = Stroke(.85.dp.toPx()))
        repeat(3) { i ->
            val t = ((phase - i * .105f) / .32f).coerceIn(0f, 1f)
            val lift = kotlin.math.sin(t * Math.PI).toFloat()
            drawCircle(primary.copy(.45f + .28f * lift), (1.55f + .28f * lift) * density,
                Offset(w * (.28f + .21f * i), h * .55f - lift * 2.8.dp.toPx()))
        }
    }
}

@Composable
private fun XiaoyiWave(pressed: Boolean, modifier: Modifier) {
    val handAngle = remember { Animatable(0f) }
    var winking by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) .91f else 1f,
        animationSpec = spring(dampingRatio = .66f, stiffness = Spring.StiffnessMedium),
        label = "xiaoyiPress"
    )

    LaunchedEffect(Unit) {
        delay(1_200)
        while (isActive) {
            coroutineScope {
                launch {
                    handAngle.animateTo(0f, keyframes {
                        durationMillis = 940
                        0f at 0 using FastOutSlowInEasing
                        8f at 210 using FastOutSlowInEasing
                        -6f at 440 using FastOutSlowInEasing
                        5f at 680 using FastOutSlowInEasing
                        0f at 940
                    })
                }
                delay(180)
                winking = true
                delay(290)
                winking = false
            }
            delay(6_200)
        }
    }

    Box(modifier.graphicsLayer {
        scaleY = pressScale
        scaleX = 1f + (1f - pressScale) * .30f
        translationY = -kotlin.math.abs(handAngle.value) * .34.dp.toPx()
        rotationZ = handAngle.value * -.25f + (1f - pressScale) * 50f
        transformOrigin = TransformOrigin(.50f, .90f)
    }) {
        Crossfade(
            targetState = when {
                pressed || winking -> R.drawable.home_xiaoyi_wink
                handAngle.isRunning -> R.drawable.home_xiaoyi_wave
                else -> R.drawable.home_xiaoyi_idle
            },
            animationSpec = tween(100),
            label = "xiaoyiWink"
        ) { pose ->
            Image(painterResource(pose), null, Modifier.fillMaxSize())
        }
    }
}
