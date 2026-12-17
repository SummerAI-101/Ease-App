package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.components.EaseToolbarButton

import androidx.compose.ui.res.stringResource
import com.healthdiary.app.R
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import com.healthdiary.app.ui.components.AppTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.ui.components.WeightTimeField
import com.healthdiary.app.data.entity.ProfileEntity
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.SheetContentPadding
import com.healthdiary.app.ui.components.SaveButton
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.theme.AccentGap
import com.healthdiary.app.ui.theme.AccentWeight
import com.healthdiary.app.ui.theme.BluePrimary
import com.healthdiary.app.ui.theme.InputFieldShape
import com.healthdiary.app.ui.theme.PeriodCoral
import kotlinx.coroutines.flow.map
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlinx.coroutines.launch
import com.healthdiary.app.ui.components.HeightEditDialog
import com.healthdiary.app.ui.components.LocalCardTone
import com.healthdiary.app.ui.navigation.Routes

/** 体重记录涨跌的绿色（跌 = 绿色） */
private val LossGreen = Color(0xFF34A853)

/**
 * 日历里三种状态**各用各的色系**，不撞车：
 * - 「今天」= 暖橙 —— 它只和时间有关，和好坏无关
 * - 「选中」= 主题蓝浅底 —— 「我正在看这一天」
 * - 「涨跌」= 红 / 绿 —— 只有它才表达好坏
 *
 * 原来选中态用的是淡绿 `#DCF2DF`，和「跌了 = 绿」同一个色系，
 * 一屏里两个绿在说两件事，扫一眼分不清。
 */
private val TodayAccent = AccentGap

// 2026-10-02：原来这里有两个写死的强调色——
//   private val WeightAccent = AccentGap    （琥珀，本来是「热量缺口」的语义色）
//   private val HeightAccent = BluePrimary
// 都没了：身高的卡整张删掉（HeightAccent 一起走），体重卡的保存按钮改走本页 tone 的 accent。
// 留着常量只会让人以为「这一页有自己的强调色」，而现在是统一的 Green。

/** 星期表头简写：一 ~ 日 */
private val WeekdayShort = listOf("一", "二", "三", "四", "五", "六", "日")

/** BMI 评判标准档位（中国成人）：偏瘦 / 正常 / 超重 / 肥胖 */
internal data class BmiLevel(val name: String, val range: String, val color: Color, val matches: (Float) -> Boolean)

internal val BmiLevels = listOf(
    BmiLevel("偏瘦", "< 18.5", Color(0xFF4A90E2)) { it < 18.5f },
    BmiLevel("正常", "18.5 ~ 23.9", Color(0xFF34A853)) { it >= 18.5f && it < 24f },
    BmiLevel("超重", "24.0 ~ 27.9", Color(0xFFF0A546)) { it >= 24f && it < 28f },
    BmiLevel("肥胖", "≥ 28.0", Color(0xFFE53935)) { it >= 28f }
)

