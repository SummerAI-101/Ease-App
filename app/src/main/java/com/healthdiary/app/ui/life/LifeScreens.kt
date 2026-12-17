@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.healthdiary.app.ui.life

import com.healthdiary.app.ui.components.CharacterFace
import com.healthdiary.app.ui.components.Expression
import com.healthdiary.app.ui.components.EaseActivityDots
import androidx.compose.ui.res.stringResource
import com.healthdiary.app.R
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.icons.EaseIcons
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.conflate
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import com.healthdiary.app.ui.theme.InputFieldShape

internal const val LIFE_ROUTE = "profile/life"
internal const val LIFE_EDITOR = "profile/life/editor"
internal fun lifeRoute(section: String = "home", date: String = LocalDate.now().toString(), id: String = "", period: String = "day") =
    "$LIFE_ROUTE?section=$section&date=$date&id=$id&period=$period"
internal fun editorRoute(date: String, id: String = "", period: String = "day") = "$LIFE_EDITOR?date=$date&id=$id&period=$period"
internal fun CoroutineScope.lifeJob(block: suspend () -> Unit) = launch {
    try { block() } catch (e: CancellationException) { throw e }
    catch (e: Exception) { EaseToast.showError(e.message ?: "操作未完成 请重试") }
}

@Composable
internal fun LifePage(title: String, back: () -> Unit, actions: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    com.healthdiary.app.ui.theme.OpenWallpaperPage {
        SubPageGlassNestedScroll(title = title, onBack = back, actions = actions, resetKey = title) { _ ->
            Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding(), content = content)
        }
    }
}
@Composable
internal fun LifeLink(title: String, detail: String, icon: com.healthdiary.app.ui.icons.EaseGlyph = EaseIcons.PhotoLibrary, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = .10f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(EaseIcons.KeyboardArrowRight, "打开", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable
internal fun LifeHint(text: String) { Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp)) }

