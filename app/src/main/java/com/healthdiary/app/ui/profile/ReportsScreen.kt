@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.components.EaseActivityDots
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.nutrition.RecordedNutrition
import com.healthdiary.app.data.nutrition.focus
import com.healthdiary.app.ui.assessment.ExerciseItem
import com.healthdiary.app.ui.assessment.PersonaCard
import com.healthdiary.app.ui.assessment.PersonaPortrait
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.CalorieBarChart
import com.healthdiary.app.ui.components.DailyMetricTable
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseSecondaryButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseToolbarButton
import com.healthdiary.app.ui.components.MessageDialog
import com.healthdiary.app.ui.components.MonthCalendar
import com.healthdiary.app.ui.components.MonthPickerSheet
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.WeightLineChart
import com.healthdiary.app.ui.diet.DietNavigation
import com.healthdiary.app.ui.diet.MealMacroRow
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.navigation.navigateToRecordPage
import com.healthdiary.app.ui.posters.ReportShareSheet
import com.healthdiary.app.ui.posters.artwork
import com.healthdiary.app.ui.posters.personaScene
import com.healthdiary.app.ui.posters.traitKind
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlinx.coroutines.launch

private val ReportMint = Color(0xFF2FA165)
private val ReportCoral = Color(0xFFE57A66)
private val ReportAmber = Color(0xFFEA933E)
private val ReportOcean = Color(0xFF4A85E8)
private val ReportViolet = Color(0xFF7B6CE6)

/**
 * 统一「健康报告」页：
 * - 分段式时段切换 + 可点选日历的快捷日期导航栏
 * - 柔和杂志风人格英雄卡（单行标签条，永不折行）
 * - 统一 2×2 指标总览卡（柔和色点 + 细分隔线，点击联动趋势图）
 * - 紧凑「小易解读」重点摘要卡（正文不拉长页面，保留最近一次解读 + 荧光/下划线重点高亮；点击弹出完整精读面板）
 * - 多维趋势图卡 + 饮食/运动/逐日/表格明细卡
 */