private data class MeasurementEditorRequest(
    val field: BodyMeasurement,
    val record: BodyRecordEntity?,
    val currentWeight: Float
)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun BodyDataScreen(container: AppContainer, navController: NavController) {
    val vm: BodyViewModel = viewModel { BodyViewModel(container.repository) }
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    val records by vm.records.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val metrics by vm.metrics.collectAsStateWithLifecycle()

    var date by remember { mutableStateOf(DateUtils.today()) }
    var weight by remember { mutableStateOf("") }
    var waist by remember { mutableStateOf("") }
    var chest by remember { mutableStateOf("") }
    var bodyFat by remember { mutableStateOf("") }
    var bodyFatAuto by remember { mutableStateOf(true) }

    // 日历网格：当前月份锚点 + 选中日期（可空，初始为今天；切月时重置）
    var calendarAnchor by remember { mutableStateOf(DateUtils.startOfMonth()) }
    var selectedDate by remember { mutableStateOf<String?>(DateUtils.today()) }

    // 点某一天弹出的详情弹窗：改体重 / 删记录都绑在这条记录上
    var sheetRecord by remember { mutableStateOf<BodyRecordEntity?>(null) }
    var sheetWeight by remember { mutableStateOf("") }
    var sheetSaving by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // 三张卡的入场**共用一条时间轴**，靠 tween 的 delayMillis 错开。
    // 状态提到 LazyColumn 外面：卡片滚出屏幕被回收、再滚回来时不会重播入场。
    val enter = remember { MutableTransitionState(false).apply { targetState = true } }

    var weightSaving by remember { mutableStateOf(false) }

    // 升序记录 + 每日体重 / 相对前一天涨跌（多个同日期记录取最新一条）
    // ⚠️ 必须 remember：这些都是纯计算。页面里一旦引入逐帧动画状态，裸语句就会变成
    // 每帧一次排序 + 建三张表；`DateUtils.*` 内部还要 Calendar.getInstance + parse，也不便宜。
    val recordsAsc = remember(records) { records.asReversed() }
    val (weightByDate, deltaByDate, recordByDate) = remember(recordsAsc) {
        val w = HashMap<String, Float>()
        val d = HashMap<String, Float>()
        val r = HashMap<String, BodyRecordEntity>()
        var last: Float? = null
        recordsAsc.forEach { rec ->
            val prev = last
            last = rec.weightKg
            w[rec.date] = rec.weightKg
            r[rec.date] = rec
            d[rec.date] = if (prev != null) rec.weightKg - prev else 0f
        }
        Triple(w, d, r)
    }
    val initialWeight = recordsAsc.firstOrNull()?.weightKg
    val today = DateUtils.today()

    // 经期日期集合：给日历格子叠一层浅红底。
    // 目的很具体——体重在经期前后会因水潴留涨一两公斤，把这些格子标出来，
    // 用户才分得清「是水肿」还是「真胖了」。
    // 本模块**不同步**，所以这里读的是纯本地表
    val periodDatesFlow = remember(container.repository) {
        container.repository.periodRecordDao.observeAll()
            .map { list -> list.map { it.date }.toSet() }
    }
    val periodDates by periodDatesFlow.collectAsStateWithLifecycle(initialValue = emptySet())

    // 当月日历几何
    val monthStart = remember(calendarAnchor) { DateUtils.startOfMonth(calendarAnchor) }
    val days = remember(monthStart) { DateUtils.daysInMonth(monthStart) }
    val firstDow = remember(monthStart) { DateUtils.dayOfWeek(monthStart) }   // 1=周一 .. 7=周日
    val leading = firstDow - 1
    val rows = (leading + days + 6) / 7

    fun switchMonth(next: Boolean) {
        calendarAnchor = if (next) DateUtils.startOfMonth(DateUtils.addDays(calendarAnchor, 32))
        else DateUtils.startOfMonth(DateUtils.addDays(calendarAnchor, -1))
        selectedDate = null
    }

    var shareBodyData by remember { mutableStateOf(false) }
    if (shareBodyData) {
        BodyDataShareSheet(recordsAsc, deltaByDate, metrics.heightCm, profile) { shareBodyData = false }
    }
    var bmiDetails by remember { mutableStateOf(false) }
    var heightEditing by remember { mutableStateOf(false) }
    var showBodyRecord by remember { mutableStateOf(false) }
    var time by remember(date, showBodyRecord) {
        mutableStateOf(DateUtils.currentTime().takeIf { date == DateUtils.today() })
    }
    var measurementEditor by remember { mutableStateOf<MeasurementEditorRequest?>(null) }
    val measurements = remember(recordsAsc) {
        BodyMeasurement.entries.associateWith { field -> recordsAsc.lastOrNull { field.value(it) != null } }
    }
    val estimatedFat = estimateBodyFat(metrics.weightKg, metrics.heightCm, profile)
    val bmi = if (metrics.heightCm > 0f && metrics.weightKg > 0f) {
        val heightMeters = metrics.heightCm / 100f
        metrics.weightKg / (heightMeters * heightMeters)
    } else null
    fun editMeasurement(field: BodyMeasurement) {
        measurementEditor = MeasurementEditorRequest(
            field, measurements[field] ?: recordByDate[today], metrics.weightKg
        )
    }
    val bodyRecordForm: @Composable () -> Unit = {
                    Column(SheetContentPadding) {
                        com.healthdiary.app.ui.components.DesignDateField(
                            date = date,
                            onDateChange = { date = it },
                            onTodayClick = { date = DateUtils.today() }
                        )
                        WeightTimeField(time, enabled = !weightSaving && !readOnly) { time = it }
                        Spacer(Modifier.height(6.dp))
                        BodyField(
                            value = weight,
                            onValueChange = { input ->
                                val filtered = input.filter { c -> c.isDigit() || c == '.' }
                                weight = filtered
                                if (bodyFatAuto) {
                                    bodyFat = estimateBodyFat(filtered.toFloatOrNull(), metrics.heightCm, profile)
                                }
                            },
                            label = "体重 (kg)",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BodyField(
                                value = waist,
                                onValueChange = { waist = it.filter { c -> c.isDigit() || c == '.' } },
                                label = "腰围 (cm)",
                                    modifier = Modifier.weight(1f)
                            )
                            BodyField(
                                value = bodyFat,
                                onValueChange = { input ->
                                    bodyFat = input.filter { c -> c.isDigit() || c == '.' }
                                    bodyFatAuto = false
                                },
                                label = "体脂率 (%)",
                                    modifier = Modifier.weight(1f)
                            )
                        }
                        // 2026-10-02：这行原来紧贴着上面的输入框，看起来像是输入框的一部分。
                        Spacer(Modifier.height(8.dp))
                        BodyField(value = chest, onValueChange = { chest = it.filter { c -> c.isDigit() || c == '.' } },
                            label = "胸围 (cm)", modifier = Modifier.fillMaxWidth())
                        // 它是**说明**，不是字段，所以要跟字段拉开一点
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "体脂率随体重自动估算 · 可手动修改",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        SaveButton(
                            label = "保存记录",
                            // 走本页 tone 的 accent（身体数据页 → Green）。
                            // 原来是写死的琥珀 AccentGap
                            accent = LocalCardTone.current.accentNow,
                            enabled = time != null && weight.toFloatOrNull()?.let { it.isFinite() && it > 0f } == true &&
                                (chest.isBlank() || chest.toFloatOrNull()?.let { it.isFinite() && it > 0f && it <= 300f } == true) && !readOnly,
                            saving = weightSaving,
                            onClick = {
                                val kg = weight.toFloatOrNull() ?: return@SaveButton
                                val recordedTime = time ?: return@SaveButton
                                weightSaving = true
                                scope.launch {
                                    try {
                                    vm.add(
                                        date = date,
                                        weightKg = kg,
                                        waistCm = waist.toFloatOrNull(),
                                        bodyFatPct = bodyFat.toFloatOrNull().takeUnless { bodyFatAuto },
                                        chestCm = chest.toFloatOrNull(),
                                        timeHhmm = recordedTime
                                    )
                                    weight = ""
                                    waist = ""
                                    chest = ""
                                    bodyFat = ""
                                    bodyFatAuto = true
                                    // 保存后若日历展示该月，刷新选中日详情
                                    selectedDate = date
                                    weightSaving = false
                                    showBodyRecord = false
                                    com.healthdiary.app.ui.components.EaseToast.showSuccess("身体数据已记录")
                                    } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                                    catch (_: Exception) { com.healthdiary.app.ui.components.EaseToast.showError("保存失败 请重试") }
                                    finally { weightSaving = false }
                                }
                            }
                        )
                    }
    }
    if (showBodyRecord) com.healthdiary.app.ui.components.AppBottomSheet(onDismiss = { showBodyRecord = false }, scrollable = true) {
        com.healthdiary.app.ui.components.SheetHeader("记录身体变化", { showBodyRecord = false })
        bodyRecordForm()
    }

    measurementEditor?.let { request ->
        MeasurementEditDialog(request, onDismiss = { measurementEditor = null }, onSave = { value, kg ->
            vm.saveMeasurements(mapOf(request.field to value), mapOf(request.field to request.record), kg)
        })
    }
    if (heightEditing) HeightEditDialog(metrics.heightCm, { heightEditing = false }, { cm ->
        scope.launch {
            try {
                vm.addHeight(DateUtils.today(), cm)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                EaseToast.showError("身高保存失败 请重试")
            }
        }
    })
    if (bmiDetails) com.healthdiary.app.ui.components.AppBottomSheet({ bmiDetails = false }, scrollable = true) {
        com.healthdiary.app.ui.components.SheetHeader("BMI 详情", { bmiDetails = false })
        Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 18.dp)) {
            BmiCard(bmi = bmi, weightKg = metrics.weightKg, heightCm = metrics.heightCm)
        }
    }

    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = stringResource(R.string.tool_body),
        onBack = { navController.popBackStack() },
        listState = listState,
        actions = {
            EaseToolbarButton(EaseIcons.Insights, "健康趋势",
                { navController.navigate(Routes.HEALTH_TRENDS) { launchSingleTop = true } })
            EaseToolbarButton(EaseIcons.Share, "分享身体数据", { shareBodyData = true })
        }
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 24.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("当前体重", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (metrics.weightKg > 0f) Format.weight(metrics.weightKg) + " kg" else "尚未记录", style = MaterialTheme.typography.displaySmall)
                    }
                    com.healthdiary.app.ui.components.EaseSecondaryButton("记录一次", { showBodyRecord = true }, enabled = !readOnly)
                }
            }

            item {
                com.healthdiary.app.ui.components.DesignSection("身体指标")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BmiOverview(bmi, adult = (profile?.age ?: 18) >= 18) { bmiDetails = true }
                    EaseCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 5.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            BodyMetricValue("身高", metrics.heightCm.takeIf { it > 0 }?.let { Format.num(it, 1) } ?: "—",
                                "cm", Modifier.weight(1f), "修改身高", enabled = !readOnly) { heightEditing = true }
                            val storedFat = BodyMeasurement.FAT.value(measurements[BodyMeasurement.FAT])
                            BodyMetricValue(if (storedFat == null) "体脂率 · 估算" else "体脂率",
                                storedFat?.let { Format.num(it, 1) } ?: estimatedFat.ifBlank { "—" },
                                "%", Modifier.weight(1f), "编辑体脂率", enabled = !readOnly) { editMeasurement(BodyMeasurement.FAT) }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            listOf(BodyMeasurement.CHEST, BodyMeasurement.WAIST).forEach { measure ->
                                BodyMetricValue(measure.label,
                                    measure.value(measurements[measure])?.let { Format.num(it, 1) } ?: "—",
                                    "cm", Modifier.weight(1f), "编辑${measure.label}", enabled = !readOnly) {
                                    editMeasurement(measure)
                                }
                            }
                        }
                    }
                }
            }

            // 体重日历卡片
            item {
                Column(Modifier.fillMaxWidth()) {
                    com.healthdiary.app.ui.components.DesignSection("按日期回看")
                    // 统一可滑动月历外壳（无箭头极简月份头 + 左右滑动切月 + 「今天」快回）
                    com.healthdiary.app.ui.components.MonthCalendarFrame(
                        monthAnchor = calendarAnchor,
                        onMonthChange = { calendarAnchor = it; selectedDate = null },
                        onJumpToday = { selectedDate = today }
                    ) { activeMonth ->
                        val activeDays = DateUtils.daysInMonth(activeMonth)
                        val activeLeading = DateUtils.dayOfWeek(activeMonth) - 1
                        val activeRows = (activeLeading + activeDays + 6) / 7
                        // 7 列日历网格：有记录的日期显示体重 + 相对前一天涨跌
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(activeRows) { r ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    repeat(7) { c ->
                                        val cellDay = r * 7 + c - activeLeading + 1
                                        val inMonth = cellDay in 1..activeDays
                                        val cellDate = if (inMonth) DateUtils.addDays(activeMonth, cellDay - 1) else null
                                        BodyCalendarCell(
                                            modifier = Modifier.weight(1f),
                                            day = if (inMonth) cellDay else null,
                                            weight = cellDate?.let { weightByDate[it] },
                                            delta = cellDate?.let { deltaByDate[it] },
                                            selected = cellDate != null && cellDate == selectedDate,
                                            isToday = cellDate == today,
                                            inPeriod = cellDate != null && cellDate in periodDates,
                                            onClick = {
                                                if (cellDate != null) {
                                                    selectedDate = cellDate
                                                    val rec = recordByDate[cellDate]
                                                    if (rec == null) {
                                                        // 空白日期：直接切到「记录体重」方便填当天
                                                        date = cellDate
                                                        scope.launch { listState.animateScrollToItem(0) }
                                                    } else {
                                                        sheetRecord = rec
                                                        sheetWeight = Format.weight(rec.weightKg)
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))

                    // 三栏汇总：目标 / 累计体重变化 / 最近变化
                    // ⚠️ 口径是**最新一条记录**，不再跟着点哪一天跑——选中日的明细已经
                    // 移到底部弹窗里，这排数字要回答的是「我现在什么情况」，
                    // 跟着日历选择乱跳反而读不出信息。
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant, thickness = 1.dp)
                    Spacer(Modifier.height(14.dp))
                    val latest = recordsAsc.lastOrNull()
                    val targetKg = profile?.targetWeightKg ?: 0f
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DayStat(
                            "目标体重",
                            if (targetKg > 0f) Format.weight(targetKg) else "--",
                            "kg",
                            Modifier.weight(1f)
                        )
                        val cum = if (latest != null && initialWeight != null) latest.weightKg - initialWeight else null
                        DayStat(
                            "累计体重变化",
                            if (cum != null) signedChange(cum) else "--",
                            "kg",
                            Modifier.weight(1f),
                            valueColor = if (cum == null) MaterialTheme.colorScheme.onSurface else changeColor(cum)
                        )
                        val latestDelta = latest?.let { deltaByDate[it.date] }
                        DayStat(
                            "最近变化",
                            if (latestDelta != null) signedChange(latestDelta) else "--",
                            "kg",
                            Modifier.weight(1f),
                            valueColor = if (latestDelta == null) MaterialTheme.colorScheme.onSurface else changeColor(latestDelta)
                        )
                    }
                }
            }

        }
    }

    // 某一天的详情：改体重 / 删记录都在这里，操作和目标绑在同一条记录上
    sheetRecord?.let { record ->
        BodyDaySheet(
            record = record,
            weightText = sheetWeight,
            onWeightChange = { sheetWeight = it.filter { c -> c.isDigit() || c == '.' } },
            saving = sheetSaving,
            onSave = {
                val kg = sheetWeight.toFloatOrNull() ?: return@BodyDaySheet
                sheetSaving = true
                scope.launch {
                    vm.add(date = record.date, weightKg = kg, waistCm = record.waistCm, bodyFatPct = record.bodyFatPct,
                        chestCm = record.chestCm, timeHhmm = record.timeHhmm)
                    selectedDate = record.date
                    sheetSaving = false
                    sheetRecord = null
                }
            },
            onDelete = {
                vm.delete(record)
                selectedDate = null
                sheetRecord = null
            },
            onDismiss = { sheetRecord = null }
        )
    }
}

