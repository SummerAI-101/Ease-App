package com.healthdiary.app.ui.notes

import com.healthdiary.app.ui.components.EaseToolbarButton

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.NoteEntity
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.UnifiedDateBar
import com.healthdiary.app.ui.components.fabColors
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.util.DateUtils
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 笔记首页。
 *
 * ## 点击规则是**白名单**
 *
 * 需求第一条点名了只有这些东西能点：右下角铅笔、空状态里的「写一篇」、
 * 笔记卡片、一周条里的日期、右上角的两个圆按钮、本月进度卡。
 * **页面空白处一律不响应。**
 *
 * 上一版这里是**黑名单**式的写法：空状态铺了一个 `fillMaxSize()` 的 `clickable`，
 * 于是整块空白都能点进编辑页——用户点哪儿都跳走，像是页面「粘手」。
 * 现在页面上没有任何一处「兜底点击」，要能点的地方各自显式挂。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(container: AppContainer, navController: NavController) {
    val vm: NotesViewModel = viewModel { NotesViewModel(container.repository) }
    val bookVm: NoteBooksViewModel = viewModel {
        NoteBooksViewModel(container.repository, container.settingsStore)
    }
    val notes by vm.notes.collectAsStateWithLifecycle()
    val earned by bookVm.earned.collectAsStateWithLifecycle()
    val seen by bookVm.seen.collectAsStateWithLifecycle()

    val dark = LocalDarkTheme.current
    val accent = MaterialTheme.colorScheme.primary
    // 「surface-1」：全 App 统一的「一块淡底」（浮层内部的 tile 色）。深色下是暗底
    val (fabBg, fabFg) = fabColors(container)
    val readOnly by container.readOnly.collectAsStateWithLifecycle()

    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    /** 一周条里选中的那天。空串 = 今天 */
    var pickedDate by rememberSaveable { mutableStateOf("") }
    var sheetTarget by remember { mutableStateOf<NoteEntity?>(null) }

    val today = remember { DateUtils.today() }

    // 分享卡片按**当月**出，所以取今天所在月的 1 号
    val shareMonth = remember(today) { DateUtils.startOfMonth(today) }
    val activeDate = pickedDate.ifBlank { today }

    // 每次进这一页踢一脚：跨月那一刻没有任何数据会变，但上个月该发本子了
    LaunchedEffect(Unit) { bookVm.refresh() }

    val noteDeleted = stringResource(R.string.toast_deleted)
    val undoLabel = stringResource(R.string.action_undo)

    val searching = query.isNotBlank()
    val visible = remember(notes, query, activeDate, searching) {
        if (searching) notes.filter { it.content.contains(query.trim(), ignoreCase = true) }
        else notes.filter { it.date == activeDate }
    }

    // 每天有没有笔记（画小点用）。和「当前选中哪天」无关，所以从全部笔记算
    val countByDate = remember(notes) { notes.groupingBy { it.date }.eachCount() }


    val monthKey = NoteBooks.monthKeyOf(today)
    val monthCount = remember(notes, monthKey) { NoteBooks.countByMonth(notes)[monthKey] ?: 0 }
    val hasNewBook = remember(earned, seen) { earned.any { it !in seen } }

    fun openNew(date: String) {
        if (readOnly) { com.healthdiary.app.ui.components.showCannotEdit(); return }
        navController.navigate(Routes.noteEdit(Routes.NO_NOTE, date))
    }

    fun deleteNote(note: NoteEntity) {
        if (readOnly) { com.healthdiary.app.ui.components.showCannotEdit(); return }
        vm.delete(note)
        EaseToast.showSuccess(noteDeleted, actionLabel = undoLabel) { vm.restore(note) }
    }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.ScrollingGlassHeader(
        state = listState,
        minimumHeight = 60.dp,
        heading = {
            com.healthdiary.app.ui.components.SubTopBar(
                title = stringResource(R.string.tool_notes),
                onBack = { navController.popBackStack() }
            ) {
                EaseToolbarButton(EaseIcons.Share, stringResource(R.string.share_card_title),
                    { navController.navigate(Routes.shareNotes(shareMonth)) })
                EaseToolbarButton(EaseIcons.MenuBook, stringResource(R.string.a11y_note_book),
                    { navController.navigate(Routes.NOTE_BOOKS) },
                    badge = if (hasNewBook) { {
                        Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.error, CircleShape))
                    } } else null)
                EaseToolbarButton(if (searchOpen) EaseIcons.Close else EaseIcons.Search,
                    stringResource(R.string.note_search), {
                        searchOpen = !searchOpen
                        if (!searchOpen) query = ""
                    })
            }
        }
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = topInset,
                bottom = 24.dp + navBottom
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (searchOpen) {
                item(key = "notes_search") {
                    AppTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = stringResource(R.string.note_search_hint),
                        singleLine = true,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            item(key = "notes_date_bar") {
                UnifiedDateBar(
                    date = activeDate,
                    onDateChange = { pickedDate = if (it == today) "" else it },
                    modifier = Modifier.padding(horizontal = 16.dp),
                    hasRecord = { (countByDate[it] ?: 0) > 0 }
                )
            }

            if (!searching) {
                item(key = "notes_month_progress") {
                    MonthProgressCard(
                        done = monthCount,
                        onClick = { navController.navigate(Routes.NOTE_BOOKS) },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            if (visible.isEmpty()) {
                item(key = "notes_empty") {
                    DayEmptyCard(
                        isToday = activeDate == today,
                        searching = searching,
                        onWrite = { openNew(activeDate) },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }
            } else {
                itemsIndexed(visible, key = { _, n -> n.id }) { index, note ->
                    val prev = visible.getOrNull(index - 1)
                    Box(Modifier.padding(start = 12.dp, end = 20.dp)) {
                        NoteTimelineRow(
                            note = note,
                            newDay = index == 0 || prev?.date != note.date,
                            lastOfDay = visible.getOrNull(index + 1)?.date != note.date,
                            accent = accent,
                            ink = MaterialTheme.colorScheme.onSurface,
                            faint = MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = { navController.navigate(Routes.noteEdit(note.id, note.date)) },
                            onLongClick = { sheetTarget = note }
                        )
                    }
                }
            }
        }
    }

    sheetTarget?.let { note ->
        NoteActionSheet(
            onDelete = {
                sheetTarget = null
                deleteNote(note)
            },
            onDismiss = { sheetTarget = null }
        )
    }
}

// ======================================================================
// 本月进度卡
// ======================================================================

/** 当月本子入口，显示已自动收录篇数。 */
@Composable
private fun MonthProgressCard(
    done: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    EaseCard(modifier = modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.glyph_note_book), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("本月的本子已经送达", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("已收录 $done 篇 · 月册与全年合订本", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("翻开 →", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
        }
    }
}

// ======================================================================
// 当天没有笔记时的空状态卡
// ======================================================================

/**
 * 淡描边的一张卡 + 一个「写一篇」小胶囊。
 *
 * ⚠️ **卡片本身不可点**，只有胶囊可点。卡片可点的话，用户想划一下页面
 * 就会莫名其妙进编辑页（需求第一条要修的就是这件事）。
 */
@Composable
private fun DayEmptyCard(
    isToday: Boolean,
    searching: Boolean,
    onWrite: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxWidth()
            // 淡描边、**不填底**：这张卡是「这里本该有内容」的占位，
            // 填一块底色会显得它和真正的笔记卡是同一层级
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), RoundedCornerShape(20.dp)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(28.dp))
        Text(
            stringResource(
                when {
                    searching -> R.string.note_search_empty
                    isToday -> R.string.note_today_empty
                    else -> R.string.note_day_empty
                }
            ),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!searching) {
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(percent = 50))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = .12f))
                    .clickable(onClick = onWrite)
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(
                    stringResource(if (isToday) R.string.note_write_one else R.string.note_write_one_past),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

// ======================================================================
// 时间线
// ======================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NoteTimelineRow(
    note: NoteEntity,
    newDay: Boolean,
    lastOfDay: Boolean,
    accent: Color,
    ink: Color,
    faint: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Match the editor page proportions so the paper and writing keep their shape.
        val cardHeight = (maxWidth - 84.dp).coerceAtLeast(1.dp) / NoteCanvasDocument.ASPECT
        Row(Modifier.fillMaxWidth().height(cardHeight)) {
            Column(
                Modifier
                    .width(52.dp)
                    .padding(top = 2.dp),
                horizontalAlignment = Alignment.End
            ) {
                if (newDay) {
                    Text(
                        monthDaySlash(note.date),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = ink.copy(alpha = 0.8f)
                    )
                }
                Text(DateUtils.hhmm(note.createdAt), fontSize = 10.sp, color = faint)
            }

            Spacer(Modifier.width(8.dp))
            Rail(
                newDay = newDay,
                lastOfDay = lastOfDay,
                accent = accent,
                faint = faint,
                holeFill = LocalEaseTokens.current.overlay.fill
            )
            Spacer(Modifier.width(10.dp))

            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            ) {
                ScaledNoteCard(note)
            }
        }
    }
}