@Composable
internal fun LifePhoto(path: String, store: LifeStore, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // AGP 8.7 false positive; value is assigned below (Google issue 368420773).
    @Suppress("ProduceStateDoesNotAssignValue")
    val bitmap by produceState<android.graphics.Bitmap?>(null, path) { value = withContext(Dispatchers.IO) {
        runCatching { com.healthdiary.app.ui.collage.decodeFile(store.resolve(path), 400, context) }.getOrNull()
    } }
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        bitmap?.let { Image(it.asImageBitmap(), "已选照片", Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
            ?: Icon(EaseIcons.PhotoLibrary, "照片暂不可用", Modifier.size(24.dp))
    }
}

@Composable
internal fun LifePreview(canvas: LifeCanvas?, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var bitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    val currentCanvas by rememberUpdatedState(canvas)
    val titleFont = com.healthdiary.app.data.fonts.BundledFonts.shareTitleId
    val bodyFont = com.healthdiary.app.data.fonts.BundledFonts.shareBodyId
    LaunchedEffect(context, titleFont, bodyFont) {
        // Keep the displayed frame while rendering, and coalesce fast gestures without cancelling every frame.
        snapshotFlow { currentCanvas }.conflate().collect { next ->
            if (next == null) { bitmap = null; failed = false; return@collect }
            failed = false
            try { bitmap = withContext(Dispatchers.Default) { lifeBitmap(context, next, 700, titleFont, bodyFont) } }
            catch (e: CancellationException) { throw e } catch (_: Exception) { bitmap = null; failed = true }
        }
    }
    Box(modifier.fillMaxWidth().aspectRatio(canvas?.aspect ?: .75f).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        bitmap?.let { Image(it.asImageBitmap(), "生活作品预览", Modifier.fillMaxSize()) }
            ?: if (failed) Text("素材暂不可用 原稿已保留") else EaseActivityDots(Modifier.size(24.dp))
    }
}

@Composable
fun LifeScreen(container: AppContainer, nav: NavController, section: String, initialDate: String, id: String, period: String) {
    val store = remember { LifeStore(container.appContext) }
    val scope = rememberCoroutineScope()
    val changes by LifeStore.changes.collectAsState()
    val today by produceState(LocalDate.now()) { while (true) { delay(30000); value = LocalDate.now() } }
    var moments by remember { mutableStateOf(emptyList<LifeMoment>()) }
    var works by remember { mutableStateOf(emptyList<LifeWork>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(changes, reload) {
        try {
            val loaded = withContext(Dispatchers.IO) { store.moments() to store.works() }
            moments = loaded.first; works = loaded.second; error = null
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = "生活数据暂不可用 原文件已保留${e.message.orEmpty()}" }
        loading = false
    }
    val date = remember(initialDate) { runCatching { LocalDate.parse(initialDate) }.getOrDefault(LocalDate.now()) }
    val title = when (section) { "calendar" -> stringResource(R.string.tool_life_calendar); "library" -> "生活收藏册"; "period" -> "生活刊物"; "memory" -> "回忆再发现"; "preferences" -> "陪伴设置"; "moment" -> "记下一刻"; "days" -> stringResource(R.string.tool_important_days); "widgets" -> "桌面小组件"; else -> stringResource(R.string.tool_life_collection) }
    if (section == "moment" && !loading && error == null) {
        LifeMomentForm(store, moments.firstOrNull { it.id == id }, date) { nav.popBackStack() }
        return
    }
    LifePage(title, { nav.popBackStack() }) {
        if (loading) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { EaseActivityDots() }; return@LifePage }
        if (error != null) { Column(Modifier.padding(start = 24.dp, top = LocalGlassHeaderTopInset.current + 12.dp, end = 24.dp, bottom = 24.dp)) { Text(error!!); TextButton(onClick = { reload++ }) { Text("重试") } }; return@LifePage }
        when (section) {
            "moment" -> LifeMomentForm(store, moments.firstOrNull { it.id == id }, date) { nav.popBackStack() }
            "calendar" -> LifeCalendar(container, nav, store, date, moments)
            "library" -> LifeLibrary(nav, store, works)
            "period" -> LifePeriods(container, nav, date, period)
            "memory" -> LifeMemories(container, nav, store, works)
            "preferences" -> LifePreferences(container, store) { nav.navigate(lifeRoute("widgets")) }
            "widgets" -> LifeWidgetsScreen(store) { nav.navigate(lifeRoute("days")) }
            "days" -> ImportantDaysScreen(store, id)
            else -> {
                var preview by remember { mutableStateOf<LifeCanvas?>(null) }
                var sourceCount by remember { mutableIntStateOf(0) }
                LaunchedEffect(changes, today) {
                    try {
                    val range = LifeRange.of(today, "day"); val sources = lifeSources(container, range)
                    sourceCount = sources.size
                    preview = createLifeCanvas(sources.take(6), range, 0, .75f, "今天的生活")
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { EaseToast.showError("今日预览暂不可用 仍可开始创作") }
                }
                val topInset = LocalGlassHeaderTopInset.current
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, top = topInset, end = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    item { LifeHint("把生活的细节 收进自己的小世界") }
                    item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        EasePrimaryButton("记下一刻", { nav.navigate(lifeRoute("moment")) }, Modifier.weight(1f))
                        OutlinedButton(onClick = { nav.navigate(lifeRoute("calendar")) }, modifier = Modifier.weight(1f)) { Text("生活日历") }
                    } }
                    item { EaseCard(modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            LifePreview(preview, Modifier.width(108.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("今日生活胶囊", style = MaterialTheme.typography.titleSmall)
                                Text("${today.monthValue}月${today.dayOfMonth}日 · 本地预览", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(if (sourceCount == 0) "从一句话或一张照片开始" else "$sourceCount 条真实素材 留下今天的片段", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                EasePrimaryButton("创作今天的胶囊", { nav.navigate(editorRoute(today.toString())) }, Modifier.fillMaxWidth())
                            }
                        }
                    } }
                    item { EaseCard(modifier = Modifier.fillMaxWidth()) { LifeLink("生活收藏册", "${works.count { it.collected }} 件收藏 · ${works.count { !it.collected }} 份草稿", EaseIcons.PhotoLibrary) { nav.navigate(lifeRoute("library")) }; HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .3f)); LifeLink("生活周刊 · 月刊 · 年度回忆", "按真实记录整理", EaseIcons.CalendarMonth) { nav.navigate(lifeRoute("period")) }; HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .3f)); LifeLink("回忆再发现", "慢慢重逢过去的片段", EaseIcons.CalendarMonth) { nav.navigate(lifeRoute("memory")) } } }
                    item { EaseCard(modifier = Modifier.fillMaxWidth()) { LifeLink("重要日子", "倒计时与已经走过的时间", EaseIcons.CalendarToday) { nav.navigate(lifeRoute("days")) } } }
                    item { LifeDiscoveries(container, store) }
                    item { LifeLink("桌面小组件", "生活快捷与重要日子", EaseIcons.CalendarToday) { nav.navigate(lifeRoute("widgets")) } }
                    item { TextButton(onClick = { nav.navigate(lifeRoute("preferences")) }) { Text("陪伴设置与桌面信息") } }
                }
            }
        }
    }
}

