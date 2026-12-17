@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.healthdiary.app.ui.life

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons
import kotlinx.coroutines.*
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

data class ImportantDay(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val date: String,
    val mode: String = "until",
    val color: Long = 0xFFE8EEF8L,
    val photo: String = "",
    val pinned: Boolean = false,
    val privateDisplay: Boolean = true,
    val updated: Long = System.currentTimeMillis()
) {
    fun json() = JSONObject().put("id", id).put("title", title).put("date", date).put("mode", mode).put("color", color)
        .put("photo", photo).put("pinned", pinned).put("privateDisplay", privateDisplay).put("updated", updated)

    fun caption(today: LocalDate = LocalDate.now()): Pair<String, Long> {
        val target = runCatching { LocalDate.parse(date) }.getOrElse { today }
        val distance = ChronoUnit.DAYS.between(today, target)
        return when {
            distance == 0L -> "就是今天" to 0L
            distance > 0 -> "还有" to distance
            else -> "已过去" to -distance
        }
    }

    companion object {
        fun from(o: JSONObject) = ImportantDay(
            o.getString("id"),
            o.getString("title"),
            o.getString("date"),
            o.optString("mode", "until"),
            o.optLong("color", 0xFFE8EEF8L),
            o.optString("photo"),
            o.optBoolean("pinned"),
            o.optBoolean("privateDisplay", true),
            o.optLong("updated")
        )
    }
}

@Composable
internal fun LifeChoice(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) { Text(label) }
}

internal fun dayDateLabel(day: ImportantDay): String {
    val parsed = runCatching { LocalDate.parse(day.date) }.getOrElse { LocalDate.now() }
    return parsed.format(DateTimeFormatter.ofPattern("yyyy年M月d日  EEEE", Locale.CHINA))
}

@Composable
internal fun ImportantDayCard(day: ImportantDay, store: LifeStore, onClick: () -> Unit) {
    ImportantDayFace(day, store, Modifier.fillMaxWidth(), aspect = 1.55f, onClick = onClick)
}

