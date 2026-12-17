package com.healthdiary.app.ui.collage

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.rememberMotionEnabled
import kotlinx.coroutines.delay

/** Shared by editing, replay, thumbnails and full-size export. Points use document pixels. */
internal fun drawDoodle(canvas: Canvas, item: CollageItem, cx: Float, cy: Float, progress: Float = 1f) {
    val points = item.doodlePoints
    if (points.isEmpty() || progress <= 0f) return
    val count = (points.size * progress).toInt().coerceIn(1, points.size)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = item.textColor.toInt()
        alpha = (android.graphics.Color.alpha(color) * item.textOpacity).toInt().coerceIn(0,255)
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        strokeWidth = item.brushWidth
        pathEffect = when(item.brushStyle) {
            "dash" -> DashPathEffect(floatArrayOf(strokeWidth*3,strokeWidth*2),0f)
            "dot" -> DashPathEffect(floatArrayOf(.1f,strokeWidth*2.5f),0f)
            else -> null
        }
    }
    canvas.save(); canvas.translate(cx,cy)
    if(count == 1) { paint.style=Paint.Style.FILL; canvas.drawCircle(points[0].x,points[0].y,paint.strokeWidth/2,paint) }
    else {
        val path = Path().apply {
            moveTo(points[0].x,points[0].y)
            for(index in 1 until count) lineTo(points[index].x,points[index].y)
        }
        canvas.drawPath(path,paint)
    }
    canvas.restore()
}

internal fun doodleItem(points: List<Offset>, color: Long, width: Float, style: String,
                        canvasWidth: Float, canvasHeight: Float): CollageItem {
    require(points.isNotEmpty())
    val left=points.minOf { it.x }-width; val top=points.minOf { it.y }-width
    val right=points.maxOf { it.x }+width; val bottom=points.maxOf { it.y }+width
    val cx=(left+right)/2; val cy=(top+bottom)/2
    return CollageItem(java.util.UUID.randomUUID().toString(),ItemType.SHAPE).apply {
        shapeKind="doodle"; doodlePoints=points.map { Offset(it.x-cx,it.y-cy) }
        brushWidth=width; brushStyle=style; textColor=color
        artWidth=right-left; artHeight=bottom-top; offsetX=cx-canvasWidth/2; offsetY=cy-canvasHeight/2
    }
}

@Composable
internal fun DoodleInput(color: Long, width: Float, style: String, onFinish: (List<Offset>) -> Unit) {
    var points by remember { mutableStateOf<List<Offset>>(emptyList()) }
    val finish by rememberUpdatedState(onFinish)
    ComposeCanvas(Modifier.fillMaxSize().pointerInput(color,width,style) {
        awaitEachGesture {
            val down=awaitFirstDown(); down.consume(); points=listOf(down.position)
            var canceled=false
            try {
                do {
                    val event=awaitPointerEvent()
                    if(event.changes.count { it.pressed }>1) canceled=true
                    val change=event.changes.firstOrNull { it.id==down.id } ?: break
                    if(!canceled && points.size<4000 && (change.position-points.last()).getDistance()>=1f)
                        points=points+Offset(change.position.x.coerceIn(0f,size.width.toFloat()),change.position.y.coerceIn(0f,size.height.toFloat()))
                    event.changes.forEach { it.consume() }
                } while(event.changes.any { it.pressed })
                if(!canceled) finish(points)
            } finally { points=emptyList() }
        }
    }) {
        if(points.isNotEmpty()) {
            val current=CollageItem("in-progress",ItemType.SHAPE).apply {
                doodlePoints=points; textColor=color; brushWidth=width; brushStyle=style
            }
            drawIntoCanvas { drawDoodle(it.nativeCanvas,current,0f,0f) }
        }
    }
}

@Composable
internal fun DoodleTools(color: Long, width: Float, style: String,
    onColor: (Long) -> Unit, onWidth: (Float) -> Unit, onStyle: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
        listOf(0xFF292925L,0xFFFFFFFFL,0xFFF8D94EL,0xFF9CB67DL,0xFFEF9EAFL,0xFF65C9C4L).forEach { value ->
            Box(Modifier.size(36.dp).clip(CircleShape).background(Color(value))
                .border(if(color==value) 3.dp else 1.dp,if(color==value) MaterialTheme.colorScheme.primary else Color.Gray,CircleShape)
                .clickable { onColor(value) })
        }
    }
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        listOf("solid" to "实线","dash" to "虚线","dot" to "点点").forEach { (id,label) ->
            FilterChip(style==id,{onStyle(id)},label={Text(label)})
        }
    }
    Text("笔刷粗细 ${width.toInt()}",style=MaterialTheme.typography.labelSmall)
    Slider(width,onWidth,valueRange=1f..16f)
}
