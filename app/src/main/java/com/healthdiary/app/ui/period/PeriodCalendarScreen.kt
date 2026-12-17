@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.period

import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EaseToolbarButton
import com.healthdiary.app.ui.components.SheetHeader

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.PeriodRecordEntity
import com.healthdiary.app.data.entity.PeriodSymptomEntity
import com.healthdiary.app.data.entity.periodColorOf
import com.healthdiary.app.data.entity.periodCrampOf
import com.healthdiary.app.data.entity.periodFlowLabel
import com.healthdiary.app.data.entity.periodMoodOf
import com.healthdiary.app.ui.components.AiSparkle
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.DayMark
import com.healthdiary.app.ui.components.MonthCalendar
import com.healthdiary.app.ui.components.PageBottomTabs
import com.healthdiary.app.ui.components.PageTab
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SheetActions
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.icons.TabIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.PeriodCoral
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.period.PeriodPrediction
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.components.RecordSwipeRow
import com.healthdiary.app.ui.components.RecordSwipeState

/**
 * 周期记录主页。
 *
 * 交互：
 * - **点一下**日历某天 = 标记 / 取消标记为经期日，同时把下面那组编辑行切到那一天
 * - **长按**某天 = 同「切到那一天并展开第一项」
 * - 日历下方的 **‹ 日期 ›** 可以跨月前后翻，用来补记前几天
 * - 下面四行是**内联快捷编辑**：未记录显示「点击记录」，已记录直接显示当前值，点开才出选择器
 *
 * 三种日历标记的含义见图例：实心珊瑚粉 = 实际记录，浅红虚线 = 预测经期，
 * 雾紫 = 易孕期，压深的紫 = 排卵日。
 *
 * 数据全程只在本机；唯一可能外发的是 AI 点评卡那一句，且要用户主动打开开关。
 */
@Composable
fun PeriodCalendarScreen(container: AppContainer, navController: NavController) {
    val vm: PeriodCalendarViewModel = viewModel { PeriodCalendarViewModel(container) }
    val setupDone by container.settingsStore.periodSetupDone
        .collectAsStateWithLifecycle(initialValue = null)

    // 首次进入先走一步「周期 / 经期天数」设置。
    // null = 还没读到 → 什么都不做，避免 DataStore 慢一拍时误跳
    LaunchedEffect(setupDone) {
        if (setupDone == false) navController.navigate(Routes.PERIOD_SETUP)
    }

    PeriodContent(vm = vm, container = container, navController = navController)
}

