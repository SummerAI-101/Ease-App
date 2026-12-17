package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.components.CharacterFace
import com.healthdiary.app.ui.components.Expression
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.SleepNapEntity
import com.healthdiary.app.data.entity.SleepRecordEntity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.scale
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.SaveButton
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.RecordSwipeRow
import com.healthdiary.app.ui.components.RecordSwipeState
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.UnsavedHint
import com.healthdiary.app.ui.components.WheelTimePicker
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealPlan
import com.healthdiary.app.util.SleepQuality
import java.util.Locale
import kotlinx.coroutines.launch
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.components.LocalCardTone
import com.healthdiary.app.ui.theme.InputFieldShape

private val WeekdayShort = listOf("一", "二", "三", "四", "五", "六", "日")

/**
 * 五档质量的语义色阶：很好 → 绿，很差 → 红。
 *
 * ⚠️ 注意 `quality` 的**数值越小越好**（`SleepQuality.labels` 是 很好/较好/一般/较差/很差，
 * `label(q) = labels[q-1]`），所以 1 = 很好。之前的映射写成了「5、4 → 绿，其余 → 红」，
 * 等于把色阶**整个反了过来**——「很好」显示成红色。月历格子和详情行也用的是这个函数，
 * 所以它们之前同样是反的，这次一并修正。
 */
private fun qualityColor(q: Int): Color = when (q) {
    1 -> Color(0xFF4CAF50)   // 很好 · 绿
    2 -> Color(0xFF8BC34A)   // 较好 · 浅绿
    3 -> Color(0xFFF0A546)   // 一般 · 黄
    4 -> Color(0xFFEF8A3C)   // 较差 · 橙
    else -> Color(0xFFE53935) // 很差 · 红
}

