package com.healthdiary.app.ui.notes

import com.healthdiary.app.ui.components.EaseToolbarButton

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.NoteEntity
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.bottomFadeScrim
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.PosterShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 心情按钮的直径。需求指定 48dp */
private val MoodButtonSize = 40.dp

/** 选项胶囊的高与圆角。需求指定 34dp / 17dp */
private val PillHeight = 34.dp
private val PillShape = RoundedCornerShape(17.dp)

/**
 * 写 / 改一条笔记。
 *
 * 正文使用完整可用空间；底部仅保留照片与样式入口。
 * 模板、纸色、心情和附加内容在可滚动面板中选择，键盘不会把纸张挤成缩略图。
 *
 * ## 心情文案那句话不落进正文
 *
 * [lineOn] + [line] 是分开的两个状态，只有「完成」时才把两者合成一段写进 `content`。
 * 好处是开关关掉那句话就没了（不用去正文里删），换心情也只替换这一句、不动正文。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    container: AppContainer,
    navController: NavController,
    noteId: Long,
    initialDate: String
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val dark = LocalDarkTheme.current
    val surface1 = if (dark) Color(0xFF262B34) else LocalEaseTokens.current.overlay.tile
    val accent = MaterialTheme.colorScheme.primary
    val grey = MaterialTheme.colorScheme.onSurfaceVariant

    val savedMsg = stringResource(R.string.toast_saved)
    val shareFailMsg = stringResource(R.string.note_share_failed)
    val pickMoodMsg = stringResource(R.string.toast_note_pick_mood_first)
    val noFoodMsg = stringResource(R.string.toast_note_no_food_today)

    var date by rememberSaveable { mutableStateOf(initialDate.ifBlank { DateUtils.today() }) }
    var text by rememberSaveable { mutableStateOf("") }
    var dirty by rememberSaveable { mutableStateOf(false) }
    var photos by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var photoWriting by rememberSaveable { mutableStateOf("[]") }
    fun photoEntries() = photos.mapIndexed { index,path -> NoteCanvasDocument.photo(NotePhotos.entries(photoWriting).find { it.path==path } ?: NotePhotoEntry(path),index) }
    var canvasState by rememberSaveable { mutableStateOf("") }
    var editingObject by remember { mutableStateOf<String?>(null) }
    var insertedSticker by remember { mutableStateOf<String?>(null) }
    var canvasObjectSelected by remember { mutableStateOf(false) }
    fun canvasDocument() = NoteCanvasDocument.read("[$canvasState]") ?: NoteCanvasDocument.fromLegacy(text,NotePhotos.entries(photoWriting))
    fun changeCanvas(doc: NoteCanvasDocument) { canvasState=doc.json().toString();text=doc.content();dirty=true }
    var importing by remember { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }
    var showStickers by rememberSaveable { mutableStateOf(false) }
    val photoCount = photos.count { !NotePhotos.isSticker(it) }
    val photoPicker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia(8)) { uris ->
        scope.launch {
            importing = true
            try {
                val remaining = (8 - photos.count { !NotePhotos.isSticker(it) }).coerceAtLeast(0)
                for (uri in uris.take(remaining)) { val path=NotePhotos.import(context,uri); photos=ArrayList(photos+path); dirty=true }
            } catch (_: Exception) { EaseToast.showError("照片导入失败 请重试") }
            finally { importing=false }
        }
    }
    /** Retain the legacy value when editing an existing note. Palettes are fixed by layout. */
    var colorId by rememberSaveable { mutableIntStateOf(0) }
    /** -1 = 没选心情。**不是 0** —— 0 会和「第 1 级」的下标语义打架，见 [NoteMood] */
    var moodLevel by rememberSaveable { mutableIntStateOf(-1) }
    var lineOn by rememberSaveable { mutableStateOf(false) }
    var line by rememberSaveable { mutableStateOf("") }
    var kcalOn by rememberSaveable { mutableStateOf(false) }
    /** null = 还没读出来。0f = 读出来了但那天没记饮食 —— 两者要分开，见下面的置灰判据 */
    var kcal by remember { mutableStateOf<Float?>(null) }
    var askDiscard by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val mood = NoteMood.byLevel(moodLevel)
    val readOnly by container.readOnly.collectAsStateWithLifecycle()

    // ⚠️ **分页器的当前页就是版式的唯一真源**。
    //
    // 之前这里另有一个 `templateId` 状态：装载时写进去、保存时读出来，
    // 但**从来没有从分页器同步回来**。后果是两条一起坏：
    //   1. 打开一条旧笔记，卡片停在第一页（纸条），而不是它自己的版式；
    //   2. 用户左右滑到别的版式，存进去的还是装载时那个值 ——「滑了没用」。
    // 现在只留分页器这一个来源，滑到哪页就是哪页。
    var templateIds by rememberSaveable(noteId) { mutableStateOf(ArrayList(ActiveNoteTemplateIds)) }
    val pagerState = rememberPagerState(pageCount = { templateIds.size })
    val templateId = templateIds.getOrElse(pagerState.currentPage) { ActiveNoteTemplateIds.first() }
    LaunchedEffect(pagerState.currentPage) {
        canvasObjectSelected=false
        editingObject=null
        focusManager.clearFocus()
        keyboard?.hide()
    }

    // 装载完成前不许把「上次用过的版式」写回去：分页器第一帧还停在第 0 页，
    // 那一下会把用户真正记住的版式冲成纸条
    var styleReady by remember { mutableStateOf(false) }
    var initialized by rememberSaveable(noteId) { mutableStateOf(false) }

    // 开一篇笔记时的初值，**只灌一次**，之后用户改的就是真源：
    // 改已有的 → 用那条自己的版式和颜色；新写 → 用**上次用过的**（需求二.3）
    LaunchedEffect(noteId) {
        if(initialized) { styleReady=true; return@LaunchedEffect }
        try {
            val wanted = if (noteId > 0L) {
                val n = container.repository.noteDao.byId(noteId)
                if (n != null) {
                    date = n.date
                    text = n.content
                    photos = ArrayList(NotePhotos.paths(n.photosJson))
                    photoWriting = n.photosJson
                    canvasState=NoteCanvasDocument.read(n.photosJson)?.json()?.toString().orEmpty()
                    colorId = n.colorId
                    moodLevel = n.moodLevel ?: -1
                    normalizeTemplateId(n.templateId)
                } else {
                    EaseToast.showError("这篇笔记已不存在")
                    navController.popBackStack()
                    return@LaunchedEffect
                }
            } else {
                colorId = container.settingsStore.noteLastColor.first()
                normalizeTemplateId(container.settingsStore.noteLastTemplate.first())
            }
            // 把分页器滚到这条笔记自己的版式上
            if (noteId > 0L && wanted !in ActiveNoteTemplateIds) {
                templateIds = arrayListOf(wanted).apply { addAll(ActiveNoteTemplateIds) }
            }
            val wantedPage = templateIds.indexOf(wanted).coerceAtLeast(0)
            if (wantedPage != pagerState.currentPage) pagerState.scrollToPage(wantedPage)
            initialized=true
            styleReady = true
        } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
        catch (_: Exception) { EaseToast.showError("笔记读取失败 请返回后重试") }
    }

    // 当日摄入：跟着日期走
    LaunchedEffect(date) { kcal = container.repository.intakeKcalOn(date) }

    // 版式/颜色一律**记住**：滑到哪一页、挑了哪支色，立刻写回设置，
    // 下次新写一条就默认是这一套。
    // 用 currentPage 而不是 settledPage：手指还没松开就已经知道要去哪一页了，
    // 记的是「用户最后停在哪」，晚一格记反而会漏掉最后一次滑动
    LaunchedEffect(templateId, colorId, styleReady) {
        if (!styleReady) return@LaunchedEffect
        container.settingsStore.setNoteLastStyle(templateId, colorId)
    }

    /** 有饮食记录才让「当日摄入」可点。null（还没读出来）也算不可点 */
    val hasFood = (kcal ?: 0f) > 0f

    fun currentLine(): String = if (lineOn && mood != null) line else ""

    fun applyMood(next: NoteMood?) {
        moodLevel = next?.level ?: -1
        dirty = true
        if (next == null) {
            // 取消心情 → 那句文案一起撤掉：「心情文案」没有心情就无从谈起
            lineOn = false
            line = ""
        } else if (lineOn) {
            // 开着开关时换心情 = 换一句话；关着就不动，免得用户没要求却多出一句
            line = next.randomLine(context)
        }
    }

    fun doSave() {
        if (!container.repository.canEditRecords()) return
        if (saving || importing || !styleReady) return
        val body = canvasDocument().content().trim()
        val extra = currentLine()
        val composed = if (extra.isNotBlank() && body.isNotEmpty()) "$body\n\n$extra" else body
        saving = true
        scope.launch {
            try {
            val existing = if (noteId > 0L) container.repository.noteDao.byId(noteId) else null
            if(NoteEditorPolicy.action(existing!=null,composed,photos.size)!=NoteEditorPolicy.Action.SAVE_CONTENT) {
                if(existing!=null) {
                    container.repository.deleteNote(existing)
                    EaseToast.showSuccess("已清空笔记")
                }
                dirty=false
                navController.popBackStack()
                return@launch
            }
            val moodValue = moodLevel.takeIf { it in 1..5 }
            if (existing != null) {
                container.repository.updateNote(
                    existing.copy(
                        date = date,
                        content = composed,
                        templateId = templateId,
                        colorId = colorId,
                        photosJson = NoteCanvasDocument.encode(photoEntries(),canvasDocument().let { d -> if(extra.isNotBlank()) d.copy(texts=d.texts.filterNot { it.id=="mood" }+NoteTextObject("mood",extra,y=.88f)) else d }),
                        moodLevel = moodValue
                    )
                )
            } else {
                container.repository.noteDao.insert(
                    NoteEntity(
                        date = date,
                        content = composed,
                        createdAt = DateUtils.nowMillis(),
                        templateId = templateId,
                        colorId = colorId,
                        photosJson = NoteCanvasDocument.encode(photoEntries(),canvasDocument().let { d -> if(extra.isNotBlank()) d.copy(texts=d.texts.filterNot { it.id=="mood" }+NoteTextObject("mood",extra,y=.88f)) else d }),
                        moodLevel = moodValue
                    )
                )
            }
            EaseToast.showSuccess(savedMsg)
            dirty=false
            navController.popBackStack()
            } catch (_: Exception) { EaseToast.showError("笔记保存失败 内容已保留 请重试") }
            finally { saving=false }
        }
    }

    /**
     * 导出当前模板页的卡片，走系统分享。
     *
     * 复用 [PosterShare]（它把图写进 `cacheDir/posters` 再用 FileProvider 分享，
     * **不往系统相册里塞东西**）——用户只是要发出去，不是要存一张图。
     * 压缩是耗时的大头，放 IO 线程；`startActivity` 必须回主线程。
     */
    fun shareCard() {
        if (!styleReady || importing) {
            EaseToast.showError(shareFailMsg)
            return
        }
        scope.launch {
            val ok = runCatching {
                val bitmap = withContext(Dispatchers.IO) { NoteJournalExport.render(context,date,text,photos,colorId,templateId,photoEntries(),canvasDocument()) }
                val file = withContext(Dispatchers.IO) {
                    PosterShare.writeToCache(context, bitmap, "Ease_笔记")
                } ?: return@runCatching false
                PosterShare.shareCached(context, file)
            }.getOrDefault(false)
            if (!ok) EaseToast.showError(shareFailMsg)
        }
    }

    fun leaveEditor() {
        if(saving || importing) return
        if (!styleReady) { navController.popBackStack(); return }
        if(readOnly || !dirty) navController.popBackStack()
        else if(!NoteEditorPolicy.hasContent(text,photos.size)) doSave()
        else askDiscard=true
    }
    BackHandler { leaveEditor() }

    val clearOnSave = noteId > 0 && dirty && !NoteEditorPolicy.hasContent(text, photos.size)
    val canSave = styleReady && !saving && !readOnly && !importing
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
    ) {
        // ---------- 顶栏（全站统一规范） ----------
        com.healthdiary.app.ui.components.TopBarGlassContainer {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(start = 6.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                com.healthdiary.app.ui.components.PageBackButton(::leaveEditor, stringResource(R.string.a11y_note_back))
                Spacer(Modifier.width(2.dp))
                Column(Modifier.weight(1f).padding(end = 6.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        "笔记",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("$date · ${noteStyleName(templateId)}",
                        style = MaterialTheme.typography.labelSmall, color = grey, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                EaseToolbarButton(EaseIcons.Share, stringResource(R.string.a11y_note_share), ::shareCard,
                    enabled = styleReady && !importing && (text.isNotBlank() || photos.isNotEmpty()))
                EaseToolbarButton(
                    if (clearOnSave && !saving) EaseIcons.DeleteOutline else EaseIcons.Check,
                    when {
                        saving -> "保存中…"
                        clearOnSave -> "清空"
                        else -> stringResource(R.string.note_done)
                    },
                    ::doSave,
                    enabled = canSave,
                    emphasized = true,
                    tint = if (clearOnSave) colors.error else colors.primary
                )
            }
        }

        // ---------- Full-size writing surface, with horizontally selectable paper styles ----------
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = styleReady && editingObject == null && !canvasObjectSelected,
                modifier = Modifier.fillMaxSize().alpha(if (styleReady) 1f else 0f),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                pageSpacing = 12.dp
            ) { page ->
                val isCurrent = page == pagerState.currentPage

                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    NoteTemplateCard(
                        templateId = templateIds[page],
                        colorId = colorId,
                        date = date,
                        modifier = Modifier.fillMaxSize(),
                        meta = NoteCardMeta(text, mood),
                        footer = if (kcalOn && hasFood) {
                            { fm ->
                                val p = notePaper()
                                Text(
                                    stringResource(R.string.note_pill_kcal, Format.kcalGrouped(kcal ?: 0f)),
                                    modifier = fm,
                                    style = p.bodyTextStyle().copy(
                                        fontSize = 11.sp,
                                        letterSpacing = 0.5.sp,
                                        color = p.faint,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }
                        } else null
                    ) { m ->
                        NoteCanvasEditor(canvasDocument(),photoEntries(),isCurrent && !(readOnly || saving || importing || !styleReady),
                            if (isCurrent) editingObject else null,
                            onEditing={ editingObject=it },onDocument=::changeCanvas,onPhoto={ entry ->
                                val doc=canvasDocument();canvasState=doc.json().toString()
                                photoWriting=NotePhotos.encodeEntries(photoEntries().map { if(it.path==entry.path) entry else it });dirty=true
                            },onDeletePhoto={ path ->
                                photos=ArrayList(photos-path)
                                if (insertedSticker == path) insertedSticker = null
                                dirty=true
                            },modifier=m,
                            onSelectionChanged={ if (isCurrent) canvasObjectSelected=it },
                            insertedSticker = if (isCurrent) insertedSticker else null)

                    }
                }
            }
        }

        // A single compact toolbar leaves the writing area above the keyboard intact.
        HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = colors.outlineVariant.copy(alpha = .38f))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            NoteTool(EaseIcons.PhotoLibrary, if (importing) "导入中…" else "照片 $photoCount/8", Modifier.weight(1f),
                enabled = canSave && photoCount < 8) {
                focusManager.clearFocus()
                keyboard?.hide()
                photoPicker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            NoteTool(EaseIcons.StarBorder, "贴纸", Modifier.weight(1f), enabled = canSave) {
                focusManager.clearFocus(); keyboard?.hide(); showStickers = true
            }
            NoteTool(EaseIcons.TextFields, "文字", Modifier.weight(1f), enabled = canSave) {
                val id="text-${System.nanoTime()}";val doc=canvasDocument()
                changeCanvas(doc.copy(texts=doc.texts+NoteTextObject(id,"",y=(.08f+doc.texts.size*.06f).coerceAtMost(.7f))))
                editingObject=id
            }
            NoteTool(EaseIcons.Palette, "样式与心情", Modifier.weight(1f), enabled = canSave) {
                focusManager.clearFocus(); keyboard?.hide(); showAppearance = true
            }
        }
    }


    if (showStickers) com.healthdiary.app.ui.collage.JournalStickerSheet(onDismiss = { showStickers = false }) { source ->
        val path = NotePhotos.importSticker(context, source)
        val doc = canvasDocument()
        val slot = photos.count(NotePhotos::isSticker) % 12
        val placement = org.json.JSONObject().put("canvas", true).put("px", .67 - (slot % 3) * .055)
            .put("py", .24 + (slot / 3) * .13).put("w", .24)
        photoWriting = NotePhotos.encodeEntries(photoEntries() + NotePhotoEntry(path, layout = placement.toString()))
        canvasState = doc.json().toString()
        photos = ArrayList(photos + path)
        editingObject = null
        insertedSticker = path
        dirty = true
    }
    if(showAppearance) AppBottomSheet(onDismiss={ showAppearance=false }) {
        Column(Modifier.fillMaxWidth().heightIn(max=520.dp).verticalScroll(rememberScrollState()).padding(horizontal=20.dp,vertical=12.dp)) {
            SheetHeader("样式与心情",onClose={ showAppearance=false })
            Text("模板",fontSize=12.sp,fontWeight=FontWeight.Medium,modifier=Modifier.padding(bottom=8.dp))
            NoteTemplatePicker(templateIds, templateId) { index ->
                scope.launch { pagerState.scrollToPage(index) }
                showAppearance = false
            }
            Spacer(Modifier.height(8.dp))
            // 第一行：今天心情 + 已选心情名
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.note_mood_today),
                    fontSize = 13.sp,
                    color = grey,
                    modifier = Modifier.weight(1f)
                )
                // 没选就什么都不显示 —— 需求原话「没选时不显示」
                mood?.let {
                    Text(
                        stringResource(it.nameRes),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = accent
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // 第二行：5 个 48dp 圆，在整行宽度里均匀分布。**再点一次已选的可以取消**
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NoteMood.all.forEach { m ->
                    val on = mood == m
                    Box(
                        Modifier
                            .size(MoodButtonSize)
                            .clip(CircleShape)
                            .background(if (on) NoteAccentFill else surface1)
                            .clickable { applyMood(if (on) null else m) },
                        contentAlignment = Alignment.Center
                    ) {
                        MoodGlyph(
                            mood = m,
                            size = if (on) 48.dp else 41.dp,
                            tint = if (on) accent else grey
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 第三行：两个小胶囊开关
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OptionPill(
                    on = lineOn,
                    // 没选心情就没得可补 —— 置灰并且点一下告诉用户为什么
                    enabled = mood != null,
                    onClick = {
                        if (mood == null) {
                            EaseToast.showError(pickMoodMsg)
                        } else {
                            lineOn = !lineOn
                            dirty = true
                            if (lineOn) line = mood.randomLine(context) else line = ""
                        }
                    },
                    icon = { on ->
                        MoodGlyph(
                            mood = if (on) mood else null,
                            size = 14.dp,
                            tint = if (on) accent else grey
                        )
                    },
                    label = stringResource(R.string.note_pill_mood_line)
                )
                OptionPill(
                    on = kcalOn,
                    enabled = hasFood,
                    onClick = {
                        if (!hasFood) {
                            EaseToast.showError(noFoodMsg)
                        } else {
                            kcalOn = !kcalOn
                        }
                    },
                    icon = null,
                    label = stringResource(
                        R.string.note_pill_kcal,
                        Format.kcalGrouped(kcal ?: 0f)
                    )
                )
            }

            Spacer(Modifier.height(12.dp))
            EasePrimaryButton("完成",{ showAppearance=false },Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
    }

    if (askDiscard) {
        EaseAlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(stringResource(R.string.note_discard_title)) },
            text = { Text(stringResource(R.string.note_discard_body)) },
            confirmButton = {
                EasePrimaryButton(
                    onClick = {
                        askDiscard = false
                        navController.popBackStack()
                    }
                ) { Text(stringResource(R.string.note_discard_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { askDiscard = false }) {
                    Text(stringResource(R.string.note_discard_keep))
                }
            }
        )
    }
}

@Composable
private fun NoteTool(icon: EaseGlyph, label: String, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.heightIn(min = 50.dp).clip(RoundedCornerShape(12.dp))
        .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
        .padding(horizontal = 3.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
        Icon(icon, null, Modifier.size(19.dp), tint = colors.primary.copy(alpha = if (enabled) 1f else .38f))
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant.copy(alpha = if (enabled) 1f else .46f),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * 选项胶囊：高 34dp、圆角 17dp、13sp，可选带一个前置小图标。
 *
 * ⚠️ **关掉时也照样能点**（置灰不等于禁用点击）：需求要求「置灰，点击提示」，
 * 所以这里不用 `Modifier.clickable(enabled = false)`——那样点了毫无反应，
 * 用户不知道为什么没动静。
 */
@Composable
private fun OptionPill(
    label: String,
    on: Boolean,
    enabled: Boolean,
    icon: (@Composable (Boolean) -> Unit)?,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    val fg = when {
        !enabled -> grey.copy(alpha = 0.45f)
        on -> accent
        else -> grey
    }
    val bg = if (on && enabled) NoteAccentFill
    else if (enabled) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)

    Row(
        Modifier
            .height(PillHeight)
            .clip(PillShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            icon(on && enabled)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (on && enabled) FontWeight.Medium else FontWeight.Normal,
            color = fg,
            maxLines = 1
        )
    }
}

// 顶栏那个 36dp 圆按钮走共享的 [NoteCircleButton]（首页、写笔记页、本子页共用一份实现）。
