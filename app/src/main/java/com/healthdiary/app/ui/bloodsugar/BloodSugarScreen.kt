@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.bloodsugar

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.BloodSugarRecordEntity
import com.healthdiary.app.data.entity.BloodSugarSlot
import com.healthdiary.app.data.entity.BloodSugarStatus
import com.healthdiary.app.data.entity.BloodSugarTargetGroup
import com.healthdiary.app.data.entity.BloodSugarTargets
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.EaseToolbarButton
import com.healthdiary.app.ui.components.MonthCalendar
import com.healthdiary.app.ui.components.MonthPickerSheet
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.util.DateUtils
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToInt

private val GlucoseCoral = Color(0xFFEB6F63)
private val GlucoseCoralDark = Color(0xFFF2857A)
private val GlucoseGreen = Color(0xFF34A86B)
private val GlucoseGreenDark = Color(0xFF56C98B)
private val GlucoseHigh = Color(0xFFE05246)
private val GlucoseLow = Color(0xFF3B82F6)

private data class EditorDraft(
    val existing: BloodSugarRecordEntity? = null,
    val date: String,
    val timeHhmm: String,
    val slot: BloodSugarSlot
)

@Composable
fun BloodSugarScreen(container: AppContainer, navController: NavController) {
    val vm: BloodSugarViewModel = viewModel { BloodSugarViewModel(container) }
    val state by vm.uiState.collectAsStateWithLifecycle()
    val dark = LocalDarkTheme.current
    val accent = if (dark) GlucoseCoralDark else GlucoseCoral
    val green = if (dark) GlucoseGreenDark else GlucoseGreen

    var tab by rememberSaveable { mutableIntStateOf(0) } // 0=日, 1=月, 2=全部
    var targetSheetOpen by rememberSaveable { mutableStateOf(false) }
    var datePickerOpen by rememberSaveable { mutableStateOf(false) }
    var monthPickerOpen by rememberSaveable { mutableStateOf(false) }
    var monthSummaryOpen by rememberSaveable { mutableStateOf(false) }
    var editorDraft by remember { mutableStateOf<EditorDraft?>(null) }
    var deleteTarget by remember { mutableStateOf<BloodSugarRecordEntity?>(null) }
    var allFilter by rememberSaveable { mutableIntStateOf(0) } // 0=全部, 1=餐前空腹, 2=餐后随机, 3=凌晨睡前
    var exportSheetOpen by rememberSaveable { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val postMealAuto by container.settingsStore.postMealSugarAutoPrompt.collectAsStateWithLifecycle(initialValue = false)
    val postMealAtMs by container.settingsStore.postMealSugarRemindAtMs.collectAsStateWithLifecycle(initialValue = 0L)
    val postMealLabel by container.settingsStore.postMealSugarMealLabel.collectAsStateWithLifecycle(initialValue = "")

    fun openAddFor(date: String, slot: BloodSugarSlot? = null) {
        val now = LocalTime.now()
        val pickedSlot = slot ?: BloodSugarSlot.suggestForHour(now.hour)
        val defaultTime = if (slot != null) slot.defaultTime else "%02d:%02d".format(now.hour, now.minute)
        editorDraft = EditorDraft(null, date, defaultTime, pickedSlot)
    }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "血糖记录",
        onBack = { navController.popBackStack() },
        listState = listState,
        actions = {
            EaseToolbarButton(
                icon = EaseIcons.Share,
                description = "复诊导出",
                onClick = { exportSheetOpen = true }
            )
            EaseToolbarButton(
                icon = EaseIcons.Flag,
                description = "血糖目标",
                onClick = { targetSheetOpen = true }
            )
            EaseToolbarButton(
                icon = EaseIcons.Add,
                description = "记录血糖",
                onClick = {
                    val defaultDate = if (tab == 0) state.selectedDate else DateUtils.today()
                    openAddFor(defaultDate)
                },
                emphasized = true
            )
        }
    ) { topInset ->
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = if (tab == 1) 12.dp else 16.dp,
                    end = if (tab == 1) 12.dp else 16.dp,
                    top = topInset + 4.dp,
                    bottom = 28.dp + navBottom
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 顶部三段切换：日 / 月 / 全部
                item(key = "bs-segments") {
                    BloodSugarSegments(
                        selected = tab,
                        accent = accent,
                        onSelect = { tab = it },
                        modifier = Modifier.padding(horizontal = if (tab == 1) 4.dp else 0.dp)
                    )
                }

                when (tab) {
                    // =========================================================
                    // 日视图
                    // =========================================================
                    0 -> {
                        item(key = "day-nav") {
                            DayNavigatorRow(
                                date = state.selectedDate,
                                onPrev = { vm.shiftDate(-1) },
                                onNext = { vm.shiftDate(1) },
                                onPick = { datePickerOpen = true }
                            )
                        }
                        item(key = "day-chart-card") {
                            DayChartAndMetricsCard(
                                records = state.dayRecords,
                                summary = state.daySummary,
                                targets = state.targets,
                                accent = accent,
                                green = green
                            )
                        }
                        item(key = "post-meal-reminder") {
                            PostMealReminderCard(
                                remindAtMs = postMealAtMs,
                                mealLabel = postMealLabel,
                                autoEnabled = postMealAuto,
                                accent = accent,
                                onStartNow = {
                                    val h = LocalTime.now().hour
                                    val label = when (h) {
                                        in 5..10 -> "早餐"
                                        in 11..15 -> "午餐"
                                        in 16..21 -> "晚餐"
                                        else -> "加餐"
                                    }
                                    scope.launch {
                                        com.healthdiary.app.ui.notify.PostMealSugarReminder.schedule(
                                            context, container.settingsStore, label
                                        )
                                        android.widget.Toast.makeText(context, "已设置 2 小时后提醒测${label}后血糖", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onCancel = {
                                    scope.launch {
                                        com.healthdiary.app.ui.notify.PostMealSugarReminder.cancel(context, container.settingsStore)
                                    }
                                },
                                onToggleAuto = { enabled ->
                                    scope.launch { container.settingsStore.setPostMealSugarAutoPrompt(enabled) }
                                }
                            )
                        }
                        if (state.dayRecords.isNotEmpty()) {
                            item(key = "day-list-header") {
                                Text(
                                    "当日记录 · ${state.dayRecords.size} 次",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                                )
                            }
                            items(state.dayRecords, key = { "day-${it.id}" }) { record ->
                                BloodSugarRecordRow(
                                    record = record,
                                    targets = state.targets,
                                    showDate = false,
                                    onClick = {
                                        editorDraft = EditorDraft(
                                            existing = record,
                                            date = record.date,
                                            timeHhmm = record.timeHhmm,
                                            slot = BloodSugarSlot.of(record.slotCode)
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // =========================================================
                    // 月视图（9 列标准血糖月表）
                    // =========================================================
                    1 -> {
                        item(key = "month-header") {
                            MonthHeaderBar(
                                monthStart = state.selectedMonth,
                                summary = state.monthSummary,
                                accent = accent,
                                onPrev = { vm.shiftMonth(-1) },
                                onNext = { vm.shiftMonth(1) },
                                onPickMonth = { monthPickerOpen = true },
                                onOpenAnalysis = { monthSummaryOpen = true }
                            )
                        }
                        item(key = "month-table") {
                            BloodSugarMonthTable(
                                monthStart = state.selectedMonth,
                                records = state.monthRecords,
                                targets = state.targets,
                                onTapRecord = { rec ->
                                    editorDraft = EditorDraft(
                                        existing = rec,
                                        date = rec.date,
                                        timeHhmm = rec.timeHhmm,
                                        slot = BloodSugarSlot.of(rec.slotCode)
                                    )
                                },
                                onTapEmpty = { dateIso, slot ->
                                    openAddFor(dateIso, slot)
                                }
                            )
                        }
                    }

                    // =========================================================
                    // 全部视图
                    // =========================================================
                    else -> {
                        item(key = "all-overview") {
                            AllOverviewCard(
                                summary = state.allSummary,
                                green = green,
                                accent = accent
                            )
                        }
                        item(key = "all-filters") {
                            val labels = listOf("全部", "餐前空腹", "餐后随机", "凌晨睡前")
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                labels.forEachIndexed { idx, label ->
                                    val active = allFilter == idx
                                    Box(
                                        Modifier
                                            .clip(CircleShape)
                                            .background(if (active) accent else LocalEaseTokens.current.cardFill)
                                            .border(
                                                0.65.dp,
                                                if (active) Color.Transparent else LocalEaseTokens.current.cardBorder,
                                                CircleShape
                                            )
                                            .clickable { allFilter = idx }
                                            .padding(horizontal = 13.dp, vertical = 6.5.dp)
                                    ) {
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        val filtered = state.allRecords.filter { rec ->
                            val slot = BloodSugarSlot.of(rec.slotCode)
                            when (allFilter) {
                                1 -> slot.targetGroup == BloodSugarTargetGroup.FASTING
                                2 -> slot.targetGroup == BloodSugarTargetGroup.POST_MEAL
                                3 -> slot.targetGroup == BloodSugarTargetGroup.NIGHT
                                else -> true
                            }
                        }
                        if (filtered.isEmpty()) {
                            item(key = "all-empty") {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 44.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "还没有血糖记录，点右上角「+」开始记录",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(filtered, key = { "all-${it.id}" }) { record ->
                                BloodSugarRecordRow(
                                    record = record,
                                    targets = state.targets,
                                    showDate = true,
                                    onClick = {
                                        editorDraft = EditorDraft(
                                            existing = record,
                                            date = record.date,
                                            timeHhmm = record.timeHhmm,
                                            slot = BloodSugarSlot.of(record.slotCode)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // ---- 复诊 PDF / CSV 导出 ----
    if (exportSheetOpen) {
        AppBottomSheet(onDismiss = { exportSheetOpen = false }) {
            SheetHeader("复诊血糖报表导出", { exportSheetOpen = false })
            val monthYm = state.selectedMonth.take(7)
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "白底黑字干净排版，可直接发给医生或打印留档（当前月份 $monthYm 共 ${state.monthRecords.size} 条，全部共 ${state.allRecords.size} 条）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                com.healthdiary.app.ui.components.SheetRowGroup {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                exportSheetOpen = false
                                scope.launch {
                                    val file = withContext(Dispatchers.IO) {
                                        com.healthdiary.app.util.MedicalReportExporter.exportBloodSugarPdf(
                                            context, monthYm, state.monthRecords, state.targets
                                        )
                                    }
                                    com.healthdiary.app.util.MedicalReportExporter.shareFile(
                                        context, file, "application/pdf", "分享血糖月度复诊 PDF"
                                    )
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("导出当月九列复诊 PDF", fontWeight = FontWeight.Medium)
                            Text("A4 矢量表格 · 含达标率、目标范围与高低色标", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    com.healthdiary.app.ui.components.SheetRowDivider()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                exportSheetOpen = false
                                scope.launch {
                                    val file = withContext(Dispatchers.IO) {
                                        com.healthdiary.app.util.MedicalReportExporter.exportBloodSugarCsv(
                                            context, monthYm, state.allRecords, state.targets
                                        )
                                    }
                                    com.healthdiary.app.util.MedicalReportExporter.shareFile(
                                        context, file, "text/csv", "分享全部血糖 CSV 表格"
                                    )
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("导出全部记录 CSV", fontWeight = FontWeight.Medium)
                            Text("UTF-8 编码 · Excel / WPS 直接打开", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    // ---- 血糖目标面板（对齐图 3） ----
    if (targetSheetOpen) {
        BloodSugarTargetSheet(
            targets = state.targets,
            accent = accent,
            onSave = { updated ->
                vm.saveTargets(updated) {
                    targetSheetOpen = false
                    EaseToast.showSuccess("血糖目标已更新")
                }
            },
            onDismiss = { targetSheetOpen = false }
        )
    }

    // ---- 月度统计分析面板 ----
    if (monthSummaryOpen) {
        AppBottomSheet(onDismiss = { monthSummaryOpen = false }, scrollable = true) {
            SheetHeader("${DateUtils.monthLabel(state.selectedMonth)} 血糖概览", { monthSummaryOpen = false })
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AllOverviewCard(summary = state.monthSummary, green = green, accent = accent)
                if (state.monthRecords.isEmpty()) {
                    Text(
                        "本月还没有血糖记录，点击月表中的「+」可快速录入。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    // ---- 日期选择面板 ----
    if (datePickerOpen) {
        AppBottomSheet(onDismiss = { datePickerOpen = false }, scrollable = true) {
            SheetHeader("选择日期", { datePickerOpen = false })
            var pickerMonth by remember(state.selectedDate) {
                mutableStateOf(DateUtils.startOfMonth(state.selectedDate))
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
            ) {
                MonthCalendar(
                    monthAnchor = pickerMonth,
                    onMonthChange = { pickerMonth = it },
                    selectedDate = state.selectedDate,
                    onSelectDate = { picked ->
                        vm.setDate(picked)
                        datePickerOpen = false
                    },
                    hasRecord = { day -> state.allRecords.any { it.date == day } },
                    accent = accent,
                    enter = remember { mutableFloatStateOf(1f) },
                    latestMonth = DateUtils.startOfMonth(DateUtils.today())
                )
            }
        }
    }

    // ---- 月份选择面板 ----
    if (monthPickerOpen) {
        MonthPickerSheet(
            month = state.selectedMonth,
            onMonthChange = { picked ->
                vm.setMonth(picked)
                monthPickerOpen = false
            },
            onDismiss = { monthPickerOpen = false },
            latestMonth = DateUtils.startOfMonth(DateUtils.today())
        )
    }

    // ---- 记录 / 编辑血糖面板 ----
    editorDraft?.let { draft ->
        BloodSugarEditorSheet(
            draft = draft,
            targets = state.targets,
            accent = accent,
            onSave = { date, time, slot, value, note ->
                vm.saveRecord(
                    existingId = draft.existing?.id ?: 0L,
                    existingUid = draft.existing?.uid,
                    existingCreatedAt = draft.existing?.createdAt,
                    date = date,
                    timeHhmm = time,
                    slot = slot,
                    valueMmol = value,
                    note = note
                ) {
                    editorDraft = null
                    EaseToast.showSuccess(if (draft.existing != null) "已更新血糖记录" else "已记录血糖")
                }
            },
            onRequestDelete = draft.existing?.let { rec ->
                {
                    editorDraft = null
                    deleteTarget = rec
                }
            },
            onDismiss = { editorDraft = null }
        )
    }

    // ---- 删除确认弹窗 ----
    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "删除这条血糖记录？",
            message = "${target.date} ${target.timeHhmm} · ${BloodSugarSlot.of(target.slotCode).label} ${formatMmol(target.valueMmol)} mmol/L",
            confirmText = "删除",
            dismissText = "取消",
            danger = true,
            onConfirm = {
                vm.deleteRecord(target) {
                    deleteTarget = null
                    EaseToast.showSuccess("已删除")
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

// =============================================================================
// 顶部三段切换（日 / 月 / 全部）
// =============================================================================

@Composable
private fun BloodSugarSegments(
    selected: Int,
    accent: Color,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val items = listOf("日", "月", "全部")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.onSurface.copy(alpha = if (dark) 0.10f else 0.065f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        items.forEachIndexed { idx, label ->
            val active = idx == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (active) accent else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(idx) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (active) Color.White else colors.onSurfaceVariant
                )
            }
        }
    }
}

// =============================================================================
// 日视图：日期导航 + 24小时趋势图 + 4项汇总
// =============================================================================

@Composable
private fun DayNavigatorRow(
    date: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isToday = date >= DateUtils.today()
    val parsed = remember(date) { runCatching { LocalDate.parse(date) }.getOrNull() }
    val centerLabel = parsed?.let { "%02d月%02d日".format(it.monthValue, it.dayOfMonth) } ?: date

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier
                .clip(CircleShape)
                .clickable(onClick = onPrev)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(EaseIcons.ChevronLeft, "前一天", Modifier.size(16.dp), tint = colors.onSurfaceVariant)
            Text("前一天", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }

        Box(
            Modifier
                .weight(1f)
                .clip(CircleShape)
                .clickable(onClick = onPick)
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
        }

        Row(
            Modifier
                .clip(CircleShape)
                .clickable(enabled = !isToday, onClick = onNext)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val tint = if (isToday) colors.onSurfaceVariant.copy(alpha = 0.35f) else colors.onSurfaceVariant
            Text("后一天", style = MaterialTheme.typography.labelMedium, color = tint)
            Icon(EaseIcons.ChevronRight, "后一天", Modifier.size(16.dp), tint = tint)
        }
    }
}

@Composable
private fun DayChartAndMetricsCard(
    records: List<BloodSugarRecordEntity>,
    summary: BloodSugarSummary,
    targets: BloodSugarTargets,
    accent: Color,
    green: Color
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalEaseTokens.current
    val dark = LocalDarkTheme.current
    val shape = RoundedCornerShape(22.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tokens.cardFill, shape)
            .border(0.75.dp, tokens.cardBorder, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "mmol/L",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant
            )
            Text(
                "空腹 ${formatMmol(targets.fastingMin)}–${formatMmol(targets.fastingMax)} · 餐后 ${formatMmol(targets.postMealMin)}–${formatMmol(targets.postMealMax)}",
                style = MaterialTheme.typography.labelSmall,
                color = green.copy(alpha = 0.88f)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(206.dp),
            contentAlignment = Alignment.Center
        ) {
            BloodSugarDayChart(
                records = records,
                targets = targets,
                lineColor = accent,
                green = green,
                modifier = Modifier.fillMaxSize()
            )
            if (records.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "暂无当日血糖记录",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        "点右上角「+」开始记录",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }

        // 下方 4 项指标条（对齐图 1）
        val wellShape = RoundedCornerShape(16.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(wellShape)
                .background(colors.onSurface.copy(alpha = if (dark) 0.06f else 0.032f))
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            DayMetricCell(
                label = "达标率",
                value = summary.inRangePercent?.let { "$it%" } ?: "--",
                valueColor = if (summary.inRangePercent != null) green else colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            DayMetricCell(
                label = "最大波动",
                value = summary.fluctuation?.let { formatMmol(it) } ?: "--",
                valueColor = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            DayMetricCell(
                label = "最高血糖",
                value = summary.max?.let { formatMmol(it) } ?: "--",
                valueColor = if (summary.max != null && summary.max > targets.postMealMax) GlucoseHigh else colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            DayMetricCell(
                label = "最低血糖",
                value = summary.min?.let { formatMmol(it) } ?: "--",
                valueColor = if (summary.min != null && summary.min < targets.fastingMin) GlucoseLow else colors.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DayMetricCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
private fun BloodSugarDayChart(
    records: List<BloodSugarRecordEntity>,
    targets: BloodSugarTargets,
    lineColor: Color,
    green: Color,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val gridColor = colors.outlineVariant.copy(alpha = 0.45f)
    val labelColor = colors.onSurfaceVariant.copy(alpha = 0.72f).toArgb()
    val pointTextColor = colors.onSurface.toArgb()

    Canvas(modifier = modifier) {
        val leftPad = 30.dp.toPx()
        val rightPad = 14.dp.toPx()
        val topPad = 12.dp.toPx()
        val bottomPad = 24.dp.toPx()
        val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

        val maxVal = maxOf(15f, (records.maxOfOrNull { it.valueMmol } ?: 0f) + 2f)
        val minVal = 0f

        fun yFor(v: Float): Float {
            val norm = ((v - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)
            return topPad + chartH * (1f - norm)
        }

        fun xFor(minutes: Int): Float {
            val norm = (minutes.coerceIn(0, 1440) / 1440f)
            return leftPad + chartW * norm
        }

        // 目标绿色阴影带（空腹下限 ~ 空腹上限，叠一层极浅餐后上限）
        val bandTop = yFor(targets.postMealMax)
        val bandFastTop = yFor(targets.fastingMax)
        val bandBot = yFor(targets.fastingMin)
        drawRect(
            color = green.copy(alpha = 0.06f),
            topLeft = Offset(leftPad, bandTop),
            size = Size(chartW, (bandBot - bandTop).coerceAtLeast(0f))
        )
        drawRect(
            color = green.copy(alpha = 0.11f),
            topLeft = Offset(leftPad, bandFastTop),
            size = Size(chartW, (bandBot - bandFastTop).coerceAtLeast(0f))
        )

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelColor
            textSize = 10.sp.toPx()
            textAlign = Paint.Align.RIGHT
        }

        // Y 轴刻度与虚线（3, 6, 9, 12, 15）
        val yTicks = listOf(3f, 6f, 9f, 12f, 15f)
        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
        yTicks.forEach { tick ->
            if (tick <= maxVal + 0.1f) {
                val y = yFor(tick)
                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, y),
                    end = Offset(leftPad + chartW, y),
                    strokeWidth = 1f,
                    pathEffect = dash
                )
                drawContext.canvas.nativeCanvas.drawText(
                    tick.toInt().toString(),
                    leftPad - 6.dp.toPx(),
                    y + 3.5.dp.toPx(),
                    textPaint
                )
            }
        }

        // 坐标轴底线与左轴线
        val axisBottom = topPad + chartH
        drawLine(gridColor, Offset(leftPad, topPad), Offset(leftPad, axisBottom), strokeWidth = 1.2f)
        drawLine(gridColor, Offset(leftPad, axisBottom), Offset(leftPad + chartW, axisBottom), strokeWidth = 1.2f)

        // X 轴时刻标签（00:00 .. 00:00）
        textPaint.textAlign = Paint.Align.CENTER
        val xTicks = listOf(0 to "00:00", 240 to "04:00", 480 to "08:00", 720 to "12:00", 960 to "16:00", 1200 to "20:00", 1440 to "00:00")
        xTicks.forEachIndexed { idx, (min, label) ->
            val x = xFor(min)
            textPaint.textAlign = when (idx) {
                0 -> Paint.Align.LEFT
                xTicks.lastIndex -> Paint.Align.RIGHT
                else -> Paint.Align.CENTER
            }
            drawContext.canvas.nativeCanvas.drawText(
                label,
                x,
                axisBottom + 16.dp.toPx(),
                textPaint
            )
        }

        // 数据曲线与数据点
        if (records.isNotEmpty()) {
            val pts = records.map { rec ->
                val x = xFor(parseMinutesOfDay(rec.timeHhmm))
                val y = yFor(rec.valueMmol)
                Triple(Offset(x, y), rec, targets.evaluate(rec.valueMmol, BloodSugarSlot.of(rec.slotCode)))
            }
            if (pts.size >= 2) {
                val path = Path().apply {
                    pts.forEachIndexed { idx, (pos, _, _) ->
                        if (idx == 0) moveTo(pos.x, pos.y)
                        else {
                            val prev = pts[idx - 1].first
                            val midX = (prev.x + pos.x) * 0.5f
                            cubicTo(midX, prev.y, midX, pos.y, pos.x, pos.y)
                        }
                    }
                }
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = pointTextColor
                textSize = 10.sp.toPx()
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            }
            pts.forEach { (pos, rec, status) ->
                val dotColor = statusColor(status, green)
                drawCircle(dotColor.copy(alpha = 0.22f), radius = 7.dp.toPx(), center = pos)
                drawCircle(Color.White, radius = 4.8.dp.toPx(), center = pos)
                drawCircle(dotColor, radius = 3.4.dp.toPx(), center = pos)
                drawContext.canvas.nativeCanvas.drawText(
                    formatMmol(rec.valueMmol),
                    pos.x,
                    (pos.y - 9.dp.toPx()).coerceAtLeast(topPad + 10.dp.toPx()),
                    valPaint
                )
            }
        }
    }
}

// =============================================================================
// 月视图：月份切换 + 9 列标准血糖月表（对齐图 2）
// =============================================================================

@Composable
private fun MonthHeaderBar(
    monthStart: String,
    summary: BloodSugarSummary,
    accent: Color,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPickMonth: () -> Unit,
    onOpenAnalysis: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val latestMonth = DateUtils.startOfMonth(DateUtils.today())
    val canNext = monthStart < latestMonth
    val ym = remember(monthStart) {
        runCatching { YearMonth.from(LocalDate.parse(monthStart)) }.getOrDefault(YearMonth.now())
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(onClick = onPrev),
            contentAlignment = Alignment.Center
        ) {
            Icon(EaseIcons.ChevronLeft, "上个月", Modifier.size(16.dp), tint = colors.onSurfaceVariant)
        }
        Row(
            Modifier
                .clip(CircleShape)
                .clickable(onClick = onPickMonth)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                "${ym.year}年${ym.monthValue}月",
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Icon(EaseIcons.KeyboardArrowDown, "选择月份", Modifier.size(16.dp), tint = colors.onSurfaceVariant)
        }
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(enabled = canNext, onClick = onNext),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                EaseIcons.ChevronRight,
                "下个月",
                Modifier.size(16.dp),
                tint = if (canNext) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.3f)
            )
        }

        Spacer(Modifier.weight(1f))

        Row(
            Modifier
                .clip(CircleShape)
                .clickable(onClick = onOpenAnalysis)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                if (summary.count > 0) "月均 ${formatMmol(summary.average ?: 0f)} · 分析" else "分析",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = accent
            )
            Icon(EaseIcons.ChevronRight, null, Modifier.size(15.dp), tint = accent)
        }
    }
}

@Composable
private fun BloodSugarMonthTable(
    monthStart: String,
    records: List<BloodSugarRecordEntity>,
    targets: BloodSugarTargets,
    onTapRecord: (BloodSugarRecordEntity) -> Unit,
    onTapEmpty: (String, BloodSugarSlot) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalEaseTokens.current
    val dark = LocalDarkTheme.current
    val green = if (dark) GlucoseGreenDark else GlucoseGreen
    val today = remember { LocalDate.now() }
    val ym = remember(monthStart) {
        runCatching { YearMonth.from(LocalDate.parse(monthStart)) }.getOrDefault(YearMonth.now())
    }
    val maxDay = if (ym == YearMonth.from(today)) today.dayOfMonth else ym.lengthOfMonth()
    val days = remember(ym, maxDay) { (maxDay downTo 1).toList() }

    // 按 (日期, 时段) 索引最新一条记录
    val cellMap = remember(records) {
        val map = LinkedHashMap<Pair<String, String>, BloodSugarRecordEntity>()
        records.forEach { rec ->
            val key = rec.date to rec.slotCode
            if (key !in map) map[key] = rec
        }
        map
    }

    val headerBg = if (dark) Color(0xFF2B2121) else Color(0xFFFFF4F2)
    val dateColBg = if (dark) Color(0xFF262020) else Color(0xFFFFF8F7)
    val bandColBg = if (dark) Color.White.copy(alpha = 0.045f) else Color(0xFFF3F5FA)
    val lineColor = colors.outlineVariant.copy(alpha = if (dark) 0.25f else 0.42f)
    val weekendTint = if (dark) GlucoseCoralDark else Color(0xFFD9735B)
    val shape = RoundedCornerShape(18.dp)

    val dateWeight = 1.12f
    val slotWeight = 1.0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tokens.cardFill, shape)
            .border(0.75.dp, tokens.cardBorder, shape)
    ) {
        // ---- 分组两行表头（对齐图 2） ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(headerBg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeaderSingleCell("日期", Modifier.weight(dateWeight).fillMaxHeight())
            VerticalDivider(color = lineColor, thickness = 0.6.dp)
            HeaderSingleCell("凌晨", Modifier.weight(slotWeight).fillMaxHeight())
            VerticalDivider(color = lineColor, thickness = 0.6.dp)
            HeaderGroupCell("早餐", "空腹", "后", lineColor, Modifier.weight(slotWeight * 2f).fillMaxHeight())
            VerticalDivider(color = lineColor, thickness = 0.6.dp)
            HeaderGroupCell("午餐", "前", "后", lineColor, Modifier.weight(slotWeight * 2f).fillMaxHeight())
            VerticalDivider(color = lineColor, thickness = 0.6.dp)
            HeaderGroupCell("晚餐", "前", "后", lineColor, Modifier.weight(slotWeight * 2f).fillMaxHeight())
            VerticalDivider(color = lineColor, thickness = 0.6.dp)
            HeaderSingleCell("睡前", Modifier.weight(slotWeight).fillMaxHeight())
            VerticalDivider(color = lineColor, thickness = 0.6.dp)
            HeaderSingleCell("随机", Modifier.weight(slotWeight).fillMaxHeight())
        }
        HorizontalDivider(color = lineColor, thickness = 0.7.dp)

        // ---- 逐日数据行 ----
        val orderedSlots = BloodSugarSlot.entries
        days.forEachIndexed { idx, dayNum ->
            if (idx > 0) HorizontalDivider(color = lineColor.copy(alpha = 0.55f), thickness = 0.5.dp)
            val dateObj = ym.atDay(dayNum)
            val dateIso = dateObj.toString()
            val isWeekend = dateObj.dayOfWeek == DayOfWeek.SATURDAY || dateObj.dayOfWeek == DayOfWeek.SUNDAY
            val isFuture = dateObj.isAfter(today)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(dateWeight)
                        .fillMaxHeight()
                        .background(dateColBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = dayNum.toString(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isWeekend) weekendTint else colors.onSurface,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                    )
                }

                orderedSlots.forEachIndexed { slotIdx, slot ->
                    val shaded = slotIdx == 1 || slotIdx == 2 || slotIdx == 5 || slotIdx == 6 || slotIdx == 7
                    val bg = if (shaded) bandColBg else Color.Transparent
                    val rec = cellMap[dateIso to slot.code]
                    Box(
                        modifier = Modifier
                            .weight(slotWeight)
                            .fillMaxHeight()
                            .background(bg)
                            .clickable(enabled = !isFuture) {
                                if (rec != null) onTapRecord(rec) else onTapEmpty(dateIso, slot)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            rec != null -> {
                                val st = targets.evaluate(rec.valueMmol, slot)
                                Text(
                                    text = formatMmol(rec.valueMmol),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusColor(st, green),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    maxLines = 1
                                )
                            }
                            !isFuture -> {
                                Text(
                                    text = "+",
                                    fontSize = 14.sp,
                                    color = colors.onSurfaceVariant.copy(alpha = 0.34f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderSingleCell(label: String, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(
            label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun HeaderGroupCell(
    title: String,
    sub1: String,
    sub2: String,
    lineColor: Color,
    modifier: Modifier
) {
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            Text(
                title,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
        HorizontalDivider(color = lineColor, thickness = 0.5.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                Text(sub1, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                Text(sub2, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

// =============================================================================
// 全部视图汇总卡 & 记录行
// =============================================================================

@Composable
private fun AllOverviewCard(
    summary: BloodSugarSummary,
    green: Color,
    accent: Color
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalEaseTokens.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tokens.cardFill, shape)
            .border(0.75.dp, tokens.cardBorder, shape)
            .padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        DayMetricCell(
            label = "累计记录",
            value = if (summary.count > 0) "${summary.count}次" else "--",
            valueColor = colors.onSurface,
            modifier = Modifier.weight(1f)
        )
        DayMetricCell(
            label = "平均血糖",
            value = summary.average?.let { formatMmol(it) } ?: "--",
            valueColor = accent,
            modifier = Modifier.weight(1f)
        )
        DayMetricCell(
            label = "达标率",
            value = summary.inRangePercent?.let { "$it%" } ?: "--",
            valueColor = green,
            modifier = Modifier.weight(1f)
        )
        DayMetricCell(
            label = "最高 / 最低",
            value = if (summary.max != null && summary.min != null) "${formatMmol(summary.max)}/${formatMmol(summary.min)}" else "--",
            valueColor = colors.onSurface,
            modifier = Modifier.weight(1.25f)
        )
    }
}

@Composable
private fun BloodSugarRecordRow(
    record: BloodSugarRecordEntity,
    targets: BloodSugarTargets,
    showDate: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalEaseTokens.current
    val dark = LocalDarkTheme.current
    val green = if (dark) GlucoseGreenDark else GlucoseGreen
    val slot = BloodSugarSlot.of(record.slotCode)
    val status = targets.evaluate(record.valueMmol, slot)
    val tint = statusColor(status, green)
    val shape = RoundedCornerShape(18.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tokens.cardFill, shape)
            .border(0.7.dp, tokens.cardBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(tint)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    slot.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                Text(
                    if (showDate) "${DateUtils.display(record.date)} ${record.timeHhmm}" else record.timeHhmm,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.onSurfaceVariant
                )
            }
            if (record.note.isNotBlank()) {
                Text(
                    record.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    formatMmol(record.valueMmol),
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = tint
                )
                Text(
                    "mmol/L",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(tint.copy(alpha = if (dark) 0.18f else 0.11f))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    status.label,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = tint
                )
            }
        }
    }
}

// =============================================================================
// 血糖目标面板（对齐图 3）
// =============================================================================

@Composable
private fun BloodSugarTargetSheet(
    targets: BloodSugarTargets,
    accent: Color,
    onSave: (BloodSugarTargets) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalEaseTokens.current
    var editing by remember { mutableStateOf(false) }
    var fastMin by remember(targets) { mutableStateOf(formatMmol(targets.fastingMin)) }
    var fastMax by remember(targets) { mutableStateOf(formatMmol(targets.fastingMax)) }
    var postMin by remember(targets) { mutableStateOf(formatMmol(targets.postMealMin)) }
    var postMax by remember(targets) { mutableStateOf(formatMmol(targets.postMealMax)) }
    var nightMin by remember(targets) { mutableStateOf(formatMmol(targets.nightMin)) }
    var nightMax by remember(targets) { mutableStateOf(formatMmol(targets.nightMax)) }
    var err by remember { mutableStateOf<String?>(null) }

    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        SheetHeader("血糖目标", onDismiss)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val groupShape = RoundedCornerShape(18.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(groupShape)
                    .background(tokens.overlay.tile, groupShape)
                    .padding(horizontal = 16.dp)
            ) {
                if (!editing) {
                    TargetDisplayRow("餐前 | 空腹", "${formatMmol(targets.fastingMin)}~${formatMmol(targets.fastingMax)} mmol/L")
                    HorizontalDivider(color = tokens.overlay.divider)
                    TargetDisplayRow("餐后 2 小时 | 随机", "${formatMmol(targets.postMealMin)}~${formatMmol(targets.postMealMax)} mmol/L")
                    HorizontalDivider(color = tokens.overlay.divider)
                    TargetDisplayRow("凌晨 | 睡前", "${formatMmol(targets.nightMin)}~${formatMmol(targets.nightMax)} mmol/L")
                } else {
                    TargetEditRow("餐前 | 空腹", fastMin, fastMax, { fastMin = it; err = null }, { fastMax = it; err = null })
                    HorizontalDivider(color = tokens.overlay.divider)
                    TargetEditRow("餐后 2 小时 | 随机", postMin, postMax, { postMin = it; err = null }, { postMax = it; err = null })
                    HorizontalDivider(color = tokens.overlay.divider)
                    TargetEditRow("凌晨 | 睡前", nightMin, nightMax, { nightMin = it; err = null }, { nightMax = it; err = null })
                }
            }

            err?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.error)
            }

            if (!editing) {
                Button(
                    onClick = { editing = true },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("修改", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(
                        onClick = {
                            val d = BloodSugarTargets()
                            fastMin = formatMmol(d.fastingMin); fastMax = formatMmol(d.fastingMax)
                            postMin = formatMmol(d.postMealMin); postMax = formatMmol(d.postMealMax)
                            nightMin = formatMmol(d.nightMin); nightMax = formatMmol(d.nightMax)
                            err = null
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("恢复默认") }
                    Button(
                        onClick = {
                            val f1 = fastMin.toFloatOrNull()
                            val f2 = fastMax.toFloatOrNull()
                            val p1 = postMin.toFloatOrNull()
                            val p2 = postMax.toFloatOrNull()
                            val n1 = nightMin.toFloatOrNull()
                            val n2 = nightMax.toFloatOrNull()
                            if (f1 == null || f2 == null || p1 == null || p2 == null || n1 == null || n2 == null ||
                                f1 < 2f || f2 > 25f || f1 >= f2 ||
                                p1 < 2f || p2 > 25f || p1 >= p2 ||
                                n1 < 2f || n2 > 25f || n1 >= n2
                            ) {
                                err = "请输入合理的血糖区间（2.0 ~ 25.0，且下限小于上限）"
                            } else {
                                onSave(BloodSugarTargets(f1, f2, p1, p2, n1, n2))
                            }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                        modifier = Modifier.weight(1.4f).height(46.dp)
                    ) {
                        Text("保存目标", fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetDisplayRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TargetEditRow(
    label: String,
    minVal: String,
    maxVal: String,
    onMinChange: (String) -> Unit,
    onMaxChange: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(
                value = minVal,
                onValueChange = onMinChange,
                placeholder = "下限",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            Text("~", color = MaterialTheme.colorScheme.onSurfaceVariant)
            AppTextField(
                value = maxVal,
                onValueChange = onMaxChange,
                placeholder = "上限",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            Text("mmol/L", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// =============================================================================
// 记录 / 编辑血糖 BottomSheet
// =============================================================================

@Composable
private fun BloodSugarEditorSheet(
    draft: EditorDraft,
    targets: BloodSugarTargets,
    accent: Color,
    onSave: (date: String, time: String, slot: BloodSugarSlot, value: Float, note: String) -> Unit,
    onRequestDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val green = if (dark) GlucoseGreenDark else GlucoseGreen

    var valueText by remember(draft) {
        mutableStateOf(draft.existing?.let { formatMmol(it.valueMmol) } ?: "")
    }
    var selectedSlot by remember(draft) { mutableStateOf(draft.slot) }
    var dateText by remember(draft) { mutableStateOf(draft.date) }
    var timeText by remember(draft) { mutableStateOf(draft.timeHhmm) }
    var noteText by remember(draft) { mutableStateOf(draft.existing?.note.orEmpty()) }

    val parsedVal = valueText.toFloatOrNull()
    val validVal = parsedVal != null && parsedVal in 1.0f..35.0f
    val liveStatus = parsedVal?.takeIf { validVal }?.let { targets.evaluate(it, selectedSlot) }

    fun adjust(delta: Float) {
        val base = valueText.toFloatOrNull() ?: 5.6f
        val next = ((base + delta).coerceIn(1.0f, 35.0f) * 10f).roundToInt() / 10f
        valueText = formatMmol(next)
    }

    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        SheetHeader(if (draft.existing != null) "编辑血糖" else "记录血糖", onDismiss)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 数值输入 + 快捷微调 + 实时状态提示
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.onSurface.copy(alpha = 0.06f))
                        .clickable { adjust(-0.1f) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("-0.1", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                }
                AppTextField(
                    value = valueText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() || it == '.' }.take(5)
                        valueText = cleaned
                    },
                    placeholder = "输入血糖值 (mmol/L)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.onSurface.copy(alpha = 0.06f))
                        .clickable { adjust(0.1f) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("+0.1", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                }
            }

            if (liveStatus != null) {
                val (minT, maxT) = targets.rangeFor(selectedSlot)
                val tint = statusColor(liveStatus, green)
                Text(
                    "当前判定：${liveStatus.label}（${selectedSlot.label}目标 ${formatMmol(minT)} ~ ${formatMmol(maxT)} mmol/L）",
                    style = MaterialTheme.typography.labelMedium,
                    color = tint
                )
            }

            // 9 个测量时段选择（3×3 整洁网格）
            Text("测量时段", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BloodSugarSlot.entries.chunked(3).forEach { rowSlots ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowSlots.forEach { slot ->
                            val active = slot == selectedSlot
                            val shape = RoundedCornerShape(12.dp)
                            Box(
                                Modifier
                                    .weight(1f)
                                    .clip(shape)
                                    .background(if (active) accent.copy(alpha = if (dark) 0.24f else 0.13f) else colors.surfaceContainerLow)
                                    .border(0.8.dp, if (active) accent.copy(alpha = 0.55f) else Color.Transparent, shape)
                                    .clickable {
                                        selectedSlot = slot
                                        if (draft.existing == null) timeText = slot.defaultTime
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    slot.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) accent else colors.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // 日期与时刻
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = dateText,
                    onValueChange = { dateText = it.take(10) },
                    placeholder = "yyyy-MM-dd",
                    modifier = Modifier.weight(1.3f)
                )
                AppTextField(
                    value = timeText,
                    onValueChange = { timeText = it.take(5) },
                    placeholder = "HH:mm",
                    modifier = Modifier.weight(1f)
                )
            }

            // 备注
            AppTextField(
                value = noteText,
                onValueChange = { noteText = it.take(80) },
                placeholder = "备注（可选，如饮食/运动/用药）",
                modifier = Modifier.fillMaxWidth()
            )

            // 操作按钮
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onRequestDelete != null) {
                    TextButton(
                        onClick = onRequestDelete,
                        modifier = Modifier.weight(0.7f)
                    ) { Text("删除", color = colors.error) }
                }
                Button(
                    onClick = {
                        val v = parsedVal ?: return@Button
                        val cleanDate = runCatching { LocalDate.parse(dateText.trim()).toString() }.getOrDefault(draft.date)
                        val cleanTime = normalizeTimeHhmm(timeText.trim(), selectedSlot.defaultTime)
                        onSave(cleanDate, cleanTime, selectedSlot, v, noteText)
                    },
                    enabled = validVal,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    modifier = Modifier.weight(1.5f).height(48.dp)
                ) {
                    Text("保存", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }
}

private fun normalizeTimeHhmm(raw: String, fallback: String): String {
    val parts = raw.split(":")
    if (parts.size != 2) return fallback
    val h = parts[0].toIntOrNull() ?: return fallback
    val m = parts[1].toIntOrNull() ?: return fallback
    if (h !in 0..23 || m !in 0..59) return fallback
    return "%02d:%02d".format(h, m)
}

private fun statusColor(status: BloodSugarStatus, green: Color): Color = when (status) {
    BloodSugarStatus.NORMAL -> green
    BloodSugarStatus.HIGH -> GlucoseHigh
    BloodSugarStatus.LOW -> GlucoseLow
}

@Composable
private fun PostMealReminderCard(
    remindAtMs: Long,
    mealLabel: String,
    autoEnabled: Boolean,
    accent: Color,
    onStartNow: () -> Unit,
    onCancel: () -> Unit,
    onToggleAuto: (Boolean) -> Unit
) {
    val nowMs = System.currentTimeMillis()
    val remainingMin = ((remindAtMs - nowMs) / 60_000L).coerceAtLeast(0L)
    val active = remindAtMs > nowMs
    val cardBg = MaterialTheme.colorScheme.surface
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("餐后 2 小时测糖提醒", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                val desc = if (active) {
                    val h = remainingMin / 60
                    val m = remainingMin % 60
                    val span = if (h > 0) "${h}小时${m}分" else "${m.coerceAtLeast(1)}分钟"
                    "${mealLabel.ifBlank { "本餐" }}后倒计时剩余 $span"
                } else {
                    "吃完饭点一下，2 小时整点推送测血糖"
                }
                Text(desc, style = MaterialTheme.typography.labelSmall, color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (active) {
                TextButton(onClick = onCancel) { Text("取消提醒", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f))
                        .clickable(onClick = onStartNow)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("2h 后提醒", style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "记录三餐后自动开启 2 小时测糖提醒",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Switch(checked = autoEnabled, onCheckedChange = onToggleAuto)
        }
    }
}

private fun formatMmol(value: Float): String = String.format(Locale.ROOT, "%.1f", value)