/**
 * 某一天体重的底部弹窗。
 *
 * 「改」用**新写一条记录**实现，而不是就地更新：本项目 `body_record` 本来就是
 * 「一天可以有多条」的追加式记录，同日取值取最新的那条（见 `weightByDate` 的构建），
 * 所以补一条即等于修正当天数值，也不破坏历史。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BodyDaySheet(
    record: BodyRecordEntity,
    weightText: String,
    onWeightChange: (String) -> Unit,
    saving: Boolean,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        Column(SheetContentPadding) {
            Text(
                DateUtils.display(record.date, record.timeHhmm) + " " + DateUtils.weekdayShort(record.date),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "腰围 ${record.waistCm?.let { Format.num(it, 1) } ?: "--"} cm · " +
                    "胸围 ${record.chestCm?.let { Format.num(it, 1) } ?: "--"} cm · " +
                    "体脂率 ${record.bodyFatPct?.let { Format.num(it, 1) } ?: "--"} %",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            BodyField(
                value = weightText,
                onValueChange = onWeightChange,
                label = "体重 (kg)",
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            SaveButton(
                label = "保存修改",
                accent = MaterialTheme.colorScheme.primary,
                enabled = weightText.toFloatOrNull() != null && !saving,
                saving = saving,
                onClick = onSave
            )
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = onDelete,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Icon(
                    EaseIcons.DeleteOutline,
                    null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("删除这天的记录", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/** 有符号的体重变化文案：跌（负数）显示 -x.x，持平 0.0 */
