package com.healthdiary.app.ui.collage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseText as Text

enum class EditorPanel(val title: String) {
    DOODLE("画笔"), TEMPLATES("一键排版"), BACKGROUND("背景"), STICKERS("贴纸"), TEXT("文字"), OBJECT("调整对象"), DRAFTS("我的作品"), EXPORT("导出预览"), MORE("作品选项")
}

/** A dock participates in layout, so it never draws over the canvas. Only its handle drags. */
@Composable
internal fun EditorDock(panel: EditorPanel, height: Dp, onDrag: (Float) -> Unit, onDone: () -> Unit,
    scrollable: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val drag by rememberUpdatedState(onDrag)
    Surface(Modifier.fillMaxWidth().height(height), shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 1.dp) {
        Column {
            Box(Modifier.fillMaxWidth().height(24.dp).pointerInput(Unit) {
                detectVerticalDragGestures { change, delta -> change.consume(); drag(delta) }
            }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(36.dp, 4.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.outlineVariant))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(panel.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                TextButton(onDone) { Text("完成") }
            }
            Column(Modifier.weight(1f).fillMaxWidth().then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 16.dp, vertical = 4.dp), content = content)
        }
    }
}

/** Fixed document pixels, fitted by a render transform. Resizing the viewport never edits objects. */
internal data class EditorViewportGeometry(
    val viewportWidth: Float, val viewportHeight: Float, val documentWidth: Float, val documentHeight: Float
) {
    val fitScale = minOf(viewportWidth / documentWidth, viewportHeight / documentHeight)
    val widthZoom = (viewportWidth / documentWidth / fitScale).coerceIn(1f, 6f)

    fun clampPan(zoom: Float, x: Float, y: Float): Offset {
        val xLimit = ((documentWidth * fitScale * zoom - viewportWidth) / 2f).coerceAtLeast(0f)
        val yLimit = ((documentHeight * fitScale * zoom - viewportHeight) / 2f).coerceAtLeast(0f)
        return Offset(x.coerceIn(-xLimit, xLimit), y.coerceIn(-yLimit, yLimit))
    }
}

@Composable
internal fun EditorViewport(width: Int, aspect: Float, zoom: Float, panX: Float, panY: Float,
    modifier: Modifier = Modifier, onInitialize: (Int) -> Unit, onTransform: (Float, Float, Float) -> Unit,
    onGeometry: (EditorViewportGeometry) -> Unit = {},
    content: @Composable BoxScope.() -> Unit) {
    val density = LocalDensity.current
    val transform by rememberUpdatedState(onTransform)
    BoxWithConstraints(modifier.clip(RoundedCornerShape(16.dp)).clipToBounds()
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f), RoundedCornerShape(16.dp))
        .pointerInput(Unit) { detectTransformGestures { _, pan, scale, _ -> transform(pan.x, pan.y, scale) } },
        contentAlignment = Alignment.Center) {
        val availableWidth = with(density) { (maxWidth - 16.dp).toPx() }.coerceAtLeast(1f)
        val availableHeight = with(density) { (maxHeight - 16.dp).toPx() }.coerceAtLeast(1f)
        LaunchedEffect(width) { if (width <= 0) onInitialize(minOf(availableWidth, availableHeight * aspect).toInt().coerceAtLeast(1)) }
        if (width > 0) {
            val geometry = remember(availableWidth, availableHeight, width, aspect) {
                EditorViewportGeometry(availableWidth, availableHeight, width.toFloat(), width / aspect)
            }
            SideEffect { onGeometry(geometry) }
            val pan = geometry.clampPan(zoom, panX, panY)
            val fit = geometry.fitScale
            Box(Modifier.requiredSize(with(density) { width.toDp() }, with(density) { (width / aspect).toDp() })
                .graphicsLayer {
                    scaleX = fit * zoom
                    scaleY = fit * zoom
                    translationX = pan.x
                    translationY = pan.y
                    shadowElevation = 10.dp.toPx()
                    shape = RoundedCornerShape(2.dp)
                }
                .clipToBounds(), content = content)
        }
    }
}