/** 中间的竖线 + 空心圆点 */
@Composable
private fun Rail(newDay: Boolean, lastOfDay: Boolean, accent: Color, faint: Color, holeFill: Color) {
    val density = LocalDensity.current
    val dotY = 14.dp
    val stroke = with(density) { 1.dp.toPx() }
    val dotR = with(density) { 4.dp.toPx() }

    Canvas(Modifier.width(14.dp).fillMaxHeight()) {
        val cx = size.width / 2f
        val y = with(density) { dotY.toPx() }
        if (!newDay) drawLine(faint, Offset(cx, 0f), Offset(cx, y - dotR), strokeWidth = stroke)
        if (!lastOfDay) drawLine(faint, Offset(cx, y + dotR), Offset(cx, size.height), strokeWidth = stroke)
        drawCircle(holeFill, radius = dotR, center = Offset(cx, y))
        drawCircle(accent, radius = dotR, center = Offset(cx, y), style = Stroke(width = stroke * 1.6f))
    }
}

/**
 * 把卡片缩放成预览：给子树换一个更小的 `LocalDensity`，让卡片**真的按小尺寸重排一遍**。
 * 用 `graphicsLayer(scaleX=…)` 只改绘制不改测量，边框和间距会被压扁。
 */
@Composable
private fun ScaledNoteCard(note: NoteEntity) {
    val base = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scale = maxWidth.value / 340f
        val scaled = remember(base.density, base.fontScale, scale) {
            Density(base.density * scale, base.fontScale)
        }
        CompositionLocalProvider(LocalDensity provides scaled) {
            NoteTemplateCard(
                templateId = note.templateId,
                colorId = note.colorId,
                date = note.date,
                modifier = Modifier.fillMaxSize(),
                meta = NoteCardMeta(note.content, NoteMood.byLevel(note.moodLevel))
            ) { m ->
                // 只读预览：小票拆左右两栏、大字按字数放大，都交给模板那一层决定
                if(NoteCanvasDocument.read(note.photosJson)!=null) NoteCanvasPage(note,m) else Column(m) {
                    NotePhotos.paths(note.photosJson).firstOrNull()?.let { NotePhoto(it, Modifier.fillMaxWidth().height(110.dp)) }
                    NoteBodyPreview(note.templateId, note.content, Modifier.fillMaxWidth(), maxLines = 8)
                }
            }
        }
    }
}

// ======================================================================
// 长按菜单
// ======================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteActionSheet(onDelete: () -> Unit, onDismiss: () -> Unit) {
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        Text(
            stringResource(R.string.note_delete_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
        )
        Text(
            stringResource(R.string.note_delete_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onDelete)
                .padding(horizontal = 24.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(EaseIcons.Delete, contentDescription = null, tint = NoteBadgeRed)
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(R.string.note_action_delete),
                style = MaterialTheme.typography.bodyLarge,
                color = NoteBadgeRed
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}

// ======================================================================
// 日期取词
// ======================================================================

/** 「10/06」 */
private fun monthDaySlash(date: String): String = try {
    val d = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).parse(date) ?: return date
    SimpleDateFormat("MM/dd", Locale.getDefault()).format(d)
} catch (_: Exception) {
    date
}
