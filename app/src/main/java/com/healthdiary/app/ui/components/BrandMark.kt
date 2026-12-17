package com.healthdiary.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.healthdiary.app.R
import com.healthdiary.app.ui.theme.AppTheme
import com.healthdiary.app.ui.theme.LocalAppTheme
import com.healthdiary.app.ui.theme.LocalDarkTheme
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Share cards and in-app branding use the same approved launcher artwork. */
@Composable
fun EaseBrandMark(
    size: Dp = 26.dp,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    interactive: Boolean = true
) = EaseAppIcon(size, modifier, animated = animated, interactive = interactive)

@Composable
fun EaseAppIcon(
    size: Dp = 56.dp,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    interactive: Boolean = true
) {
    val motionEnabled = animated && rememberMotionEnabled()
    if (!motionEnabled) {
        Image(
            painter = painterResource(R.drawable.ease_brand_icon),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
        return
    }

    val infinite = rememberInfiniteTransition(label = "easeLogoIdle")
    val bob by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "easeLogoBob"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "easeLogoBreathe"
    )
    val tilt by infinite.animateFloat(
        initialValue = -2.0f,
        targetValue = 2.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "easeLogoTilt"
    )

    val scope = rememberCoroutineScope()
    val tapScale = remember { Animatable(1f) }
    val tapRotation = remember { Animatable(0f) }
    val tapLift = remember { Animatable(0f) }
    val sparkleProgress = remember { Animatable(0f) }
    val interactionSource = remember { MutableInteractionSource() }

    val triggerBounce: () -> Unit = {
        scope.launch {
            launch {
                tapScale.snapTo(1f)
                tapScale.animateTo(0.90f, tween(85, easing = FastOutSlowInEasing))
                tapScale.animateTo(1.12f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium))
                tapScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
            }
            launch {
                tapLift.snapTo(0f)
                tapLift.animateTo(-1f, tween(130, easing = FastOutSlowInEasing))
                tapLift.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
            }
            launch {
                tapRotation.snapTo(0f)
                tapRotation.animateTo(-6f, tween(85))
                tapRotation.animateTo(5.5f, tween(130))
                tapRotation.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                sparkleProgress.snapTo(0.01f)
                sparkleProgress.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
                sparkleProgress.snapTo(0f)
            }
        }
    }

    val clickModifier = if (interactive) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = triggerBounce
        )
    } else Modifier

    Box(
        modifier = modifier
            .size(size)
            .then(clickModifier),
        contentAlignment = Alignment.BottomCenter
    ) {
        if (sparkleProgress.value > 0f) {
            Canvas(Modifier.fillMaxSize()) {
                drawLogoSparkles(sparkleProgress.value)
            }
        }
        Image(
            painter = painterResource(R.drawable.ease_brand_icon),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val idleScaleX = 1f + 0.020f * breathe
                    val idleScaleY = 1f + 0.016f * (1f - breathe)
                    scaleX = idleScaleX * tapScale.value
                    scaleY = idleScaleY * tapScale.value
                    rotationZ = tilt + tapRotation.value
                    val maxBobPx = (size.toPx() * 0.032f).coerceIn(1.0f, 4.0f)
                    val tapHopPx = (size.toPx() * 0.11f).coerceIn(3f, 8f)
                    translationY = bob * maxBobPx + tapLift.value * tapHopPx
                    transformOrigin = TransformOrigin(0.54f, 0.88f)
                }
        )
    }
}

