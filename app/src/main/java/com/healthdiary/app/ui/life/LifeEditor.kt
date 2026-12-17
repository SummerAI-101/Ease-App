@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.healthdiary.app.ui.life

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.ai.OpenAiClient
import com.healthdiary.app.ui.collage.*
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.UUID
import com.healthdiary.app.ui.theme.InputFieldShape

internal class LifeEditorModel(private val container: AppContainer, private val workId: String, date: String, private val period: String, private val sessionId: String) : ViewModel() {
    private val context = container.appContext
    private val store = LifeStore(context)
    private val range = LifeRange.of(LocalDate.parse(date), period)
    private var id = workId.ifBlank { sessionId }
    private var base: LifeWork? = null
    private var draftCreated = false
    var favorite by mutableStateOf(false); private set
    private var announcedDraft = false
    var title by mutableStateOf(periodNames[period] ?: "生活胶囊"); private set
    var pages by mutableStateOf(emptyList<LifeCanvas>()); private set
    var source by mutableStateOf(emptyList<LifeSource>()); private set
    var included by mutableStateOf(emptySet<String>()); private set
    var page by mutableIntStateOf(0)
    var template by mutableIntStateOf(0); private set
    var aspect by mutableFloatStateOf(.75f); private set
    var loaded by mutableStateOf(false); private set
    var status by mutableStateOf("尚未编辑"); private set
    var failure by mutableStateOf<String?>(null); private set
    var selected by mutableIntStateOf(-1)
    private val undo = ArrayDeque<String>()
    private val redo = ArrayDeque<String>()
    var canUndo by mutableStateOf(false); private set
    var canRedo by mutableStateOf(false); private set
    private fun updateHistoryActions() { canUndo = undo.isNotEmpty(); canRedo = redo.isNotEmpty() }
    private val queue = Channel<Pair<LifeWork, CompletableDeferred<Unit>?>>(Channel.UNLIMITED)
    init {
        viewModelScope.launch {
            for ((work, completion) in queue) {
                try {
                    withContext(Dispatchers.IO) { store.save(work.copy(document = portableDocument(work.document))) }
                    status = if (work.collected) "已收藏" else if (favorite) "修改稿已保存 · 未更新收藏" else "草稿已保存"
                    if (!work.collected && !announcedDraft) { announcedDraft = true; EaseToast.showSuccess("修改已保存到草稿") }
                    failure = null; completion?.complete(Unit)
                } catch (e: Exception) { failure = "保存失败 原稿已保留：${e.message}"; status = "保存失败"; completion?.completeExceptionally(e) }
            }
        }
        viewModelScope.launch {
            try {
                val savedWorks = withContext(Dispatchers.IO) { store.works() }
                val work = savedWorks.firstOrNull { it.id == workId.ifBlank { sessionId } }
                if (workId.isNotBlank()) requireNotNull(work) { "作品不存在 可能已被删除" }
                if (work != null) {
                    base = work
                    favorite = work.collected
                    announcedDraft = true
                    val restored = if (work.collected) savedWorks.firstOrNull { it.id == "edit_" + work.id } ?: work else work
                    title = restored.title
                    pages = decode(restored.document)
                    aspect = pages.first().aspect; template = lifeTemplates.indexOf(pages.first().template).coerceAtLeast(0)
                    // Editing a favourite always writes a separate working draft until explicitly updated.
                    if (work.collected) { id = "edit_" + work.id; draftCreated = restored !== work }
                    else draftCreated = true
                    status = if (restored !== work || !work.collected) "已恢复草稿" else "已收藏"
                } else {
                    template = when (period) { "year" -> 4; "month" -> 2; else -> 0 }
                    withContext(Dispatchers.IO) {
                        if (store.preferences().optBoolean("learning")) {
                            val learned = store.snapshot().optJSONObject("learned")
                            lifeTemplates.indices.maxByOrNull { learned?.optInt(lifeTemplates[it]) ?: 0 }?.let { if ((learned?.optInt(lifeTemplates[it]) ?: 0) > 0) template = it }
                        }
                    }
                    source = lifeSources(container, range)
                    val representatives = when (period) {
                        "year" -> source.groupBy { it.date.take(7) }.values.flatMap { group ->
                            listOfNotNull(group.firstOrNull { it.photo != null }, group.lastOrNull { it.kind == "moment" }, group.lastOrNull { it.kind == "exercise" }, group.lastOrNull { it.kind == "agenda" }).ifEmpty { group.take(1) }
                        }
                        "month" -> source.groupBy { LifeRange.of(LocalDate.parse(it.date), "week").start }.values.flatMap { group ->
                            listOfNotNull(group.firstOrNull { it.photo != null }, group.lastOrNull { it.kind == "moment" }, group.lastOrNull { it.kind == "exercise" }, group.lastOrNull { it.kind == "agenda" }).ifEmpty { group.take(1) }
                        }
                        else -> source
                    }
                    included = representatives.map { it.id }.toSet()
                    pages = generate()
                }
                loaded = true
            } catch (e: Exception) { failure = e.message ?: "作品载入失败" }
        }
    }
    private fun generate(): List<LifeCanvas> {
        val selected = source.filter { it.id in included }.flatMap { entry ->
            entry.text.chunked(38).ifEmpty { listOf("") }.mapIndexed { part, text -> entry.copy(id = entry.id + ":$part", text = text, photo = entry.photo.takeIf { part == 0 }) }
        }
        if (period == "year" && selected.isNotEmpty()) return selected.groupBy { java.time.YearMonth.parse(it.date.take(7)) }.toSortedMap().flatMap { (month, entries) ->
            entries.chunked(6).map { createLifeCanvas(it, LifeRange(month.atDay(1), month.atEndOfMonth()), template, aspect, "$title · ${month.monthValue}月") }
        }
        return selected.chunked(6).ifEmpty { listOf(emptyList()) }.map { createLifeCanvas(it, range, template, aspect, title) }
    }
    private fun bundle(portable: Boolean = false): String = JSONObject().put("version", 1).put("title", title).put("pages", JSONArray(pages.map {
        JSONObject(if (portable) portableCanvas(context, store, it) else encodeLifeCanvas(context, it))
    })).toString()
    private fun portableDocument(json: String): String {
        val root = JSONObject(json)
        objects(root.getJSONArray("pages")).forEach { page -> objects(page.getJSONArray("items")).forEach { item ->
            val path = item.optString("imageUri"); if (path.isNotBlank()) item.put("imageUri", store.retain(path))
        } }
        return root.toString()
    }
    private fun decode(json: String): List<LifeCanvas> {
        val root = JSONObject(json)
        return objects(root.optJSONArray("pages")).ifEmpty { listOf(root) }.map { decodeLifeCanvas(context, store, it.toString()) }
    }
    private fun checkpoint() {
        undo.addLast(bundle()); while (undo.size > 25) undo.removeFirst(); redo.clear()
        updateHistoryActions()
    }
    private fun currentWork(document: String, collected: Boolean = false) = LifeWork(id, title,
        base?.date ?: range.start.toString(), base?.end ?: range.end.toString(), base?.period ?: period, document, collected)
    private fun saveDraft() {
        status = "保存中"
        // Serialize before launching: a later gesture cannot mutate the snapshot being saved.
        try {
            val document = bundle()
            draftCreated = true
            queue.trySend(currentWork(document) to null)
        } catch (e: Exception) { failure = e.message; status = "保存失败" }
    }
    fun rename(value: String) {
        if (!loaded) return
        if (value.take(80) == title) return
        checkpoint()
        title = value.take(80)
        if (loaded) {
            pages = pages.map { canvas -> canvas.copy(items = canvas.items.map { item -> item.snapshotCopy().also { if (it.id == "life_title") it.text = title.chunked(18).joinToString("\n") } }) }
            saveDraft()
        }
    }
    fun regenerate(newTemplate: Int = template, newAspect: Float = aspect, fromSources: Boolean = false) {
        checkpoint()
        val userShapes = pages.flatMap { it.items }.filter { it.type == ItemType.SHAPE && it.id.startsWith("user_shape_") }.map { it.snapshotCopy() }
        template = newTemplate; aspect = newAspect
        if (!fromSources) {
            // Reflow an existing document without discarding user photos and text.
            source = pages.flatMapIndexed { p, canvas -> canvas.items.filterIndexed { index, item ->
                item.type != ItemType.SHAPE && item.id != "life_title" &&
                    !(index == 0 && item.type == ItemType.TEXT && item.text.matches(Regex("\\d{4}-\\d{2}-\\d{2}( — \\d{4}-\\d{2}-\\d{2})?"))) &&
                    !(item.type == ItemType.TEXT && item.text in lifeTemplates.map { "Ease · $it" })
            }.mapIndexed { i, item ->
                LifeSource("saved:$p:$i", base?.date ?: range.start.toString(), if (item.type == ItemType.TEXT) item.text else "", item.imageUri, "saved")
            } }; included = source.map { it.id }.toSet()
        }
        pages = generate().mapIndexed { index, canvas -> if (index == 0) canvas.copy(items = canvas.items + userShapes) else canvas }
        page = 0; selected = -1; saveDraft()
    }
    fun toggleSource(id: String) { included = if (id in included) included - id else included + id }
    fun edit(action: (MutableList<CollageItem>) -> Unit) {
        if (!loaded || pages.isEmpty()) return
        checkpoint()
        val canvas = pages[page]
        val items = canvas.items.map { it.snapshotCopy() }.toMutableList(); action(items)
        pages = pages.toMutableList().also { it[page] = canvas.copy(items = items) }
        saveDraft()
    }
    fun background(color: Long) { if (pages[page].background == CollageBg.Solid(color)) return; checkpoint(); pages = pages.toMutableList().also { it[page] = it[page].copy(background = CollageBg.Solid(color)) }; saveDraft() }
    private fun restoreHistory(json: String) { title = JSONObject(json).optString("title", title); pages = decode(json); aspect = pages.first().aspect; template = lifeTemplates.indexOf(pages.first().template).coerceAtLeast(0); page = page.coerceAtMost(pages.lastIndex); selected = -1; updateHistoryActions(); saveDraft() }
    fun undo() { if (undo.isNotEmpty()) { redo.addLast(bundle()); restoreHistory(undo.removeLast()) } }
    fun redo() { if (redo.isNotEmpty()) { undo.addLast(bundle()); restoreHistory(redo.removeLast()) } }
    fun addPhoto(path: String) { edit { list -> list.add(CollageItem(UUID.randomUUID().toString(), ItemType.STICKER, store.resolve(path)).apply { scale = 2f }); selected = list.lastIndex } }
    suspend fun collect() {
        require(title.isNotBlank()) { "请填写作品标题" }
        val completion = CompletableDeferred<Unit>()
        val doc = bundle()
        val work = currentWork(doc, true).copy(id = base?.takeIf { it.collected }?.id ?: id)
        queue.send(work to completion); completion.await()
        withContext(Dispatchers.IO) { if (work.id != id) store.delete(id, "works"); store.learn(pages.first().template) }
        base = work; favorite = true; id = "edit_" + work.id; draftCreated = false
    }
    suspend fun flush() {
        if (!draftCreated) return
        val completion = CompletableDeferred<Unit>()
        queue.send(currentWork(bundle()) to completion)
        completion.await()
    }
    override fun onCleared() { queue.close() }
}

