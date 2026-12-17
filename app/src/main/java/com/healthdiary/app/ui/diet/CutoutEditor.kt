package com.healthdiary.app.ui.diet

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.util.SubjectBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Corrections use the original RGB and edit alpha only; restoring never invents hidden pixels. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun CutoutEditor(source: Bitmap, initial: Bitmap, onApply: suspend (Bitmap) -> Unit, onDismiss: () -> Unit) {
    var working by remember(source, initial) {
        mutableStateOf(
            if (source.width == initial.width && source.height == initial.height) {
                initial.copy(Bitmap.Config.ARGB_8888, true).apply { setHasAlpha(true) }
            } else {
                Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888).also { aligned ->
                    val bounds = android.graphics.Rect(0, 0, source.width, source.height)
                    android.graphics.Canvas(aligned).drawBitmap(initial, null, bounds, Paint(Paint.FILTER_BITMAP_FLAG))
                }
            }
        )
    }
    val history = remember(initial) { ArrayDeque<Bitmap>() }
    var revision by remember { mutableIntStateOf(0) }
    var restore by remember { mutableStateOf(false) }
    var brush by remember { mutableFloatStateOf(.045f) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val close = { if (!saving) onDismiss() }
    DisposableEffect(initial) { onDispose { working.recycle(); history.forEach { it.recycle() } } }
    val editorHeight = LocalConfiguration.current.screenHeightDp.dp * .80f
    AppBottomSheet(onDismiss = close, dismissOnClickOutside = !saving, dismissOnBackPress = !saving) {
        Column(Modifier.fillMaxWidth().height(editorHeight).background(MaterialTheme.colorScheme.background)) {
            SheetHeader("调整抠图", close)
            Text("擦掉多余的背景或补回漏抠的部分", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(16.dp)) {
                val density = LocalDensity.current
                val width = with(density) { maxWidth.toPx() }; val height = with(density) { maxHeight.toPx() }
                val scale = minOf(width / source.width, height / source.height)
                val left = (width - source.width * scale) / 2; val top = (height - source.height * scale) / 2
                val radius = minOf(source.width, source.height) * brush
                val canvas = remember(working) { android.graphics.Canvas(working) }
                val paint = remember(source, restore, radius) { Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = radius * 2; strokeCap = Paint.Cap.ROUND; style = Paint.Style.STROKE
                    if (restore) {
                        shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
                    } else xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                } }
                var previous: Offset? by remember { mutableStateOf(null) }
                fun imagePoint(point: Offset): Offset? {
                    val x = (point.x - left) / scale; val y = (point.y - top) / scale
                    return if (x in 0f..source.width.toFloat() && y in 0f..source.height.toFloat()) Offset(x, y) else null
                }
                fun stroke(point: Offset) {
                    val p = imagePoint(point)
                    if (p != null) {
                        val last = previous ?: p
                        canvas.drawLine(last.x, last.y, p.x, p.y, paint)
                        // A tap/zero-length line must still leave a round brush mark.
                        if (last == p) {
                            val dot = Paint(paint).apply { style = Paint.Style.FILL }
                            canvas.drawCircle(p.x, p.y, radius, dot)
                        }
                        revision++
                    }
                    previous = p
                }
                Canvas(Modifier.fillMaxSize().semantics { contentDescription = "抠图编辑画布" }.pointerInput(working, restore, radius, saving) {
                    if (!saving) awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (imagePoint(down.position) != null) {
                            if (history.size >= 5) history.removeFirst().recycle()
                            history.addLast(working.copy(Bitmap.Config.ARGB_8888, true))
                            previous = null; stroke(down.position); down.consume()
                        }
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) { previous = null; break }
                            stroke(change.position); change.consume()
                        }
                    }
                }) {
                    revision // Mutable bitmap edits invalidate drawing through this state.
                    val tile = 16.dp.toPx()
                    for (y in 0..(size.height / tile).toInt()) for (x in 0..(size.width / tile).toInt()) {
                        drawRect(if ((x + y) % 2 == 0) Color(0xFFE9E9E9) else Color(0xFFD6D6D6),
                            Offset(x * tile, y * tile), androidx.compose.ui.geometry.Size(tile, tile))
                    }
                    drawImage(working.asImageBitmap(), dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                        dstSize = IntSize((source.width * scale).roundToInt(), (source.height * scale).roundToInt()))
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(!restore, { restore = false }, label = { Text("擦除多余") }, enabled = !saving)
                    FilterChip(restore, { restore = true }, label = { Text("补回缺失") }, enabled = !saving)
                    Spacer(Modifier.weight(1f))
                    TextButton(enabled = !saving && revision >= 0 && history.isNotEmpty(), onClick = {
                        val next = history.removeLast(); working.recycle(); working = next; revision++
                    }) { Text("撤销") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("笔刷", style = MaterialTheme.typography.labelMedium)
                    Slider(brush, { brush = it }, valueRange = .01f.. .10f, enabled = !saving, modifier = Modifier.weight(1f).padding(start = 16.dp))
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                EasePrimaryButton(enabled = !saving, modifier = Modifier.fillMaxWidth(), onClick = {
                    scope.launch {
                        saving = true; error = null
                        try {
                            check(withContext(Dispatchers.Default) { SubjectBitmap.hasVisiblePixels(working) }) { "请至少保留一部分主体" }
                            onApply(working)
                            onDismiss()
                        }
                        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                        catch (failure: Exception) { error = failure.message ?: "保存失败，请重试" }
                        finally { saving = false }
                    }
                }) { Text(if (saving) "正在应用…" else "应用抠图") }
            }
        }
    }
}