private fun DrawScope.drawLogoSparkles(progress: Float) {
    val fade = (1f - progress).coerceIn(0f, 1f)
    val center = Offset(size.width / 2f, size.height / 2f)
    val baseRadius = size.minDimension * 0.56f
    // Soft expanding blue-white halo ring
    drawCircle(
        color = Color(0xFF4B89FF).copy(alpha = 0.24f * fade),
        radius = baseRadius * (0.85f + 0.52f * progress),
        center = center,
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = (size.minDimension * 0.055f).coerceAtLeast(1.5f))
    )
    val angles = floatArrayOf(-55f, 25f, 145f, 215f)
    angles.forEachIndexed { idx, deg ->
        val rad = deg * (PI / 180.0)
        val dist = baseRadius * (0.90f + 0.62f * progress)
        val px = center.x + (cos(rad) * dist).toFloat()
        val py = center.y + (sin(rad) * dist).toFloat()
        val dotRadius = (size.minDimension * if (idx % 2 == 0) 0.09f else 0.065f) * fade
        val color = if (idx % 2 == 0) Color(0xFF3A7BFF) else Color(0xFFFFFFFF)
        drawCircle(color = color.copy(alpha = 0.85f * fade), radius = dotRadius, center = Offset(px, py))
    }
}

/** Render the original bubble paths with the current theme's ink, fill and accent. */
@Composable
fun EaseHomeBrand(modifier: Modifier = Modifier, compact: Boolean = false) {
    val theme = LocalAppTheme.current
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val original = theme == AppTheme.PURE && !dark
    val vector = ImageVector.vectorResource(R.drawable.ease_wordmark_bubble)
    val paths = remember(vector) { wordmarkPaths(vector.root) }
    val outline = when {
        compact -> lerp(colors.onSurface, colors.onSurfaceVariant, .48f)
        original -> Color(0xFF101110)
        dark -> lerp(colors.primary, colors.onSurface, .25f)
        else -> lerp(colors.onSurface, colors.primary, .34f)
    }
    val letterFill = when {
        original -> Color.White
        theme == AppTheme.GLASS -> colors.surface.copy(alpha = .68f)
        theme == AppTheme.PAPER && !dark -> Color(0xFFFFF9F0)
        else -> colors.surface
    }
    val accent = when {
        compact -> lerp(colors.primary, letterFill.copy(alpha = 1f), .60f)
        original -> Color(0xFF76A8F0)
        else -> lerp(colors.primary, letterFill.copy(alpha = 1f), .28f)
    }
    val strokeFactor = when (theme) {
        AppTheme.PURE -> 1f
        AppTheme.PAPER -> .91f
        AppTheme.WARM -> .84f
        AppTheme.GLASS -> .76f
    }
    Canvas(modifier.size(width = if (compact) 89.dp else 124.dp, height = if (compact) 33.dp else 44.dp)
        .semantics { contentDescription = "Ease" }) {
        val ratio = minOf(size.width / vector.viewportWidth, size.height / vector.viewportHeight)
        translate(top = (size.height - vector.viewportHeight * ratio) / 2f) {
            scale(ratio, ratio, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                paths.forEach { mark ->
                    val fill = when (mark.sourceFill) {
                        Color.White -> letterFill
                        Color(0xFF76A8F0) -> accent
                        else -> outline
                    }
                    drawPath(mark.path, fill)
                    if (mark.strokeWidth > 0f) {
                        drawPath(mark.path, outline, style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = mark.strokeWidth * strokeFactor * if (compact) .68f else 1f,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            join = androidx.compose.ui.graphics.StrokeJoin.Round
                        ))
                    }
                }
            }
        }
    }
}

private data class WordmarkPath(
    val path: androidx.compose.ui.graphics.Path,
    val sourceFill: Color?,
    val strokeWidth: Float
)

private fun wordmarkPaths(node: VectorNode, x: Float = 0f, y: Float = 0f): List<WordmarkPath> = when (node) {
    is VectorGroup -> node.flatMap { wordmarkPaths(it, x + node.translationX, y + node.translationY) }
    is VectorPath -> listOf(WordmarkPath(
        node.pathData.toPath().apply { translate(androidx.compose.ui.geometry.Offset(x, y)) },
        (node.fill as? SolidColor)?.value,
        node.strokeLineWidth
    ))
}