@Composable
private fun LifeMomentForm(store: LifeStore, existing: LifeMoment?, date: LocalDate, done: () -> Unit) {
    val scope = rememberCoroutineScope()
    var day by rememberSaveable { mutableStateOf(existing?.date ?: date.toString()) }
    var time by rememberSaveable { mutableStateOf(existing?.let { it.time.ifBlank { recordedLifeTime(it.created, it.date) } } ?: java.time.LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))) }
    var showTime by remember { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf(existing?.text ?: "") }
    var state by rememberSaveable { mutableStateOf(existing?.state ?: "") }
    var photos by rememberSaveable { mutableStateOf(existing?.photos ?: emptyList()) }
    var included by rememberSaveable { mutableStateOf(existing?.included ?: false) }
    var saving by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    val dirty = day != (existing?.date ?: date.toString()) || text != existing?.text.orEmpty() ||
        state != existing?.state.orEmpty() || photos != (existing?.photos ?: emptyList<String>()) || included != (existing?.included ?: false) || (existing != null && time != existing.time.ifBlank { recordedLifeTime(existing.created, existing.date) })
    val hasContent = state.isNotBlank() || text.isNotBlank() || photos.isNotEmpty()
    fun leave() { if (saving || importing) return; if (dirty) confirmLeave = true else done() }
    BackHandler { leave() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris -> scope.lifeJob {
        importing = true
        try { photos = (photos + withContext(Dispatchers.IO) { uris.map(store::importAsset) }).distinct() }
        finally { importing = false }
    } }
    LifePage(if (existing == null) "记下一刻" else "编辑这一刻", ::leave) {
    val topInset = LocalGlassHeaderTopInset.current
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, top = topInset, end = 20.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { PageHeading("此刻 是什么状态？", "一天可以记录多次 没有打卡任务") }
        item { LifeLink("记录日期", day, EaseIcons.CalendarMonth) { if (!saving) showDate = true } }
        item { LifeLink("记录时间", time.ifBlank { "未记录时间" }, EaseIcons.Schedule) { if (!saving) showTime = true } }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("轻松", "忙碌", "疲惫", "平静", "期待").forEach { label ->
                    EaseFilterChip(state == label, { state = if (state == label) "" else label }, label = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 5.dp)) {
                            CharacterFace(when (label) {
                                "轻松" -> Expression.Smile
                                "忙碌" -> Expression.Wave
                                "疲惫" -> Expression.Sleepy
                                "平静" -> Expression.Calm
                                else -> Expression.Wink
                            }, Modifier.size(38.dp))
                            Text(label)
                        }
                    })
                }
            }
        }
        item { OutlinedTextField(state, { state = it.take(30) }, label = { Text("生活状态（可自定义）") }, modifier = Modifier.fillMaxWidth(), shape = InputFieldShape) }
        item { OutlinedTextField(text, { text = it }, label = { Text("写下一句话") }, minLines = 5, modifier = Modifier.fillMaxWidth(), shape = InputFieldShape) }
        item { OutlinedButton(enabled = !importing && !saving, onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text(if (importing) "正在导入照片…" else "添加照片（${photos.size}）") } }
        items(photos) { photo -> Row(verticalAlignment = Alignment.CenterVertically) { LifePhoto(photo, store, Modifier.size(80.dp)); Text("照片 ${photos.indexOf(photo) + 1}", Modifier.weight(1f).padding(start = 12.dp)); TextButton(onClick = { photos = photos - photo }) { Text("移除") } } }
        item { Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(included, { included = it }); Text("自愿加入生活胶囊") } }
        if (!hasContent) item { LifeHint("选一个状态、写一句话或添加照片 就可以保存") }
        if (existing != null) item { TextButton(onClick = { confirmDelete = true }) { Text("删除这条记录", color = MaterialTheme.colorScheme.error) } }
    }
    EasePrimaryButton("保存这一刻", { if (!saving) { saving = true; scope.launch {
            try { val record = LifeMoment(existing?.id ?: java.util.UUID.randomUUID().toString(), day, state, text, photos, included, existing?.created ?: System.currentTimeMillis(), time = time)
                withContext(Dispatchers.IO) { store.save(record) }; done() }
            catch (e: Exception) { EaseToast.showError(e.message ?: "保存失败") } finally { saving = false }
        } } }, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), enabled = !saving && !importing && hasContent)
    }
    if (showDate) LifeDatePicker(day, { showDate = false }) { day = it; showDate = false }
    if (showTime) LifeTimePicker(time.ifBlank { "12:00" }, { showTime = false }) { time = it; showTime = false }
    if (confirmLeave) EaseAlertDialog(onDismissRequest = { confirmLeave = false }, title = { Text("这一刻还没保存") }, text = { Text("继续编辑可以保留刚才填写的内容") }, confirmButton = { TextButton(onClick = { confirmLeave = false }) { Text("继续编辑") } }, dismissButton = { TextButton(onClick = done) { Text("放弃修改") } })
    if (confirmDelete) EaseAlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("删除这条生活记录？") }, text = { Text("已收藏作品中的快照会保留 原健康记录不受影响") }, confirmButton = { TextButton(onClick = { scope.lifeJob { withContext(Dispatchers.IO) { store.delete(existing!!.id, "moments") }; done() } }) { Text("删除") } }, dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } })
}