/** 睡眠记录：录入（夜间/小睡）+ 当月月历 + 选中日详情 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepScreen(container: AppContainer, navController: NavController) {
    val vm: SleepViewModel = viewModel { SleepViewModel(container.repository) }
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    val records by vm.records.collectAsStateWithLifecycle()
    val napRecords by vm.napRecords.collectAsStateWithLifecycle()

    // 选中/录入日期（点日历格即切这里）
    var date by remember { mutableStateOf(DateUtils.today()) }
    var monthAnchor by remember { mutableStateOf(DateUtils.startOfMonth()) }

    var sleepTime by remember { mutableStateOf("23:30") }
    var wakeTime by remember { mutableStateOf("07:00") }
    var quality by remember { mutableIntStateOf(3) }

    // 当前正在用滚轮调整哪个时间；null = 收起。四个时间框共用同一块内嵌滚轮区。
    var picking by remember { mutableStateOf<TimeTarget?>(null) }

    var editingNap by remember { mutableStateOf<SleepNapEntity?>(null) }
    var napDate by remember { mutableStateOf(DateUtils.today()) }
    var napOpen by remember { mutableStateOf(false) }
    var napStart by remember { mutableStateOf("14:00") }
    var napEnd by remember { mutableStateOf("14:30") }

    // 待删除的睡眠记录 / 小睡：列表右侧的删除钮直接落库太狠，先确认再删
    var deleteNightTarget by remember { mutableStateOf<SleepRecordEntity?>(null) }
    var deleteNapTarget by remember { mutableStateOf<SleepNapEntity?>(null) }

    val scope = rememberCoroutineScope()

    // 「有未保存的修改」：只要动过表单就亮，保存成功或换日期就灭。
    // 不能靠「表单和已存记录比对」来判断——同一天可以有多条记录，比出来的结果没有意义。
    var nightDirty by remember { mutableStateOf(false) }
    var napDirty by remember { mutableStateOf(false) }
    var nightSaving by remember { mutableStateOf(false) }
    var napSaving by remember { mutableStateOf(false) }

    // 月历格子的错开入场：换月才重播，写一条记录不重播
    val enter = rememberEnterProgressState(identity = monthAnchor)

    val duration = Calculations.sleepDurationMinutes(sleepTime, wakeTime)
    val napDuration = Calculations.sleepDurationMinutes(napStart, napEnd)

    val selectedNights = remember(records, date) { records.filter { it.date == date } }
    val selectedNaps = remember(napRecords, date) { napRecords.filter { it.date == date } }
    val nightMinutes = selectedNights.sumOf { it.durationMinutes }
    val napMinutes = selectedNaps.sumOf { it.durationMinutes }
    fun selectDate(value: String) {
        date = value
        monthAnchor = DateUtils.startOfMonth(value)
        picking = null
    }

    // 当月月历数据（聚合到天）
    val monthStart = DateUtils.startOfMonth(monthAnchor)
    val days = DateUtils.daysInMonth(monthStart)
    val nightByDate = records.filter { it.date in monthStart..DateUtils.addDays(monthStart, days - 1) }
        .groupBy { it.date }
    val napByDate = napRecords.filter { it.date in monthStart..DateUtils.addDays(monthStart, days - 1) }
        .groupBy { it.date }

    fun switchMonth(next: Boolean) {
        monthAnchor = if (next) DateUtils.startOfMonth(DateUtils.addDays(monthAnchor, 32))
        else DateUtils.startOfMonth(DateUtils.addDays(monthAnchor, -1))
    }

    val nightRecordForm: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth()) {
                com.healthdiary.app.ui.components.DesignSection(if (date == DateUtils.today()) "记下昨晚" else "记录夜间睡眠")
                Spacer(Modifier.height(4.dp))
                com.healthdiary.app.ui.components.DesignDateField(
                    date = date,
                    onDateChange = { selectDate(it) },
                    onTodayClick = { selectDate(DateUtils.today()) }
                )
                Spacer(Modifier.height(10.dp))
                // 底部对齐 + 连接线抬高半个输入框高度，让线正好落在两个框的垂直中心
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TimeField(
                        label = "入睡时间", value = sleepTime,
                        onValueChange = { sleepTime = MealPlan.maskTimeInput(it); nightDirty = true },
                        onPick = { picking = if (picking == TimeTarget.SLEEP) null else TimeTarget.SLEEP },
                        active = picking == TimeTarget.SLEEP,
                        modifier = Modifier.weight(1f)
                    )
                    SleepSpanConnector()
                    TimeField(
                        label = "起床时间", value = wakeTime,
                        onValueChange = { wakeTime = MealPlan.maskTimeInput(it); nightDirty = true },
                        onPick = { picking = if (picking == TimeTarget.WAKE) null else TimeTarget.WAKE },
                        active = picking == TimeTarget.WAKE,
                        modifier = Modifier.weight(1f)
                    )
                }
                // 内嵌滚轮：滚动即回写，没有「确定」按钮。
                // key(picking) 是必须的——同一处 call site 下换目标时，滚轮要**重新定位**到
                // 那个目标的时间，不 key 的话会沿用上一条的时间不动的旧位置。
                AnimatedVisibility(
                    visible = picking == TimeTarget.SLEEP || picking == TimeTarget.WAKE,
                    enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                    label = "nightWheel"
                ) {
                    key(picking) {
                        val isWake = picking == TimeTarget.WAKE
                        WheelTimePicker(
                            time = if (isWake) wakeTime else sleepTime,
                            accent = MaterialTheme.colorScheme.primary,
                            onTimeChange = {
                                if (isWake) wakeTime = it else sleepTime = it
                                nightDirty = true
                            },
                            onDone = { picking = null }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("睡眠质量", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                QualitySelector(selected = quality, onSelect = { quality = it; nightDirty = true })
                Spacer(Modifier.height(14.dp))
                DurationChip(label = if (duration > 0 && Calculations.normalizeHm(sleepTime) > Calculations.normalizeHm(wakeTime)) "睡眠时长 · 跨夜" else "睡眠时长", minutes = duration, accent = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(10.dp))
                UnsavedHint(visible = nightDirty)
                Spacer(Modifier.height(8.dp))
                SaveButton(
                    label = "保存夜间睡眠",
                    accent = MaterialTheme.colorScheme.primary,
                    enabled = !readOnly && duration > 0 && !nightSaving,
                    saving = nightSaving,
                    onClick = {
                        nightSaving = true
                        scope.launch {
                            // ⚠️ 必须 try/catch/finally：vm.add 是会抛的挂起调用，
                            // 之前没有 catch —— 写库失败时 `nightSaving = false` 那行根本不会执行，
                            // 按钮就永远停在「保存中…」，用户只能退出重进
                            try {
                                vm.add(date = date, sleepTime = sleepTime, wakeTime = wakeTime, quality = quality)
                                nightDirty = false
                                com.healthdiary.app.ui.components.EaseToast.showSuccess("睡眠已记录")
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (failure: Exception) {
                                // 失败保留输入：nightDirty 不动、UnsavedHint 还在
                                com.healthdiary.app.ui.components.EaseToast.showError("保存失败 · 请重试")
                            } finally {
                                nightSaving = false
                            }
                        }
                    }
                )
            }
    }

    val scrollState = rememberScrollState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "睡眠记录",
        onBack = { navController.popBackStack() },
        scrollState = scrollState
    ) { topInset ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(start = 16.dp, end = 16.dp, top = topInset, bottom = 28.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SoftCard(tone = CardTone.Blue, contentPadding = PaddingValues(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(DateUtils.display(date) + " · 已记录睡眠", style = MaterialTheme.typography.labelMedium)
                        Text(if (nightMinutes + napMinutes > 0) Format.hm(nightMinutes + napMinutes) else "尚未记录",
                            style = MaterialTheme.typography.headlineMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                    selectedNights.maxByOrNull { it.id }?.let {
                        Text(SleepQuality.label(it.quality), color = qualityColor(it.quality), style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("夜间 " + Format.hm(nightMinutes) + "    ·    小睡 " + Format.hm(napMinutes),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            nightRecordForm()

            com.healthdiary.app.ui.components.DesignSection("零星小睡", action = { TextButton({ editingNap = null; napDate = date; napStart = "14:00"; napEnd = "14:30"; napDirty = false; picking = null; napOpen = true }) { Text("添加") } })
            selectedNaps.forEach { nap ->
                com.healthdiary.app.ui.components.DesignRow(EaseIcons.Nightlight, nap.startTime + " — " + nap.endTime, Format.hm(nap.durationMinutes)) { editingNap = nap; napDate = nap.date; napStart = nap.startTime; napEnd = nap.endTime; napDirty = false; picking = null; napOpen = true }
            }
            com.healthdiary.app.ui.components.DesignSection("按日期回看")
            // 当月睡眠月历（统一极简头部 + 左右滑动切月 + 保留占位符与柔和边框）
            SoftCard(tone = CardTone.Blue, contentPadding = PaddingValues(14.dp)) {
                com.healthdiary.app.ui.components.MonthCalendarFrame(
                    monthAnchor = monthAnchor,
                    onMonthChange = { monthAnchor = it },
                    onJumpToday = { selectDate(DateUtils.today()) }
                ) { activeMonth ->
                    val activeDays = DateUtils.daysInMonth(activeMonth)
                    val leading = DateUtils.dayOfWeek(activeMonth) - 1
                    val weekRows = (leading + activeDays + 6) / 7
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(weekRows) { r ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                repeat(7) { c ->
                                    val day = r * 7 + c - leading + 1
                                    val inMonth = day in 1..activeDays
                                    val dayDate = if (inMonth) DateUtils.addDays(activeMonth, day - 1) else null
                                    val nights = dayDate?.let { nightByDate[it].orEmpty() }.orEmpty()
                                    val naps = dayDate?.let { napByDate[it].orEmpty() }.orEmpty()
                                    val totalMin = nights.sumOf { it.durationMinutes.toLong() }.toInt() +
                                        naps.sumOf { it.durationMinutes.toLong() }.toInt()
                                    val avgQuality = if (nights.isNotEmpty()) {
                                        (nights.map { it.quality }.average()).roundToIntSafe()
                                    } else null
                                    SleepDayCell(
                                        modifier = Modifier
                                            .weight(1f)
                                            .enterStagger(enter, index = r * 7 + c, riseDp = 8.dp),
                                        day = if (inMonth) day else null,
                                        totalMin = totalMin,
                                        avgQuality = avgQuality,
                                        selected = dayDate == date,
                                        onClick = { if (dayDate != null) selectDate(dayDate) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 选中日详情
            val nightThatDay = selectedNights
            val napThatDay = selectedNaps
            val swipe = remember(date) { RecordSwipeState() }
            SoftCard {
                SectionTitle("${DateUtils.display(date)} · 睡眠")
                Spacer(Modifier.height(6.dp))
                if (nightThatDay.isEmpty() && napThatDay.isEmpty()) {
                    Text(
                        "当日暂无睡眠记录",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    nightThatDay.forEach { record ->
                        key("night:${record.id}") {
                            RecordSwipeRow("night:${record.id}", swipe, { deleteNightTarget = record }) {
                                SleepDayRow(
                                    title = "${record.sleepTime} → ${record.wakeTime}",
                                    sub = "${Format.hm(record.durationMinutes)} · ${SleepQuality.label(record.quality)}",
                                    minutes = record.durationMinutes,
                                    color = qualityColor(record.quality),
                                )
                            }
                        }
                    }
                    if (nightThatDay.isNotEmpty() && napThatDay.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                    napThatDay.forEach { record ->
                        key("nap:${record.id}") {
                            RecordSwipeRow("nap:${record.id}", swipe, { deleteNapTarget = record }) {
                                SleepDayRow(
                                    title = "${record.startTime} → ${record.endTime}",
                                    sub = "小睡 ${Format.hm(record.durationMinutes)}",
                                    minutes = record.durationMinutes,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 删夜间睡眠：先确认再落库；失败如实说一声（那一行本来就是从 Room 流里来的，没删掉就还在）
    deleteNightTarget?.let { record ->
        com.healthdiary.app.ui.components.ConfirmDialog(
            title = "删除这条睡眠记录？",
            message = "${DateUtils.display(record.date)}\n${record.sleepTime} → ${record.wakeTime} · ${Format.hm(record.durationMinutes)}",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                deleteNightTarget = null
                vm.delete(record) { ok, msg ->
                    if (!ok) com.healthdiary.app.ui.components.EaseToast.showError(msg ?: "删除失败 · 请重试")
                }
            },
            onDismiss = { deleteNightTarget = null }
        )
    }

    deleteNapTarget?.let { record ->
        com.healthdiary.app.ui.components.ConfirmDialog(
            title = "删除这条小睡？",
            message = "${DateUtils.display(record.date)}\n${record.startTime} → ${record.endTime} · ${Format.hm(record.durationMinutes)}",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                deleteNapTarget = null
                vm.deleteNap(record) { ok, msg ->
                    if (!ok) com.healthdiary.app.ui.components.EaseToast.showError(msg ?: "删除失败 · 请重试")
                }
            },
            onDismiss = { deleteNapTarget = null }
        )
    }

    if (napOpen) com.healthdiary.app.ui.components.AppBottomSheet({ if (!napSaving) napOpen = false }, scrollable = true) {
        com.healthdiary.app.ui.components.SheetHeader(if (editingNap == null) "记录小睡" else "编辑小睡", { if (!napSaving) napOpen = false })
            // 零星小睡录入：**次要卡片**——淡底、无边框，与上面白底带框的主录入卡拉开主次
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                com.healthdiary.app.ui.components.DesignDateField(
                    date = napDate,
                    onDateChange = { napDate = it; napDirty = true },
                    onTodayClick = { napDate = DateUtils.today(); napDirty = true }
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TimeField(
                        label = "开始时间", value = napStart,
                        onValueChange = { napStart = MealPlan.maskTimeInput(it); napDirty = true },
                        onPick = { picking = if (picking == TimeTarget.NAP_START) null else TimeTarget.NAP_START },
                        active = picking == TimeTarget.NAP_START,
                        modifier = Modifier.weight(1f)
                    )
                    SleepSpanConnector()
                    TimeField(
                        label = "结束时间", value = napEnd,
                        onValueChange = { napEnd = MealPlan.maskTimeInput(it); napDirty = true },
                        onPick = { picking = if (picking == TimeTarget.NAP_END) null else TimeTarget.NAP_END },
                        active = picking == TimeTarget.NAP_END,
                        modifier = Modifier.weight(1f)
                    )
                }
                AnimatedVisibility(
                    visible = picking == TimeTarget.NAP_START || picking == TimeTarget.NAP_END,
                    enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                    label = "napWheel"
                ) {
                    key(picking) {
                        val isEnd = picking == TimeTarget.NAP_END
                        WheelTimePicker(
                            time = if (isEnd) napEnd else napStart,
                            accent = MaterialTheme.colorScheme.tertiary,
                            onTimeChange = {
                                if (isEnd) napEnd = it else napStart = it
                                napDirty = true
                            },
                            onDone = { picking = null }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                DurationChip(label = "小睡时长", minutes = napDuration, accent = MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.height(10.dp))
                UnsavedHint(visible = napDirty)
                Spacer(Modifier.height(8.dp))
                SaveButton(
                    label = "保存小睡",
                    accent = MaterialTheme.colorScheme.tertiary,
                    enabled = !readOnly && !napSaving && napDuration > 0,
                    saving = napSaving,
                    onClick = {
                        napSaving = true
                        scope.launch {
                            try {
                                val editing = editingNap
                                if (editing == null) vm.addNap(date = napDate, startTime = napStart, endTime = napEnd)
                                else vm.updateNap(editing, napDate, napStart, napEnd)
                                napDirty = false
                                napOpen = false
                                com.healthdiary.app.ui.components.EaseToast.showSuccess("小睡已保存")
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (failure: Exception) {
                                com.healthdiary.app.ui.components.EaseToast.showError("保存失败 · 请重试")
                            } finally {
                                napSaving = false
                            }
                        }
                    }
                )
            }


    }

}

@Composable
private fun SleepDayCell(
    day: Int?,
    totalMin: Int,
    avgQuality: Int?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (day == null) {
        Box(modifier.height(52.dp))
        return
    }
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    Column(
        modifier
            .height(52.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "$day",
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
        if (totalMin > 0) {
            val label = compactSleep(totalMin)
            val measurer = rememberTextMeasurer()
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
                val baseStyle = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    letterSpacing = 0.sp,
                    fontFeatureSettings = "tnum"
                )
                val measured = remember(label, baseStyle) { measurer.measure(AnnotatedString(label), baseStyle) }
                val scale = ((constraints.maxWidth - 2).coerceAtLeast(1).toFloat() / measured.size.width.coerceAtLeast(1)).coerceIn(0.72f, 1f)
                Text(
                    label,
                    modifier = Modifier.fillMaxWidth(),
                    style = baseStyle.copy(fontSize = 10.5.sp * scale),
                    color = avgQuality?.let { qualityColor(it) } ?: MaterialTheme.colorScheme.tertiary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        } else {
            Text("—", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 选中日的单条记录（夜间或小睡） */