private fun signedChange(change: Float): String = when {
    change > 0.05f -> "+${Format.weight(change)}"
    change < -0.05f -> "-${Format.weight(-change)}"
    else -> "0.0"
}

/**
 * 日历格子里的涨跌文案，**带方向箭头**。
 *
 * 只靠红绿区分是不够的：色弱的人分不出，快速扫一眼时也来不及分辨颜色。
 * ↑/↓ 是一层不依赖颜色的冗余信息，方向本身就是语义。
 */
private fun deltaText(change: Float): String = when {
    change > 0.05f -> "↑${Format.weight(change)}"
    change < -0.05f -> "↓${Format.weight(-change)}"
    else -> "0.0"
}

/** 涨红 / 跌绿 / 持平灰 */
@Composable
private fun changeColor(change: Float): Color = when {
    change > 0.05f -> MaterialTheme.colorScheme.error
    change < -0.05f -> LossGreen
    else -> MaterialTheme.colorScheme.onSurface
}

/**
 * 详情面板的并排指标。
 *
 * 层级刻意拉开：数字用 `headlineSmall` + Bold（比日历格子里的 `titleSmall` 大一截），
 * 单位与标签压到 `labelSmall` 且带透明度——这三个数是这一屏的结论，
 * 排版上就该比日历本身更重，而不是三行一样粗细的字。
 */