@Composable
internal fun LifeDatePicker(initial: String, dismiss: () -> Unit, choose: (String) -> Unit) {
    var selected by rememberSaveable { mutableStateOf(initial) }
    var visible by rememberSaveable { mutableStateOf(initial.take(7)) }
    val month = YearMonth.parse(visible)
    EaseDialog(onDismissRequest = dismiss) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 420.dp).fillMaxWidth().then(SheetContentPadding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("选择记录日期", style = MaterialTheme.typography.titleMedium)
                Text(LocalDate.parse(selected).format(DateTimeFormatter.ofPattern("yyyy年M月d日")), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(enabled = month.year > 1, onClick = { visible = month.minusYears(1).toString() }) { Text("上一年") }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text("${month.year}年") }
                    TextButton(enabled = month.year < 9999, onClick = { visible = month.plusYears(1).toString() }) { Text("下一年") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(enabled = month > YearMonth.of(1, 1), onClick = { visible = month.minusMonths(1).toString() }) { Text("上月") }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text("${month.monthValue}月") }
                    TextButton(enabled = month < YearMonth.of(9999, 12), onClick = { visible = month.plusMonths(1).toString() }) { Text("下月") }
                }
                Row(Modifier.fillMaxWidth()) { listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                    Box(Modifier.weight(1f).heightIn(min = 36.dp), contentAlignment = Alignment.Center) { Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } }
                val offset = month.atDay(1).dayOfWeek.value - 1
                repeat((offset + month.lengthOfMonth() + 6) / 7) { week ->
                    Row(Modifier.fillMaxWidth()) { repeat(7) { col ->
                        val day = week * 7 + col - offset + 1
                        val value = if (day in 1..month.lengthOfMonth()) month.atDay(day).toString() else null
                        Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (value == selected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                            .then(if (value != null) Modifier.clickable { selected = value } else Modifier), contentAlignment = Alignment.Center) {
                            if (value != null) Text("$day", Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    } }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = dismiss) { Text("取消") }
                    TextButton(onClick = { choose(selected) }) { Text("确定") }
                }
            }
        }
    }
}

