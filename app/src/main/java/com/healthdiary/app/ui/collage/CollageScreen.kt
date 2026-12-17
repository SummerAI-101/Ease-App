package com.healthdiary.app.ui.collage

import com.healthdiary.app.ui.components.EaseToolbarButton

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
import androidx.compose.ui.text.style.TextOverflow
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
import com.healthdiary.app.ui.theme.InputFieldShape

/** 今日拼贴：贴纸/文字自由拖动、缩放、旋转，价格标签、自定义背景、字体，导出图片 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollageScreen(container: AppContainer, navController: NavController) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val densityF = density.density
    val scope = rememberCoroutineScope()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    val initialPoster=remember { CollageNavigation.pendingPoster.value }
    var items by remember { mutableStateOf(initialPoster?.items?.map { it.snapshotCopy() } ?: listOf<CollageItem>()) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var editingTextId by remember { mutableStateOf<String?>(null) }
    var priceItemId by remember { mutableStateOf<String?>(null) }



    var viewportZoom by remember { mutableFloatStateOf(1f) }
    var viewportX by remember { mutableFloatStateOf(0f) }
    var viewportY by remember { mutableFloatStateOf(0f) }
    var viewportGeometry by remember { mutableStateOf<EditorViewportGeometry?>(null) }
    var canvasAspect by remember { mutableFloatStateOf(initialPoster?.let { it.width/it.height } ?: 1f) }
    var templateId by remember { mutableStateOf(initialPoster?.template.orEmpty()) }
    var templateOriginal by remember { mutableStateOf(initialPoster) }
    var canvasHeightPx by remember { mutableIntStateOf(0) }
    var canvasPx by remember { mutableIntStateOf(initialPoster?.width?.toInt() ?: 0) }
    var bg by remember { mutableStateOf<CollageBg>(initialPoster?.background ?: CollageBg.Solid(0xFFFFFFFF)) }
    var draftVersion by remember { mutableIntStateOf(0) }
    var importMode by remember { mutableStateOf<String?>(null) }
    var showImportPrompt by remember { mutableStateOf(false) }




    var exporting by remember { mutableStateOf(false) }

    var restored by remember { mutableStateOf(initialPoster!=null) }
    var brushColor by remember { mutableLongStateOf(0xFF292925L) }
    var brushWidth by remember { mutableFloatStateOf(4f) }
    var brushStyle by remember { mutableStateOf("solid") }
    val doodleProgress = 1f
    var panel by remember { mutableStateOf<EditorPanel?>(null) }
    var panelFraction by remember { mutableFloatStateOf(.36f) }
    var documentId by remember { mutableStateOf(java.util.UUID.randomUUID().toString()) }
    var documentName by remember { mutableStateOf("我的创作") }
    var documentDensity by remember { mutableFloatStateOf(initialPoster?.density ?: densityF) }
    var dirty by remember { mutableStateOf(false) }
    var draftEntries by remember { mutableStateOf<List<ArtworkDraft>>(emptyList()) }
    var draftLibraryVersion by remember { mutableIntStateOf(0) }
    var deletedDrafts by remember { mutableStateOf<DeletedDrafts?>(null) }
    val library = remember { DraftLibrary(File(context.filesDir, "collage/history")) }
    val saveMutex = EditorSession.saveMutex
    var exportPreviewReady by remember { mutableStateOf(false) }
    LaunchedEffect(panel,draftVersion) { if(panel==EditorPanel.EXPORT) exportPreviewReady=false }
    val saveGate = remember { DraftSaveGate() }


    fun exportArtwork(share: Boolean) {
        if (exporting || canvasPx <= 0) return
        exporting = true
        panel = null
        val snapshot = items.map { it.snapshotCopy() }
        val background = bg
        val edge = canvasPx
        val savedAspect = canvasAspect
        val savedDensity = documentDensity
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val font = prepareArtworkFonts(context, snapshot)
                    val bitmap = renderCollage(snapshot, savedDensity, edge, background, font, savedAspect, context)
                        ?: error("无法生成图片")
                    try {
                        if (share) com.healthdiary.app.util.PosterShare.writeToCache(context, bitmap, "Ease_拼贴")
                        else if (saveCollageToGallery(context, bitmap)) true else null
                    } finally { bitmap.recycle() }
                }
                if (result is File) {
                    if (!com.healthdiary.app.util.PosterShare.shareCached(context, result)) EaseToast.showError("分享失败 · 请重试")
                } else if (result == true) EaseToast.showSuccess("已保存到相册")
                else EaseToast.showError("导出失败 · 请重试")
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (failure: Exception) { EaseToast.showError(failure.message ?: "导出失败 · 请重试") }
            finally { exporting = false }
        }
    }

    val redoHistory = remember { mutableStateListOf<CanvasHistory>() }
    val undoHistory = remember { mutableStateListOf<CanvasHistory>() }
    fun rememberUndo() {
        redoHistory.clear()
        undoHistory.add(CanvasHistory(items.map { it.snapshotCopy() }, bg, canvasAspect, templateId))
        if (undoHistory.size > 20) undoHistory.removeAt(0)
    }
    fun undo() {
        if (undoHistory.isEmpty()) return
        redoHistory.add(CanvasHistory(items.map { it.snapshotCopy() }, bg, canvasAspect, templateId))
        val snapshot = undoHistory.removeAt(undoHistory.lastIndex)
        items = snapshot.first.map { it.snapshotCopy() }
        bg = snapshot.second; canvasAspect = snapshot.aspect; templateId = snapshot.template
        selectedId = null
        editingTextId = null
        dirty = true; draftVersion++
    }

    fun markDirty() { dirty = true; draftVersion++ }
    fun closePanel() { focusManager.clearFocus(); keyboardController?.hide(); panel = null; editingTextId = null; priceItemId = null }
    fun frameCanvas(zoom: Float, x: Float = 0f, y: Float = 0f) {
        val nextZoom = zoom.coerceIn(1f, 6f)
        val pan = viewportGeometry?.clampPan(nextZoom, x, y) ?: Offset.Zero
        if (nextZoom == viewportZoom && pan.x == viewportX && pan.y == viewportY) return
        viewportZoom = nextZoom
        viewportX = pan.x
        viewportY = pan.y
        markDirty()
    }
    fun placeInView(item: CollageItem) {
        val geometry = viewportGeometry ?: return
        val pan = geometry.clampPan(viewportZoom, viewportX, viewportY)
        val scale = geometry.fitScale * viewportZoom
        item.offsetX = -pan.x / scale
        item.offsetY = -pan.y / scale
    }
    fun snapshot() = EditorSave(items.map { it.snapshotCopy() }, bg, canvasAspect, templateId,
        EditorDocumentInfo(documentId, documentName, canvasPx, documentDensity, viewportZoom, viewportX, viewportY, selectedId),
        draftVersion, templateOriginal, undoHistory.toList(), redoHistory.toList())
    suspend fun persist(saved: EditorSave) = saveMutex.withLock {
        if (!saveGate.permits(saved.info.id,saved.revision)) return@withLock
        val json = withContext(Dispatchers.IO) {
            val value = serializeEditorSave(context, saved)
            val original = saved.original?.let {
                val originalAspect = if (it.height > 0f) it.width / it.height else saved.aspect
                CollageDraft.serialize(context, it.items, it.background, originalAspect, it.template)
            }.orEmpty()
            val thumbnail = renderArtworkThumbnail(context, saved)
            library.save(saved.info.id, saved.info.name, value, original, thumbnail)
            value to original
        }
        container.settingsStore.setCollageDraft(json.first)
        container.settingsStore.setCollageTemplateOriginal(json.second)
        saveGate.saved(saved.info.id,saved.revision)
        if (documentId == saved.info.id && draftVersion == saved.revision) dirty = false
    }
    fun openText(item: CollageItem) { selectedId = item.id; editingTextId = item.id; panel = EditorPanel.TEXT }

    androidx.compose.runtime.SideEffect { if(restored) EditorSession.latest=snapshot() }

    fun select(item: CollageItem) {
        // 单击只进入选中态；不再重排 z 序（避免 tap 触发整树重组），置顶可用工具栏「上移」
        selectedId = item.id
        editingTextId = null
        if(panel==EditorPanel.TEXT && item.type!=ItemType.TEXT) closePanel()
        markDirty()
    }

    fun addSticker(path: String) {
        rememberUndo()
        val item = CollageItem(id = "s${System.nanoTime()}", type = ItemType.STICKER, imageUri = path)
        placeInView(item)
        item.animatePlacement = true
        items = items + item
        select(item)
        markDirty()
    }

    fun addText() {
        rememberUndo()
        val item = CollageItem(id = "t${System.currentTimeMillis()}", type = ItemType.TEXT).apply {
            text = ""
            fontSize = 26f
        }
        placeInView(item)
        items = items + item
        select(item)
        openText(item)
        markDirty()
    }

    fun layerMove(id: String, delta: Int) {
        val idx = items.indexOfFirst { it.id == id }
        if (idx < 0) return
        val to = (idx + delta).coerceIn(0, items.lastIndex)
        if (idx == to) return
        rememberUndo()
        val list = items.toMutableList()
        val it = list.removeAt(idx)
        list.add(to, it)
        items = list
        markDirty()
    }

    // Restore first; a newly generated sticker is appended to, rather than replacing, the draft.
    LaunchedEffect(Unit) {
        if(initialPoster!=null) {
            CollageNavigation.pendingPoster.compareAndSet(initialPoster,null)
            restored=true
            return@LaunchedEffect
        }
        try {
            val cached=EditorSession.latest
            val draft = if(cached!=null) withContext(Dispatchers.IO) { serializeEditorSave(context,cached) } else container.settingsStore.collageDraft.first()
            val originalValue = cached?.original?.let { original -> withContext(Dispatchers.IO) {
                CollageDraft.serialize(context,original.items,original.background,original.width/original.height,original.template)
            } } ?: container.settingsStore.collageTemplateOriginal.first()
            if (CollageNavigation.pendingPoster.value != null && draft.isNotBlank()) {
                val original = originalValue
                withContext(Dispatchers.IO) {
                    val info=EditorDocumentInfo.read(draft)
                    library.save(info?.id ?: DraftLibrary.legacyId(draft),info?.name ?: "我的作品",draft,original)
                }
            }
            if (draft.isNotEmpty()) {
                val info = EditorDocumentInfo.read(draft)
                documentId = info?.id ?: DraftLibrary.legacyId(draft)
                documentName = info?.name ?: "我的作品"
                if (info != null) {
                    canvasPx = info.width; documentDensity = info.density
                    viewportZoom = info.zoom; viewportX = info.panX; viewportY = info.panY; selectedId = info.selectedId
                }
                val history = withContext(Dispatchers.IO) { restoreEditorHistory(context, draft) }
                undoHistory.addAll(history.first); redoHistory.addAll(history.second)
                val original = originalValue
                if (original.isNotBlank()) withContext(Dispatchers.IO) { CollageDraft.deserialize(context, original) }?.let { restoredOriginal ->
                    templateOriginal = EditablePoster(CollageDraft.template(original), 1f, 1f / CollageDraft.aspect(original), densityF, restoredOriginal.first, restoredOriginal.second)
                }
                canvasAspect = CollageDraft.aspect(draft)
                templateId = CollageDraft.template(draft)
                withContext(Dispatchers.IO) { CollageDraft.deserialize(context, draft) }?.let { (savedItems, savedBg) ->
                    items = savedItems; bg = savedBg
                }
            }
            val pending = CollageNavigation.pendingStickerPath.value
            if (pending != null) {
                if (File(pending).isFile) addSticker(pending) else EaseToast.showError("贴纸文件已不可用 · 请重新生成")
                CollageNavigation.pendingStickerPath.compareAndSet(pending, null)
            }
            restored = true
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { EaseToast.showError("草稿读取失败 · 请返回后重试") }
    }

    LaunchedEffect(restored, canvasPx, importMode) {
        val imported = CollageNavigation.pendingDiet.value
        if (restored && canvasPx > 0 && imported != null) {
            if (items.isNotEmpty() && importMode == null) {
                showImportPrompt = true
                return@LaunchedEffect
            }
            rememberUndo()
            if (importMode == "new") {
                documentId = java.util.UUID.randomUUID().toString(); documentName = "饮食拼贴"
                items = emptyList(); bg = CollageBg.Solid(0xFFFFFFFF); templateOriginal = null; templateId = ""
                undoHistory.clear(); redoHistory.clear()
            }
            val edge = canvasPx.toFloat()
            val columns = kotlin.math.ceil(kotlin.math.sqrt(imported.records.size.toDouble())).toInt().coerceAtLeast(1)
            val rows = kotlin.math.ceil(imported.records.size.toDouble() / columns).toInt().coerceAtLeast(1)
            val cell = minOf(edge * .9f / columns, edge * .78f / rows)
            val newItems = imported.records.flatMapIndexed { index, record ->
                val x = (index % columns - (columns - 1) / 2f) * cell
                val y = (index / columns - (rows - 1) / 2f) * cell + edge * .04f
                val photo = record.imagePath?.takeIf { File(it).isFile }?.let { path ->
                    CollageItem("diet-${record.id}-" + System.nanoTime(), ItemType.STICKER, path).apply {
                        offsetX = x; offsetY = y - cell * .12f
                        scale = (cell * .62f / (120f * documentDensity)).coerceIn(.15f, 3f)
                    }
                }
                val label = CollageItem("label-${record.id}-" + System.nanoTime(), ItemType.TEXT).apply {
                    text = record.foodName + "\n" + record.kcal.toInt() + " kcal"
                    offsetX = x; offsetY = y + if (photo != null) cell * .30f else 0f
                    fontSize = (cell / documentDensity * .09f).coerceIn(10f, 20f)
                    fontFamilyIndex = 1
                }
                listOfNotNull(photo, label)
            }
            val title = CollageItem("date-" + System.nanoTime(), ItemType.TEXT).apply {
                text = imported.date + " · 饮食记录"; offsetY = -edge * .43f; fontSize = 18f
            }
            items = items + title + newItems
            CollageNavigation.pendingDiet.compareAndSet(imported, null)
            markDirty()
        }
    }

    val pendingPoster by CollageNavigation.pendingPoster.collectAsState()
    LaunchedEffect(restored, pendingPoster) {
        if (initialPoster==null && restored && pendingPoster != null) canvasAspect = pendingPoster!!.width / pendingPoster!!.height
    }
    LaunchedEffect(restored, pendingPoster, canvasPx, canvasHeightPx) {
        val document = pendingPoster
        if (initialPoster==null && restored && document != null && canvasPx > 0 && kotlin.math.abs(canvasPx.toFloat() / canvasHeightPx.coerceAtLeast(1) - canvasAspect) < .02f) {
            rememberUndo()
            documentId = java.util.UUID.randomUUID().toString(); documentName = "饮食海报"
            documentDensity = densityF; undoHistory.clear(); redoHistory.clear()
            val ratio = canvasPx / document.width
            items = document.items.map { source -> source.snapshotCopy().apply {
                offsetX *= ratio; offsetY *= ratio
                if (type == ItemType.STICKER) scale *= ratio
                if (type == ItemType.TEXT) fontSize *= document.density * ratio / documentDensity
                artWidth *= ratio; artHeight *= ratio; arrowDx *= ratio; arrowDy *= ratio; arcRadius *= ratio
            } }
            bg = document.background; templateId = document.template
            templateOriginal = EditablePoster(document.template, canvasPx.toFloat(), canvasHeightPx.toFloat(), densityF, items.map { it.snapshotCopy() }, bg)
            CollageNavigation.pendingPoster.compareAndSet(document, null)
            markDirty()
        }
    }

    var leaving by remember { mutableStateOf(false) }
    var askLeave by remember { mutableStateOf(false) }
    fun saveAndBack() {
        if (leaving) return
        if (!restored) { navController.popBackStack(); return }
        if (!dirty && items.isEmpty()) { EditorSession.latest=null; navController.popBackStack(); return }
        if (dirty) { askLeave=true; return }
        leaving = true
        scope.launch {
            try {
                EditorSession.latest=null
                navController.popBackStack()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { EaseToast.showError("草稿保存失败 · 请重试") }
            finally { leaving = false }
        }
    }
    androidx.activity.compose.BackHandler { if (panel != null) closePanel() else saveAndBack() }

    if (askLeave) EaseAlertDialog(onDismissRequest = { askLeave=false }, title = { Text("保存这次创作吗？") },
        confirmButton = { TextButton(onClick = { scope.launch {
            try { if(items.isNotEmpty()) persist(snapshot()); EditorSession.latest=null; navController.popBackStack() }
            catch (_: Exception) { EaseToast.showError("草稿保存失败 请重试") }
        } }) { Text("保存草稿") } },
        dismissButton = { TextButton(onClick = { EditorSession.latest=null; navController.popBackStack() }) { Text("不保存离开") } })
    val storageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            exportArtwork(false)
        } else {
            EaseToast.showError("需要存储权限才能保存图片")
        }
    }
    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { decodeUri(context, uri, 1600)?.asImageBitmap() }
                if (bmp != null) { rememberUndo(); bg = CollageBg.Image(bmp); markDirty() }
                else EaseToast.showError("背景图片加载失败")
            }
        }
    }
    val stickerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val path = withContext(Dispatchers.IO) { saveStickerFromUri(context, uri) }
                if (path != null) addSticker(path)
                else EaseToast.showError("图片加载失败")
            }
        }
    }

    val selectedItem = items.firstOrNull { it.id == selectedId }
    canvasHeightPx = if (canvasPx > 0) (canvasPx / canvasAspect).toInt() else 0
    fun deleteSelected(item: CollageItem) {
        rememberUndo(); items = items.filterNot { it.id == item.id || (item.type == ItemType.STICKER && it.linkedId == item.id) }
        selectedId = null; editingTextId = null; if (panel == EditorPanel.TEXT || panel == EditorPanel.OBJECT) panel = null
        markDirty()
    }
    fun openDraft(entry: ArtworkDraft) {
        scope.launch {
            try {
                val json = withContext(Dispatchers.IO) { entry.file.readText() }
                val loaded = withContext(Dispatchers.IO) { CollageDraft.deserialize(context, json) } ?: error("草稿暂不可用 · 原文件已保留")
                val info = EditorDocumentInfo.read(json)
                items = loaded.first; bg = loaded.second; canvasAspect = CollageDraft.aspect(json); templateId = CollageDraft.template(json)
                documentId = entry.id; documentName = entry.name; documentDensity = info?.density ?: densityF
                if (info != null && info.width > 0) canvasPx = info.width
                viewportZoom = info?.zoom ?: 1f; viewportX = info?.panX ?: 0f; viewportY = info?.panY ?: 0f
                selectedId = info?.selectedId?.takeIf { id -> items.any { it.id == id } }; editingTextId = null
                val original = File(entry.file.parentFile, entry.id + ".original.json")
                templateOriginal = withContext(Dispatchers.IO) {
                    if (original.isFile) original.readText().let { value -> CollageDraft.deserialize(context, value)?.let {
                        EditablePoster(CollageDraft.template(value), canvasPx.toFloat(), canvasPx / canvasAspect, documentDensity, it.first, it.second)
                    } } else null
                }
                val history = withContext(Dispatchers.IO) { restoreEditorHistory(context,json) }
                undoHistory.clear(); undoHistory.addAll(history.first); redoHistory.clear(); redoHistory.addAll(history.second)
                panel = null; markDirty()
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (failure: Exception) { EaseToast.showError(failure.message ?: "草稿读取失败") }
        }
    }
    LaunchedEffect(panel, draftLibraryVersion) {
        if (panel == EditorPanel.DRAFTS) {
            try {
                draftEntries = withContext(Dispatchers.IO) { library.list() }
            } catch (_: Exception) { EaseToast.showError("草稿列表暂不可用") }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        val availableHeight = maxHeight
        val keyboard = WindowInsets.ime.getBottom(density) > 0
        val compact = keyboard || availableHeight < 520.dp
        val reserved = if (keyboard) 108.dp else if (compact) 152.dp else 200.dp
        val panelHeight = minOf(availableHeight * (if(keyboard) .60f else panelFraction), (availableHeight - reserved).coerceAtLeast(80.dp))
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 6.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                com.healthdiary.app.ui.components.PageBackButton({ if (panel != null) closePanel() else saveAndBack() })
                Spacer(Modifier.width(2.dp))
                Text(
                    "自由创作",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton({ undo() }, enabled = undoHistory.isNotEmpty()) { Icon(EaseIcons.Undo, "撤销") }
                IconButton({ if (redoHistory.isNotEmpty()) {
                    undoHistory.add(CanvasHistory(items.map { it.snapshotCopy() },bg,canvasAspect,templateId))
                    val next=redoHistory.removeAt(redoHistory.lastIndex)
                    items=next.first.map { it.snapshotCopy() }; bg=next.second; canvasAspect=next.aspect; templateId=next.template
                    selectedId=null; closePanel(); markDirty()
                } }, enabled = redoHistory.isNotEmpty()) { Icon(EaseIcons.Redo,"重做") }
                if (!keyboard) EaseToolbarButton(EaseIcons.Share, "分享", {
                    panel = EditorPanel.EXPORT
                    panelFraction = .56f
                }, enabled = restored && !exporting)
                EaseToolbarButton(EaseIcons.Check, "保存", {
                    scope.launch {
                        try {
                            if (items.isNotEmpty()) persist(snapshot())
                            EaseToast.showSuccess("作品已保存")
                        } catch (_: Exception) { EaseToast.showError("保存失败 · 请重试") }
                    }
                }, enabled = restored && canvasPx > 0, emphasized = true)
            }
            if (!keyboard) Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ panel = if (panel == EditorPanel.DRAFTS) null else EditorPanel.DRAFTS; panelFraction = .56f }) {
                    Text("作品库", style = MaterialTheme.typography.labelSmall)
                }
                Text(documentName, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                val widthZoom = viewportGeometry?.widthZoom ?: 1f
                val reframed = kotlin.math.abs(viewportZoom - 1f) > .01f
                TextButton({
                    if (reframed) frameCanvas(1f)
                    else frameCanvas(widthZoom, y = Float.POSITIVE_INFINITY)
                }, enabled = reframed || widthZoom > 1.01f) {
                    Text(if (reframed) "适合屏幕" else "适合宽度", style = MaterialTheme.typography.labelSmall)
                }
                IconButton({ panel=EditorPanel.MORE }) { Icon(EaseIcons.MoreHoriz,"作品选项") }
            }
            EditorViewport(canvasPx,canvasAspect,viewportZoom,viewportX,viewportY,
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = 10.dp),
                onInitialize={ canvasPx=it },onTransform={ dx,dy,zoom ->
                    frameCanvas(viewportZoom * zoom, viewportX + dx, viewportY + dy)
                }, onGeometry = { viewportGeometry = it }) {
                ArtworkBackground(bg,canvasPx,canvasAspect,documentDensity,Modifier.matchParentSize().clickable {
                    selectedId=null; editingTextId=null
                    if (panel==EditorPanel.TEXT || panel==EditorPanel.OBJECT) panel=null
                })
                if (items.isEmpty() && restored && panel != EditorPanel.DOODLE) Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    TextButton({ panel = EditorPanel.TEMPLATES }) { Text("选择画布排版") }
                }
                items.forEach { item -> key(item.id) {
                    var bmp by remember(item.imageUri) { mutableStateOf<ImageBitmap?>(item.imageUri?.let(PosterImageCache::get)) }
                    LaunchedEffect(item.imageUri,item.type) { if(bmp!=null) return@LaunchedEffect; bmp=if(item.type==ItemType.STICKER) withContext(Dispatchers.IO) {
                        item.imageUri?.let { decodeFile(it,800,context)?.asImageBitmap() }
                    } else null }
                    val sw= bmp?.let { min(120f*documentDensity/it.width,120f*documentDensity/it.height)*it.width } ?: 120f*documentDensity
                    val sh= bmp?.let { min(120f*documentDensity/it.width,120f*documentDensity/it.height)*it.height } ?: 120f*documentDensity
                    CollageItemView(Modifier.align(Alignment.Center),item,bmp,sw,sh,item.id==selectedId,item.id==editingTextId,
                        gestureEnabled=panel!=EditorPanel.DOODLE,
                        doodleProgress=if(item.shapeKind=="doodle") doodleProgress else 1f,
                        renderDensity=documentDensity,selectedProvider={ selectedId==item.id },onTap={ select(item) },
                        onDoubleTap={ if(item.type==ItemType.TEXT) openText(item) else { select(item); panel=EditorPanel.OBJECT } },
                        onTransformStart={ rememberUndo() },onTransform={ pan,zoom,rot ->
                            item.offsetX+=pan.x; item.offsetY+=pan.y
                            if(item.type==ItemType.STICKER) items.filter { it.linkedId==item.id }.forEach { linked ->
                                linked.offsetX+=pan.x; linked.offsetY+=pan.y
                                if(linked.type==ItemType.SHAPE) { linked.rotation+=rot; linked.scale=(linked.scale*zoom).coerceIn(.1f,8f) }
                            }
                            item.scale=(item.scale*zoom).coerceIn(.1f,8f)
                            if(item.type==ItemType.TEXT && item.linkedId.isNotBlank()) items.filter { it.type==ItemType.SHAPE && it.shapeKind=="arrow" && it.linkedId==item.linkedId }.forEach { arrow ->
                                arrow.offsetX+=pan.x/2; arrow.offsetY+=pan.y/2; arrow.arrowDx-=pan.x; arrow.arrowDy-=pan.y
                                arrow.artWidth=kotlin.math.abs(arrow.arrowDx)+12; arrow.artHeight=kotlin.math.abs(arrow.arrowDy)+12
                            }
                            item.rotation+=rot; markDirty()
                        })
                } }
                if(panel==EditorPanel.DOODLE) DoodleInput(brushColor,brushWidth*documentDensity,brushStyle) { points ->
                    rememberUndo()
                    items=items+doodleItem(points,brushColor,brushWidth*documentDensity,brushStyle,canvasPx.toFloat(),canvasPx/canvasAspect)
                    markDirty()
                }
            }
            if(panel==null && !keyboard) selectedItem?.let { item ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp)
                    .clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                    .horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                    if (item.type == ItemType.TEXT) TextButton({ openText(item) }) { Text("编辑文字") }
                    TextButton({ panel = EditorPanel.OBJECT; panelFraction = .39f }) { Text("大小与图层") }
                    TextButton({
                        rememberUndo()
                        val copies = duplicateArtwork(item, items)
                        items = items + copies
                        select(copies.first())
                    }) { Text("复制") }
                    TextButton({ deleteSelected(item) }) { Text("删除", color = MaterialTheme.colorScheme.error) }
                }
            }
            panel?.takeUnless { it == EditorPanel.STICKERS }?.let { active ->
                EditorDock(active,panelHeight,onDrag={ delta ->
                    panelFraction=(panelFraction-delta/(availableHeight.value*densityF)).coerceIn(.18f,.64f)
                },onDone={ closePanel() },scrollable=active !in listOf(EditorPanel.TEXT,EditorPanel.STICKERS,EditorPanel.DRAFTS)) {
                    when(active) {
                        EditorPanel.DOODLE -> DoodleTools(brushColor,brushWidth,brushStyle,
                            { brushColor=it },{ brushWidth=it },{ brushStyle=it })
                        EditorPanel.TEMPLATES -> {
                            Text("选个排版 照片和文字自动放好 可以撤销", style = MaterialTheme.typography.bodySmall)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("留白便签", "双图手账", "生活杂志").forEachIndexed { index, label ->
                                    com.healthdiary.app.ui.components.EaseFilterChip(false, {
                                        rememberUndo()
                                        items = arrangeCreation(items, canvasPx.toFloat(), canvasPx / canvasAspect, documentDensity, index)
                                        if (items.all { it.type == ItemType.TEXT }) bg = CollageBg.Solid(if (index == 1) 0xFFFAF1E3 else 0xFFFFFDF8)
                                        viewportZoom=1f; viewportX=0f; viewportY=0f; selectedId=null
                                        markDirty(); closePanel()
                                    }, { Text(label) })
                                }
                            }
                        }
                        EditorPanel.TEXT -> selectedItem?.takeIf { it.type==ItemType.TEXT }?.let {
                            TextTools(it,{ rememberUndo() },{ markDirty() },{ panelFraction=.64f }) { shape ->
                                val food=items.firstOrNull { parent -> parent.id==it.linkedId && parent.type==ItemType.STICKER }
                                if(food!=null && shape!=0) {
                                    val image=food.imageUri?.let { path -> decodeFile(path,512,context) }
                                    if(image!=null) {
                                        val fit=minOf(120f*densityF/image.width,120f*densityF/image.height)*food.scale
                                        val w=image.width*fit;val h=image.height*fit
                                        image.recycle()
                                        val letterPaint=android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {textSize=it.fontSize*densityF}
                                        val textHalf=textBounds(it,letterPaint).second*it.scale/2
                                        it.offsetX=food.offsetX
                                        if(shape==3) {
                                            it.arcRadius=maxOf(w,h)/2/it.scale+it.fontSize*densityF
                                            it.offsetY=food.offsetY
                                        } else it.offsetY=food.offsetY+(if(shape==1)-1 else 1)*(h/2+textHalf+6f*densityF)
                                    }
                                }
                            }
                        } ?: TextButton({ addText() }) { Text("添加文字") }
                        EditorPanel.BACKGROUND -> BackgroundTools(bg,
                            { rememberUndo(); bg=CollageBg.Solid(it); markDirty() },
                            { rememberUndo(); bg=CollageBg.Paper(it); markDirty() },
                            { bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
                        EditorPanel.STICKERS -> Unit
                        EditorPanel.OBJECT -> if(selectedItem!=null) {
                            val index = items.indexOfFirst { it.id == selectedItem.id }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                TextButton(onClick = { layerMove(selectedItem.id, -1) }, enabled = index > 0) { Text("下移一层") }
                                TextButton(onClick = { layerMove(selectedItem.id, 1) }, enabled = index in 0 until items.lastIndex) { Text("上移一层") }
                                TextButton({ rememberUndo(); selectedItem.offsetX = 0f; selectedItem.rotation = 0f; markDirty() }) { Text("居中摆正") }
                            }
                            EditorSlider("缩放",selectedItem.scale,.1f..8f,{ rememberUndo() }) { selectedItem.scale=it; markDirty() }
                            EditorSlider("旋转",((selectedItem.rotation+180)%360+360)%360-180,-180f..180f,{ rememberUndo() }) { selectedItem.rotation=it; markDirty() }
                            if(selectedItem.type==ItemType.STICKER) {
                                var priceEditing by remember(selectedItem.id) { mutableStateOf(false) }
                                OutlinedTextField(selectedItem.price.orEmpty(),{ value ->
                                    if(!priceEditing) { rememberUndo(); priceEditing=true }
                                    selectedItem.price=normalizeArtworkPrice(value).takeIf { it.isNotBlank() }; markDirty()
                                },label={ Text("价格") },singleLine=true,modifier=Modifier.fillMaxWidth(), shape = InputFieldShape)
                            }
                        } else Text("先选择画布中的元素")
                        EditorPanel.DRAFTS -> ArtworkDraftGrid(draftEntries,deletedDrafts,onUndoDelete={ scope.launch {
                            try { deletedDrafts?.let { deleted -> withContext(Dispatchers.IO) { library.restore(deleted) }; saveGate.restore(deleted.ids) }; deletedDrafts=null; draftLibraryVersion++ }
                            catch (_:Exception) { EaseToast.showError("恢复失败 · 请重试") }
                        } },thumbnail={ entry -> loadArtworkThumbnail(context,entry,canvasPx,documentDensity) },onOpen={ openDraft(it) },
                            onRename={ entry,name -> scope.launch { try { withContext(Dispatchers.IO) { library.rename(entry.id,name) }
                                if(entry.id==documentId) { documentName=name.trim().ifBlank { "我的作品" }; markDirty() }; draftLibraryVersion++
                            } catch (_:Exception) { EaseToast.showError("重命名失败") } } },
                            onDelete={ ids -> scope.launch { saveMutex.withLock {
                                try {
                                    deletedDrafts=withContext(Dispatchers.IO) { library.delete(ids) }
                                    saveGate.retire(ids)
                                    if(documentId in ids) {
                                        documentId=java.util.UUID.randomUUID().toString(); documentName="我的创作"; items=emptyList(); bg=CollageBg.Solid(0xFFFFFFFF)
                                        templateOriginal=null; templateId=""; selectedId=null; editingTextId=null; undoHistory.clear(); redoHistory.clear(); dirty=false
                                        viewportZoom=1f; viewportX=0f; viewportY=0f; canvasAspect=1f; documentDensity=densityF
                                        container.settingsStore.setCollageDraft(""); container.settingsStore.setCollageTemplateOriginal("")
                                    }
                                    draftLibraryVersion++
                                } catch (_:Exception) { EaseToast.showError("删除失败 · 原作品已保留") }
                            } } })
                        EditorPanel.EXPORT -> {
                            ArtworkExportPreview(context,snapshot()) { exportPreviewReady=it }
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                com.healthdiary.app.ui.components.EaseSecondaryButton("保存到相册", {
                                    if(Build.VERSION.SDK_INT<Build.VERSION_CODES.Q) storageLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) else exportArtwork(false)
                                }, Modifier.weight(1f), enabled = !exporting && exportPreviewReady)
                                com.healthdiary.app.ui.components.EasePrimaryButton(if(exporting) "生成中" else "系统分享", { exportArtwork(true) }, Modifier.weight(1f), enabled = !exporting && exportPreviewReady)
                            }
                        }
                        EditorPanel.MORE -> {
                            OutlinedTextField(documentName,{ documentName=it.take(60); markDirty() },label={ Text("作品名称") },modifier=Modifier.fillMaxWidth(), shape = InputFieldShape)
                            TextButton({ panel=EditorPanel.TEMPLATES }) { Text("一键排版") }
                            TextButton({ panel=EditorPanel.DOODLE }) { Text("画笔") }
                            TextButton({ panel=EditorPanel.STICKERS }) { Text("贴纸素材库") }
                            TextButton({ panel=EditorPanel.DRAFTS; panelFraction=.56f }) { Text("我的草稿") }
                            TextButton({ frameCanvas(1f); closePanel() }) { Text("适合屏幕") }
                            TextButton({ scope.launch { try { navController.navigate(Routes.dietPoster(DateUtils.today())) { launchSingleTop=true } }
                                catch (_:Exception) { EaseToast.showError("请先保存当前作品") } } }) { Text("饮食海报模板") }
                            templateOriginal?.let { original -> TextButton({ rememberUndo(); items=original.items.map { it.snapshotCopy() }; bg=original.background; markDirty(); closePanel() }) { Text("复原模板") } }
                        }
                    }
                }
            }
            if(!keyboard) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    ActionButton(EaseIcons.TextFields, "文字", {
                        if (selectedItem?.type == ItemType.TEXT) openText(selectedItem) else addText()
                        panelFraction = .36f
                    }, Modifier.weight(1f), restored, panel == EditorPanel.TEXT)
                    ActionButton(EaseIcons.Image, "照片", {
                        closePanel()
                        stickerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, Modifier.weight(1f), restored)
                    ActionButton(EaseIcons.AutoAwesome, "贴纸", {
                        closePanel()
                        panel = EditorPanel.STICKERS
                    }, Modifier.weight(1f), restored, panel == EditorPanel.STICKERS)
                    ActionButton(EaseIcons.Edit, "画笔", {
                        selectedId = null
                        editingTextId = null
                        panel = EditorPanel.DOODLE
                        panelFraction = .26f
                    }, Modifier.weight(1f), restored, panel == EditorPanel.DOODLE)
                    ActionButton(EaseIcons.Palette, "背景", {
                        panel = EditorPanel.BACKGROUND
                        panelFraction = .36f
                    }, Modifier.weight(1f), restored, panel == EditorPanel.BACKGROUND)
                }
            }
        }
    }
    if (panel == EditorPanel.STICKERS) JournalStickerSheet(onDismiss = ::closePanel) { path ->
        addSticker(retainJournalStickerForArtwork(context, path))
    }
    if(showImportPrompt) EaseAlertDialog(onDismissRequest={ showImportPrompt=false; CollageNavigation.pendingDiet.value=null },
        title={ Text("导入饮食记录") },text={ Text("添加到当前作品或开始新作品") },
        confirmButton={ TextButton({ showImportPrompt=false; importMode="new" }) { Text("新建拼贴") } },
        dismissButton={ TextButton({ showImportPrompt=false; importMode="append" }) { Text("添加到当前") } })
}

@Composable
private fun ActionButton(
    icon: com.healthdiary.app.ui.icons.EaseGlyph,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false
) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val contentColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = .38f)
        Icon(icon, null, tint = contentColor, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else contentColor)
    }
}

// ---------- 数据 / 导出 ----------

private fun saveStickerFromUri(context: Context, uri: Uri): String? = try {
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    val dir = File(context.filesDir, "collage").apply { mkdirs() }
    val file = File(dir, "sticker_${System.currentTimeMillis()}.png")
    file.writeBytes(bytes)
    file.absolutePath
} catch (_: Exception) {
    null
}

internal fun saveCollageToGallery(context: Context, bitmap: Bitmap): Boolean {
    var uri: Uri? = null
    return try {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "Ease_拼贴_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Ease")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        val saved = context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } == true
        if (!saved) { context.contentResolver.delete(uri, null, null); return false }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        true
    } catch (_: Exception) {
        uri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
        false
    }
}

/** 导出固定 1600px · 编辑坐标与预览一致 */