@Composable
private fun DayStat(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = valueColor,
                maxLines = 1
            )
            Spacer(Modifier.width(2.dp))
            Text(
                unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
        )
    }
}

/**
 * 日历格子。
 *
 * 状态各用各的表达方式，互不干扰：
 * - **有记录** → 实心浅灰圆角卡 + 大号体重 + 带箭头的涨跌
 * - **无记录** → **不画底块**，只有一个浅浅的日号和一个「—」
 * - **今天** → 日号用暖橙加粗；**选中** → 主题蓝浅底
 * - **经期** → 珊瑚粉淡底（见 [inPeriod]）
 *
 * 「无记录不画底块」是这次的关键：原来每格都垫一块浅灰，整月看过去是一张均匀的网，
 * 「哪几天有记录」要一格一格读数字才知道。现在有记录的那几天是**整月唯一的实心块**，
 * 扫一眼就能数出来。
 *
 * @param inPeriod 这天在经期里。叠一层珊瑚粉淡底，**排在 `selected` 之后、`hasRecord` 之前**：
 *   选中态是「当前操作对象」不该被盖；而经期底色比中性的 surfaceVariant 信息量更大，
 *   两者同时存在时让经期赢——用户要的就是「这几天体重涨了是不是水肿」这一个判断。
 */