@Composable
private fun SleepDayRow(
    title: String,
    sub: String,
    minutes: Int,
    color: Color
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = color)
        }
        Text(Format.hm(minutes), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun TimeField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
    /** 该框的滚轮正展开着：描边点亮，让「现在在调哪一个」一眼可见 */
    active: Boolean = false
) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        com.healthdiary.app.ui.theme.WallpaperControl {
OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = { Text("HH:mm") },
            trailingIcon = {
                IconButton(onClick = onPick) {
                    Icon(
                        EaseIcons.Schedule,
                        if (active) "收起滚轮" else "滚动选择",
                        tint = if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            colors = if (active) {
                OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LocalCardTone.current.accentNow,
                    unfocusedBorderColor = LocalCardTone.current.accentNow
                )
            } else {
                OutlinedTextFieldDefaults.colors()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = InputFieldShape
        )
}
    }
}

/** 四个时间框共用的内嵌滚轮目标 */
private enum class TimeTarget { SLEEP, WAKE, NAP_START, NAP_END }

// 内嵌滚轮时间选择器（WheelTimePicker / WheelColumn / parseHhmm）已提取到
// `ui/components/Wheel.kt`——便便模块的「便于何时」要用同一套手感。
// 这里删除的是原 private 实现，签名与行为完全不变。

