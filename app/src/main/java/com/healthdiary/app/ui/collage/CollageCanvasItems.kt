package com.healthdiary.app.ui.collage

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.material3.Surface
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalConfiguration
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.ui.icons.EaseIcons
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EaseLazyRow as LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.SubTopBar
import java.io.File
import kotlin.math.atan2
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.EaseAlertDialog

@Composable
internal fun CollageItemView(
    modifier: Modifier = Modifier,
    item: CollageItem,
    bmp: ImageBitmap?,
    stickerW: Float,
    stickerH: Float,
    isSelected: Boolean,
    editing: Boolean,
    gestureEnabled: Boolean = true,
    doodleProgress: Float = 1f,
    renderDensity: Float,
    selectedProvider: () -> Boolean,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onTransformStart: () -> Unit,
    onTransform: (pan: Offset, zoom: Float, rotation: Float) -> Unit
) {
    val motion = com.healthdiary.app.ui.components.rememberMotionEnabled()
    val placement = remember(item.id) { Animatable(if(item.animatePlacement && motion) 0f else 1f) }
    LaunchedEffect(bmp,motion) {
        if(bmp != null && item.animatePlacement && motion) {
            placement.animateTo(1f,androidx.compose.animation.core.spring(dampingRatio=.62f,stiffness=300f))
            item.animatePlacement=false
        } else if(!motion) placement.snapTo(1f)
    }
    val density = LocalDensity.current
    val shape = RoundedCornerShape(12.dp)
    // 贴纸命中区尺寸（aspect-fit，px→dp）：把 pointerInput 热区显式限定到可见图片边界，
    // 避免点击图片周围大块空白/选中高亮也误选；阴影/描边不参与布局不计入命中区。
    val bwDp = (stickerW / density.density).dp
    val bhDp = (stickerH / density.density).dp
    Box(
        // 关键：graphicsLayer 在 pointerInput 之前 —— 变换后的视觉位置与点击热区对齐
        modifier
            .graphicsLayer {
                translationX = item.offsetX
                translationY = item.offsetY - 32f*renderDensity*(1f-placement.value)
                scaleX = item.scale*(.82f+.18f*placement.value)
                scaleY = item.scale*(.82f+.18f*placement.value)
                rotationZ = item.rotation-9f*(1f-placement.value)
            }
            .then(if (item.type == ItemType.STICKER) Modifier.size(bwDp, bhDp) else Modifier)
            .then(if (gestureEnabled) Modifier.collageGestures(item, selectedProvider, onTap, onDoubleTap, onTransformStart, onTransform) else Modifier)
            // 贴纸的选中态边框改为内部内嵌（见 STICKER 分支 overlay），不再给外层加大号外框
            .then(if (isSelected && item.type == ItemType.SHAPE) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
    ) {
        when (item.type) {
            ItemType.STICKER -> {
                // 命中区域贴合图片实际显示尺寸（aspect-fit，由调用处计算），避免大方形留白误命中
                Box(Modifier.size(bwDp, bhDp)) {
                    ComposeCanvas(Modifier.fillMaxSize()) { drawIntoCanvas { target ->
                        bmp?.let { target.nativeCanvas.drawBitmap(it.asAndroidBitmap(),null,RectF(0f,0f,size.width,size.height),Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)) }
                        item.price?.let { drawPriceBadge(target.nativeCanvas,size.width/2,size.height/2,size.width,size.height,0f,renderDensity,it) }
                    } }
                    // 内嵌选中框：比外层整体小一圈、贴纸显示范围内收紧（保留 3dp 手感间距）
                    if (isSelected) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                        )
                    }
                }
            }
            ItemType.SHAPE -> {
                ComposeCanvas(Modifier.size((item.artWidth / density.density).dp, (item.artHeight / density.density).dp)) {
                    drawIntoCanvas { drawCollageShape(it.nativeCanvas, item, size.width / 2, size.height / 2, doodleProgress) }
                }
            }
            ItemType.TEXT -> {
                val context = LocalContext.current
                val customTypeface = remember { androidx.core.content.res.ResourcesCompat.getFont(context, com.healthdiary.app.R.font.lxgw_neoxihei) }
                val repository = remember { com.healthdiary.app.data.fonts.FontRepository.get(context) }
                val fontVersion by repository.changes.collectAsState()
                LaunchedEffect(item.fontId) { repository.refresh(item.fontId) }
                val resolvedFont = remember(item.fontId, fontVersion) { repository.typeface(item.fontId) }
                val paint = collageTextPaint(item, renderDensity, if (item.fontId == "legacy") customTypeface else resolvedFont)
                val bounds = textBounds(item, paint)
                ComposeCanvas(Modifier.size((bounds.first / density.density).dp, (bounds.second / density.density).dp)
                    .then(if (isSelected) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)) else Modifier)) {
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.save()
                        canvas.nativeCanvas.translate(size.width / 2f, size.height / 2f)
                        drawCollageText(canvas.nativeCanvas, item, paint)
                        canvas.nativeCanvas.restore()
                    }
                }
            }
        }
    }
}