@Composable
internal fun BodyCalendarCell(
    modifier: Modifier = Modifier,
    day: Int?,
    weight: Float?,
    delta: Float?,
    selected: Boolean,
    isToday: Boolean,
    inPeriod: Boolean,
    onClick: (() -> Unit)? = null
) {
    if (day == null) {
        Box(modifier.height(76.dp))
        return
    }
    val hasRecord = weight != null
    val bg = when {
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        inPeriod -> PeriodCoral.copy(alpha = 0.18f)
        hasRecord -> MaterialTheme.colorScheme.surfaceVariant
        else -> Color.Transparent
    }
    Box(
        modifier
            .height(76.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
    ) {
        Text(
            "$day",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isToday || selected) FontWeight.SemiBold else FontWeight.Normal,
            color = when {
                isToday -> TodayAccent
                selected -> MaterialTheme.colorScheme.primary
                hasRecord -> MaterialTheme.colorScheme.onSurfaceVariant
                // 无记录的日期连数字都压淡一档，进一步把它推到背景里
                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            },
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 6.dp, top = 3.dp)
        )
        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .padding(top = 12.dp, start = 2.dp, end = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (weight != null) {
                val weightLabel = Format.weight(weight)
                val d = delta ?: 0f
                val deltaLabel = deltaText(d)
                val measurer = rememberTextMeasurer()
                // 按格子真实可用宽度自适应字号 + 关闭自动换行，确保 3 位数体重（如 118.5）在任意字体与列宽下都完整显示
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val availPx = (constraints.maxWidth - 2).coerceAtLeast(1).toFloat()
                    val weightBase = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        fontFeatureSettings = "tnum"
                    )
                    val measuredW = remember(weightLabel, weightBase) {
                        measurer.measure(AnnotatedString(weightLabel), weightBase)
                    }
                    val scaleW = (availPx / measuredW.size.width.coerceAtLeast(1)).coerceIn(0.68f, 1f)
                    Text(
                        weightLabel,
                        modifier = Modifier.fillMaxWidth(),
                        style = weightBase.copy(fontSize = 13.sp * scaleW),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val availPx = (constraints.maxWidth - 2).coerceAtLeast(1).toFloat()
                    val deltaBase = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        letterSpacing = 0.sp,
                        fontFeatureSettings = "tnum"
                    )
                    val measuredD = remember(deltaLabel, deltaBase) {
                        measurer.measure(AnnotatedString(deltaLabel), deltaBase)
                    }
                    val scaleD = (availPx / measuredD.size.width.coerceAtLeast(1)).coerceIn(0.72f, 1f)
                    Text(
                        deltaLabel,
                        modifier = Modifier.fillMaxWidth(),
                        style = deltaBase.copy(fontSize = 10.5.sp * scaleD),
                        color = when {
                            d > 0.05f -> MaterialTheme.colorScheme.error
                            d < -0.05f -> LossGreen
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
            } else {
                Text(
                    "—",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@Composable
private fun BodyMetricValue(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier,
    action: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(9.dp))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = action, onClick = onClick)
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = muted)
            if (enabled) Icon(EaseIcons.KeyboardArrowRight, null, Modifier.size(16.dp), tint = muted)
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            if (value != "—") Text(unit, style = MaterialTheme.typography.labelSmall, color = muted,
                modifier = Modifier.padding(bottom = 2.dp))
        }
    }
}

private val BmiTicks = listOf(14f, 18.5f, 24f, 28f, 40f)

