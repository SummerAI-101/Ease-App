package com.healthdiary.app.ui.notes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons

private val ObjectControlInset = 16.dp

/** Object controls live around the selection, leaving the writing surface available. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun NoteCanvasEditor(
    document: NoteCanvasDocument,
    photos: List<NotePhotoEntry>,
    editable: Boolean,
    editingId: String?,
    onEditing: (String?) -> Unit,
    onDocument: (NoteCanvasDocument) -> Unit,
    onPhoto: (NotePhotoEntry) -> Unit,
    onDeletePhoto: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSelectionChanged: (Boolean) -> Unit = {},
    insertedSticker: String? = null
) {
    var selected by remember { mutableStateOf<String?>(null) }
    var styleId by remember { mutableStateOf<String?>(null) }
    val latestDocument by rememberUpdatedState(document)
    val latestPhotos by rememberUpdatedState(photos)
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    val fonts = com.healthdiary.app.data.fonts.FontRepository.get(context)
    val textMeasurer = rememberTextMeasurer()
    val scroll = rememberScrollState()
    val pageCount = NoteCanvasNative.pageCount(context, document, photos)

    fun finishTyping() {
        onEditing(null)
        focusManager.clearFocus()
        keyboard?.hide()
    }
    fun select(id: String) {
        selected = id
        finishTyping()
    }
    fun textChange(id: String, change: (NoteTextObject) -> NoteTextObject) {
        onDocument(latestDocument.copy(texts = latestDocument.texts.map { if (it.id == id) change(it) else it }))
    }

    LaunchedEffect(editingId) { if (editingId != null) selected = editingId }
    LaunchedEffect(insertedSticker, editable) {
        if (editable && insertedSticker != null && photos.any { it.path == insertedSticker }) selected = insertedSticker
    }
    LaunchedEffect(selected) { onSelectionChanged(selected != null) }
    LaunchedEffect(editable) { if (!editable) { selected = null; styleId = null } }

    BoxWithConstraints(modifier) {
        val pageWidth = maxWidth
        val pageHeight = pageWidth / NoteCanvasDocument.ASPECT
        val bounded = maxHeight.value.isFinite()
        val canvasHeight = maxOf(pageHeight * pageCount, if (bounded) maxHeight else 0.dp)
        val pagePixels = with(density) { pageWidth.toPx() }
        val heightPixels = with(density) { pageHeight.toPx() }
        val availablePages = canvasHeight / pageHeight

        fun changePhoto(path: String, index: Int, pan: Offset, zoom: Float, rotation: Float, center: Boolean = false) {
            val previous = latestPhotos.firstOrNull { it.path == path } ?: return
            val layout = photoLayout(NoteCanvasDocument.photo(previous, index))
            val width = (layout.optDouble("w", .42) * zoom).toFloat().coerceIn(.12f, .95f)
            val height = (width * NoteCanvasDocument.ASPECT / NotePhotoCache.ratio(context, path)).coerceAtMost(.95f)
            val x = if (center) (1f - width) / 2 else layout.optDouble("px", .04).toFloat() + pan.x / pagePixels
            layout.put("px", x.coerceIn(0f, 1f - width))
                .put("py", (layout.optDouble("py", .24).toFloat() + pan.y / heightPixels).coerceIn(0f, availablePages - height))
                .put("w", width.toDouble())
                .put("rotation", layout.optDouble("rotation", 0.0) + rotation)
            onPhoto(previous.copy(top = "", left = "", right = "", bottom = "", layout = layout.toString()))
        }

        Column(Modifier.fillMaxWidth().then(if (bounded) Modifier.verticalScroll(scroll) else Modifier)) {
            Box(Modifier.fillMaxWidth().height(canvasHeight).clipToBounds()
                .semantics { contentDescription = "笔记可编辑画布" }
                .pointerInput(editable, pagePixels, heightPixels) {
                    detectTapGestures(
                        onTap = { selected = null; finishTyping() },
                        onDoubleTap = { point ->
                            if (editable) {
                                val id = "text-${System.nanoTime()}"
                                onDocument(latestDocument.copy(texts = latestDocument.texts + NoteTextObject(
                                    id, "", point.x / pagePixels, point.y / heightPixels, .6f)))
                                selected = id
                                onEditing(id)
                            }
                        }
                    )
                }) {
                var selectionOverlay: (@Composable BoxScope.() -> Unit)? = null
                photos.forEachIndexed { index, raw -> key(raw.path) {
                    val entry = NoteCanvasDocument.photo(raw, index)
                    val layout = photoLayout(entry)
                    val label = if (NotePhotos.isSticker(entry.path)) "贴纸" else "照片"
                    val width = layout.optDouble("w", .42).toFloat().coerceIn(.12f, .95f)
                    val height = (width * NoteCanvasDocument.ASPECT / photoRatio(entry.path)).coerceAtMost(.95f)
                    val active = editable && selected == entry.path
                    Box(Modifier.offset(pageWidth * layout.optDouble("px", .04).toFloat() - ObjectControlInset,
                        pageHeight * layout.optDouble("py", .24).toFloat() - ObjectControlInset)
                        .rotate(layout.optDouble("rotation", 0.0).toFloat())) {
                        Box(Modifier.padding(ObjectControlInset)) {
                            Box(Modifier.size(pageWidth * width, pageHeight * height)
                                .semantics { contentDescription = "${label}对象${index + 1}" }
                                .noteObjectGestures(editable, active, false,
                                    tap = { select(entry.path) },
                                    transform = { pan, zoom, rotation ->
                                        select(entry.path)
                                        changePhoto(entry.path, index, pan, zoom, rotation)
                                    })) {
                                NotePhoto(entry.path, Modifier.fillMaxSize(), Color.Transparent)
                            }
                        }
                    }
                    if (active) {
                        selectionOverlay = {
                            ObjectSelectionControls(
                                x = pageWidth * layout.optDouble("px", .04).toFloat(),
                                y = pageHeight * layout.optDouble("py", .24).toFloat(),
                                width = pageWidth * width, height = pageHeight * height,
                                rotation = layout.optDouble("rotation", 0.0).toFloat(),
                                description = "${label}操作${index + 1}", onResize = { delta ->
                                    changePhoto(entry.path, index, Offset.Zero,
                                        (1f + (delta.x + delta.y) / (pagePixels * width)).coerceIn(.75f, 1.3f), 0f)
                                }
                            ) { close ->
                                DropdownMenuItem(text = { Text("${label}居中") }, onClick = {
                                    changePhoto(entry.path, index, Offset.Zero, 1f, 0f, center = true)
                                    close()
                                })
                                DropdownMenuItem(text = { Text("${label}回正") }, onClick = {
                                    val current = latestPhotos.first { it.path == entry.path }
                                    changePhoto(entry.path, index, Offset.Zero, 1f,
                                        -photoLayout(current).optDouble("rotation", 0.0).toFloat())
                                    close()
                                })
                                DropdownMenuItem(text = { Text("旋转$label") }, onClick = {
                                    changePhoto(entry.path, index, Offset.Zero, 1f, 15f)
                                    close()
                                })
                                DropdownMenuItem(text = { Text("删除$label") }, onClick = {
                                    onDeletePhoto(entry.path)
                                    selected = null
                                    close()
                                })
                            }
                        }
                    }
                } }
                document.texts.forEach { node -> key(node.id) {
                    val focused = editable && editingId == node.id
                    val active = editable && selected == node.id
                    val focus = remember { FocusRequester() }
                    var textWidth by remember { mutableFloatStateOf(24f) }
                    var textHeight by remember { mutableFloatStateOf(24f) }
                    var frameWidth by remember { mutableFloatStateOf(84f) }
                    var frameHeight by remember { mutableFloatStateOf(48f) }
                    val width = (node.width * node.scale).coerceIn(.12f, .96f)
                    val maxWidth = pageWidth * width
                    val style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = (16f * node.scale * pageWidth.value / 340f).sp,
                        lineHeight = (24f * node.scale * pageWidth.value / 340f).sp,
                        color = if (node.color == 0L) ink else Color(node.color),
                        fontFamily = if (node.fontId.isBlank()) MaterialTheme.typography.bodyLarge.fontFamily else fonts.family(node.fontId))
                    val editingWidth = if (focused) {
                        val measured = textMeasurer.measure(node.text.ifEmpty { " " }, style,
                            constraints = Constraints(maxWidth = with(density) { maxWidth.roundToPx() }))
                        with(density) { (measured.size.width.toDp() + 4.dp).coerceIn(minOf(24.dp, maxWidth), maxWidth) }
                    } else 24.dp
                    Box(Modifier.offset(pageWidth * node.x - ObjectControlInset, pageHeight * node.y - ObjectControlInset)
                        .rotate(node.rotation)) {
                        Box(Modifier.padding(ObjectControlInset)) {
                            Box(Modifier.widthIn(min = minOf(pageWidth * (84f / 340f), maxWidth), max = maxWidth)
                                .heightIn(min = pageWidth * (48f / 340f))
                                .semantics { contentDescription = "文字对象${node.id}" }
                                .onSizeChanged { frameWidth = it.width.toFloat(); frameHeight = it.height.toFloat() }
                                .noteObjectGestures(editable, active, focused,
                                    tap = {
                                        if (selected == node.id) onEditing(node.id) else select(node.id)
                                    },
                                    transform = { pan, zoom, rotation ->
                                        select(node.id)
                                        textChange(node.id) {
                                            it.copy(
                                                x = (it.x + pan.x / pagePixels).coerceIn(0f, (1f - textWidth / pagePixels).coerceAtLeast(0f)),
                                                y = (it.y + pan.y / heightPixels).coerceIn(0f, (availablePages - textHeight / heightPixels).coerceAtLeast(0f)),
                                                scale = (it.scale * zoom).coerceIn(.4f, 4f),
                                                rotation = it.rotation + rotation)
                                        }
                                    })) {
                                if (focused) {
                                    LaunchedEffect(node.id) { withFrameNanos { }; focus.requestFocus() }
                                    BasicTextField(node.text, { value -> textChange(node.id) { it.copy(text = value) } },
                                        modifier = Modifier.width(editingWidth).focusRequester(focus),
                                        textStyle = style, cursorBrush = SolidColor(accent),
                                        onTextLayout = { textWidth = it.size.width.toFloat(); textHeight = it.size.height.toFloat() })
                                } else {
                                    Text(node.text.ifEmpty { "点两下输入文字" }, style = style,
                                        modifier = Modifier.widthIn(max = maxWidth).onSizeChanged {
                                            textWidth = it.width.toFloat(); textHeight = it.height.toFloat()
                                        })
                                }
                            }
                        }
                    }
                    if (active) {
                        selectionOverlay = {
                            ObjectSelectionControls(
                                x = pageWidth * node.x, y = pageHeight * node.y,
                                width = with(density) { frameWidth.toDp() },
                                height = with(density) { frameHeight.toDp() }, rotation = node.rotation,
                                description = "文字操作${node.id}", onResize = { delta ->
                                    finishTyping()
                                    textChange(node.id) { it.copy(scale = (it.scale *
                                        (1f + (delta.x + delta.y) / (frameWidth + frameHeight))).coerceIn(.4f, 4f)) }
                                }
                            ) { close ->
                                DropdownMenuItem(
                                    text = { Text(if (focused) "完成输入" else "编辑文字") },
                                    onClick = {
                                        if (focused) finishTyping() else onEditing(node.id)
                                        close()
                                    }
                                )
                                DropdownMenuItem(text = { Text("文字样式") }, onClick = {
                                    finishTyping()
                                    styleId = node.id
                                    close()
                                })
                                DropdownMenuItem(text = { Text("放大文字") }, onClick = {
                                    textChange(node.id) { it.copy(scale = (it.scale * 1.25f).coerceAtMost(4f)) }
                                    close()
                                })
                                DropdownMenuItem(text = { Text("缩小文字") }, onClick = {
                                    textChange(node.id) { it.copy(scale = (it.scale / 1.25f).coerceAtLeast(.4f)) }
                                    close()
                                })
                                DropdownMenuItem(text = { Text("删除文字") }, onClick = {
                                    onDocument(latestDocument.copy(texts = latestDocument.texts.filterNot { it.id == node.id }))
                                    finishTyping()
                                    selected = null
                                    close()
                                })
                            }
                        }
                    }
                } }
                key(selected) { selectionOverlay?.invoke(this) }
            }
        }
    }
    styleId?.let { id ->
        com.healthdiary.app.ui.components.AppBottomSheet(onDismiss = { styleId = null }) {
            Column(Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()).padding(16.dp)) {
                com.healthdiary.app.ui.components.SheetHeader("文字样式", onClose = { styleId = null })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf(0xFF403D37L, 0xFFB95269L, 0xFF547DABL, 0xFF56866DL, 0xFFAC793FL, 0xFF8B6CADL).forEach { color ->
                        Box(Modifier.size(34.dp).background(Color(color), CircleShape).clickable { textChange(id) { it.copy(color = color) } })
                    }
                }
                com.healthdiary.app.ui.fonts.FontPicker(latestDocument.texts.find { it.id == id }?.fontId.orEmpty(), reading = false) { font ->
                    textChange(id) { it.copy(fontId = font) }
                }
            }
        }
    }
}

@Composable
private fun ObjectSelectionControls(
    x: Dp,
    y: Dp,
    width: Dp,
    height: Dp,
    rotation: Float,
    description: String,
    onResize: (Offset) -> Unit,
    menu: @Composable ColumnScope.(() -> Unit) -> Unit
) {
    val verticalInset = ObjectControlInset + (36.dp - height).coerceAtLeast(0.dp) / 2
    Box(Modifier.offset(x - ObjectControlInset, y - verticalInset).rotate(rotation)) {
        Box(Modifier.padding(horizontal = ObjectControlInset, vertical = verticalInset).size(width, height))
        SelectionFrame(verticalInset)
        ObjectResizeHandle(Modifier.align(Alignment.BottomEnd), onResize)
        ObjectMenu(description, Modifier.align(Alignment.TopEnd), menu)
    }
}

@Composable
private fun BoxScope.SelectionFrame(verticalInset: Dp) {
    val color = MaterialTheme.colorScheme.primary.copy(alpha = .43f)
    Canvas(Modifier.matchParentSize().padding(horizontal = ObjectControlInset, vertical = verticalInset)) {
        val reach = minOf(10.dp.toPx(), size.minDimension / 4f)
        val corners = Path()
        for (edgeX in listOf(0f, size.width)) {
            for (edgeY in listOf(0f, size.height)) {
                val inwardX = if (edgeX == 0f) reach else -reach
                val inwardY = if (edgeY == 0f) reach else -reach
                corners.moveTo(edgeX + inwardX, edgeY)
                corners.quadraticTo(edgeX, edgeY, edgeX, edgeY + inwardY)
            }
        }
        drawPath(corners, color, style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun ObjectResizeHandle(modifier: Modifier, onDrag: (Offset) -> Unit) {
    val latest by rememberUpdatedState(onDrag)
    var dragging by remember { mutableStateOf(false) }
    Box(modifier.size(32.dp).semantics { contentDescription = "拖动调整大小" }
        .pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { dragging = true }, onDragEnd = { dragging = false }, onDragCancel = { dragging = false }
            ) { change, delta -> change.consume(); latest(delta) }
        },
        contentAlignment = Alignment.Center) {
        ObjectHandleIcon(EaseIcons.OpenInFull, dragging)
    }
}

@Composable
private fun ObjectMenu(description: String, modifier: Modifier, items: @Composable ColumnScope.(() -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier.size(32.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().semantics { contentDescription = description }
            .clickable(role = Role.Button) { open = true }, contentAlignment = Alignment.Center) {
            ObjectHandleIcon(EaseIcons.MoreHoriz, open)
        }
        com.healthdiary.app.ui.components.EaseGlassDropdownMenu(
            expanded = open,
            onDismissRequest = { open = false }
        ) { items { open = false } }
    }
}

@Composable
private fun ObjectHandleIcon(icon: EaseGlyph, active: Boolean) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    Box(Modifier.size(24.dp).shadow(2.dp, shape)
        .background(if (active) colors.primaryContainer else colors.surface, shape)
        .border(1.dp, colors.outlineVariant, shape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp),
            tint = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant)
    }
}

@Composable
private fun Modifier.noteObjectGestures(
    enabled: Boolean, selected: Boolean, editing: Boolean,
    tap: () -> Unit, transform: (Offset, Float, Float) -> Unit
): Modifier {
    val currentTap by rememberUpdatedState(tap)
    val currentTransform by rememberUpdatedState(transform)
    val currentlySelected by rememberUpdatedState(selected)
    val currentlyEditing by rememberUpdatedState(editing)
    return pointerInput(enabled) {
        if (enabled) awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var moving = false
            var cancelled = false
            do {
                val event = awaitPointerEvent()
                val point = event.changes.firstOrNull { it.id == down.id } ?: break
                val fingers = event.changes.count { it.pressed }
                if (fingers >= 2) cancelled = false
                else if (event.changes.any { it.isConsumed }) cancelled = true
                val distance = (point.position - down.position).getDistance()
                val held = point.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis
                val directDrag = currentlySelected && distance > viewConfiguration.touchSlop
                if (!moving && fingers < 2 && !held && !directDrag && distance > viewConfiguration.touchSlop) cancelled = true
                if (!cancelled && (fingers >= 2 || directDrag || (held && point.pressed))) {
                    moving = true
                    currentTransform(if (fingers >= 2) event.calculatePan() else point.position - point.previousPosition,
                        if (fingers >= 2) event.calculateZoom() else 1f, if (fingers >= 2) event.calculateRotation() else 0f)
                    event.changes.forEach { it.consume() }
                }
                if (!point.pressed && !moving && !cancelled && distance < viewConfiguration.touchSlop && !currentlyEditing) {
                    point.consume()
                    currentTap()
                }
            } while (event.changes.any { it.pressed })
        }
    }
}