/**
 * 单个元素手势：
 * - 触摸即选中：按下时若未选中立即 onTap()（进入选中态）。因此无论「轻点」还是「拖拽」，
 *   手指一碰到贴纸就能立刻看到选中效果，不再因为手指轻微移动把点击误判成拖拽而"点了没反应"；
 * - 变换：累计位移超过 tapSlop 才视为拖拽（用「距按下位置的累计距离」判断，而非单帧位移，
 *   慢速拖动也能被识别）；手势结束时一次性应用到 item（写入 mutableFloatState，graphicsLayer 读取不触发重组）；
 * - key 只用 item.id（不再用 isSelected）：选中态变化不会取消重启手势协程、打断进行中的拖拽；
 *   是否已选中通过 selectedProvider 实时读取；
 * - 消费全部事件（含 up），防止背景/上层把点贴纸误判成「点空白」而取消选中。
 */
private fun Modifier.collageGestures(
    item: CollageItem,
    selectedProvider: () -> Boolean,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onTransformStart: () -> Unit,
    onTransform: (pan: Offset, zoom: Float, rotation: Float) -> Unit
): Modifier = pointerInput(item) {
    fun canvasPoint(point: Offset): Offset {
        val center = Offset(size.width / 2f, size.height / 2f)
        val local = (point - center) * item.scale
        val radians = Math.toRadians(item.rotation.toDouble())
        val x = (local.x * kotlin.math.cos(radians) - local.y * kotlin.math.sin(radians)).toFloat()
        val y = (local.x * kotlin.math.sin(radians) + local.y * kotlin.math.cos(radians)).toFloat()
        return center + Offset(x + item.offsetX, y + item.offsetY)
    }
    var lastTapTime = 0L
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        // 按下即选中（若尚未选中），选中效果即时可见
        if (!selectedProvider()) onTap()

        val pointers = mutableMapOf<PointerId, Offset>()
        val initialPoint = canvasPoint(down.position)
        pointers[down.id] = initialPoint
        var pan = Offset.Zero
        var zoom = 1f
        var rotation = 0f
        var gestureStarted = false
        var historyCaptured = false
        var prevCentroid = initialPoint
        var lastDist = 0f
        var lastAngle = 0f
        val tapSlop = viewConfiguration.touchSlop

        while (true) {
            val event = awaitPointerEvent()
            event.changes.forEach { c ->
                if (c.pressed) pointers[c.id] = canvasPoint(c.position) else pointers.remove(c.id)
            }
            if (pointers.isNotEmpty()) {
                val centroid = pointers.values.reduce { a, b -> a + b } / pointers.size.toFloat()
                if (pointers.size >= 2) {
                    gestureStarted = true
                    val pts = pointers.values.toList()
                    val dist = (pts[0] - pts[1]).getDistance()
                    val angle = atan2((pts[1].y - pts[0].y).toDouble(), (pts[1].x - pts[0].x).toDouble()).toFloat()
                    if (lastDist > 0f) zoom *= dist / lastDist
                    if (lastAngle != 0f) rotation += angle - lastAngle
                    lastDist = dist
                    lastAngle = angle
                    pan += centroid - prevCentroid
                } else {
                    lastDist = 0f; lastAngle = 0f
                    val delta = centroid - prevCentroid
                    pan += delta
                    if (!gestureStarted && (centroid - initialPoint).getDistance() > tapSlop) {
                        gestureStarted = true
                    }
                }
                prevCentroid = centroid
            }
            if (gestureStarted && pointers.isNotEmpty()) {
                if (!historyCaptured) { onTransformStart(); historyCaptured = true }
                onTransform(pan, zoom, Math.toDegrees(rotation.toDouble()).toFloat())
                pan = Offset.Zero; zoom = 1f; rotation = 0f
            }
            // 消费全部事件（含 up），避免背景/上层把本贴纸的点击误判成「点空白」而取消选中
            event.changes.forEach { it.consume() }
            if (event.changes.all { !it.pressed }) break
        }

        if (!gestureStarted) {
            // 单击/双击：选中已在按下时完成，这里只负责双击（编辑文字）
            val now = System.currentTimeMillis()
            if (now - lastTapTime < 300) {
                onDoubleTap()
                lastTapTime = 0
            } else {
                lastTapTime = now
            }
        }
    }
}