@Composable
private fun BmiOverview(bmi: Float?, adult: Boolean, onDetails: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val level = bmi?.takeIf { adult }?.let { value -> BmiLevels.firstOrNull { it.matches(value) } }
    EaseCard(onClick = onDetails, contentPadding = PaddingValues(horizontal = 15.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("BMI", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("详情", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Icon(EaseIcons.KeyboardArrowRight, null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
        }
        Row(Modifier.padding(top = 3.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(bmi?.let { Format.num(it, 1) } ?: "—", style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold)
            Text(level?.name ?: if (bmi == null) "记录身高和体重后显示" else "kg/m²",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        if (adult) {
            fun fraction(value: Float) = ((value - BmiTicks.first()) / (BmiTicks.last() - BmiTicks.first())).coerceIn(0f, 1f)
            Canvas(Modifier.fillMaxWidth().height(18.dp).padding(horizontal = 12.dp)) {
                val gap = 3.dp.toPx()
                val bar = 6.dp.toPx()
                BmiLevels.forEachIndexed { index, band ->
                    val left = fraction(BmiTicks[index]) * size.width
                    val right = fraction(BmiTicks[index + 1]) * size.width
                    drawRoundRect(band.color, Offset(left + gap / 2, center.y - bar / 2),
                        Size((right - left - gap).coerceAtLeast(0f), bar), CornerRadius(bar / 2))
                }
                if (bmi != null && level != null) {
                    val mark = Offset(fraction(bmi) * size.width, center.y)
                    drawCircle(colors.surface, 7.dp.toPx(), mark)
                    drawCircle(level.color, 5.5.dp.toPx(), mark, style = Stroke(width = 2.dp.toPx()))
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().height(16.dp)) {
                val labelWidth = 29.dp
                BmiTicks.forEach { tick ->
                    Box(Modifier.offset(x = (maxWidth - labelWidth) * fraction(tick)).width(labelWidth),
                        contentAlignment = Alignment.Center) {
                        Text(tick.toString().removeSuffix(".0"), style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun MeasurementEditDialog(
    request: MeasurementEditorRequest,
    onDismiss: () -> Unit,
    onSave: suspend (Float, Float) -> Unit
) {
    val scope = rememberCoroutineScope()
    val field = request.field
    val initial = field.value(request.record)
    var input by remember(request) { mutableStateOf(initial?.toString()?.removeSuffix(".0").orEmpty()) }
    var weightInput by remember(request) { mutableStateOf("") }
    var saving by remember(request) { mutableStateOf(false) }
    var error by remember(request) { mutableStateOf<String?>(null) }
    val value = input.toFloatOrNull()?.takeIf { it != initial && field.isValid(it) }
    val needsWeight = request.record == null && request.currentWeight <= 0f
    val weight = if (needsWeight) weightInput.toFloatOrNull() else request.currentWeight
    EaseAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("编辑${field.label} (${field.unit})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = input,
                    onValueChange = { text ->
                        if (!saving) {
                            input = text.filter { it.isDigit() || it == '.' }.take(8)
                            error = null
                        }
                    },
                    placeholder = "",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                request.record?.let {
                    Text("记录日期 ${DateUtils.display(it.date)}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (needsWeight) {
                    Text("体重 (kg)", style = MaterialTheme.typography.labelMedium)
                    AppTextField(weightInput, { text ->
                        if (!saving) weightInput = text.filter { it.isDigit() || it == '.' }.take(8)
                    }, placeholder = "", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val kg = weight ?: return@TextButton
                val measurement = value ?: return@TextButton
                saving = true
                scope.launch {
                    try {
                        onSave(measurement, kg)
                        onDismiss()
                        EaseToast.showSuccess("已保存")
                    } catch (cancel: kotlinx.coroutines.CancellationException) {
                        throw cancel
                    } catch (failure: Exception) {
                        error = failure.message?.takeIf { it == "原记录已变化，请重新打开后再编辑" } ?: "保存失败，请重试"
                    } finally {
                        saving = false
                    }
                }
            }, enabled = !saving && value != null && (!needsWeight || weight?.let { it.isFinite() && it > 0f } == true)) {
                Text("保存")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("取消") } }
    )
}

@Composable
private fun BmiCard(
    bmi: Float?,
    weightKg: Float,
    heightCm: Float
) {
    // 档位色做成动画：记录新体重让 BMI 变化时，颜色是平滑过渡而不是硬切
    val levelColor by animateColorAsState(
        targetValue = bmi?.let { v -> (BmiLevels.firstOrNull { it.matches(v) } ?: BmiLevels[1]).color }
            ?: MaterialTheme.colorScheme.outline,
        animationSpec = tween(400),
        label = "bmiColor"
    )
    SoftCard {
        if (bmi == null) {
            Text(
                "记录身高和体重后自动计算 BMI",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val active = BmiLevels.firstOrNull { it.matches(bmi) } ?: BmiLevels[1]
            // 换档（或首次出现）时把徽标从 0.82 弹回 1
            val badge = remember { Animatable(1f) }
            LaunchedEffect(active.name) {
                badge.snapTo(0.82f)
                badge.animateTo(
                    1f,
                    spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                // 数字从 0 滚到当前值；identity = Unit，所以只有首次进入会滚，
                // 之后记录新体重只做平滑跟随，不会重播。
                RollingNumber(
                    value = bmi.toDouble(),
                    identity = Unit,
                    formatter = { Format.num(it.toFloat(), 1) },
                    style = MaterialTheme.typography.displaySmall,
                    color = levelColor
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "kg/m²",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Spacer(Modifier.weight(1f))
                // 当前档位标签：首次出现与每次换档都轻轻弹一下，而不是静态色块。
                // 用显式 Animatable 而不是 AnimatedContent——只有「弹一下」这一个诉求，
                // 不值得为它引入一整套进出场转场。
                Text(
                    active.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = levelColor,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = badge.value
                            scaleY = badge.value
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .background(levelColor.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "计算依据 · 体重 ${Format.num(weightKg, 1)} kg · 身高 ${Format.num(heightCm, 1)} cm",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (bmi != null) {
            // 上面 else 分支里那个 active 只活在那个作用域内，这里要重新取一次
            val active = BmiLevels.firstOrNull { it.matches(bmi) } ?: BmiLevels[1]
            Spacer(Modifier.height(16.dp))
            Text(
                "评判标准（中国成人）",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            BmiLevels.forEach { level ->
                val isActive = level === active
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(level.color))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        level.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isActive) level.color else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        level.range,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isActive) {
                        Spacer(Modifier.weight(1f))
                        Text("当前", style = MaterialTheme.typography.labelSmall, color = level.color)
                    }
                }
            }
        }
    }

}

/** 按 Deurenberg 公式估算体脂率（使用最新身高记录，返回格式化字符串，无法估算时返回空串） */
private fun estimateBodyFat(weightKg: Float?, heightCm: Float, profile: ProfileEntity?): String {
    val w = weightKg ?: return ""
    val p = profile ?: return ""
    if (heightCm <= 0f || p.age <= 0) return ""
    val h = heightCm / 100f
    val bmi = w / (h * h)
    return Format.num(Calculations.bodyFatPercentage(bmi, p.age, p.gender), 1)
}

/** 输入框的圆角。手绘描边和裁剪都要用，抽出来免得两处写不一样 */

/**
 * 身体数据页的输入框。
 *
 * 三条规矩，全页所有输入框**一视同仁**（原来体重/腰围/体脂率走琥珀色、身高走蓝色，
 * 同一屏里两种强调色只会显得没规矩）：
 * 1. 聚焦态一律**主题蓝**；
 * 2. 边框 idle 1dp 浅灰、focus 1.5dp 主题蓝，**只做颜色与粗细的过渡**（150ms）；
 * 3. **不要发光**——上一版给聚焦态叠了 `Modifier.shadow(6.dp, ambientColor = accent,
 *    spotColor = accent)`，那是一圈带色的晕影，又粗又亮，是「刺眼」的根源。
 *
 * 边框用 `drawBehind` 手绘而不是 `Modifier.border`：宽度在 1dp↔1.5dp 之间变，
 * 走 `border` 会参与布局测量，聚焦瞬间把里面的文字挤动半像素；
 * 画上去就完全不参与布局。
 */
@Composable
private fun BodyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val primary = MaterialTheme.colorScheme.primary
    val idleBorder = MaterialTheme.colorScheme.outlineVariant

    val borderColor by animateColorAsState(
        targetValue = if (focused) primary.copy(alpha = .65f) else idleBorder.copy(alpha = .45f),
        animationSpec = tween(150),
        label = "bodyFieldBorder"
    )
    val borderWidth by animateDpAsState(
        targetValue = 1.dp,
        animationSpec = tween(150),
        label = "bodyFieldBorderW"
    )
    val labelColor by animateColorAsState(
        targetValue = if (focused) primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(150),
        label = "bodyFieldLabel"
    )

    Column(
        modifier
            .clip(InputFieldShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .drawBehind {
                val w = borderWidth.toPx()
                // 内缩半个线宽：Stroke 是以路径为中心往外画一半的，不缩会被裁掉外侧
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(w / 2f, w / 2f),
                    size = Size(size.width - w, size.height - w),
                    cornerRadius = CornerRadius(16.dp.toPx()),
                    style = Stroke(width = w)
                )
            }
            // 固定最小高度 + 内容垂直居中：
            // 空态只有一行（占位符），会落在这个高度**正中**；
            // 有内容时是「小标签 + 数值」两行，正好把它填满。
            // 两种状态**同高**，所以敲下第一个字符时框不会跳一下。
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center
    ) {
        // 2026-10-02：改成**浮动标签**。
        // 原来标签恒定占一行、输入行无条件占第二行，空的时候看起来就是
        // 「文字吊在框顶、下面一大块空白」——实测框高 57dp，标签上方 17dp、下方 35dp，
        // 底下那 35dp 全是空输入行。现在空态标签当占位符、在框里居中。
        Text(label, style = MaterialTheme.typography.labelSmall, color = labelColor)
        Box {
            // 占位符和真实输入框叠在同一格：两者都是 bodyLarge 单行、高度一致
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                interactionSource = interaction,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}


