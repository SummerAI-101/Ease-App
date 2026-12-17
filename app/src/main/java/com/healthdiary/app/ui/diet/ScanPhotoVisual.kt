package com.healthdiary.app.ui.diet

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.rememberMotionEnabled
import com.healthdiary.app.util.SubjectBitmap

@Composable
internal fun ScanPhotoVisual(
    sticker: Bitmap?,
    height: Dp = 260.dp,
    photo: ImageBitmap? = null,
    scanning: Boolean = false,
    paused: Boolean = false
) {
    val subject = remember(sticker) { sticker?.let(SubjectBitmap::trim) }
    DisposableEffect(subject) { onDispose { if (subject != null && subject !== sticker) subject.recycle() } }
    val bitmap = remember(subject) { subject?.asImageBitmap() }
    val motion = rememberMotionEnabled()
    val hasSticker = bitmap != null
    val placement = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(hasSticker, motion) {
        when {
            !motion -> placement.snapTo(1f)
            !hasSticker -> placement.snapTo(0f)
            else -> placement.animateTo(1f, spring(dampingRatio = .72f, stiffness = Spring.StiffnessMediumLow))
        }
    }


    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .height(animateDpAsState(height, if (motion) tween(320) else snap(), label = "mealPhotoHeight").value),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap,
                "识别后的食物贴纸",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(8.dp).graphicsLayer {
                    val progress = placement.value
                    translationY = -18.dp.toPx() * (1f - progress)
                    scaleX = .95f + .05f * progress
                    scaleY = scaleX
                    alpha = progress.coerceIn(0f, 1f)
                }
            )
        } else if (photo != null) {
            Image(photo, "原始餐食照片", Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Fit)
            if (motion && scanning && !paused) PhotoScanBeam(Modifier.matchParentSize())
        }
    }
}

@Composable
private fun PhotoScanBeam(modifier: Modifier) {
    val phase = rememberInfiniteTransition(label = "photoScanBeam").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1450, easing = LinearEasing),
            androidx.compose.animation.core.RepeatMode.Reverse), label = "scanBeam"
    )
    val primary = androidx.compose.material3.MaterialTheme.colorScheme.primary
    val mint = Color(0xFF34D399)
    Canvas(modifier) {
        val margin = 18.dp.toPx()
        val y = margin + (size.height - 2 * margin) * phase.value
        val glow = 30.dp.toPx()
        drawRect(Brush.verticalGradient(
            0f to Color.Transparent, .46f to primary.copy(.14f), .5f to mint.copy(.26f),
            .54f to primary.copy(.14f), 1f to Color.Transparent,
            startY = y - glow, endY = y + glow
        ), topLeft = Offset(0f, y - glow), size = Size(size.width, glow * 2))
        drawLine(Brush.horizontalGradient(listOf(Color.Transparent, primary.copy(.85f),
            mint.copy(.95f), primary.copy(.85f), Color.Transparent)),
            Offset(margin, y), Offset(size.width - margin, y), 2.dp.toPx(),
            androidx.compose.ui.graphics.StrokeCap.Round)
    }
}