@Composable
fun LifeEditorScreen(container: AppContainer, nav: NavController, date: String, id: String, period: String) {
    val sessionId = rememberSaveable { UUID.randomUUID().toString() }
    val vm: LifeEditorModel = viewModel { LifeEditorModel(container, id, date, period, sessionId) }
    val scope = rememberCoroutineScope(); val context = container.appContext; val store = remember { LifeStore(context) }
    var tool by rememberSaveable { mutableStateOf("") }
    var exitFailure by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var exportMenu by remember { mutableStateOf(false) }
    var showSources by remember { mutableStateOf(false) }
    var pendingSources by remember { mutableStateOf(emptySet<String>()) }
    var showText by remember { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var aiMode by remember { mutableStateOf<String?>(null) }
    var aiInput by remember { mutableStateOf("") }
    var aiResult by remember { mutableStateOf<String?>(null) }
    var aiResultMode by remember { mutableStateOf("") }
    var aiMenu by remember { mutableStateOf(false) }
    var showStickers by remember { mutableStateOf(false) }
    var stickerFiles by remember { mutableStateOf(emptyList<String>()) }
    fun leavePage() { if (!nav.popBackStack()) nav.navigate(lifeRoute()) { launchSingleTop = true } }
    fun back() {
        if (leaving) return
        tool = ""
        scope.launch { leaving = true
            try { withTimeout(3000) { vm.flush() }; leavePage() }
            catch (e: CancellationException) { if (e is TimeoutCancellationException) exitFailure = true else throw e }
            catch (_: Exception) { exitFailure = true }
            finally { leaving = false }
        }
    }
    BackHandler { back() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris -> scope.lifeJob {
        val assets = withContext(Dispatchers.IO) { uris.map(store::importAsset) }; assets.forEach(vm::addPhoto)
    } }
    var replaceIndex by remember { mutableIntStateOf(-1) }
    val replacePhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && replaceIndex >= 0) scope.lifeJob {
            val path = withContext(Dispatchers.IO) { store.importAsset(uri) }
            vm.edit { list -> list.getOrNull(replaceIndex)?.let { old -> list[replaceIndex] = CollageItem(old.id, old.type, store.resolve(path)).apply { offsetX = old.offsetX; offsetY = old.offsetY; scale = old.scale; rotation = old.rotation; price = old.price; linkedId = old.linkedId } } }
            replaceIndex = -1
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) scope.lifeJob { busy = true; try {
            withContext(Dispatchers.IO) {
                val canvas = vm.pages[vm.page]
                val bitmap = lifeExportBitmap(context, canvas)
                try { requireNotNull(context.contentResolver.openOutputStream(uri)).use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) } } finally { bitmap.recycle() }
            }; EaseToast.showSuccess("已导出当前页")
        } finally { busy = false } }
    }
    val exportAll = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.lifeJob { busy = true; try {
            val pages = vm.pages
            withContext(Dispatchers.IO) { java.util.zip.ZipOutputStream(requireNotNull(context.contentResolver.openOutputStream(uri))).use { zip ->
                pages.forEachIndexed { index, canvas ->
                    val bitmap = lifeExportBitmap(context, canvas)
                    try { zip.putNextEntry(java.util.zip.ZipEntry("Ease-${index + 1}.png")); check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, zip)); zip.closeEntry() } finally { bitmap.recycle() }
                }
            } }; EaseToast.showSuccess("已导出全部页面")
        } finally { busy = false } }
    }
    LifePage("生活创作", ::back, { Text(vm.status, modifier = Modifier.widthIn(max = 104.dp), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall) }) {
        if (!vm.loaded) { Column(Modifier.padding(24.dp)) { Text(vm.failure ?: "正在整理真实记录……") }; return@LifePage }
        val canvas = vm.pages[vm.page]
        val previewWidth = minOf(320f, LocalConfiguration.current.screenHeightDp * .44f * canvas.aspect).dp
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(vm.title, vm::rename, label = { Text("作品名称") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = InputFieldShape)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = vm.canUndo && !busy, onClick = vm::undo) { Text("撤销") }
                Text("${vm.page + 1} / ${vm.pages.size}", style = MaterialTheme.typography.labelMedium)
                TextButton(enabled = vm.canRedo && !busy, onClick = vm::redo) { Text("重做") }
            }
            Box(Modifier.width(previewWidth)) {
                LifePreview(canvas, Modifier.pointerInput(canvas, vm.page) {
                    detectTapGestures(onTap = { point ->
                        vm.selected = hitLifeItem(canvas, point.x, point.y, size.width.toFloat())
                    }, onDoubleTap = { point ->
                        vm.selected = hitLifeItem(canvas, point.x, point.y, size.width.toFloat())
                        canvas.items.getOrNull(vm.selected)?.takeIf { it.type == ItemType.TEXT }?.let { text = it.text; showText = true }
                    })
                }.pointerInput(vm.selected, vm.page) {
                    if (vm.selected >= 0) detectTransformGestures { _, pan, zoom, rotation ->
                        if (vm.selected in canvas.items.indices) vm.edit { list -> list[vm.selected].apply {
                            offsetX += pan.x * 600f / size.width; offsetY += pan.y * 600f / size.width
                            scale = (scale * zoom).coerceIn(.1f, 8f); this.rotation += rotation
                        } }
                    }
                })
                LifeSelectionOutline(canvas, vm.selected)
            }
            canvas.items.getOrNull(vm.selected)?.let { selected ->
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.Center) {
                    if (selected.type == ItemType.TEXT) TextButton(onClick = { text = selected.text; showText = true }) { Text("改文字") }
                    if (selected.type == ItemType.STICKER) TextButton(onClick = { replaceIndex = vm.selected; replacePhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("换照片") }
                    TextButton(onClick = { vm.edit { it[vm.selected].offsetX = 0f; it[vm.selected].rotation = 0f } }) { Text("居中摆正") }
                    TextButton(onClick = { tool = "调整" }) { Text("调大小") }
                }
            }
            if (vm.pages.size > 1) Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = vm.page > 0, onClick = { vm.page--; vm.selected = -1 }) { Text("上一页") }
                TextButton(enabled = vm.page < vm.pages.lastIndex, onClick = { vm.page++; vm.selected = -1 }) { Text("下一页") }
            }
            LifeHint(if (vm.selected >= 0) "拖动换位置 · 双指调整大小 · 修改自动保存" else "点选照片或文字，直接修改 · 双击文字可快改")
            vm.failure?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("照片", "文字", "样式", "调整", "素材").forEach { label ->
                TextButton(onClick = {
                    when (label) {
                        "照片" -> picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        "文字" -> { vm.selected = -1; text = ""; showText = true }
                        else -> tool = if (label == "素材") "内容" else label
                    }
                }, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
                    Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) {
                OutlinedButton(onClick = { exportMenu = true }, enabled = !busy && !leaving, modifier = Modifier.fillMaxWidth()) { Text("导出与更多") }
                com.healthdiary.app.ui.components.EaseGlassDropdownMenu(expanded = exportMenu, onDismissRequest = { exportMenu = false }) {
                    DropdownMenuItem(text = { Text("导出本页") }, onClick = { exportMenu = false; export.launch("Ease-$date-${vm.page + 1}.png") })
                    if (vm.pages.size > 1) DropdownMenuItem(text = { Text("导出全部 ${vm.pages.size} 页") }, onClick = { exportMenu = false; exportAll.launch("Ease-$date-全部页面.zip") })
                    DropdownMenuItem(text = { Text("AI 可选整理") }, onClick = { exportMenu = false; aiMenu = true })
                }
            }
            EasePrimaryButton(if (busy) "处理中" else if (vm.favorite) "更新收藏" else "收藏作品", { scope.lifeJob { busy = true; try { vm.collect(); EaseToast.showSuccess("作品已收藏") } finally { busy = false } } }, Modifier.weight(1f), enabled = !busy && !leaving)
        }
    }
    if (exitFailure) EaseAlertDialog(onDismissRequest = { exitFailure = false }, title = { Text("草稿尚未保存成功") }, text = { Text("最近成功保存的版本仍会保留 可以重试或先退出") }, confirmButton = { TextButton(onClick = { exitFailure = false; back() }) { Text("重试保存") } }, dismissButton = { TextButton(onClick = { exitFailure = false; leavePage() }) { Text("先退出") } })
    if (tool.isNotBlank()) com.healthdiary.app.ui.components.AppBottomSheet(onDismiss = { tool = "" }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.width((72f * vm.pages[vm.page].aspect).dp)) { LifePreview(vm.pages[vm.page]) }
                Column(Modifier.weight(1f)) { Text(tool, style = MaterialTheme.typography.titleLarge); LifeHint(vm.status) }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (tool) {
                "内容" -> {
                    LifeLink("添加照片", "加入自己的照片", com.healthdiary.app.ui.icons.EaseIcons.PhotoLibrary) { tool = ""; picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    LifeLink("添加文字", "留下一句话", com.healthdiary.app.ui.icons.EaseIcons.TextFields) { vm.selected = -1; text = ""; tool = ""; showText = true }
                    LifeLink("添加贴纸", "图形与已有素材", com.healthdiary.app.ui.icons.EaseIcons.StarBorder) { scope.lifeJob {
                        stickerFiles = withContext(Dispatchers.IO) { File(context.filesDir, "stickers").walkTopDown().filter { it.isFile && it.extension.lowercase() in listOf("png", "webp", "jpg", "jpeg") }.map { it.absolutePath }.toList() }; tool = ""; showStickers = true
                    } }
                    if (vm.source.isNotEmpty()) LifeLink("选择素材", "已选 ${vm.included.size} / ${vm.source.size} 条真实记录", com.healthdiary.app.ui.icons.EaseIcons.Tune) { pendingSources = vm.included; tool = ""; showSources = true }
                }
                "样式" -> {
                    Text("点选样式 自动排好 · 撤销可恢复上一个版面", style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        lifeTemplates.forEachIndexed { i, name -> Column(Modifier.width(82.dp).clickable { if (i != vm.template) { vm.regenerate(i, vm.aspect) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                            val sample = remember(i) { createLifeCanvas(emptyList(), LifeRange.of(LocalDate.now(), "day"), i, .75f, name) }
                            LifePreview(sample, Modifier.border(if (vm.template == i) 2.dp else 0.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)))
                            Text(name, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp))
                        } }
                    }
                    Text("作品比例", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("3:4" to .75f, "1:1" to 1f, "9:16" to .5625f).forEach { (label, aspect) -> LifeChoice(label, vm.aspect == aspect, { if (vm.aspect != aspect) { vm.regenerate(vm.template, aspect) } }, Modifier.weight(1f)) } }
                    Text("背景", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("白纸" to 0xFFFFFEFAL, "暖纸" to 0xFFFAF5E9L, "深灰" to 0xFF24272EL, "雾蓝" to 0xFFE8EEF8L).forEach { (name, color) -> LifeChoice(name, (vm.pages[vm.page].background as? CollageBg.Solid)?.color == color, { vm.background(color) }) } }
                }
                "调整" -> {
                    LifeHint("选择一个元素后再调整")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        vm.pages[vm.page].items.forEachIndexed { index, item -> LifeChoice(when(item.type) { ItemType.TEXT -> item.text.take(10).ifBlank { "文字" }; ItemType.STICKER -> "照片或贴纸 ${index + 1}"; else -> "图形 ${index + 1}" }, vm.selected == index, { vm.selected = if (vm.selected == index) -1 else index }) }
                    }
                    vm.pages[vm.page].items.getOrNull(vm.selected)?.let { item ->
                        val index = vm.selected
                        if (item.type == ItemType.TEXT) {
                            TextButton(onClick = { text = item.text; tool = ""; showText = true }) { Text("修改文字") }
                            LifeHint("字号"); Slider(item.fontSize.coerceIn(10f,70f), { value -> vm.edit { it[index].fontSize = value } }, valueRange = 10f..70f)
                            Row { listOf("深灰" to 0xFF1D2330L, "白色" to 0xFFFFFEFAL, "蓝色" to 0xFF5577E8L).forEach { (name, ink) -> TextButton(onClick = { vm.edit { it[index].textColor = ink } }) { Text(name) } } }
                            Row { listOf("左对齐", "居中", "右对齐").forEachIndexed { alignment, label -> TextButton(onClick = { vm.edit { it[index].textAlignIndex = alignment } }) { Text(label) } } }
                        }
                        if (item.type == ItemType.STICKER) TextButton(onClick = { tool = ""; replaceIndex = index; replacePhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("更换图片") }
                        LifeHint("大小"); Slider(item.scale.coerceIn(.2f,5f), { value -> vm.edit { it[index].scale = value } }, valueRange = .2f..5f)
                        LifeHint("旋转"); Slider(item.rotation.coerceIn(-180f,180f), { value -> vm.edit { it[index].rotation = value } }, valueRange = -180f..180f)
                        TextButton(onClick = { tool = "" }) { Text("回到画布拖动位置") }
                        Row { TextButton(onClick = { vm.edit { list -> val moved = list.removeAt(index); list.add(moved); vm.selected = list.lastIndex } }) { Text("置顶") }; TextButton(onClick = { vm.edit { list -> val moved = list.removeAt(index); list.add(0, moved); vm.selected = 0 } }) { Text("置底") }; TextButton(onClick = { vm.edit { it.removeAt(index) }; vm.selected = -1 }) { Text("删除元素") } }
                        TextButton(onClick = { vm.selected = -1 }) { Text("取消选择") }
                    }
                }
            }
            TextButton(onClick = { tool = "" }) { Text("收起工具") }
            Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showText) EaseAlertDialog(onDismissRequest = { showText = false }, title = { Text("作品文字") }, text = { OutlinedTextField(text, { text = it }, minLines = 3, shape = InputFieldShape) }, confirmButton = { TextButton(onClick = {
        val selected = vm.selected
        vm.edit { list -> if (selected in list.indices && list[selected].type == ItemType.TEXT) list[selected].text = text else { list.add(CollageItem(UUID.randomUUID().toString(), ItemType.TEXT).apply { this.text = text; fontId = "system"
            val background = (vm.pages[vm.page].background as? CollageBg.Solid)?.color ?: 0xFFFFFFFFL
            textColor = if (androidx.core.graphics.ColorUtils.calculateLuminance(background.toInt()) < .35) 0xFFFFFEFAL else 0xFF1D2330L
        }); vm.selected = list.lastIndex } }; showText = false
    }) { Text("保存文字") } })
    if (showStickers) EaseAlertDialog(onDismissRequest = { showStickers = false }, title = { Text("选择贴纸") }, text = { Column(Modifier.heightIn(max = 400.dp).verticalScrollCompat()) {
        LifeHint("复用已有贴纸 加入作品时保存独立素材")
        Row { listOf("ring" to "虚线圈", "arrow" to "箭头", "rect" to "纸条").forEach { (kind, name) -> TextButton(onClick = {
            vm.edit { list -> list.add(CollageItem("user_shape_" + UUID.randomUUID().toString(), ItemType.SHAPE).apply { shapeKind = kind; textColor = 0xFF5577E8; artWidth = 100f; artHeight = 60f; arrowDx = 100f; arrowDy = 0f }); vm.selected = list.lastIndex }; showStickers = false
        }) { Text(name) } } }
        stickerFiles.forEach { path -> Row { LifePhoto(path, store, Modifier.size(60.dp)); TextButton(onClick = { scope.lifeJob { val retained = withContext(Dispatchers.IO) { store.retain(path) }; vm.addPhoto(retained); showStickers = false } }) { Text("加入贴纸") } } }
        if (stickerFiles.isEmpty()) LifeHint("还没有已有照片贴纸可以先添加照片或使用上面的图形")
    } }, confirmButton = { TextButton(onClick = { showStickers = false }) { Text("关闭") } })
    if (showSources) EaseAlertDialog(onDismissRequest = { showSources = false }, title = { Text("选择真实素材") }, text = { Column(Modifier.heightIn(max = 400.dp).verticalScrollCompat()) {
        LifeHint("已选 ${pendingSources.size} 条 · 应用后重新排版 可撤销手动布局调整")
        Row { TextButton(onClick = { pendingSources = vm.source.map { it.id }.toSet() }) { Text("全选") }; TextButton(onClick = { pendingSources = emptySet() }) { Text("清空") } }
        vm.source.forEach { s -> Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Checkbox(s.id in pendingSources, { checked -> pendingSources = if (checked) pendingSources + s.id else pendingSources - s.id }); Text("${s.date} · ${s.text.ifBlank { "照片" }}") } }
    } }, confirmButton = { TextButton(onClick = { (vm.included union pendingSources).filter { (it in vm.included) != (it in pendingSources) }.forEach(vm::toggleSource); vm.regenerate(fromSources = true); showSources = false }) { Text("应用并排版") } }, dismissButton = { TextButton(onClick = { showSources = false }) { Text("取消") } })
    if (aiMenu) EaseAlertDialog(onDismissRequest = { aiMenu = false }, title = { Text("AI 可选增强") }, text = { Column { listOf("润色标题", "优化描述", "推荐创作风格", "整理生活回忆").forEach { mode -> TextButton(onClick = {
        aiInput = if (mode == "润色标题") vm.title else vm.pages.flatMap { it.items }.filter { it.type == ItemType.TEXT }.joinToString("\n") { it.text }
        aiMode = mode; aiMenu = false
    }) { Text(mode) } } } }, confirmButton = { TextButton(onClick = { aiMenu = false }) { Text("取消") } })
    aiMode?.let { mode -> EaseAlertDialog(onDismissRequest = { if (!busy) aiMode = null }, title = { Text(mode) }, text = { Column { LifeHint("将使用现有 AI 配置发送下面的文字 可能产生服务商费用；不发送图片或其他历史记录可先删改")
        OutlinedTextField(aiInput, { aiInput = it }, minLines = 3, maxLines = 7, shape = InputFieldShape)
    } }, confirmButton = { TextButton(enabled = !busy, onClick = { scope.lifeJob { busy = true; try {
        val cfg = container.aiClientConfigOnce(); require(cfg.apiKey.isNotBlank()) { "请先在现有 AI 设置配置服务 本地功能仍可使用" }
        aiResult = OpenAiClient(cfg.apiKey, cfg.baseUrl, cfg.model).completeText("你是中文生活作品编辑任务：${mode} 只使用用户提供的事实 不补写经历 不做健康诊断 不要求打卡只返回候选文本\n" + aiInput, 700).getOrThrow()
        aiResultMode = mode
        aiMode = null
    } finally { busy = false } } }) { Text(if (busy) "处理中" else "发送这段文字") } }, dismissButton = { TextButton(enabled = !busy, onClick = { aiMode = null }) { Text("取消") } }) }
    aiResult?.let { result -> EaseAlertDialog(onDismissRequest = { aiResult = null }, title = { Text("AI 候选内容") }, text = { Text(result) }, confirmButton = { TextButton(onClick = {
        if (aiResultMode == "润色标题") { vm.rename(result) }
        else { text = result; vm.selected = -1; showText = true }; aiResult = null
    }) { Text(if (aiResultMode == "润色标题") "采用标题" else "作为作品文字编辑") } }, dismissButton = { TextButton(onClick = { aiResult = null }) { Text("不用了") } }) }
}

@Composable
private fun Modifier.verticalScrollCompat(): Modifier = this.then(Modifier.verticalScroll(rememberScrollState()))