@Composable
private fun LifeCalendar(container: AppContainer, nav: NavController, store: LifeStore, initial: LocalDate, moments: List<LifeMoment>) {
    var selected by rememberSaveable { mutableStateOf(initial.toString()) }
    val date = LocalDate.parse(selected); val month = YearMonth.from(date)
    var sources by remember { mutableStateOf(emptyList<LifeSource>()) }
    var monthDays by remember { mutableStateOf(emptySet<String>()) }
    var importantDays by remember { mutableStateOf(emptyList<ImportantDay>()) }
    val changes by LifeStore.changes.collectAsState()
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(selected, moments, retry, changes) {
        loading = true; loadError = false; sources = emptyList()
        try {
            sources = lifeSources(container, LifeRange.of(date, "day"), timeline = true)
            monthDays = lifeSources(container, LifeRange.of(date, "month"), timeline = true).map { it.date }.toSet() + moments.map { it.date }
            importantDays = withContext(Dispatchers.IO) { store.days() }
            monthDays = monthDays + importantDays.map { it.date }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { loadError = true }
        finally { loading = false }
    }
    val topInset = LocalGlassHeaderTopInset.current
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, top = topInset, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Row(verticalAlignment = Alignment.CenterVertically) { TextButton(onClick = { selected = date.minusMonths(1).toString() }) { Text("上月") }; Text("${month.year}年${month.monthValue}月", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); TextButton(onClick = { selected = date.plusMonths(1).toString() }) { Text("下月") } } }
        item { Row(Modifier.fillMaxWidth()) { listOf("一","二","三","四","五","六","日").forEach { Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { LifeHint(it) } } } }
        item {
            val offset = month.atDay(1).dayOfWeek.value - 1
            Column { (0 until (offset + month.lengthOfMonth() + 6) / 7).forEach { week -> Row {
                (0..6).forEach { col -> val d = week * 7 + col - offset + 1
                    Box(Modifier.weight(1f).height(48.dp), contentAlignment = Alignment.Center) {
                        if (d in 1..month.lengthOfMonth()) { val value = month.atDay(d).toString()
                            Column(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(if (value == selected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent).clickable { selected = value }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text("$d"); if (value in monthDays) Text("·", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            } } }
        }
        item { Row { Text(selected, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); TextButton(onClick = { selected = LocalDate.now().toString() }) { Text("今天") }; TextButton(onClick = { nav.navigate(lifeRoute("moment", selected)) }) { Text("记一刻") } } }
        val daily = moments.filter { it.date == selected }
        items(importantDays.filter { it.date == selected }, key = { "day:" + it.id }) { day -> ImportantDayCard(day, store) { nav.navigate(lifeRoute("days", id = day.id)) } }
        val entries = timelineEntries(daily, sources)
        items(entries, key = { "timeline:" + it.id }) { entry ->
            if (entry.time.isBlank() && entries.indexOfFirst { it.time.isBlank() } == entries.indexOf(entry)) LifeHint("未记录时间")
            LifeTimelineCard(entry, store) {
                if (entry.source?.kind == "food") com.healthdiary.app.ui.diet.DietNavigation.pendingDate.value = selected
                if (entry.source?.kind == "exercise") com.healthdiary.app.ui.exercise.ExerciseNavigation.pendingDate.value = selected
                nav.navigate(if (entry.moment != null) lifeRoute("moment", selected, entry.moment.id) else when (entry.source?.kind) {
                    "food" -> com.healthdiary.app.ui.navigation.Routes.DIET
                    "exercise" -> com.healthdiary.app.ui.navigation.Routes.EXERCISE
                    else -> com.healthdiary.app.ui.navigation.Routes.agenda(selected)
                })
            }
        }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (loadError) item { TextButton(onClick = { retry++ }) { Text("重新加载记录") } }
        if (!loading && !loadError && entries.isEmpty() && importantDays.none { it.date == selected }) item { LifeHint("这一天还没有记录 留白也很好") }
        item { EasePrimaryButton("创作这一天的胶囊", { nav.navigate(editorRoute(selected)) }, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun LifeLibrary(nav: NavController, store: LifeStore, works: List<LifeWork>) {
    var collected by rememberSaveable { mutableStateOf(true) }
    var filter by rememberSaveable { mutableStateOf("all") }
    var deletion by remember { mutableStateOf<LifeWork?>(null) }
    val scope = rememberCoroutineScope()
    val topInset = LocalGlassHeaderTopInset.current
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, top = topInset, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { PageHeading("把喜欢的日子留下", "收藏长期保留 草稿随时接着编辑") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                EaseFilterChip(collected, { collected = true }, label = { Text("已收藏") })
                EaseFilterChip(!collected, { collected = false }, label = { Text("草稿") })
                Spacer(Modifier.weight(1f))
                Text("${works.count { it.collected == collected }} 件",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf("all" to "全部") + periodNames.toList()).forEach { (key, name) ->
                    EaseFilterChip(filter == key, { filter = key }, label = { Text(name) })
                }
            }
        }
        val list = works.filter { it.collected == collected && (filter == "all" || it.period == filter) }.sortedByDescending { it.updated }
        if (list.isEmpty()) item { EaseCard(modifier = Modifier.fillMaxWidth()) { LifeHint(if (filter != "all") "这个分类还没有${if (collected) "收藏" else "草稿"} 可以切换分类查看" else if (collected) "还没有收藏作品喜欢的生活片段 可以慢慢留下" else "开始编辑后会自动保存草稿")
            TextButton(onClick = { nav.navigate(editorRoute(LocalDate.now().toString())) }) { Text("创作一件生活作品") }
        } }
        items(list, key = { it.id }) { w -> EaseCard(modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().clickable { nav.navigate(editorRoute(w.date, w.id, w.period)) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LifeWorkCover(w, store, Modifier.width(86.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(w.title.ifBlank { "未命名作品" }, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(periodNames[w.period].orEmpty(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(w.date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (collected) "打开作品 →" else "继续编辑 →", style = MaterialTheme.typography.labelMedium)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = { deletion = w }) { Text("删除", color = MaterialTheme.colorScheme.error) } }
        } }
    }
    deletion?.let { work -> EaseAlertDialog(onDismissRequest = { deletion = null }, title = { Text("删除这件作品？") }, text = { Text("仅删除作品 不删除原始健康记录与生活记录") }, confirmButton = { TextButton(onClick = { scope.lifeJob { withContext(Dispatchers.IO) { store.delete(work.id, "works") }; deletion = null } }) { Text("删除") } }, dismissButton = { TextButton(onClick = { deletion = null }) { Text("取消") } }) }
}

@Composable
private fun LifeWorkCover(work: LifeWork, store: LifeStore, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    @Suppress("ProduceStateDoesNotAssignValue")
    val canvas by produceState<LifeCanvas?>(null, work.document) {
        value = withContext(Dispatchers.Default) { runCatching {
            val root = org.json.JSONObject(work.document)
            decodeLifeCanvas(context, store, (root.optJSONArray("pages")?.getJSONObject(0) ?: root).toString())
        }.getOrNull() }
    }
    if (canvas != null) LifePreview(canvas, modifier)
    else Box(modifier.aspectRatio(.75f).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) { Icon(EaseIcons.PhotoLibrary, "作品封面") }
}

@Composable
private fun LifePeriods(container: AppContainer, nav: NavController, initial: LocalDate, initialPeriod: String) {
    var period by rememberSaveable { mutableStateOf(if (initialPeriod in listOf("week","month","year")) initialPeriod else "week") }
    var day by rememberSaveable { mutableStateOf(initial.toString()) }
    val date = LocalDate.parse(day); val range = LifeRange.of(date, period)
    var count by remember { mutableIntStateOf(0) }; var canvas by remember { mutableStateOf<LifeCanvas?>(null) }
    var loadError by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(day, period, retry) {
        canvas = null; count = 0; loadError = false
        try { val source = lifeSources(container, range); count = source.size; canvas = createLifeCanvas(source.take(6), range, if (period == "year") 4 else 2, .75f, periodNames.getValue(period)) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { loadError = true }
    }
    val topInset = LocalGlassHeaderTopInset.current
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, top = topInset, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            val periods = listOf("week", "month", "year")
            DesignSegments(periods.map(periodNames::getValue), periods.indexOf(period), { period = periods[it] })
        }
        item { Row(verticalAlignment = Alignment.CenterVertically) { TextButton(onClick = { day = (when (period) { "week" -> date.minusWeeks(1); "month" -> date.minusMonths(1); else -> date.minusYears(1) }).toString() }) { Text("上一期") }; TextButton(onClick = { day = LocalDate.now().toString() }) { Text("本期") }; TextButton(onClick = { day = (when (period) { "week" -> date.plusWeeks(1); "month" -> date.plusMonths(1); else -> date.plusYears(1) }).toString() }) { Text("下一期") } } }
        item { Text("${range.start} — ${range.end}", style = MaterialTheme.typography.titleSmall); if (range.end >= LocalDate.now() && range.start <= LocalDate.now()) LifeHint("本期进行中 预览会随记录更新") }
        item { if (loadError) TextButton(onClick = { retry++ }) { Text("重新加载预览") }
            else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { LifePreview(canvas, Modifier.widthIn(max = 240.dp)) } }
        item { LifeHint(if (count == 0) "本期没有可整理的记录 可添加文字或照片创作 不会补写经历" else "$count 条真实素材 · 编辑时可选择 多页完整保留") }
        item { EasePrimaryButton("预览、编辑与收藏", { nav.navigate(editorRoute(day, period = period)) }, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun LifeMemories(container: AppContainer, nav: NavController, store: LifeStore, works: List<LifeWork>) {
    var hiddenMode by rememberSaveable { mutableStateOf(false) }
    var candidate by remember { mutableStateOf<LifeWork?>(null) }
    var historical by remember { mutableStateOf<LifeSource?>(null) }
    var history by remember { mutableStateOf(emptyList<LifeSource>()) }
    val scope = rememberCoroutineScope(); val changes by LifeStore.changes.collectAsState()
    var hidden by remember { mutableStateOf(emptySet<String>()) }
    var choosing by remember { mutableStateOf(false) }
    LaunchedEffect(changes) { scope.lifeJob { hidden = withContext(Dispatchers.IO) { store.hidden() } } }
    fun choose() {
        if (choosing) return
        choosing = true
        scope.lifeJob { try {
        historical = null
        candidate = withContext(Dispatchers.IO) { works.firstOrNull { it.collected && it.date < LocalDate.now().toString() && store.eligible(it.id) } }
        if (candidate != null) candidate?.let { withContext(Dispatchers.IO) { store.markShown(it.id) } }
        else {
            history = lifeSources(container, LifeRange(LocalDate.of(1900, 1, 1), LocalDate.now().minusDays(7)))
                .filter { it.kind != "photo" && it.text.isNotBlank() }
            historical = withContext(Dispatchers.IO) { history.asReversed().firstOrNull { store.eligible(it.id) } }
            historical?.let { withContext(Dispatchers.IO) { store.markShown(it.id) } }
        }
        } finally { choosing = false } }
    }
    LaunchedEffect(Unit) { choose() }
    val topInset = LocalGlassHeaderTopInset.current
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, top = topInset, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { PageHeading("遇见以前的某一天", "不强制回顾 也不发送回忆通知") }
        item { TextButton(onClick = { hiddenMode = !hiddenMode }) { Text(if (hiddenMode) "返回回忆" else "管理隐藏内容") } }
        if (hiddenMode) {
            items(works.filter { it.id in hidden }, key = { it.id }) { w -> EaseCard(modifier = Modifier.fillMaxWidth()) { Text(w.title); TextButton(onClick = { scope.lifeJob { withContext(Dispatchers.IO) { store.hide(w.id, false) } } }) { Text("恢复回顾") } } }
            items(hidden.filter { key -> works.none { it.id == key } }) { key -> EaseCard(modifier = Modifier.fillMaxWidth()) { Text(history.firstOrNull { it.id == key }?.text ?: "已隐藏的历史片段"); TextButton(onClick = { scope.lifeJob { withContext(Dispatchers.IO) { store.hide(key, false) } } }) { Text("恢复回顾") } } }
            if (hidden.isEmpty()) item { LifeHint("没有隐藏的内容") }
        } else {
            val w = candidate
            if (choosing) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (!choosing && w == null && historical == null) item { LifeHint("暂时没有适合重逢的片段可以到收藏册随时翻看") }
            else if (w == null) historical?.let { source -> item { EaseCard(modifier = Modifier.fillMaxWidth()) { Text(source.text, style = MaterialTheme.typography.titleMedium); LifeHint(source.date)
                LifeLink("看看那一天", "查看真实历史记录") { nav.navigate(lifeRoute("calendar", source.date)) }
                TextButton(onClick = { scope.lifeJob { withContext(Dispatchers.IO) { store.hide(source.id, true) }; historical = null } }) { Text("不再回顾这条") }
            } } }
            else item { EaseCard(modifier = Modifier.fillMaxWidth()) { Text(w.title, style = MaterialTheme.typography.titleMedium); LifeHint(w.date); LifeLink("打开这段回忆", "查看、编辑与导出") { nav.navigate(editorRoute(w.date, w.id, w.period)) }; TextButton(onClick = { scope.lifeJob { withContext(Dispatchers.IO) { store.hide(w.id, true) }; candidate = null } }) { Text("不再回顾这条") } } }
            item { OutlinedButton(enabled = !choosing, onClick = { choose() }) { Text(if (choosing) "正在寻找…" else "换一段") } }
            item { TextButton(onClick = { nav.navigate(lifeRoute("library")) }) { Text("查看生活收藏册") } }
        }
    }
}

@Composable
private fun LifeDiscoveries(container: AppContainer, store: LifeStore) {
    var discovery by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try { withContext(Dispatchers.IO) {
            val prefs = store.preferences()
            if (!prefs.optBoolean("discoveries", true)) return@withContext
            val range = LifeRange.of(LocalDate.now(), "week")
            val source = lifeSources(container, range)
            val moments = store.moments().count { range.contains(it.date) }
            val exercise = source.count { it.kind == "exercise" }
            discovery = when { moments > 0 -> "本周留下了 $moments 条生活片段 随时可以整理成周刊"; exercise > 0 -> "本周记录了 $exercise 次运动 生活周刊里可以看到这些片段"; source.isNotEmpty() -> "本周有 ${source.map { it.date }.distinct().size} 天留下记录 可以翻开日历看看"; else -> null }
        } } catch (e: CancellationException) { throw e }
        catch (_: Exception) { discovery = null }
    }
    discovery?.let { EaseCard(modifier = Modifier.fillMaxWidth()) { Text("每日小发现", style = MaterialTheme.typography.titleSmall); LifeHint(it); LifeHint("依据本周已有记录 · 本地整理") } }
}