private fun Double.roundToIntSafe(): Int = kotlin.math.round(this).toInt()

/** 月历格子里的紧凑时长：52dp 宽的格子放不下「7小时30分钟」 */
private fun compactSleep(minutes: Int): String =
    if (minutes < 60) "${minutes}m" else String.format(Locale.CHINA, "%.1fh", minutes / 60f)

/** 五档质量对应的表情图标（与 `SleepQuality.labels` 一一对应，顺序不能改） */
private val QualityIcons = listOf(
    Expression.Laugh, Expression.Smile, Expression.Calm, Expression.Sleepy, Expression.Sad
)

/**
 * 两个时间框之间的连接线：直观表达「从 A 到 B 是一段睡眠区间」。
 *
 * 调用处用 `Alignment.Bottom` 对齐，这里再抬 `56/2 = 28dp`——
 * OutlinedTextField 默认高度 56dp，抬半个高度线才落在两个框的垂直中心线上。
 */
@Composable
private fun SleepSpanConnector() {
    Box(
        Modifier
            .width(22.dp)
            .padding(bottom = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        )
    }
}

/**
 * 睡眠质量选择器：5 个等宽段，每段一个表情图标 + 文字。
 *
 * **为什么不用一排 FilterChip**：chip 是定宽并排的，5 个在窄屏 / 大字号下会超出一张卡的宽度，
 * 第 5 个（很差）被裁掉、只剩一个没有文字的空框——看起来像个多余的占位符（用户就是这么报的）。
 * 换成 `weight(1f)` 等宽段之后，任何字号下都放得下。
 */