@Composable
fun ReportsScreen(container: AppContainer, navController: NavController) {
    val vm: ReportsViewModel = viewModel { ReportsViewModel(container.repository, container) }
    val range by vm.range.collectAsStateWithLifecycle()
    val anchor by vm.date.collectAsStateWithLifecycle()
    val loadError by vm.error.collectAsStateWithLifecycle()
    val loadedReport by vm.report.collectAsStateWithLifecycle()
    val generatedPersona by vm.persona.collectAsStateWithLifecycle()
    val generatedPersonaNote by vm.personaNote.collectAsStateWithLifecycle()
    val personaBusy by vm.personaBusy.collectAsStateWithLifecycle()
    val aiText by vm.aiText.collectAsStateWithLifecycle()
    val aiGeneratedAt by vm.aiGeneratedAt.collectAsStateWithLifecycle()
    val aiBusy by vm.aiBusy.collectAsStateWithLifecycle()
    val aiNote by vm.aiNote.collectAsStateWithLifecycle()
    val analysisHistory by vm.analysisHistory.collectAsStateWithLifecycle()

    val isDay = range == ReportsViewModel.Range.DAY
    val weekRolling by vm.weekRolling.collectAsStateWithLifecycle()
    val today = DateUtils.today()
    val (from, to) = remember(range, anchor, weekRolling) { reportDateRange(range, anchor, weekRolling) }
    val report = loadedReport?.takeIf { it.from == from && it.to == to }

    val groundedTrait = report?.persona?.traits?.firstOrNull { !it.private && it.kind != "stool" }
    val persona = generatedPersona ?: groundedTrait?.title
    val personaNote = if (generatedPersona != null) generatedPersonaNote else groundedTrait?.detail ?: generatedPersonaNote

    // 仅保留最近一次解读（本时段已有则用本时段，否则承接最近保存的一份）
    val latestSaved = analysisHistory.firstOrNull()
    val displayedAiText = aiText ?: latestSaved?.text
    val displayedAiTime = remember(aiText, aiGeneratedAt, latestSaved) {
        when {
            aiText != null && aiGeneratedAt != null && aiGeneratedAt!! > 0L -> formatShortTime(aiGeneratedAt!!)
            latestSaved != null -> "${latestSaved.periodLabel} · ${latestSaved.timeLabel}"
            else -> null
        }
    }

    val reportContext = androidx.compose.ui.platform.LocalContext.current
    val reportPrefs = remember(reportContext) {
        reportContext.getSharedPreferences("health_report_prefs", android.content.Context.MODE_PRIVATE)
    }
    // 记住上一次在健康报告中选中的核心维度（默认 0=日均摄入/热量达标，与 2×2 总览及下方 4 个 Tab 严格 1-2-3-4 一一对应）
    var chartTab by remember {
        mutableIntStateOf(reportPrefs.getInt("last_chart_tab_v2", 0).coerceIn(0, 3))
    }
    fun selectChartTab(tab: Int) {
        val next = tab.coerceIn(0, 3)
        chartTab = next
        reportPrefs.edit().putInt("last_chart_tab_v2", next).apply()
    }
    var detailTab by remember { mutableIntStateOf(0) }  // 0=饮食洞察, 1=运动明细, 2=逐日记录, 3=完整表格
    var personaSheetOpen by remember { mutableStateOf(false) }
    var datePickerOpen by remember { mutableStateOf(false) }
    var xiaoYiSheetOpen by remember { mutableStateOf(false) }
    var shareOpen by remember { mutableStateOf(false) }
    var shareFail by remember { mutableStateOf(false) }

    fun shareCurrent() { if (report?.hasAnyData == true) shareOpen = true }

    if (shareOpen) report?.let { current ->
        val title = when (range) {
            ReportsViewModel.Range.DAY -> "健康日报"
            ReportsViewModel.Range.WEEK -> if (weekRolling) "健康周报" else "自然周报"
            ReportsViewModel.Range.MONTH -> "健康月报"
            else -> "健康月报"
        }
        val shareAdvice = (aiText ?: current.summary.joinToString("\n"))
            .split('\n').map { it.trim() }
            .filter { it.isNotBlank() && !(it.startsWith("【") && it.endsWith("】")) }
            .take(5)
        ReportShareSheet(
            current.artwork(
                title = title,
                tag = persona,
                note = personaNote,
                advice = shareAdvice,
                isAi = aiText != null
            )
        ) { shareOpen = false }
    }

    val scrollState = rememberScrollState()
    com.healthdiary.app.ui.components.ScrollingGlassHeader(
        scrollState = scrollState,
        minimumHeight = 62.dp,
        heading = {
            SubTopBar(
                stringResource(R.string.tool_reports),
                onBack = { navController.popBackStack() },
                actions = {
                    EaseToolbarButton(
                        EaseIcons.Share, "分享海报", { shareCurrent() },
                        enabled = report?.hasAnyData == true
                    )
                }
            )
        }
    ) { topInset ->
        val current = report
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = topInset, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            EditorialPeriodControl(
                range = range,
                rollingWeek = weekRolling,
                from = from,
                to = to,
                isCurrent = to >= today,
                onSelect = { selected, rolling ->
                    if (selected == ReportsViewModel.Range.WEEK) vm.setWeekRolling(rolling)
                    vm.setRange(selected)
                },
                onPrevious = { vm.shiftAnchor(backward = true) },
                onNext = { vm.shiftAnchor(backward = false) },
                onToday = { vm.setDate(today) },
                onPickDate = { datePickerOpen = true }
            )

            if (current != null) {
                when {
                    loadError != null -> {
                        Text(loadError.orEmpty(), color = MaterialTheme.colorScheme.error)
                        EaseSecondaryButton("重新读取", vm::retry)
                    }
                    !current.hasAnyData -> {
                        Column(
                            Modifier.fillMaxWidth().padding(top = 72.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("本时段暂无记录", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "记录饮食、运动、体重或睡眠后，这里会自动为你汇总分析。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                        }
                    }
                    else -> {
                        // 杂志风人格卡片（单行标签条，永不折行）
                        EditorialPersonaCard(
                            tag = persona,
                            note = personaNote,
                            traits = current.persona.traits
                                .filter { !it.private && it.kind != "stool" }
                                .take(4)
                                .map { it.title },
                            busy = personaBusy,
                            onClick = { personaSheetOpen = true }
                        )

                        EditorialOverviewGrid(
                            report = current,
                            isDay = isDay,
                            activeChartTab = chartTab,
                            onPickTab = ::selectChartTab
                        )

                        // 多维趋势图卡
                        EditorialTrendCard(
                            report = current,
                            activeTab = chartTab,
                            onTabChange = ::selectChartTab
                        )

                        // 紧凑「小易解读」重点摘要卡（控制页面长度；正文高亮重点，点开精读全文）
                        XiaoYiDigestCard(
                            text = displayedAiText,
                            timeLabel = displayedAiTime,
                            busy = aiBusy,
                            note = aiNote,
                            fallbackLines = current.summary,
                            onOpenFull = { xiaoYiSheetOpen = true },
                            onRefresh = { vm.analyze() }
                        )

                        if (current.crossInsights.isNotEmpty()) {
                            CrossMetricInsightsCard(current.crossInsights)
                        }

                        // 分组明细探索卡
                        EditorialDetailsCard(
                            report = current,
                            isDay = isDay,
                            activeTab = detailTab,
                            onTabChange = { detailTab = it },
                            onOpenDay = { day ->
                                DietNavigation.pendingDate.value = day
                                navController.navigateToRecordPage(Routes.DIET)
                            }
                        )

                        Text(
                            "本报告仅作健康生活参考，不参与任何计算，请结合自身情况调整。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }

    // ---- 快速选日/选周/选月日历面板 ----
    if (datePickerOpen) {
        if (range == ReportsViewModel.Range.MONTH) {
            MonthPickerSheet(
                month = from,
                onMonthChange = { target ->
                    vm.setDate(target)
                    datePickerOpen = false
                },
                onDismiss = { datePickerOpen = false },
                latestMonth = DateUtils.startOfMonth(today)
            )
        } else {
            AppBottomSheet(onDismiss = { datePickerOpen = false }, scrollable = true) {
                SheetHeader("选择报告日期", { datePickerOpen = false })
                var pickerMonth by remember(anchor) {
                    mutableStateOf(LocalDate.parse(anchor).withDayOfMonth(1).toString())
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        when (range) {
                            ReportsViewModel.Range.DAY -> "点选任意一天查看当日报告"
                            ReportsViewModel.Range.WEEK -> if (weekRolling) "点选截止日期查看对应近 7 天报告" else "点选任意一天查看所在自然周报告"
                            else -> "点选截止日期查看对应近 30 天报告"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MonthCalendar(
                        monthAnchor = pickerMonth,
                        onMonthChange = { pickerMonth = it },
                        selectedDate = anchor,
                        onSelectDate = { picked ->
                            val capped = if (picked > today) today else picked
                            vm.setDate(capped)
                            datePickerOpen = false
                        },
                        hasRecord = { false },
                        accent = MaterialTheme.colorScheme.primary,
                        enter = remember { mutableFloatStateOf(1f) },
                        latestMonth = DateUtils.startOfMonth(today)
                    )
                }
            }
        }
    }

    // ---- 小易复盘全文面板 ----
    if (xiaoYiSheetOpen) {
        AppBottomSheet(onDismiss = { xiaoYiSheetOpen = false }, scrollable = true) {
            SheetHeader("小易复盘", { xiaoYiSheetOpen = false })
            XiaoYiFullReadingContent(
                text = displayedAiText,
                timeLabel = displayedAiTime,
                busy = aiBusy,
                note = aiNote,
                fallbackLines = report?.summary.orEmpty(),
                onRefresh = { vm.analyze() }
            )
        }
    }

    if (personaSheetOpen) {
        AppBottomSheet(onDismiss = { personaSheetOpen = false }, scrollable = true) {
            SheetHeader("人格标签图鉴", { personaSheetOpen = false })
            report?.let { r ->
                Column(Modifier.padding(horizontal = 20.dp)) {
                    PersonaCard(persona, personaNote, personaBusy, expanded = true, traits = r.persona.traits)
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
    }

    if (shareFail) {
        MessageDialog(title = "提示", message = "分享失败 · 请重试", onDismiss = { shareFail = false })
    }
}

private enum class ReportPeriod(val label: String, val range: String, val rollingWeek: Boolean = false) {
    LAST_WEEK("近7天", ReportsViewModel.Range.WEEK, rollingWeek = true),
    WEEK("自然周", ReportsViewModel.Range.WEEK),
    LAST_MONTH("近30天", ReportsViewModel.Range.THIRTY),
    MONTH("按月", ReportsViewModel.Range.MONTH),
    DAY("按日", ReportsViewModel.Range.DAY)
}

private fun formatReportPeriodLabel(range: String, from: String, to: String): String {
    val currentYear = DateUtils.today().take(4)
    return when (range) {
        ReportsViewModel.Range.MONTH -> DateUtils.monthLabel(from)
        ReportsViewModel.Range.DAY -> {
            val d = LocalDate.parse(from)
            if (from.take(4) == currentYear) "${d.monthValue}月${d.dayOfMonth}日"
            else "${d.year}年${d.monthValue}月${d.dayOfMonth}日"
        }
        else -> {
            val sameYear = from.take(4) == to.take(4)
            val isThisYear = sameYear && from.take(4) == currentYear
            val f = if (isThisYear) from.drop(5).replace('-', '.') else from.replace('-', '.')
            val t = if (sameYear) to.drop(5).replace('-', '.') else to.replace('-', '.')
            "$f – $t"
        }
    }
}

@Composable
private fun EditorialPeriodControl(
    range: String,
    rollingWeek: Boolean,
    from: String,
    to: String,
    isCurrent: Boolean,
    onSelect: (String, Boolean) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onPickDate: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val activePeriod = ReportPeriod.entries.first {
        it.range == range && (range != ReportsViewModel.Range.WEEK || it.rollingWeek == rollingWeek)
    }
    val dateLabel = remember(range, from, to) { formatReportPeriodLabel(range, from, to) }
    val latestPrev by rememberUpdatedState(onPrevious)
    val latestNext by rememberUpdatedState(onNext)
    val latestIsCurrent by rememberUpdatedState(isCurrent)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val swipeThresholdPx = with(LocalDensity.current) { 42.dp.toPx() }
    val dragOffsetX = remember { Animatable(0f) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 极简轻量分段轨道
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(colors.onSurface.copy(alpha = 0.045f))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            ReportPeriod.entries.forEach { period ->
                val active = period == activePeriod
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) colors.surface else Color.Transparent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab
                        ) { onSelect(period.range, period.rollingWeek) }
                        .semantics { selected = active }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        period.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) colors.onSurface else colors.onSurfaceVariant,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // 与全站月历统一的极简日期行：无 < > 箭头、无下拉图标、无多余卡片阴影；支持点击选日期 + 左右滑动切时段
        Row(
            Modifier
                .fillMaxWidth()
                .clipToBounds()
                .pointerInput(Unit) {
                    var totalDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDrag = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            totalDrag += dragAmount
                            val blockedForward = totalDrag < 0f && latestIsCurrent
                            val damped = if (blockedForward) totalDrag * 0.16f else (totalDrag * 0.42f).coerceIn(-88f, 88f)
                            scope.launch { dragOffsetX.snapTo(damped) }
                        },
                        onDragCancel = {
                            totalDrag = 0f
                            scope.launch { dragOffsetX.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 520f)) }
                        },
                        onDragEnd = {
                            val swipeNext = totalDrag <= -swipeThresholdPx && !latestIsCurrent
                            val swipePrev = totalDrag >= swipeThresholdPx
                            totalDrag = 0f
                            scope.launch { dragOffsetX.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 520f)) }
                            when {
                                swipeNext -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestNext()
                                }
                                swipePrev -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestPrev()
                                }
                            }
                        }
                    )
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedContent(
                targetState = from to dateLabel,
                transitionSpec = {
                    val dir = if (targetState.first >= initialState.first) 1 else -1
                    (slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { w -> dir * (w / 3) } + fadeIn(tween(180)))
                        .togetherWith(slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { w -> -dir * (w / 3) } + fadeOut(tween(140)))
                },
                label = "reportDateSlide",
                modifier = Modifier.graphicsLayer { translationX = dragOffsetX.value }
            ) { (_, label) ->
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(colors.onSurface.copy(alpha = 0.045f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onPickDate() }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            AnimatedVisibility(
                visible = !isCurrent,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140))
            ) {
                Text(
                    "今天",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onToday() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun EditorialPersonaCard(
    tag: String?,
    note: String?,
    traits: List<String>,
    busy: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surface,
        shadowElevation = 0.5.dp
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            colors.primary.copy(alpha = .07f),
                            colors.surface,
                            colors.surface
                        )
                    )
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (tag != null) {
                    Box(
                        Modifier.size(72.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PersonaPortrait(
                            personaScene(tag, note).traitKind,
                            "人格标签插画：$tag",
                            Modifier.size(68.dp)
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "本时段状态",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                        if (busy) EaseActivityDots(Modifier.size(12.dp))
                    }
                    Text(
                        tag ?: "生活切片",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    if (!note.isNullOrBlank()) {
                        Text(
                            note,
                            minLines = 2,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(EaseIcons.ChevronRight, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant.copy(alpha = .5f))
            }

            if (traits.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    traits.forEach { t ->
                        Text(
                            t,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .border(
                                    width = 0.75.dp,
                                    color = colors.outlineVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(50)
                                )
                                .padding(horizontal = 11.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialOverviewGrid(
    report: ReportData,
    isDay: Boolean,
    activeChartTab: Int,
    onPickTab: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dividerColor = colors.outlineVariant.copy(alpha = .28f)
    val weightStr = report.weightChange?.let {
        (if (it > 0.05f) "+" else if (it < -0.05f) "−" else "") + Format.weight(abs(it))
    } ?: "—"
    val weightTint = when {
        report.weightChange == null -> colors.onSurface
        report.weightChange < -0.05f -> ReportMint
        report.weightChange > 0.05f -> ReportCoral
        else -> colors.onSurface
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surface,
        shadowElevation = 0.5.dp
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                OverviewCell(
                    dotColor = ReportOcean,
                    title = if (isDay) "当日摄入" else "日均摄入",
                    value = Format.kcal(report.intakeAvg),
                    unit = "kcal",
                    sub = "达标 ${report.onTargetDays}/${report.days} 天",
                    selected = activeChartTab == 0,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onPickTab(0) }
                )
                VerticalDivider(Modifier.fillMaxHeight(), thickness = 0.75.dp, color = dividerColor)
                OverviewCell(
                    dotColor = ReportMint,
                    title = "体重变化",
                    value = weightStr,
                    unit = "kg",
                    sub = report.weightEnd?.let { "最新 ${Format.weight(it)} kg" } ?: "暂无称重",
                    valueColor = weightTint,
                    selected = activeChartTab == 1,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onPickTab(1) }
                )
            }
            HorizontalDivider(thickness = 0.75.dp, color = dividerColor)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                OverviewCell(
                    dotColor = ReportAmber,
                    title = "专项运动",
                    value = report.workoutCount.toString(),
                    unit = "次",
                    sub = "${Format.kcal(report.exerciseTotal)} kcal · ${report.exerciseDays}天",
                    selected = activeChartTab == 2,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onPickTab(2) }
                )
                VerticalDivider(Modifier.fillMaxHeight(), thickness = 0.75.dp, color = dividerColor)
                OverviewCell(
                    dotColor = ReportViolet,
                    title = "平均缺口",
                    value = Format.kcal(report.gapAvg),
                    unit = "kcal",
                    sub = "饮水 ${Format.num(report.waterTotal / 1000f, 1)} L",
                    valueColor = if (report.gapAvg >= 0f) colors.primary else ReportCoral,
                    selected = activeChartTab == 3,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onPickTab(3) }
                )
            }
        }
    }
}

@Composable
private fun OverviewCell(
    dotColor: Color,
    title: String,
    value: String,
    unit: String,
    sub: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .background(if (selected) dotColor.copy(alpha = .065f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(dotColor))
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = valueColor
            )
            Text(
                unit,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
        Text(
            sub,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EditorialTrendCard(
    report: ReportData,
    activeTab: Int,
    onTabChange: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    // 与上方 2×2 指标总览严格 1→2→3→4 一一对应：日均摄入→热量达标，体重变化→体重趋势，专项运动→摄入与运动，平均缺口→营养构成
    val tabs = listOf(
        "热量达标" to ReportOcean,
        "体重趋势" to ReportMint,
        "摄入与运动" to ReportAmber,
        "营养构成" to ReportViolet
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surface,
        shadowElevation = 0.5.dp
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceContainerLow)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                tabs.forEachIndexed { idx, (label, accentColor) ->
                    val active = activeTab == idx
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) colors.surface else Color.Transparent)
                            .clickable { onTabChange(idx) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) accentColor else colors.onSurfaceVariant,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "reportChartContent"
            ) { tab ->
                when (tab) {
                    0 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CalorieBarChart(
                            daily = report.rows.map { it.date to it.intake },
                            target = report.targetIntake,
                            barColor = ReportOcean,
                            interactive = true
                        )
                        Text(
                            if (report.targetIntake > 0f) "目标 ${Format.kcal(report.targetIntake)} kcal（达标 ${report.onTargetDays} 天 / 超标 ${report.overTargetDays} 天）"
                            else "完善身体档案后显示每日目标参考线",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    1 -> {
                        val pts = report.rows.mapNotNull { row -> row.weightKg?.let { row.date to it } }
                        if (pts.size >= 2) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                WeightLineChart(
                                    points = pts,
                                    lineColor = ReportMint,
                                    xTickCount = pts.size.coerceAtMost(7),
                                    interactive = true,
                                    unit = " kg"
                                )
                                ReportTreatDots(points = pts, treatDays = report.treatDays)
                                Row(Modifier.fillMaxWidth()) {
                                    ReportMiniStat("期初", Format.weight(pts.first().second), "kg", Modifier.weight(1f))
                                    ReportMiniStat("期末", Format.weight(pts.last().second), "kg", Modifier.weight(1f))
                                    val diff = pts.last().second - pts.first().second
                                    ReportMiniStat(
                                        "变化",
                                        (if (diff > 0.05f) "+" else if (diff < -0.05f) "−" else "") + Format.weight(abs(diff)),
                                        "kg",
                                        Modifier.weight(1f),
                                        valueColor = if (diff < -0.05f) ReportMint else if (diff > 0.05f) ReportCoral else colors.onSurface
                                    )
                                }
                            }
                        } else {
                            Text(
                                pts.singleOrNull()?.let { "本时段记录体重 ${Format.weight(it.second)} kg（记录两次以上显示趋势曲线）" }
                                    ?: "本时段暂无体重记录",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 18.dp)
                            )
                        }
                    }
                    2 -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        IntakeActivityChart(report.rows)
                    }
                    else -> {
                        if (report.hasFoodRecords) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                val nutrition = RecordedNutrition(report.intakeAvg, report.proteinAvg, report.carbAvg, report.fatAvg)
                                MealMacroRow(nutrition)
                                Text(
                                    nutrition.focus().periodAdvice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                "本时段暂无饮食记录",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 紧凑「小易解读」重点摘要卡：
 * - 放在报告页内仅展示 2~3 行最核心结论（带重点高亮/下划线），绝不拉长主页面；
 * - 保留最近一次解读，点击卡片弹出完整精读面板，右上角可直接「重新解读」。
 */
@Composable
private fun XiaoYiDigestCard(
    text: String?,
    timeLabel: String?,
    busy: Boolean,
    note: String?,
    fallbackLines: List<String>,
    onOpenFull: () -> Unit,
    onRefresh: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val digestLine = remember(text, fallbackLines) {
        val lines = if (!text.isNullOrBlank()) {
            text.split('\n').map { it.trim() }.filter { it.isNotBlank() && !(it.startsWith("【") && it.endsWith("】")) }
        } else fallbackLines.filter { it.isNotBlank() }
        lines.take(2).joinToString(" ")
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surface,
        shadowElevation = 0.5.dp
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(colors.primary.copy(alpha = .06f), colors.surface)
                    )
                )
                .clickable(onClick = onOpenFull)
                .padding(horizontal = 18.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.primary.copy(alpha = .12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(EaseIcons.AutoAwesome, null, Modifier.size(18.dp), tint = colors.primary)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("小易复盘", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        timeLabel?.let { "最近更新 · $it" } ?: "提炼本时段核心变化与下一步建议",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = onRefresh,
                    enabled = !busy,
                    shape = CircleShape,
                    color = colors.primary.copy(alpha = .10f)
                ) {
                    Row(
                        Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (busy) {
                            EaseActivityDots(Modifier.size(12.dp), color = colors.primary)
                        }
                        Text(
                            when {
                                busy -> "生成中…"
                                text != null -> "重新复盘"
                                else -> "生成复盘"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = colors.error)
            }

            if (digestLine.isNotBlank()) {
                HorizontalDivider(thickness = 0.6.dp, color = colors.outlineVariant.copy(alpha = 0.35f))
                androidx.compose.material3.Text(
                    text = buildHighlightedXiaoYiText(
                        raw = digestLine,
                        inkColor = colors.onSurface
                    ),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        lineHeight = 23.sp,
                        color = colors.onSurface.copy(alpha = 0.80f)
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "查看完整复盘",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary,
                    fontWeight = FontWeight.Medium
                )
                Icon(EaseIcons.ChevronRight, null, Modifier.size(16.dp), tint = colors.primary)
            }
        }
    }
}

@Composable
private fun XiaoYiFullReadingContent(
    text: String?,
    timeLabel: String?,
    busy: Boolean,
    note: String?,
    fallbackLines: List<String>,
    onRefresh: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val paragraphs = remember(text, fallbackLines) {
        if (!text.isNullOrBlank()) {
            text.split('\n').map { it.trim() }.filter { it.isNotBlank() }
        } else fallbackLines.filter { it.isNotBlank() }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                timeLabel?.let { "最近更新 · $it" } ?: "本时段基础小结",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant
            )
            Surface(
                onClick = onRefresh,
                enabled = !busy,
                shape = CircleShape,
                color = colors.primary.copy(alpha = .11f)
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (busy) {
                        EaseActivityDots(Modifier.size(12.dp), color = colors.primary)
                    }
                    Text(
                        if (busy) "生成中…" else if (text != null) "重新复盘" else "立即生成",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (note != null) {
            Text(note, style = MaterialTheme.typography.bodySmall, color = colors.error)
        }

        if (paragraphs.isNotEmpty()) {
            paragraphs.forEach { line ->
                val isHeading = line.startsWith("【") && line.endsWith("】")
                if (isHeading) {
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(colors.primary)
                        )
                        Text(
                            line.removePrefix("【").removeSuffix("】"),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    androidx.compose.material3.Text(
                        text = buildHighlightedXiaoYiText(
                            raw = line,
                            inkColor = colors.onSurface
                        ),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 25.sp,
                            color = colors.onSurface.copy(alpha = 0.80f)
                        )
                    )
                }
            }
        }
    }
}

/**
 * 极简克制的编辑级重点排印（零色块底色、零下划线、零杂色染色）：
 * 仅对关键量化数字与 `**显式重点**` 使用深墨色半粗体 + 等宽数字，保持阅读平静优雅。
 */
private fun buildHighlightedXiaoYiText(
    raw: String,
    inkColor: Color
): AnnotatedString {
    val cleanBuilder = StringBuilder()
    val explicitSpans = mutableListOf<IntRange>()
    var i = 0
    while (i < raw.length) {
        if (i + 1 < raw.length && raw[i] == '*' && raw[i + 1] == '*') {
            val end = raw.indexOf("**", i + 2)
            if (end > i + 2) {
                val startIdx = cleanBuilder.length
                cleanBuilder.append(raw.substring(i + 2, end))
                explicitSpans.add(startIdx until cleanBuilder.length)
                i = end + 2
                continue
            }
        }
        cleanBuilder.append(raw[i])
        i++
    }
    val text = cleanBuilder.toString()
    val metricRegex = Regex("[+−-]?\\d+(?:\\.\\d+)?(?:/\\d+)?\\s*(?:kcal|kg|天|次|分钟|小时|L|g|%|元)|¥\\d+(?:\\.\\d+)?")

    return buildAnnotatedString {
        append(text)
        metricRegex.findAll(text).forEach { m ->
            addStyle(
                SpanStyle(
                    color = inkColor,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                m.range.first,
                m.range.last + 1
            )
        }
        explicitSpans.forEach { range ->
            addStyle(
                SpanStyle(
                    color = inkColor,
                    fontWeight = FontWeight.SemiBold
                ),
                range.first,
                range.last + 1
            )
        }
    }
}

@Composable
private fun EditorialDetailsCard(
    report: ReportData,
    isDay: Boolean,
    activeTab: Int,
    onTabChange: (Int) -> Unit,
    onOpenDay: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tabs = listOf("饮食洞察", "运动明细", "逐日记录", "完整表格")
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surface,
        shadowElevation = 0.5.dp
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceContainerLow)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    val active = activeTab == idx
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) colors.surface else Color.Transparent)
                            .clickable { onTabChange(idx) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) colors.primary else colors.onSurfaceVariant,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            when (activeTab) {
                0 -> {
                    val total = report.mealShares.sumOf { it.count }
                    if (total == 0) {
                        Text("本时段还没有饮食记录", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    } else {
                        val max = report.mealShares.maxOf { it.count }.coerceAtLeast(1)
                        report.mealShares.forEach { share ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(share.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(38.dp))
                                Box(
                                    Modifier.weight(1f).height(9.dp).clip(CircleShape).background(colors.surfaceContainerLow)
                                ) {
                                    if (share.count > 0) {
                                        Box(
                                            Modifier.fillMaxWidth(share.count.toFloat() / max).height(9.dp)
                                                .clip(CircleShape).background(ReportOcean)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text("${share.count} 条", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.width(40.dp))
                            }
                        }
                    }
                    if (report.frequentOutsidePlan.isNotEmpty()) {
                        HorizontalDivider(Modifier.padding(vertical = 10.dp), color = colors.outlineVariant.copy(alpha = .35f))
                        Text("常吃食物", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        report.frequentOutsidePlan.forEach { f ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(f.name, style = MaterialTheme.typography.bodySmall)
                                Text("${f.count} 次", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
                1 -> {
                    if (report.exerciseItems.isEmpty()) {
                        Text("本时段还没有专项运动记录", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    } else {
                        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                            ReportMiniStat("合计消耗", Format.kcal(report.exerciseTotal), "kcal", Modifier.weight(1f))
                            ReportMiniStat("运动天数", "${report.exerciseDays}", "天", Modifier.weight(1f))
                            ReportMiniStat("累计时长", Format.kcal(report.exerciseTotalMinutes), "分钟", Modifier.weight(1f))
                        }
                        report.exerciseItems.take(8).forEach { item ->
                            UnifiedExerciseRow(item)
                        }
                    }
                }
                2 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        report.rows.asReversed().forEach { row ->
                            DesignRow(
                                EaseIcons.CalendarToday,
                                DateUtils.display(row.date),
                                "摄入 ${Format.kcal(row.intake)} kcal · 体重 ${row.weightKg?.let { Format.weight(it) + " kg" } ?: "未记录"}"
                            ) { onOpenDay(row.date) }
                        }
                    }
                }
                else -> {
                    SummaryBand(report, isDay)
                    DailyMetricTable(report.rows)
                }
            }
        }
    }
}

private fun formatShortTime(millis: Long): String {
    val zone = ZoneId.systemDefault()
    val dt = Instant.ofEpochMilli(millis).atZone(zone)
    val today = LocalDate.now(zone)
    val hm = DateTimeFormatter.ofPattern("HH:mm")
    return when (dt.toLocalDate()) {
        today -> "今天 ${dt.format(hm)}"
        today.minusDays(1) -> "昨天 ${dt.format(hm)}"
        else -> dt.format(DateTimeFormatter.ofPattern("M月d日 HH:mm"))
    }
}

@Composable
private fun ReportTreatDots(points: List<Pair<String, Float>>, treatDays: Set<String>) {
    val marked = points.count { (d, _) -> d in treatDays }
    if (marked == 0) return
    val dot = MaterialTheme.colorScheme.tertiary
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp)) {
        points.forEach { (date, _) ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (date in treatDays) Box(Modifier.size(6.dp).clip(CircleShape).background(dot))
            }
        }
    }
}

@Composable
private fun UnifiedExerciseRow(item: ExerciseItem) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(item.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val dur = when {
                item.steps > 0 -> "${item.steps} 步"
                item.minutes > 0f -> "${Format.kcal(item.minutes)} 分钟"
                else -> "—"
            }
            Text("${DateUtils.display(item.date)} · $dur", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("${Format.kcal(item.kcal)} kcal", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun ReportMiniStat(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = valueColor)
            Spacer(Modifier.width(2.dp))
            Text(unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SummaryBand(r: ReportData, isDay: Boolean) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            "喝水 ${Format.num(r.waterTotal / 1000f, 1)}L · 开销 ¥${Format.money(r.expenseTotal)}" +
                " · 收入 ¥${Format.money(r.incomeTotal)} · 结余 ${Format.signedMoney(r.netTotal)}",
            style = MaterialTheme.typography.labelSmall,
            color = if (r.netTotal < 0.0) ReportCoral else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(3.dp))
        Text(
            "蛋白/碳水/脂肪 日均 ${Format.grams(r.proteinAvg)}/${Format.grams(r.carbAvg)}/${Format.grams(r.fatAvg)} g",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun CrossMetricInsightsCard(insights: List<com.healthdiary.app.data.ai.CrossMetricInsight>) {
    com.healthdiary.app.ui.components.EaseCard {
        Text("跨维度发现", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        Text(
            "把饮食、血糖、睡眠、生理期、运动与开销连起来看（纯本机统计）",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        insights.forEachIndexed { idx, item ->
            val badgeColor = when (item.severity) {
                com.healthdiary.app.data.ai.CrossMetricInsight.Severity.POSITIVE -> Color(0xFF16A34A)
                com.healthdiary.app.data.ai.CrossMetricInsight.Severity.NOTICE -> Color(0xFFD97706)
                com.healthdiary.app.data.ai.CrossMetricInsight.Severity.INFO -> MaterialTheme.colorScheme.primary
            }
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(badgeColor.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(item.badge, fontSize = 11.sp, color = badgeColor, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (idx < insights.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                )
            }
        }
    }
}