@Composable
private fun PeriodContent(
    vm: PeriodCalendarViewModel,
    container: AppContainer,
    navController: NavController
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val monthAnchor by vm.monthAnchor.collectAsStateWithLifecycle()
    // identity 同时含 tab 与 monthAnchor：切页或换月都重播入场，记一条记录不会重放整页
    val enter = rememberEnterProgressState(identity = tab to monthAnchor)
    var exportOpen by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    com.healthdiary.app.ui.components.SubPageGlassNestedScroll(
        title = "生理期",
        onBack = { navController.popBackStack() },
        resetKey = tab,
        actions = {
            EaseToolbarButton(EaseIcons.Share, "复诊导出", { exportOpen = true })
            // 首次设置过的值随时能改（比如一开始跳过了，后来想补上）
            EaseToolbarButton(EaseIcons.Settings, "设置", { navController.navigate(Routes.PERIOD_SETUP) })
        }
    ) { topInset ->
        Column(Modifier.fillMaxSize().padding(top = topInset)) {
            com.healthdiary.app.ui.components.DesignSegments(listOf("记录", "统计"), tab, { tab = it }, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))

            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> PeriodRecordTab(vm = vm, navController = navController, enter = enter)
                    else -> PeriodStatsTab(container = container)
                }
            }
        }
    }

    if (exportOpen) {
        AppBottomSheet(onDismiss = { exportOpen = false }) {
            SheetHeader("导出复诊生理期记录", { exportOpen = false })
            Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                Text(
                    "白底黑字表格排版，方便妇科复诊时直接展示或打印",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                com.healthdiary.app.ui.components.SheetRowGroup {
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            exportOpen = false
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    val recs = container.repository.periodRecordDao.getAll()
                                    val symMap = container.repository.periodSymptomDao.getAll().associateBy({ it.id }, { it.name })
                                    val links = container.repository.periodRecordSymptomDao.getAll()
                                        .groupBy({ it.recordId }, { symMap[it.symptomId].orEmpty() })
                                        .mapValues { (_, v) -> v.filter { it.isNotBlank() } }
                                    com.healthdiary.app.util.MedicalReportExporter.exportPeriodPdf(ctx, recs, links)
                                }
                                com.healthdiary.app.util.MedicalReportExporter.shareFile(ctx, file, "application/pdf", "分享生理期复诊 PDF")
                            }
                        }.padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("导出复诊 PDF", fontWeight = FontWeight.Medium)
                            Text("含日期、经量、痛经程度、症状与备注", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    com.healthdiary.app.ui.components.SheetRowDivider()
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            exportOpen = false
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    val recs = container.repository.periodRecordDao.getAll()
                                    val symMap = container.repository.periodSymptomDao.getAll().associateBy({ it.id }, { it.name })
                                    val links = container.repository.periodRecordSymptomDao.getAll()
                                        .groupBy({ it.recordId }, { symMap[it.symptomId].orEmpty() })
                                        .mapValues { (_, v) -> v.filter { it.isNotBlank() } }
                                    com.healthdiary.app.util.MedicalReportExporter.exportPeriodCsv(ctx, recs, links)
                                }
                                com.healthdiary.app.util.MedicalReportExporter.shareFile(ctx, file, "text/csv", "分享生理期 CSV 表格")
                            }
                        }.padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("导出 CSV 表格", fontWeight = FontWeight.Medium)
                            Text("UTF-8 编码 · Excel / WPS 直接打开", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PeriodRecordTab(
    vm: PeriodCalendarViewModel,
    navController: NavController,
    enter: androidx.compose.runtime.State<Float>
) {
    val ui by vm.uiState.collectAsStateWithLifecycle()
    val monthAnchor by vm.monthAnchor.collectAsStateWithLifecycle()
    val symptoms by vm.symptoms.collectAsStateWithLifecycle()
    val comment by vm.comment.collectAsStateWithLifecycle()

    var selectedDate by remember { mutableStateOf(DateUtils.today()) }
    var managingSymptoms by remember { mutableStateOf(false) }

    val record = ui.recordByDate[selectedDate]

    // 日期或**任何会进文案的字段**变了就重算那句点评
    //（本地立刻出，开关打开时才升级成 AI 版）。
    // ⚠️ 症状必须进 key：漏了它，勾上「痛经」之后点评还停在旧那句
    val symptomIds = ui.symptomIdsByDate[selectedDate].orEmpty()
    LaunchedEffect(
        selectedDate,
        record?.flowCode,
        record?.colorCode,
        record?.crampCode,
        record?.moodCode,
        symptomIds
    ) {
        vm.ensureComment(selectedDate)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(Modifier.fillMaxWidth()) {
                MonthCalendar(
                    monthAnchor = monthAnchor,
                    onMonthChange = vm::setMonth,
                    selectedDate = selectedDate,
                    onSelectDate = { date ->
                        // 点 = 标记/取消，同时把下面的编辑行切到这一天
                        vm.toggleDay(date)
                        selectedDate = date
                    },
                    // 记录标记全部走 markFor，不用默认那颗小圆点
                    hasRecord = { false },
                    accent = PeriodCoral,
                    enter = enter,
                    markFor = { date -> ui.marks[date] ?: DayMark.None },
                    onLongPressDate = { date ->
                        selectedDate = date
                        if (ui.recordByDate[date] == null) vm.toggleDay(date)
                    }
                )
                Spacer(Modifier.height(12.dp))
                PeriodLegend(
                    showPrediction = (ui.prediction as? PeriodPrediction.Ready)?.stale == false
                )
            }
        }

        item {
            Column(Modifier.fillMaxWidth()) {
                PeriodDateNav(
                    date = selectedDate,
                    onShift = { days ->
                        selectedDate = DateUtils.addDays(selectedDate, days)
                        // 翻到别的月份时把日历也跟着翻过去，否则编辑行的日期和日历对不上
                        if (selectedDate.take(7) != monthAnchor.take(7)) vm.setMonth(selectedDate)
                    }
                )
                Spacer(Modifier.height(4.dp))
                PeriodEditorRows(
                    vm = vm,
                    date = selectedDate,
                    record = record,
                    symptomIds = ui.symptomIdsByDate[selectedDate].orEmpty().toSet(),
                    symptoms = symptoms,
                    onManageSymptoms = { managingSymptoms = true }
                )
            }
        }

        if (comment != null) {
            item { PeriodAiCard(text = comment!!) }
        }

        item { PredictionCard(ui.prediction) }
    }

    if (managingSymptoms) {
        SymptomManagerDialog(
            symptoms = symptoms,
            onAdd = vm::addSymptom,
            onDelete = vm::deleteSymptom,
            onDismiss = { managingSymptoms = false }
        )
    }
}