@Composable
private fun QualitySelector(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SleepQuality.labels.forEachIndexed { i, label ->
            val q = i + 1
            val active = selected == q
            val tint = qualityColor(q)
            val bg by animateColorAsState(
                targetValue = if (active) tint.copy(alpha = 0.16f) else Color.Transparent,
                animationSpec = tween(220),
                label = "qualityBg"
            )
            val fg by animateColorAsState(
                targetValue = if (active) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(220),
                label = "qualityFg"
            )
            val pop by animateFloatAsState(
                targetValue = if (active) 1f else 0.9f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "qualityPop"
            )
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(bg)
                    .clickable { onSelect(q) }
                    .padding(vertical = 6.dp)
                    .scale(pop),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CharacterFace(QualityIcons[i], Modifier.size(40.dp))
                Spacer(Modifier.height(2.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = fg,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * 睡眠时长：整个表单的**核心结果**，所以给它独立小卡片 + 大号数字，
 * 而不是原来混在表单里的一行小字。
 *
 * 数字走 RollingNumber：`identity = Unit` 表示进场滚一次，之后调时间只做平滑跟随，
 * 不会每改一个字就从头滚。
 */
@Composable
private fun DurationChip(label: String, minutes: Int, accent: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.10f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(EaseIcons.Bedtime, null, tint = accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        if (minutes <= 0) {
            Text("请检查起止时间", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
        } else RollingNumber(
            value = minutes.toDouble(),
            identity = Unit,
            formatter = { Format.hm(it.roundToIntSafe()) },
            style = MaterialTheme.typography.titleLarge,
            color = accent
        )
    }
}