@Composable
internal fun ImportantDaysScreen(store: LifeStore, focusId: String = "") {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val changes by LifeStore.changes.collectAsState()
    var days by remember { mutableStateOf(emptyList<ImportantDay>()) }
    var editor by remember { mutableStateOf<ImportantDay?>(null) }
    var detailId by rememberSaveable { mutableStateOf("") }
    var widgetDay by remember { mutableStateOf<ImportantDay?>(null) }
    var opened by rememberSaveable(focusId) { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf("all") } // all / upcoming / past
    var error by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }

    LaunchedEffect(changes, focusId) {
        try {
            days = withContext(Dispatchers.IO) { store.days() }
            error = false
            if (!opened && focusId.isNotBlank()) {
                detailId = days.firstOrNull { it.id == focusId }?.id.orEmpty()
                opened = true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = true
        }
    }

    val filteredDays = remember(days, filter, today) {
        val subset = when (filter) {
            "upcoming" -> days.filter { it.caption(today).first != "已过去" }
            "past" -> days.filter { it.caption(today).first == "已过去" }
            else -> days
        }
        subset.sortedWith(compareByDescending<ImportantDay> { it.pinned }.thenBy { it.date })
    }

    val topInset = LocalGlassHeaderTopInset.current
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = topInset, end = 20.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "把重要的日子放在心上",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            if (days.isEmpty()) "记录倒数与值得珍藏的纪念日" else "共 ${days.size} 个日子 · 点击可查看详情或放桌面",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Surface(
                        onClick = {
                            editor = ImportantDay(
                                title = "",
                                date = LocalDate.now().toString(),
                                privateDisplay = false
                            )
                        },
                        shape = CircleShape,
                        color = colors.primary
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(EaseIcons.Add, null, Modifier.size(16.dp), tint = colors.onPrimary)
                            Text("新建", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onPrimary)
                        }
                    }
                }
            }

            if (days.isNotEmpty()) {
                item {
                    val tabs = listOf("all" to "全部 (${days.size})", "upcoming" to "倒数中", "past" to "已走过")
                    DesignSegments(
                        labels = tabs.map { it.second },
                        selected = tabs.indexOfFirst { it.first == filter }.coerceAtLeast(0),
                        onSelect = { filter = tabs[it].first }
                    )
                }
            }

            if (error) {
                item { LifeHint("重要日子暂不可用，原文件已保留") }
            }

            if (days.isEmpty() && !error) {
                item {
                    SoftCard {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(EaseIcons.ImportantDays, null, Modifier.size(36.dp), tint = colors.primary.copy(alpha = 0.7f))
                            Text("还没有记录重要日子", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "生日、旅行、考试倒计时或彼此的纪念日，都可以做成日历卡片放到桌面。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            EasePrimaryButton(
                                label = "添加第一个重要日子",
                                onClick = {
                                    editor = ImportantDay(
                                        title = "",
                                        date = LocalDate.now().toString(),
                                        privateDisplay = false
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            } else if (filteredDays.isEmpty()) {
                item {
                    LifeHint(if (filter == "upcoming") "目前没有即将到来的倒数日子" else "目前没有已走过的纪念日")
                }
            } else {
                // 全部与分组下统一卡片规格
                items(filteredDays, key = { it.id }) { day ->
                    UnifiedImportantDayCard(
                        day = day,
                        today = today,
                        onClick = { detailId = day.id }
                    )
                }
            }
        }
    }

    editor?.let { day ->
        key(day.id) {
            ImportantDayEditorSheet(
                day = day,
                isExisting = days.any { it.id == day.id },
                store = store,
                onDismiss = { editor = null },
                onSaved = { updated, backdropStyle ->
                    scope.lifeJob {
                        withContext(Dispatchers.IO) {
                            store.save(updated)
                            store.preference(dayBackdropKey(updated.id), backdropStyle)
                            ImportantDayWidget.updateAll(context)
                        }
                        editor = null
                        detailId = updated.id
                    }
                },
                onPinDesktop = { updated, backdropStyle ->
                    scope.lifeJob {
                        withContext(Dispatchers.IO) {
                            store.save(updated)
                            store.preference(dayBackdropKey(updated.id), backdropStyle)
                            ImportantDayWidget.updateAll(context)
                        }
                        editor = null
                        widgetDay = updated
                    }
                },
                onDeleted = {
                    scope.lifeJob {
                        withContext(Dispatchers.IO) {
                            store.delete(day.id, "days")
                            ImportantDayWidget.updateAll(context)
                        }
                        editor = null
                        if (detailId == day.id) detailId = ""
                    }
                }
            )
        }
    }

    if (editor == null && widgetDay == null) {
        days.firstOrNull { it.id == detailId }?.let { day ->
            ImportantDayDetail(
                day = day,
                store = store,
                back = { detailId = "" },
                edit = { editor = day },
                widget = { widgetDay = day }
            )
        }
    }

    widgetDay?.let { day ->
        WidgetAddSheet("day", store, day) { widgetDay = null }
    }
}

/** 首页列表统一规格卡片：每条日子尺寸、布局与右侧双色倒数块完全一致。 */
@Composable
private fun UnifiedImportantDayCard(
    day: ImportantDay,
    today: LocalDate,
    onClick: () -> Unit
) {
    val (caption, distance) = remember(day, today) { day.caption(today) }
    val accent = Color(dayAccent(day.color))
    val deepAccent = lerp(accent, Color.Black, 0.16f)
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)

    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clip(shape)
            .background(colors.surface)
            .border(0.8.dp, colors.outlineVariant.copy(alpha = 0.50f), shape)
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 左侧主题色标
        Box(
            Modifier
                .width(4.dp)
                .height(38.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    day.title.ifBlank { "重要日子" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (day.pinned) {
                    Text(
                        "置顶",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent.copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 1.5.dp)
                    )
                }
            }
            Text(
                dayTargetLine(day, today),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))

        // 右侧 Days Matter 风格双色日历天数块（统一宽度）
        if (distance == 0L) {
            Box(
                Modifier
                    .width(86.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "今天",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        } else {
            Row(
                Modifier
                    .width(86.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        distance.toString(),
                        fontSize = if (distance >= 1000L) 15.sp else if (distance >= 100L) 17.sp else 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
                Column(
                    Modifier
                        .width(28.dp)
                        .fillMaxHeight()
                        .background(deepAccent),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        if (caption == "还有") "剩" else "已",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.85f),
                        lineHeight = 10.sp
                    )
                    Text(
                        "天",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        lineHeight = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportantDayEditorSheet(
    day: ImportantDay,
    isExisting: Boolean,
    store: LifeStore,
    onDismiss: () -> Unit,
    onSaved: (ImportantDay, String) -> Unit,
    onPinDesktop: (ImportantDay, String) -> Unit,
    onDeleted: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val initialBackdrop = remember(day.id) { dayBackdropId(store, day.id) }
    var title by rememberSaveable { mutableStateOf(day.title) }
    var date by rememberSaveable { mutableStateOf(day.date) }
    var mode by rememberSaveable { mutableStateOf(day.mode) }
    var color by rememberSaveable { mutableLongStateOf(day.color) }
    var photo by rememberSaveable { mutableStateOf(day.photo) }
    var backdrop by rememberSaveable { mutableStateOf(initialBackdrop) }
    var crop by remember { mutableStateOf("") }
    var pinned by rememberSaveable { mutableStateOf(day.pinned) }
    var privacy by rememberSaveable { mutableStateOf(day.privateDisplay) }
    var advancedOpen by rememberSaveable { mutableStateOf(false) }
    var chooseDate by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }

    fun current() = day.copy(
        title = title.trim(),
        date = date,
        mode = mode,
        color = color,
        photo = photo,
        pinned = pinned,
        privateDisplay = privacy,
        updated = System.currentTimeMillis()
    )

    fun dismiss() {
        if (!busy) {
            val dirty = title != day.title || date != day.date || mode != day.mode ||
                color != day.color || photo != day.photo || pinned != day.pinned ||
                privacy != day.privateDisplay || backdrop != initialBackdrop
            if (dirty) discard = true else onDismiss()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.lifeJob {
            busy = true
            try { crop = withContext(Dispatchers.IO) { store.importAsset(uri) } } finally { busy = false }
        }
    }

    val today = remember { LocalDate.now() }
    val previewDay = current().copy(title = title.ifBlank { "重要日子" })

    AppBottomSheet(onDismiss = ::dismiss, scrollable = true) {
        SheetHeader(if (isExisting) "编辑日子" else "添加新日子", ::dismiss)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 实时日历卡片预览
            FlipCalendarCardPreview(
                day = previewDay,
                today = today,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { chooseDate = true }
            )

            // 主表单卡片（参考倒数日简洁行式排版）
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerLow
            ) {
                Column(Modifier.fillMaxWidth()) {
                    // 事件名称
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(EaseIcons.EditNote, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                        TextField(
                            value = title,
                            onValueChange = { title = it.take(60) },
                            placeholder = { Text("输入事件名称", color = colors.onSurfaceVariant.copy(alpha = 0.65f)) },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        thickness = 0.5.dp,
                        color = colors.outlineVariant.copy(alpha = 0.45f)
                    )
                    // 目标日
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { chooseDate = true }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(EaseIcons.CalendarMonth, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                            Text("目标日", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                "(未来日期为倒数，过去日期为正数)",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 30.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val parsed = runCatching { LocalDate.parse(date) }.getOrElse { today }
                            Text(
                                parsed.format(DateTimeFormatter.ofPattern("yyyy-M-d EEEE", Locale.CHINA)),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(dayAccent(color))
                            )
                            Icon(EaseIcons.ChevronRight, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        thickness = 0.5.dp,
                        color = colors.outlineVariant.copy(alpha = 0.45f)
                    )
                    // 置顶
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(EaseIcons.Flag, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                        Text("置顶", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(pinned, { pinned = it })
                    }
                }
            }

            // 可折叠进阶设置（参考截图一/二）
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerLow
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { advancedOpen = !advancedOpen }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(EaseIcons.Tune, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("进阶设置", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            if (!advancedOpen) {
                                Text(
                                    "计数方式 / 主题配色 / 背景风格 / 桌面隐私",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            if (advancedOpen) EaseIcons.KeyboardArrowUp else EaseIcons.ChevronRight,
                            null,
                            Modifier.size(18.dp),
                            tint = colors.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = advancedOpen) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HorizontalDivider(thickness = 0.5.dp, color = colors.outlineVariant.copy(alpha = 0.45f))

                            // 计数方式
                            DesignSegments(
                                labels = listOf("倒计时", "正数纪念"),
                                selected = if (mode == "since") 1 else 0,
                                onSelect = { mode = if (it == 1) "since" else "until" }
                            )

                            // 卡片主题色
                            Text("卡片主题色", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ImportantDayColorSwatches.forEach { (label, tint) ->
                                    val active = color == tint
                                    val dotColor = Color(dayAccent(tint))
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) dotColor.copy(alpha = 0.12f) else colors.surface)
                                            .border(
                                                width = if (active) 1.5.dp else 0.7.dp,
                                                color = if (active) dotColor else colors.outlineVariant.copy(alpha = 0.45f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { color = tint }
                                            .padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                        Text(label, fontSize = 10.5.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                                    }
                                }
                            }

                            // 背景风格
                            Text("详情页与分享背景", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DayBackdropStyles.forEach { style ->
                                    val active = photo.isBlank() && backdrop == style.id
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) colors.primaryContainer.copy(alpha = 0.55f) else colors.surface)
                                            .border(
                                                width = if (active) 1.5.dp else 0.7.dp,
                                                color = if (active) colors.primary else colors.outlineVariant.copy(alpha = 0.45f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { photo = ""; backdrop = style.id }
                                            .padding(vertical = 7.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            Modifier
                                                .size(20.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Brush.verticalGradient(listOf(Color(style.previewTop), Color(style.previewBottom))))
                                                .border(0.6.dp, colors.outlineVariant, RoundedCornerShape(6.dp))
                                        )
                                        Text(style.label, fontSize = 10.sp)
                                    }
                                }
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    enabled = !busy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (busy) "正在导入…" else if (photo.isNotBlank()) "更换相册背景" else "从相册选背景")
                                }
                                if (photo.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { photo = "" },
                                        enabled = !busy,
                                        shape = RoundedCornerShape(12.dp)
                                    ) { Text("恢复默认") }
                                }
                            }

                            HorizontalDivider(thickness = 0.5.dp, color = colors.outlineVariant.copy(alpha = 0.45f))

                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("桌面隐藏名称与日期", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "开启后桌面小组件不展示具体事件名",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                Switch(privacy, { privacy = it })
                            }
                        }
                    }
                }
            }

            // 保存主按钮
            Button(
                onClick = { onSaved(current(), backdrop) },
                enabled = !busy && title.isNotBlank(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(dayAccent(color)),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(if (busy) "处理中…" else "保存", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }

            if (isExisting) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { onPinDesktop(current(), backdrop) },
                        enabled = !busy && title.isNotBlank(),
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) { Text("放到桌面") }
                    TextButton(
                        onClick = { deleting = true },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { Text("删除这个日子", color = MaterialTheme.colorScheme.error) }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }

    if (crop.isNotBlank()) LifePhotoCrop(crop, store, { crop = "" }) { photo = it; crop = "" }
    if (chooseDate) LifeDatePicker(date, { chooseDate = false }) { date = it; chooseDate = false }
    if (discard) EaseAlertDialog(
        onDismissRequest = { discard = false },
        title = { Text("修改还没保存") },
        confirmButton = { TextButton(onClick = { discard = false }) { Text("继续编辑") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("放弃修改") } }
    )
    if (deleting) EaseAlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("删除这个日子？") },
        text = { Text("桌面对应卡片会显示日子已删除 不会删除原照片") },
        confirmButton = { TextButton(onClick = { deleting = false; onDeleted() }) { Text("删除", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("取消") } }
    )
}