/** ‹ 2026-09-21 周一 › —— 直接翻看/编辑某一天，不必去点日历格子 */
@Composable
private fun PeriodDateNav(date: String, onShift: (Int) -> Unit) {
    com.healthdiary.app.ui.components.UnifiedDateBar(date, { next ->
        val days = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(date), java.time.LocalDate.parse(next)).toInt()
        onShift(days)
    })
}

/**
 * 内联快捷编辑行。
 *
 * 替代了原来那个「两个空泛的 + 号入口，点进去才知道能填什么」的设计：
 * 每一行**当场显示当前值**，没记录的显示浅色「点击记录」，
 * 想看自己填了什么不必每次点进二级页面。
 */
@Composable
private fun PeriodEditorRows(
    vm: PeriodCalendarViewModel,
    date: String,
    record: PeriodRecordEntity?,
    symptomIds: Set<Long>,
    symptoms: List<PeriodSymptomEntity>,
    onManageSymptoms: () -> Unit
) {
    var expanded by remember(date) { mutableStateOf<String?>(null) }
    var draft by remember(date) {
        mutableStateOf(
            EditorDraft(
                flow = record?.flowCode.orEmpty(),
                color = record?.colorCode.orEmpty(),
                cramp = record?.crampCode.orEmpty(),
                mood = record?.moodCode,
                note = record?.note.orEmpty()
            )
        )
    }
    // 记录被外部改掉（比如日历上取消了标记）时，草稿要跟着回到库里的值
    LaunchedEffect(record?.flowCode, record?.colorCode, record?.crampCode, record?.moodCode) {
        draft = EditorDraft(
            flow = record?.flowCode.orEmpty(),
            color = record?.colorCode.orEmpty(),
            cramp = record?.crampCode.orEmpty(),
            mood = record?.moodCode,
            note = record?.note.orEmpty()
        )
    }

    fun save(newSymptomIds: Set<Long> = symptomIds) {
        vm.saveDetail(
            date = date,
            flowCode = draft.flow,
            colorCode = draft.color,
            crampCode = draft.cramp,
            moodCode = draft.mood,
            note = draft.note.trim().ifBlank { null },
            symptomIds = newSymptomIds.toList()
        )
    }

    // 没被标记成经期日的日子：先提示点一下，不给编辑行（没有记录可编辑）
    if (record == null) {
        Text(
            "这一天还没有标记。在日历上点一下，或按上面的箭头翻到有记录的日子。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val symptomNames = symptoms.filter { it.id in symptomIds }.map { it.name }

    InlineEditRow(
        icon = EaseIcons.WaterDrop,
        label = "流量",
        value = draft.flow.takeIf { it.isNotEmpty() }?.let { periodFlowLabel(it) },
        expanded = expanded == "flow",
        onToggle = { expanded = if (expanded == "flow") null else "flow" }
    ) {
        FlowSelector(
            selectedCode = draft.flow,
            onSelect = { draft = draft.copy(flow = it); save() },
            accent = PeriodCoral
        )
    }

    InlineEditRow(
        icon = EaseIcons.Palette,
        label = "颜色",
        value = periodColorOf(draft.color.takeIf { it.isNotEmpty() })?.label,
        expanded = expanded == "color",
        onToggle = { expanded = if (expanded == "color") null else "color" }
    ) {
        ColorSelector(
            selectedCode = draft.color,
            onSelect = { draft = draft.copy(color = it); save() },
            accent = PeriodCoral
        )
    }

    InlineEditRow(
        icon = EaseIcons.Bolt,
        label = "痛经",
        value = periodCrampOf(draft.cramp.takeIf { it.isNotEmpty() })?.label,
        expanded = expanded == "cramp",
        onToggle = { expanded = if (expanded == "cramp") null else "cramp" }
    ) {
        CrampSelector(
            selectedCode = draft.cramp,
            onSelect = { draft = draft.copy(cramp = it); save() },
            accent = PeriodCoral
        )
    }

    InlineEditRow(
        icon = EaseIcons.Mood,
        label = "心情",
        value = periodMoodOf(draft.mood)?.label,
        expanded = expanded == "mood",
        onToggle = { expanded = if (expanded == "mood") null else "mood" }
    ) {
        MoodRow(
            selectedCode = draft.mood,
            onSelect = { draft = draft.copy(mood = it); save() },
            accent = PeriodCoral
        )
    }

    InlineEditRow(
        icon = EaseIcons.WaterDrop,
        label = "症状",
        value = symptomNames.takeIf { it.isNotEmpty() }?.joinToString("、"),
        expanded = expanded == "symptom",
        onToggle = { expanded = if (expanded == "symptom") null else "symptom" }
    ) {
        SymptomChipRow(
            symptoms = symptoms,
            selectedIds = symptomIds,
            onToggle = { id ->
                // 症状是整体替换语义：把这个 id 加进去或去掉，再整份存回去
                val next = if (id in symptomIds) symptomIds - id else symptomIds + id
                save(next)
            },
            onManage = onManageSymptoms
        )
    }

    InlineEditRow(
        icon = EaseIcons.Mood,
        label = "备注",
        value = draft.note.takeIf { it.isNotBlank() },
        expanded = expanded == "note",
        onToggle = { expanded = if (expanded == "note") null else "note" }
    ) {
        Column {
            AppTextField(
                value = draft.note,
                onValueChange = { draft = draft.copy(note = it.take(120)) },
                placeholder = "写点什么（可选）",
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            SheetActions(
                confirmText = "保存备注",
                onConfirm = { save() },
                onDismiss = { expanded = null }
            )
        }
    }
}

/** 编辑行的草稿。**只在点「保存」或切换选项时落库**，不是每敲一个字都写一次 */
private data class EditorDraft(
    val flow: String,
    val color: String,
    val cramp: String,
    val mood: String?,
    val note: String
)

@Composable
private fun InlineEditRow(
    icon: EaseGlyph,
    label: String,
    value: String?,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = PeriodCoral, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                value ?: "点击记录",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (value != null) FontWeight.SemiBold else FontWeight.Normal,
                color = if (value != null) PeriodCoral
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                if (expanded) EaseIcons.ExpandLess else EaseIcons.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(top = 4.dp, bottom = 14.dp)) { content() }
        }
    }
}

/**
 * AI 点评卡。
 *
 * 视觉与首页那张 AI 反馈条同源：**同一颗 `AiSparkle` 渐变星**、同一套蓝紫淡底、
 * 同样的圆角与字号。刻意不引入任何拟人化形象。
 *
 * ⚠️ 文案**默认是本地拼出来的**（`PeriodComment.local`），开关打开时才换成模型写的。
 * 卡片本身不区分两者——用户不需要知道这句话是谁写的。
 */
@Composable
private fun PeriodAiCard(text: String) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AiSparkle()
            Spacer(Modifier.width(10.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * 预测结果卡。
 *
 * ⚠️ 数据不足时**只给提示、不给任何日期**。这是需求里明确要求的克制：
 * 凭一两次记录算出来的「下次经期」很容易被当真，而用户可能拿它去安排行程。
 *
 * 例外是用户在设置页**自己填过**周期天数（`fromManual`）：那是她自报的值，
 * 不是我们的推测，所以给一份并明确标注来源。
 */
@Composable
private fun PredictionCard(prediction: PeriodPrediction) {
    SoftCard {
        when (prediction) {
            is PeriodPrediction.InsufficientData -> {
                SectionTitle("周期预测")
                Spacer(Modifier.height(8.dp))
                Text(
                    "数据不足 · 再记录几次会更准确",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "已经记录了 ${prediction.recordedSpans} 次经期，" +
                        "再记 ${prediction.needMoreSpans} 次就能给出下次经期与排卵期的预测。" +
                        "在那之前这里不会显示任何推测的日期；" +
                        "如果你知道自己的大概周期，也可以在右上角「设置」里填一个。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            is PeriodPrediction.Ready -> {
                val next = prediction.cycles.firstOrNull()
                if (prediction.stale || next == null) {
                    SectionTitle("周期预测")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "很久没有记录了 · 预测已暂停",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "距离上次记录已经超过两个周期，继续往前推算只会给出没有意义的日期。" +
                            "记一次新的经期就会自动恢复",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    SectionTitle("下次经期预测")
                    Spacer(Modifier.height(10.dp))
                    PredictionLine("预计开始", DateUtils.display(next.periodStart))
                    PredictionLine("预计持续", "${prediction.stats.avgPeriodDays} 天")
                    Spacer(Modifier.height(6.dp))
                    PredictionLine("排卵日", "约 ${DateUtils.display(next.ovulation)}")
                    PredictionLine(
                        "易孕期",
                        "${DateUtils.display(next.fertileFrom)} – ${DateUtils.display(next.fertileTo)}"
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (prediction.fromManual) {
                            // 自报值必须写明来源与「什么时候会被替换掉」，
                            // 否则用户会以为这是记了几次之后算出来的
                            "按你在设置里填的 ${prediction.stats.avgCycleDays} 天周期推算。" +
                                "记满 3 个完整周期后会自动改用你自己的实际数据。仅供参考。"
                        } else {
                            "按平均周期 ${prediction.stats.avgCycleDays} 天推算，" +
                                "仅供参考；周期受作息与压力影响，请勿用于医学判断。"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PredictionLine(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * 自定义症状管理：加一个 / 删掉自己加过的。
 *
 * 预置的 8 个**删不掉**（SQL 层就带 `isPreset = 0`），所以这里只列非预置项，
 * 删掉之后历史记录里的引用由外键 CASCADE 一起清理，不会留下悬空关联。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SymptomManagerDialog(
    symptoms: List<PeriodSymptomEntity>,
    onAdd: (String) -> Unit,
    onDelete: (PeriodSymptomEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val custom = symptoms.filter { !it.isPreset }
    val swipe = remember { RecordSwipeState() }

    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义症状") },
        text = {
            Column {
                AppTextField(
                    value = draft,
                    onValueChange = { draft = it.take(6) },
                    placeholder = "新增一个症状",
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                if (custom.isEmpty()) {
                    Text(
                        "还没有自定义症状。上面输入框里写一个（最多 6 个字）就能加进来。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(Modifier.height(180.dp)) {
                        items(custom, key = { it.id }) { symptom ->
                            RecordSwipeRow(symptom.id.toString(), swipe, { onDelete(symptom) }) {
                                Text(symptom.name, style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).wrapContentHeight(Alignment.CenterVertically))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onAdd(draft)
                    draft = ""
                },
                enabled = draft.isNotBlank()
            ) { Text("添加") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        }
    )
}
