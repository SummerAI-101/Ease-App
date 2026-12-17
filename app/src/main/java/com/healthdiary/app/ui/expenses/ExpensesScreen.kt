@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.healthdiary.app.ui.expenses

import com.healthdiary.app.ui.components.EaseToolbarButton
import com.healthdiary.app.ui.components.RecordSwipeRow
import com.healthdiary.app.ui.components.RecordSwipeState

import androidx.compose.ui.res.stringResource
import com.healthdiary.app.R
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.DesignSegments
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.MonthPickerSheet
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.border
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.items
import com.healthdiary.app.ui.components.EaseLazyRow as LazyRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.navigationBarsPadding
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
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.ExpenseCurrency
import com.healthdiary.app.data.convertExpenseAmount
import androidx.compose.runtime.CompositionLocalProvider
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.dao.CategoryExpense
import com.healthdiary.app.data.dao.DailyExpense
import com.healthdiary.app.data.entity.CategoryColorChoices
import com.healthdiary.app.ui.components.fabColors
import com.healthdiary.app.ui.components.guardedWrite
import com.healthdiary.app.data.entity.CategoryIcons
import com.healthdiary.app.data.entity.ExpenseCategoryEntity
import com.healthdiary.app.data.entity.ExpenseEntryEntity
import com.healthdiary.app.data.entity.defaultExpenseCategories
import com.healthdiary.app.data.entity.expenseCategoryPreset
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import com.healthdiary.app.ui.components.EaseDialog as Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.lerp
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.components.DuplicateHintBar
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.theme.InputFieldShape
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.ui.components.RecordMetaText
import com.healthdiary.app.ui.components.RollingMoney
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.components.rememberIntroFloatState
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.util.SimilarRecords
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import com.healthdiary.app.ui.diet.PriceInput
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.DateUtils
import java.util.Locale
import kotlin.math.roundToInt
import com.healthdiary.app.util.Format
import kotlinx.coroutines.launch
import org.json.JSONObject
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.easeFieldColors
import com.healthdiary.app.ui.BottomContentPadding
import com.healthdiary.app.ui.components.EaseAlertDialog

/** 每日开销：合并「饮食价格」+「手动记账」，支持手动条目 添加/点击编辑/左滑删除 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(container: AppContainer, navController: NavController) {
    val vm: ExpensesViewModel = viewModel { ExpensesViewModel(container.repository, container.settingsStore.expenseCurrency, container.expenseExchangeRates.state) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        com.healthdiary.app.ui.navigation.RecordNavigation.expenseDate.collect { selected ->
            if (selected != null) {
                vm.setMonth(selected)
                com.healthdiary.app.ui.navigation.RecordNavigation.expenseDate.value = null
            }
        }
    }
    LaunchedEffect(container) { container.expenseExchangeRates.refresh() }
    val state by vm.state.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalExpenseCurrency provides state.currency,
        LocalExpenseExchangeRate provides state.exchangeRate.rate,
        LocalExpenseExchangeState provides state.exchangeRate) {
        ExpensesContent(container, navController, vm, state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpensesContent(container: AppContainer, navController: NavController,
    vm: ExpensesViewModel, state: ExpensesUiState) {
    val currency = state.currency
    val scope = rememberCoroutineScope()
    var showAutomatic by remember { mutableStateOf(false) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    // 导出小票：面板自己管范围/预览/导出，页面只负责开和收提示
    var showReceipt by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ExpenseEntryEntity?>(null) }
    var editingFood by remember { mutableStateOf<com.healthdiary.app.data.entity.FoodRecordEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ExpenseRowItem?>(null) }
    var detailsOnly by remember { mutableStateOf(false) }
    val recentSwipe = remember(state.monthStart) { RecordSwipeState() }
    val daySwipe = remember(state.monthStart) { RecordSwipeState() }
    fun edit(row: ExpenseRowItem, quick: Boolean) {
        detailsOnly = quick
        recentSwipe.revealedKey = null
        daySwipe.revealedKey = null
        editing = row.manual
        editingFood = row.foodRecord
    }
    val incomingPayment by com.healthdiary.app.ui.navigation.RecordNavigation.paymentEvent.collectAsStateWithLifecycle()
    LaunchedEffect(incomingPayment) {
        val uid = incomingPayment ?: return@LaunchedEffect
        val event = container.paymentLedger.event(uid)
        if (event?.kind == "payment") {
            val entry = event?.expenseUid?.let { container.repository.expenseDao.byUid(it) }
            if (entry != null) { vm.setMonth(entry.date); detailsOnly = false; editing = entry }
            else EaseToast.showError("这笔账已不存在 可在每日开销中查看其他记录")
        }
        com.healthdiary.app.ui.navigation.RecordNavigation.paymentEvent.value = null
    }

    var selectedDay by remember { mutableStateOf<String?>(null) }
    var focusedEntry by remember { mutableStateOf<ExpenseEntryEntity?>(null) }
    val focusRequest by com.healthdiary.app.ui.navigation.RecordNavigation.expenseRecord.collectAsStateWithLifecycle()
    LaunchedEffect(focusRequest) {
        val request=focusRequest ?: return@LaunchedEffect
        vm.setMonth(request.date)
        val entry=if(request.savedRecordUid.isNotBlank()) container.repository.expenseDao.byUid(request.savedRecordUid)
        else if(request.savedRecordId!=null) container.repository.expenseDao.byId(request.savedRecordId)
        else container.repository.expenseDao.byRange(request.date,request.date,0,null).filter {
            kotlin.math.abs(it.amount-request.amount)<.005 && it.note.orEmpty()==request.note.orEmpty() &&
                it.category.orEmpty()==request.category.orEmpty().takeUnless { category -> category=="其他" }.orEmpty()
        }.singleOrNull()
        focusedEntry=entry
        selectedDay=entry?.date ?: request.date
        if(entry==null) EaseToast.showError("未找到唯一对应的记账 请按当天明细查看")
        com.healthdiary.app.ui.navigation.RecordNavigation.expenseRecord.value=null
    }

    var calendarPickedDate by remember { mutableStateOf<String?>(null) }
    val recordCurrency by container.settingsStore.expenseRecordCurrency.collectAsStateWithLifecycle(initialValue = ExpenseCurrency.CNY)
    LaunchedEffect(state.monthStart) {
        if (calendarPickedDate?.startsWith(state.monthStart.take(7)) == false) calendarPickedDate = null
        if (selectedDay?.startsWith(state.monthStart.take(7)) == false) selectedDay = null
    }
    var categoriesOpen by remember { mutableStateOf(false) }
    var incomeTab by remember { mutableStateOf(0) }
    var budgetOpen by remember { mutableStateOf(false) }
    var budgetText by remember { mutableStateOf("") }
    val (fabBg, fabFg) = fabColors(container)
    // ⚠️ 三态：null = 还没读出来。拿 `""` 兜底的话，设过预算的用户冷启动会先看到
    // 「设预算」，下一帧才跳成真预算 —— 而且 `budget == null` 还要驱动进度条，
    // 一帧的 null 会让进度条从 0 重来一次
    val budgetJson by container.settingsStore.monthBudgetJson.collectAsStateWithLifecycle(initialValue = null)
    val monthKey = currency.budgetKey(state.monthStart.take(7))
    val budget = budgetJson?.let { budgetForMonth(it, monthKey, currency, state.exchangeRate.rate) }
    val categories by vm.categories.collectAsStateWithLifecycle()
    // 自定义分类的三个弹窗入口
    var catCreating by remember { mutableStateOf(false) }
    var catNewIncome by remember { mutableStateOf(false) }
    var catEditing by remember { mutableStateOf<ExpenseCategoryEntity?>(null) }
    var catDeleting by remember { mutableStateOf<ExpenseCategoryEntity?>(null) }
    // 自定义分类的颜色覆盖表：饼图/日历/明细行都按它取色，取不到再回落到静态色板
    val customColors = remember(categories, incomeTab) {
        categories.filter { it.isIncome == incomeTab }.associate { it.name to it.color }
    }
    val customIcons = remember(categories, incomeTab) {
        categories.filter { it.isIncome == incomeTab }.associate { it.name to it.icon }
    }

    // 「记一笔」FAB：向下滚收成圆按钮、向上滚或停下展开。
    // 方向要用 snapshotFlow 观察，不能塞进 derivedStateOf —— 那里面读写状态是错的用法。
    val listState = rememberLazyListState()
    var fabExpanded by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        var prevIndex = 0
        var prevOffset = 0
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (i, o) ->
                val down = if (i != prevIndex) i > prevIndex else o > prevOffset + 6
                fabExpanded = !(down && i > 0)
                prevIndex = i
                prevOffset = o
            }
    }

    if (state.conversionUnavailable) {
        ExpenseConversionUnavailable(
            title = stringResource(R.string.tool_expenses), currency = currency, state = state.exchangeRate,
            onBack = { navController.popBackStack() },
            onCurrencyChange = { selected -> scope.launch { container.settingsStore.setExpenseCurrency(selected) } },
            onRefresh = { scope.launch { container.expenseExchangeRates.refresh(force = true) } },
            onDetails = { navController.navigate(Routes.EXPENSE_DETAILS) },
            onAdd = guardedWrite(container) { detailsOnly = false; showAdd = true }
        )
    } else Box(Modifier.fillMaxSize()) {
        com.healthdiary.app.ui.components.SubPageGlassScroll(
            title = stringResource(R.string.tool_expenses),
            onBack = { navController.popBackStack() },
            listState = listState,
            actions = {
                EaseToolbarButton(EaseIcons.CalendarToday, "选择月份", { showMonthPicker = true })
                EaseToolbarButton(EaseIcons.ReceiptLong, "导出小票", { showReceipt = true })
                ExpenseCurrencyToggle(currency, { selected ->
                    scope.launch { container.settingsStore.setExpenseCurrency(selected) }
                }, onRefresh = { scope.launch { container.expenseExchangeRates.refresh(force = true) } })
                AutoPaymentEntry(container) { showAutomatic = true }
            }
        ) { topInset ->
            val s = state
            // ⚠️ pointerInput 的 key 必须是 Unit。以前用 state.monthStart 做 key，
            // 每次切月都会**销毁重建**手势检测器；拖拽途中若发生切月，协程被取消，
            // 拿到的是 onDragCancel 而不是 onDragEnd —— 那个 if 永远不执行，
            // 表现就是「横滑切月有时候没反应」。用 rememberUpdatedState 保证回调始终是最新的。
            val switchMonth by rememberUpdatedState<(Boolean) -> Unit>(vm::switchMonth)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        var dragX = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dragX = 0f },
                            onHorizontalDrag = { change, amount ->
                                change.consume()
                                dragX += amount
                            },
                            onDragEnd = {
                                if (dragX < -60) switchMonth(true)
                                else if (dragX > 60) switchMonth(false)
                            }
                        )
                    },
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = BottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 顶部：**本月支出 / 本月收入**（点击标题与小转换图标整块区域即可切换）+ 结余与对应摘要。
                item {
                    val isIncome = incomeTab == 1
                    val haptic = LocalHapticFeedback.current
                    val modeColor = if (isIncome) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                    val monthHeading = if (s.monthStart == DateUtils.startOfMonth(DateUtils.today())) {
                        if (isIncome) "本月收入" else "本月支出"
                    } else {
                        if (isIncome) "${DateUtils.monthLabel(s.monthStart)}收入"
                        else stringResource(R.string.expense_month_total, DateUtils.monthLabel(s.monthStart))
                    }
                    val heroAmount = if (isIncome) s.incomeTotal else s.total
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    incomeTab = if (isIncome) 0 else 1
                                }
                                .padding(end = 6.dp, top = 2.dp, bottom = 2.dp)
                                .semantics { contentDescription = "切换本月支出与本月收入" },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                monthHeading,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(modeColor.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                HorizontalSwapIcon(
                                    tint = modeColor,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        RollingMoney(
                            value = heroAmount,
                            // identity 含月份、币种与收支模式：切月或切收支时平滑滚动切换
                            identity = Triple(s.monthStart, currency, incomeTab),
                            signed = false,
                            symbol = currency.symbol,
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
                            // 颜色一律按**目标值**判定：拿动画值取色会让颜色在滚动途中突变
                            color = modeColor
                        )
                        ExpenseCashVisual(heroAmount.toString(), Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp), compact = true)
                        Text("本月结余 ${currency.symbol}" + Format.money(s.net), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 5.dp))
                        if (s.rowCount > 0) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (isIncome) {
                                    buildString {
                                        append("收入 ${currency.symbol}").append(Format.money(s.incomeTotal))
                                        append("（共 ").append(s.incomeCount).append(" 笔）")
                                        append(" · 支出 ${currency.symbol}").append(Format.money(s.total))
                                    }
                                } else {
                                    buildString {
                                        append("支出 ${currency.symbol}").append(Format.money(s.total))
                                        append("（饮食 ${currency.symbol}").append(Format.money(s.foodTotal))
                                        append(" · 记账 ${currency.symbol}").append(Format.money(s.manualTotal)).append("）")
                                        append(" · 收入 ${currency.symbol}").append(Format.money(s.incomeTotal))
                                        append(" · 共 ").append(s.rowCount).append(" 笔")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isIncome) {
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // 预算只对**支出**计算：收入不能抵预算，
                                // 否则「工资到账所以这个月随便花」就成了它的逻辑
                                val over = budget != null && s.total > budget!!
                                Text(
                                    when {
                                        // 还没读出来：留空。这时 `budget` 是 null，
                                        // 写「本月未设生活费预算」就是一句错话
                                        budgetJson == null -> ""
                                        budget != null ->
                                            "月预算 ${currency.symbol}${Format.money(budget!!)} · 已用 ${currency.symbol}${Format.money(s.total)} · 剩余 ${currency.symbol}${Format.money(budget!! - s.total)}"
                                        else -> "本月未设生活费预算"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when {
                                        over -> MaterialTheme.colorScheme.error
                                        budget != null -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    budgetText = budget?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: ""
                                    budgetOpen = true
                                }) {
                                    // 同样：还没读出来时按钮文字也留空，别先摆一个「设预算」
                                    Text(
                                        when {
                                            budgetJson == null -> ""
                                            budget == null -> "设预算"
                                            else -> "改预算"
                                        }
                                    )
                                }
                            }
                            // 预算进度条：纯文字看不出「还剩多少、离超支多远」
                            if (budget != null && budget!! > 0.0) {
                                Spacer(Modifier.height(6.dp))
                                val frac = (s.total / budget!!).coerceIn(0.0, 1.0).toFloat()
                                val budgetBarColor = when {
                                    s.total > budget!! -> MaterialTheme.colorScheme.error
                                    frac >= 0.85f -> Color(0xFFF0A546)
                                    else -> MaterialTheme.colorScheme.primary
                                }
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth(frac)
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(budgetBarColor)
                                    )
                                }
                            }
                        }
                    }
                }

                // 每日趋势（随顶部支出/收入模式切换）
                item {
                    val isIncome = incomeTab == 1
                    Column {
                        DesignSection(if (isIncome) "每日收入" else "每日花费")
                        Spacer(Modifier.height(12.dp))
                        DailyExpenseChart(
                            daily = if (isIncome) s.dailyIncome else s.daily,
                            daysInMonth = s.daysInMonth,
                            isIncome = isIncome,
                            identity = s.monthStart to incomeTab
                        )
                    }
                }

                item {
                    val isIncome = incomeTab == 1
                    // 标题右侧给「全部明细 ›」；收支切换已统一收口到顶部「本月支出 / 本月收入」旁
                    DesignSection(if (isIncome) "最近收入" else "最近明细", action = {
                        TextButton({ navController.navigate(Routes.EXPENSE_DETAILS) }) {
                            Text("全部明细 ›", fontSize = 11.sp)
                        }
                    })
                    val filtered = s.rows.filter { row -> if (isIncome) row.isIncome else !row.isIncome }
                    if (filtered.isEmpty()) {
                        Text(
                            "这个月还没有" + if (isIncome) "收入记录" else "支出记录",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // 默认只铺 3 条：一个月几十笔全铺开会把这一页拉成一张长流水，
                    // 上面那些真正要看的统计反而被推得看不见
                    val shown = filtered.take(RECENT_PREVIEW)
                    Column(Modifier.animateContentSize()) {
                        shown.forEach { row ->
                            ExpenseRowLine(row, recentSwipe, onEdit = ::edit, onDelete = { deleteTarget = it },
                                customColors = customColors, customIcons = customIcons)
                        }
                    }
                    DesignSection("按日期回看")
                }

                // 消费日历：当月每日总额网格，点某天查看/操作该日明细
                item {
                    // 按日聚合是纯计算，别每次都重算（加了动画后重组频率会高得多）
                    val calendarRows = remember(s.rows, incomeTab) { s.rows.filter { it.isIncome == (incomeTab == 1) } }
                    val totals = remember(s, incomeTab) { calendarAmountsByDate(s, incomeTab == 1) }
                    ExpenseCalendar(
                        monthStart = s.monthStart,
                        monthEnd = s.monthEnd,
                        daysInMonth = s.daysInMonth,
                        netByDate = totals,
                        rows = calendarRows,
                        income = incomeTab == 1,
                        selectedDay = expenseCalendarDay(selectedDay, s.monthStart),
                        onSelectDay = { selectedDay = it; calendarPickedDate = it },
                        swipe = daySwipe,
                        onEdit = ::edit,
                        onDelete = { deleteTarget = it },
                        customColors = customColors,
                        customIcons = customIcons
                    )
                }
            }
        }

        // 「记一笔」按钮：向下滚时收成纯图标圆按钮，向上滚/停下展开带文字
        AnimatedContent(
            targetState = fabExpanded,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .semantics(mergeDescendants = true) { contentDescription = "记一笔" }
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 32.dp),
            transitionSpec = {
                (fadeIn(tween(200)) + scaleIn(initialScale = 0.82f, animationSpec = tween(220)))
                    .togetherWith(fadeOut(tween(140)))
            },
            label = "fab"
        ) { expanded ->
            if (expanded) {
                ExtendedFloatingActionButton(
                    onClick = guardedWrite(container) { detailsOnly = false; showAdd = true },
                    icon = { Icon(EaseIcons.Add, null) },
                    text = { Text("记一笔") },
                    containerColor = fabBg.copy(alpha = .76f),
                    contentColor = fabFg,
                    elevation = androidx.compose.material3.FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)
                )
            } else {
                FloatingActionButton(
                    onClick = guardedWrite(container) { detailsOnly = false; showAdd = true },
                    containerColor = fabBg.copy(alpha = .76f),
                    contentColor = fabFg,
                    elevation = androidx.compose.material3.FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)
                ) {
                    Icon(EaseIcons.Add, "记一笔")
                }
            }
        }

    }

    if (categoriesOpen) AppBottomSheet({ categoriesOpen = false }, scrollable = true) {
        SheetHeader("分类统计", { categoriesOpen = false })
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            DesignSegments(listOf("支出", "收入"), incomeTab, { incomeTab = it })
            CategoryPieChart(categories = if (incomeTab == 1) state.byIncomeCategory else state.byCategory,
                centerLabel = if (incomeTab == 1) "总收入" else "总支出",
                identity = state.monthStart to incomeTab, customColors = customColors, isIncome = incomeTab == 1)
        }
    }

    focusedEntry?.let { entry ->
        AppBottomSheet(onDismiss = { focusedEntry = null }, scrollable = true) {
            SheetHeader("已定位到这笔记账",onClose={focusedEntry=null})
            Column(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text(entry.note?.takeIf { it.isNotBlank() } ?: entry.category ?: "记账",style=MaterialTheme.typography.titleLarge)
                Text(ExpenseCurrency.fromCode(entry.currency).symbol+Format.money(entry.amount),style=MaterialTheme.typography.headlineMedium)
                Text("${DateUtils.display(entry.date)} · ${entry.category ?: "未分类"}",color=MaterialTheme.colorScheme.onSurfaceVariant)
                EasePrimaryButton(onClick={focusedEntry=null;detailsOnly=false;editing=entry},modifier=Modifier.fillMaxWidth()) { Text("修改这笔记录") }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showMonthPicker) MonthPickerSheet(state.monthStart, vm::setMonth, { showMonthPicker = false })
    if (showAutomatic) PaymentCaptureSheet(container) { showAutomatic = false }

    // 导出小票面板
    if (showReceipt) {
        ReceiptSheet(
            container = container,
            initialKind = if (incomeTab == 1) ReceiptKind.INCOME else ReceiptKind.EXPENSE,
            initialMonth = state.monthStart.takeIf { incomeTab == 1 },
            currency = currency,
            exchangeRate = state.exchangeRate.rate,
            onDismiss = { showReceipt = false },
            onFinished = { msg, isError ->
                showReceipt = false
                // 空串 = 这次不需要提示（分享成功时系统面板本身就是反馈）
                if (msg.isNotEmpty()) {
                    if (isError) EaseToast.showError(msg) else EaseToast.showSuccess(msg)
                }
            }
        )
    }

    // 新增 / 编辑 弹窗
    if (showAdd) {
        ExpenseEditDialog(
            title = "记一笔",
            start = "1900-01-01",
            end = "2100-12-31",
            initial = null,
            initialDate = expenseDraftDate(calendarPickedDate),
            initialIncome = incomeTab == 1,
            initialRecordCurrency = recordCurrency,
            onRecordCurrencyChange = { selected -> scope.launch { container.settingsStore.setExpenseRecordCurrency(selected) } },
            initialCurrency = currency,
            categories = categories,
            onCurrencyChange = { selected -> scope.launch { container.settingsStore.setExpenseCurrency(selected) } },
            exchangeRateState = state.exchangeRate,
            onRefreshExchangeRate = { scope.launch { container.expenseExchangeRates.refresh(force = true) } },
            onCreateCategory = { inc -> catNewIncome = inc; catCreating = true },
            onEditCategory = { catEditing = it },
            onConfirm = { amount, date, category, note, isIncome, selectedCurrency, done ->
                vm.add(amount, date, category, note, isIncome, selectedCurrency) { ok, msg ->
                    done(ok)
                    if (ok) {
                        // 顺手把日历选中日切到刚记的那天：否则明细面板还停在"今天"，
                        // 用户记完 9/8 回来只觉得"没记上"。
                        if (!date.startsWith(state.monthStart.take(7))) vm.setMonth(date)
                        selectedDay = date
                        incomeTab = if (isIncome) 1 else 0
                        EaseToast.showSuccess((if (isIncome) "已记收入 " else "已记账 ") +
                            selectedCurrency.symbol + selectedCurrency.format(amount))
                    } else {
                        EaseToast.showError(msg ?: "保存失败 · 请重试")
                    }
                }
            },
            onDismiss = { showAdd = false }
        )
    }

    editing?.let { entry ->
        ExpenseEditDialog(
            title = if (entry.isIncomeBool) "编辑收入" else "编辑开销",
            start = "1900-01-01",
            end = "2100-12-31",
            initial = entry,
            detailsOnly = detailsOnly,
            initialCurrency = currency,
            categories = categories,
            onCurrencyChange = { selected -> scope.launch { container.settingsStore.setExpenseCurrency(selected) } },
            exchangeRateState = state.exchangeRate,
            onRefreshExchangeRate = { scope.launch { container.expenseExchangeRates.refresh(force = true) } },
            onCreateCategory = { inc -> catNewIncome = inc; catCreating = true },
            onEditCategory = { catEditing = it },
            onConfirm = { amount, date, category, note, isIncome, selectedCurrency, done ->
                vm.updateEntry(entry, amount, date, category, note, isIncome, selectedCurrency) { ok, msg ->
                    done(ok)
                    if (ok) {
                        if (!date.startsWith(state.monthStart.take(7))) vm.setMonth(date)
                        selectedDay = date
                        incomeTab = if (isIncome) 1 else 0
                        EaseToast.showSuccess("已保存")
                    }
                    else EaseToast.showError(msg ?: "保存失败 · 请重试")
                }
            },
            onDismiss = { if (editing?.uid == entry.uid && editing?.id == entry.id) editing = null }
        )
    }

    editingFood?.let { food ->
        FoodExpenseEditSheet(container, food, state, categories,
            detailsOnly = detailsOnly,
            onCreateCategory = { inc -> catNewIncome = inc; catCreating = true },
            onEditCategory = { catEditing = it },
            onSaved = { date, income -> vm.setMonth(date); incomeTab = if (income) 1 else 0; selectedDay = date },
            onDismiss = { editingFood = null })
    }

    // 新建 / 编辑自定义分类
    if (catCreating) {
        var saving by remember { mutableStateOf(false) }
        CategoryEditDialog(
            editing = null,
            categories = categories,
            onSave = { name, icon, color ->
                if (!saving) {
                    saving = true
                    vm.addCategory(name, icon, color, catNewIncome) { ok, msg ->
                        saving = false
                        if (ok) catCreating = false else EaseToast.showError(msg ?: "保存失败 · 请重试")
                    }
                }
            },
            onDelete = null,
            onDismiss = { if (!saving) catCreating = false },
            saving = saving
        )
    }
    catEditing?.let { c ->
        var saving by remember(c.id) { mutableStateOf(false) }
        CategoryEditDialog(
            editing = c,
            categories = categories,
            onSave = { name, icon, color ->
                if (!saving) {
                    saving = true
                    vm.updateCategory(c, name, icon, color) { ok, msg ->
                        saving = false
                        if (ok) catEditing = null else EaseToast.showError(msg ?: "保存失败 · 请重试")
                    }
                }
            },
            // 预置分类不给删除入口——它们的名字被大量历史记录引用
            onDelete = if (c.isDefault) null else ({ catEditing = null; catDeleting = c }),
            onDismiss = { if (!saving) catEditing = null },
            saving = saving
        )
    }
    catDeleting?.let { c ->
        var usage by remember { mutableStateOf<Int?>(null) }
        LaunchedEffect(c.id) { usage = vm.categoryUsage(c.name) }
        EaseAlertDialog(
            onDismissRequest = { catDeleting = null },
            title = { Text("删除分类「${c.name}」？") },
            text = {
                Text(
                    when (val u = usage) {
                        null -> "正在统计使用情况…"
                        0 -> "还没有记录用过这个分类 · 删除没有影响"
                        else -> "已有 $u 条记录在用这个分类。**记录本身不会被删**，" +
                            "但它们在饼图和明细里会回退成默认灰色（分类名仍然保留）。"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    catDeleting = null
                    vm.deleteCategory(c) { ok, msg ->
                        if (!ok) EaseToast.showError(msg ?: "删除失败 · 请重试")
                    }
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { catDeleting = null }) { Text("取消") } }
        )
    }

    deleteTarget?.let { row ->
        ExpenseDeleteDialog(row, vm) { deleteTarget = null }
    }

    if (budgetOpen) {
        ExpenseBudgetDialog(
            initialText = budgetText,
            currency = currency,
            onSave = { value ->
                budgetOpen = false
                scope.launch {
                    val map = parseBudgetMap(budgetJson.orEmpty()).toMutableMap()
                    map.remove("USD:$monthKey")
                    if (value != null && value > 0.0) map[monthKey] = budgetValueForSave(budgetJson.orEmpty(), monthKey, value, currency,
                        state.exchangeRate.rate) else map.remove(monthKey)
                    val json = JSONObject().apply { map.forEach { (k, v) -> put(k, v) } }.toString()
                    container.settingsStore.setMonthBudgetJson(json)
                }
            },
            onDismiss = { budgetOpen = false }
        )
    }
}

/*
 * ⚠️ 这里原来是一个 `ManualSwipeRow`（SwipeToDismissBox 左滑露出红色删除条），已移除。
 *
 * 移除原因：整页的 LazyColumn 上挂着 `detectHorizontalDragGestures` 做左右滑动切月，
 * 而滑删也是水平手势、还在同一个轴上——父级会把看到的每一个水平拖拽都 consume 掉，
 * 两者没有任何仲裁（没有 nestedScroll、没有 verticalScroll 分隔）。
 * 结果是「想切月结果删了一笔」的误触，而且误触的是不可逆操作。
 * 现在删除走**长按 → 确认弹窗**，和切月彻底不在一个手势维度上。
 */

/** 明细行内容：手动行点击编辑；饮食关联行点击跳饮食 */
@OptIn(ExperimentalFoundationApi::class)
/** 「最近明细」默认铺几条。一个月几十笔全铺开会把整页拉成长流水 */
private const val RECENT_PREVIEW = 3

/**
 * 明细行。支出/收入列表、全部明细页**共用这一份** —— 两处各写一遍的话，
 * 「分类为空显示什么」这种事迟早只在一处修好。
 *
 * 副标题的格式是 `日期 · 分类`，分类走 [ExpenseRowItem.categoryLabel]，
 * 空/null 会变成「未分类」而不是字面量 `null`。
 */
@Composable
internal fun ExpenseRowLine(
    row: ExpenseRowItem,
    swipe: RecordSwipeState,
    onEdit: (ExpenseRowItem, Boolean) -> Unit,
    onDelete: (ExpenseRowItem) -> Unit,
    customColors: Map<String, Long> = emptyMap(),
    customIcons: Map<String, String> = emptyMap()
) {
    val currency = row.amountCurrency ?: LocalExpenseCurrency.current
    ExpenseSwipeRow(row, swipe, onDelete) {
        DesignRow(
            categoryIconFor(row.category, customIcons, row.isIncome),
            row.title,
            row.date + " · " + row.categoryLabel,
            iconTint = categoryColor(row.category, customColors, row.isIncome),
            value = (if (row.isIncome) "+" else "") + currency.symbol + currency.format(row.amount),
            onLongClick = { onEdit(row, true) },
            onClick = { onEdit(row, false) }
        )
    }
}

@Composable
private fun ExpenseSwipeRow(
    row: ExpenseRowItem,
    swipe: RecordSwipeState,
    onDelete: (ExpenseRowItem) -> Unit,
    content: @Composable () -> Unit
) {
    val key = row.manual?.let { "expense:${it.uid}" } ?: "food:${row.foodRecord?.uid}"
    androidx.compose.runtime.key(key) {
        RecordSwipeRow(key, swipe, { onDelete(row) }, content)
    }
}

@Composable
internal fun ExpenseDeleteDialog(row: ExpenseRowItem, vm: ExpensesViewModel, onClose: () -> Unit) {
    val currency = row.amountCurrency ?: LocalExpenseCurrency.current
    val title = when {
        row.kind == ExpenseRowKind.FOOD -> "删除这笔饮食开销？"
        row.isIncome -> "删除这条收入？"
        else -> "删除这条记录？"
    }
    val details = "${row.title}\n${currency.symbol}${currency.format(row.amount)} · ${DateUtils.display(row.date)}"
    ConfirmDialog(
        title = title,
        message = if (row.kind == ExpenseRowKind.FOOD) "$details\n这条饮食记录会保留。" else details,
        confirmText = "删除",
        danger = true,
        onConfirm = {
            onClose()
            vm.delete(row) { ok, msg ->
                val entry = row.manual
                when {
                    !ok -> EaseToast.showError(msg ?: "删除失败 · 请重试")
                    entry == null -> EaseToast.showSuccess("已删除开销")
                    else -> EaseToast.showSuccess("已删除", actionLabel = "撤销") {
                        vm.restore(entry) { restored, error ->
                            if (!restored) EaseToast.showError(error ?: "撤销失败 · 请重试")
                        }
                    }
                }
            }
        },
        onDismiss = onClose
    )
}

/**
 * 「展开更多 ↓ / 收起 ↑」。
 *
 * 就地展开、不跳页：点开只是想多看几笔，为这个跳走再跳回来反而更重。
 * 展开动画由外层 Column 的 `animateContentSize()` 负责。
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ExpandToggle(expanded: Boolean, hidden: Int, onToggle: () -> Unit) {
    val ink = MaterialTheme.colorScheme.primary
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (expanded) "收起" else "展开更多 " + hidden + " 条",
            style = MaterialTheme.typography.labelMedium,
            color = ink
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            if (expanded) EaseIcons.KeyboardArrowUp else EaseIcons.KeyboardArrowDown,
            contentDescription = if (expanded) "收起" else "展开更多",
            tint = ink,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
internal fun RowContent(
    item: ExpenseRowItem,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    customColors: Map<String, Long> = emptyMap(),
    customIcons: Map<String, String> = emptyMap()
) {
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress
            )
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 分类图标：色与环形图同一张表（自定义分类优先），两处配色一眼对得上
        val tint = categoryColor(item.category, customColors, item.isIncome)
        Box(
            Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                categoryIconFor(item.category, customIcons, item.isIncome),
                item.category ?: "其他",
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.bodyLarge)
            // 末尾那个「19:28」由 RecordMetaText 统一负责，和饮食/运动两处是同一个组件
            RecordMetaText(
                base = DateUtils.display(item.date) +
                    (item.category?.let { " · $it" } ?: " · 其他") +
                    when {
                        item.kind != ExpenseRowKind.MANUAL -> " · 饮食"
                        item.isIncome -> " · 收入"
                        com.healthdiary.app.data.payments.PaymentSource.fromUid(item.manual?.uid.orEmpty()) != null ->
                            " · 自动 · " + com.healthdiary.app.data.payments.PaymentSource.fromUid(item.manual!!.uid)!!.label +
                                if (item.manual.amount == 0.0) " · 已全额退款" else ""
                        else -> " · 手动"
                    },
                createdAt = item.createdAt
            )
        }
        Text(
            if (item.isIncome) "+${LocalExpenseCurrency.current.symbol}${Format.money(item.amount)}" else "−${LocalExpenseCurrency.current.symbol}${Format.money(item.amount)}",
            style = MaterialTheme.typography.titleSmall,
            color = if (item.isIncome) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.primary
        )
    }
}

/** Category editors share the app bottom sheet and its single entrance animation. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AnimatedDialog(
    onDismiss: () -> Unit,
    /**
     * false = 正在写入。此时点遮罩 / 按返回键都不关窗 ——
     * 否则用户点保存后又顺手点一下背景，界面先没了、写入还在路上，
     * 成功提示发不出来，用户以为没记上。
     */
    dismissible: Boolean = true,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit
) {
    val close: () -> Unit = { if (dismissible) onDismiss() }
    AppBottomSheet(onDismiss = close, scrollable = true,
        dismissOnBackPress = dismissible, dismissOnClickOutside = dismissible) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp)) {
            content(close)
        }
    }
}

/** 图标键 → 矢量图（自定义分类存的是键，Room 存不了 EaseGlyph） */
internal fun expenseCategoryIcon(key: String): EaseGlyph = when (key) {
    CategoryIcons.RESTAURANT -> EaseIcons.Restaurant
    CategoryIcons.DRINK -> EaseIcons.LocalDrink
    CategoryIcons.COOKIE -> EaseIcons.Cookie
    CategoryIcons.BUS -> EaseIcons.DirectionsBus
    CategoryIcons.BAG -> EaseIcons.ShoppingBag
    CategoryIcons.HOME -> EaseIcons.Home
    CategoryIcons.FASTFOOD -> EaseIcons.Fastfood
    CategoryIcons.CAFE -> EaseIcons.LocalCafe
    CategoryIcons.GROCERY -> EaseIcons.LocalGroceryStore
    CategoryIcons.CAR -> EaseIcons.DirectionsCar
    CategoryIcons.TAXI -> EaseIcons.LocalTaxi
    CategoryIcons.TRAIN -> EaseIcons.Train
    CategoryIcons.FLIGHT -> EaseIcons.Flight
    CategoryIcons.SCHOOL -> EaseIcons.School
    CategoryIcons.BOOK -> EaseIcons.MenuBook
    CategoryIcons.GAME -> EaseIcons.SportsEsports
    CategoryIcons.MOVIE -> EaseIcons.Movie
    CategoryIcons.SPORT -> EaseIcons.FitnessCenter
    CategoryIcons.MEDICAL -> EaseIcons.MedicalServices
    CategoryIcons.PHARMACY -> EaseIcons.Medication
    CategoryIcons.PET -> EaseIcons.Pets
    CategoryIcons.GIFT -> EaseIcons.CardGiftcard
    CategoryIcons.BEAUTY -> EaseIcons.Spa
    CategoryIcons.CLOTHES -> EaseIcons.Checkroom
    CategoryIcons.PHONE -> EaseIcons.PhoneAndroid
    CategoryIcons.WIFI -> EaseIcons.Wifi
    CategoryIcons.BOLT -> EaseIcons.Bolt
    CategoryIcons.LAUNDRY -> EaseIcons.LocalLaundryService
    CategoryIcons.SAVINGS -> EaseIcons.Savings
    CategoryIcons.BANK -> EaseIcons.AccountBalance
    CategoryIcons.WORK -> EaseIcons.Work
    CategoryIcons.SUBSCRIPTIONS -> EaseIcons.Subscriptions
    CategoryIcons.AI -> EaseIcons.SmartToy
    CategoryIcons.HOTEL -> EaseIcons.Hotel
    CategoryIcons.AWARD -> EaseIcons.EmojiEvents
    CategoryIcons.PART_TIME -> EaseIcons.Schedule
    CategoryIcons.SUBSIDY -> EaseIcons.VolunteerActivism
    CategoryIcons.REIMBURSEMENT -> EaseIcons.ReceiptLong
    CategoryIcons.INVESTMENT -> EaseIcons.TrendingUp
    CategoryIcons.WALLET -> EaseIcons.Wallet
    CategoryIcons.MUSIC -> EaseIcons.MusicNote
    CategoryIcons.CAMERA -> EaseIcons.PhotoCamera
    CategoryIcons.BABY -> EaseIcons.ChildCare
    CategoryIcons.BICYCLE -> EaseIcons.DirectionsBike
    CategoryIcons.REPAIR -> EaseIcons.Build
    CategoryIcons.COMPUTER -> EaseIcons.Computer
    CategoryIcons.LAUNDRY_BASKET -> EaseIcons.Inventory2
    CategoryIcons.GARDEN -> EaseIcons.Yard
    CategoryIcons.INSURANCE -> EaseIcons.Security
    CategoryIcons.DONATION -> EaseIcons.FavoriteBorder
    CategoryIcons.DELIVERY -> EaseIcons.LocalShipping
    CategoryIcons.PALETTE -> EaseIcons.Palette
    // ⚠️ 兜底不能删：icon 是存在数据库里的字符串，
    // 万一以后有 key 被移除/写错，这里保证不崩、只是回退成默认图标
    else -> EaseIcons.Payments
}

/**
 * 新建 / 编辑自定义分类：名称 + 图标 + 颜色。
 *
 * [editing] 为 null 表示新建；[onDelete] 为 null 表示不给删除入口（预置分类走这条）。
 *
 * ⚠️ **改名不会同步历史记录**：记录里存的是分类名字符串，改完之后旧记录还挂着旧名字，
 * 会回退成默认灰色。删除确认弹窗里已经说明了这一点，改名的影响是一样的。
 */
@Composable
internal fun CategoryEditDialog(
    editing: ExpenseCategoryEntity?,
    categories: List<ExpenseCategoryEntity>,
    onSave: (name: String, icon: String, color: Long) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
    /** 写入中：禁用保存钮，避免连点建出两条同名分类（重名会被库层拒绝） */
    saving: Boolean = false
) {
    val reserved = remember(categories, editing?.id) {
        categories.filter { it.id != editing?.id } + defaultExpenseCategories()
    }
    val icons = remember(reserved) {
        val used = reserved.map { it.icon }.toSet()
        CategoryIcons.all.filterNot { it in used }
    }
    val colors = remember(reserved) {
        val used = reserved.map { it.color }.toSet()
        CategoryColorChoices.filterNot { it in used }
    }
    var name by remember(editing?.id) { mutableStateOf(editing?.name.orEmpty()) }
    var selectedIcon by remember(editing?.id) { mutableStateOf(editing?.icon) }
    var selectedColor by remember(editing?.id) { mutableStateOf(editing?.color) }
    val icon = selectedIcon?.takeIf { it in icons } ?: icons.firstOrNull()
    val color = selectedColor?.takeIf { it in colors } ?: colors.firstOrNull()

    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "新建分类" else "编辑分类") },
        text = {
            Column {
                OutlinedTextField(
                    colors = easeFieldColors(),
                    value = name,
                    onValueChange = { name = it.take(6) },
                    label = { Text("分类名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = InputFieldShape
                )
                Spacer(Modifier.height(14.dp))
                Text("图标", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                // ⚠️ 换成 LazyRow：图标加到 30+ 个之后，原来的 Row **溢出部分是被裁掉的**
                // —— 那不是「看不全」，是**点不到**。颜色那行同理，两行都得能横滑。
                val iconListState = rememberLazyListState()
                // 打开时把当前选中项滚到可见位置：编辑一个用了第 20 个图标的分类，
                // 列表停在最左边的话，用户会看到「一个都没选中」（其实在屏幕外）
                LaunchedEffect(Unit) {
                    val idx = icons.indexOf(icon)
                    if (idx > 0) iconListState.scrollToItem(idx)
                }
                LazyRow(
                    state = iconListState,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(icons, key = { it }) { key ->
                        val selected = icon == key
                        // 外层 48dp 是可点范围（Material 最小触控目标），
                        // 内层 38dp 才是视觉尺寸 —— 两者分开，视觉没变大、更好点
                        Box(
                            Modifier
                                .size(48.dp)
                                .clickable { selectedIcon = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    expenseCategoryIcon(key),
                                    key,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("颜色", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                val colorListState = rememberLazyListState()
                LaunchedEffect(Unit) {
                    val idx = colors.indexOf(color)
                    if (idx > 0) colorListState.scrollToItem(idx)
                }
                LazyRow(
                    state = colorListState,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(colors, key = { it }) { c ->
                        val selected = color == c
                        // 同样是「48dp 触区 + 30dp 视觉」两层
                        Box(
                            Modifier
                                .size(48.dp)
                                .clickable { selectedColor = c },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(c))
                                    .border(
                                        width = if (selected) 3.dp else 0.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface
                                        else Color.Transparent,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }
                if (icon == null || color == null) {
                    Text("可用图标或颜色已用完", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && icon != null && color != null && !saving,
                onClick = { if (icon != null && color != null) onSave(name.trim(), icon, color) }
            ) { Text("保存") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

/** 把日期夹到 [start, end]（yyyy-MM-dd 字典序即时间序） */
internal fun clampTo(start: String, end: String, date: String): String = when {
    date < start -> start
    date > end -> end
    else -> date
}

/** 小巧双箭头水平转换图标（用于「本月支出 ⇄ 本月收入」紧凑切换） */
@Composable
private fun HorizontalSwapIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.4.dp.toPx()
        val head = w * 0.24f
        // 上方右向箭头 →
        val y1 = h * 0.30f
        drawLine(tint, Offset(w * 0.10f, y1), Offset(w * 0.90f, y1), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.90f, y1), Offset(w * 0.90f - head, y1 - head * 0.85f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.90f, y1), Offset(w * 0.90f - head, y1 + head * 0.85f), stroke, StrokeCap.Round)
        // 下方左向箭头 ←
        val y2 = h * 0.70f
        drawLine(tint, Offset(w * 0.90f, y2), Offset(w * 0.10f, y2), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.10f, y2), Offset(w * 0.10f + head, y2 - head * 0.85f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.10f, y2), Offset(w * 0.10f + head, y2 + head * 0.85f), stroke, StrokeCap.Round)
    }
}

/**
 * 每日收支柱状图：按当月 1..N 天排布，随顶部支出/收入模式切换对应数据、主题色与点击气泡。
 */
@Composable
private fun DailyExpenseChart(
    daily: List<DailyExpense>,
    daysInMonth: Int,
    isIncome: Boolean,
    identity: Any?,
    modifier: Modifier = Modifier
) {
    val barColor = if (isIncome) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val symbol = LocalExpenseCurrency.current.symbol
    val textMeasurer = rememberTextMeasurer()
    val amountByDay = remember(daily) { daily.associate { it.date.substringAfterLast('-') to it.total } }
    val maxValue = remember(daily) { daily.maxOfOrNull { it.total } ?: 0.0 }

    val tickStyle = remember(onSurfaceVariant) { TextStyle(fontSize = 9.sp, color = onSurfaceVariant) }
    val tickLabels = remember(daysInMonth, tickStyle) {
        (1..daysInMonth)
            .filter { it == 1 || it % 5 == 0 || it == daysInMonth }
            .associateWith { textMeasurer.measure(AnnotatedString("$it"), tickStyle) }
    }
    val emptyLabel = remember(tickStyle, isIncome) {
        textMeasurer.measure(
            AnnotatedString(if (isIncome) "本月暂无收入记录" else "本月暂无支出记录"),
            TextStyle(fontSize = 13.sp, color = onSurfaceVariant)
        )
    }

    // 被点中的柱子（null = 无气泡）
    var picked by remember(identity) { mutableStateOf<Int?>(null) }
    // 生长：identity 变（切月或切收支）才从头长；同视图记一笔只做平滑跟随
    val grow = rememberIntroFloatState(
        target = 1f,
        identity = identity,
        intro = tween(durationMillis = 620, easing = FastOutSlowInEasing)
    )
    // 气泡弹出：picked 一变就重新弹一次
    val bubblePop = rememberIntroFloatState(
        target = if (picked != null) 1f else 0f,
        identity = picked,
        intro = tween(durationMillis = 200, easing = FastOutSlowInEasing)
    )
    val bubbleBg = MaterialTheme.colorScheme.inverseSurface
    val bubbleFg = MaterialTheme.colorScheme.inverseOnSurface
    val bubbleStyle = remember(bubbleFg) { TextStyle(fontSize = 10.sp, color = bubbleFg) }
    val bubbleLabels = remember(amountByDay, bubbleStyle, symbol) {
        amountByDay.mapValues { (_, v) -> textMeasurer.measure(AnnotatedString(compactMoney(v, symbol)), bubbleStyle) }
    }

    Column(modifier.fillMaxWidth()) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(190.dp)
                .pointerInput(daysInMonth, amountByDay) {
                    detectTapGestures { offset ->
                        val slotW = size.width / daysInMonth
                        val day = ((offset.x / slotW).toInt() + 1).coerceIn(1, daysInMonth)
                        val key = day.toString().padStart(2, '0')
                        picked = if (picked == day || (amountByDay[key] ?: 0.0) <= 0.0) null else day
                    }
                }
        ) {
            val topPad = 26.dp.toPx()
            val bottomPad = 18.dp.toPx()
            val chartH = size.height - topPad - bottomPad
            val slotW = size.width / daysInMonth
            val barW = slotW * 0.54f
            val g = grow.value

            // 基线
            drawLine(surfaceVariant, Offset(0f, topPad + chartH), Offset(size.width, topPad + chartH), 1.dp.toPx())

            for (day in 1..daysInMonth) {
                val key = day.toString().padStart(2, '0')
                val amount = amountByDay[key] ?: 0.0
                val barLeft = (day - 1) * slotW + (slotW - barW) / 2f

                if (amount > 0.0 && maxValue > 0.0 && g > 0.001f) {
                    val h = ((amount / maxValue * chartH).toFloat().coerceAtLeast(2.dp.toPx())) * g
                    drawRoundRect(
                        color = if (picked == day) barColor.copy(alpha = 1f) else barColor.copy(alpha = 0.88f),
                        topLeft = Offset(barLeft, topPad + chartH - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(2.5.dp.toPx())
                    )
                }
                tickLabels[day]?.let { layout ->
                    drawText(
                        layout,
                        topLeft = Offset((day - 1) * slotW + (slotW - layout.size.width) / 2f, topPad + chartH + 4.dp.toPx())
                    )
                }
            }

            // 气泡：scale + alpha 弹出
            val pop = bubblePop.value
            picked?.let { day ->
                val key = day.toString().padStart(2, '0')
                val v = amountByDay[key] ?: 0.0
                val layout = bubbleLabels[key]
                if (v > 0.0 && layout != null && pop > 0.01f) {
                    val cx = (day - 1) * slotW + slotW / 2f
                    val barTop = topPad + chartH -
                        ((v / maxValue * chartH).toFloat().coerceAtLeast(2.dp.toPx())) * g
                    val padH = 9.dp.toPx()
                    val padV = 5.dp.toPx()
                    val bw = (layout.size.width + padH * 2) * pop
                    val bh = (layout.size.height + padV * 2) * pop
                    val by = (barTop - 8.dp.toPx() - bh).coerceAtLeast(2.dp.toPx())
                    val bx = (cx - bw / 2f).coerceIn(2.dp.toPx(), (size.width - bw - 2.dp.toPx()).coerceAtLeast(2.dp.toPx()))
                    drawRoundRect(
                        color = bubbleBg,
                        topLeft = Offset(bx, by),
                        size = Size(bw, bh),
                        cornerRadius = CornerRadius(7.dp.toPx())
                    )
                    drawText(
                        layout,
                        topLeft = Offset(
                            bx + bw / 2f - layout.size.width * pop / 2f,
                            by + bh / 2f - layout.size.height * pop / 2f
                        ),
                        alpha = pop
                    )
                }
            }

            if (daily.isEmpty()) {
                drawText(
                    emptyLabel,
                    topLeft = Offset(
                        (size.width - emptyLabel.size.width) / 2f,
                        (size.height - emptyLabel.size.height) / 2f
                    )
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ChartLegend(barColor, if (isIncome) "收入" else "支出")
        }
    }
}

@Composable
private fun ChartLegend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 分类占比环形饼图：饮食+手动合并后按分类展示 */
@Composable
internal fun CategoryPieChart(
    categories: List<CategoryExpense>,
    centerLabel: String,
    identity: Any?,
    customColors: Map<String, Long> = emptyMap(),
    modifier: Modifier = Modifier,
    isIncome: Boolean = false
) {
    val rows = remember(categories) { categories.filter { it.total.isFinite() && it.total > 0.0 } }
    val colors = MaterialTheme.colorScheme
    val currency = LocalExpenseCurrency.current
    if (rows.isEmpty()) {
        Box(
            modifier.fillMaxWidth().background(colors.surfaceVariant.copy(alpha = .38f), RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(if (isIncome) "所选日期暂无收入记录" else "所选日期暂无支出记录",
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        return
    }

    val total = rows.sumOf { it.total }
    val percentages = remember(rows) { expenseCategoryPercentages(rows.map { it.total }) }
    val scan = rememberIntroFloatState(1f, identity, intro = tween(650, easing = FastOutSlowInEasing))
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(centerLabel, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            RollingNumber(
                value = total, identity = identity, formatter = { currency.symbol + currency.format(it) },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Canvas(Modifier.size(108.dp)) {
                val stroke = 13.dp.toPx()
                val offset = Offset(stroke / 2, stroke / 2)
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val style = Stroke(width = stroke)
                drawCircle(colors.surfaceVariant, radius = (size.minDimension - stroke) / 2, style = style)

                val visibleSweep = 360f * scan.value.coerceIn(0f, 1f)
                var covered = 0f
                rows.forEach { category ->
                    val sweep = (category.total / total * 360.0).toFloat()
                    val gap = if (rows.size == 1) 0f else minOf(2.4f, sweep * .25f)
                    val shown = minOf(sweep - gap, visibleSweep - covered - gap / 2)
                    if (shown > 0) drawArc(
                        categoryColor(category.category, customColors, isIncome),
                        startAngle = -90f + covered + gap / 2,
                        sweepAngle = shown,
                        useCenter = false,
                        topLeft = offset,
                        size = arcSize,
                        style = style
                    )
                    covered += sweep
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEachIndexed { index, category ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(9.dp).background(categoryColor(category.category, customColors, isIncome), CircleShape))
                            Text(category.category, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                            Text("${percentages[index]}%", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                        Text(currency.symbol + currency.format(category.total), Modifier.padding(start = 17.dp),
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

internal fun expenseCategoryPercentages(amounts: List<Double>): List<Int> {
    val total = amounts.sum()
    if (total <= 0.0) return List(amounts.size) { 0 }
    val exact = amounts.map { it / total * 100.0 }
    val whole = exact.map { it.toInt() }.toMutableList()
    exact.indices.sortedByDescending { exact[it] - whole[it] }
        .take((100 - whole.sum()).coerceAtLeast(0))
        .forEach { whole[it]++ }
    return whole
}

// ---- 月预算 & 消费日历 ----

private val WeekdayShort = listOf("一", "二", "三", "四", "五", "六", "日")

private val CATEGORY_FALLBACK = Color(0xFFB0BEC5)

internal fun categoryColor(name: String?, custom: Map<String, Long> = emptyMap(), isIncome: Boolean = false): Color {
    val key = name?.takeIf { it.isNotBlank() } ?: "其他"
    return (custom[key] ?: expenseCategoryPreset(key, isIncome)?.color)?.let { Color(it) }
        ?: CATEGORY_FALLBACK
}

internal fun categoryIconFor(name: String?, customIcons: Map<String, String> = emptyMap(), isIncome: Boolean = false): EaseGlyph {
    val key = name?.takeIf { it.isNotBlank() } ?: "其他"
    return expenseCategoryIcon(customIcons[key] ?: expenseCategoryPreset(key, isIncome)?.icon ?: CategoryIcons.PAYMENTS)
}

private fun parseBudgetMap(json: String): Map<String, Double> {
    if (json.isBlank()) return emptyMap()
    return try {
        val obj = JSONObject(json)
        val m = mutableMapOf<String, Double>()
        obj.keys().forEach { k -> m[k] = obj.optDouble(k) }
        m
    } catch (_: Exception) {
        emptyMap()
    }
}

internal fun budgetForMonth(json: String, monthKey: String, currency: ExpenseCurrency = ExpenseCurrency.CNY,
    rate: com.healthdiary.app.data.ExpenseExchangeRate? = null): Double? {
    val budgets = parseBudgetMap(json)
    return budgets[monthKey]?.let { if (currency == ExpenseCurrency.CNY || rate != null)
        convertExpenseAmount(it, ExpenseCurrency.CNY, currency, rate) else null }
        ?: budgets["USD:$monthKey"]?.let { if (currency == ExpenseCurrency.USD || rate != null)
            convertExpenseAmount(it, ExpenseCurrency.USD, currency, rate) else null }
}

internal fun budgetValueForSave(json: String, monthKey: String, value: Double, currency: ExpenseCurrency,
    rate: com.healthdiary.app.data.ExpenseExchangeRate?): Double {
    val original = budgetForMonth(json, monthKey, ExpenseCurrency.CNY, rate)
    return if (original == null) convertExpenseAmount(value, currency, ExpenseCurrency.CNY, rate)
    else com.healthdiary.app.data.expenseAmountForSave(original, ExpenseCurrency.CNY, value, currency, rate)
}

/** Keep the selected date within the displayed month; today is the initial detail. */
internal fun expenseCalendarDay(selected: String?, monthStart: String, today: String = DateUtils.today()): String =
    selected?.takeIf { it.take(7) == monthStart.take(7) }
        ?: today.takeIf { it.take(7) == monthStart.take(7) } ?: monthStart

/** The cell sign follows the tab: expenses are negative, income is positive. */
internal fun calendarAmountsByDate(s: ExpensesUiState, income: Boolean): Map<String, Double> =
    (if (income) s.dailyIncome else s.daily).associate { it.date to if (income) -it.total else it.total }

/**
 * 日历格里的紧凑金额。
 *
 * 格子实际只有约 **51dp** 宽（屏宽 450 − 列表 32 − 卡片 24 − 6 道间隙 36，再 ÷7）。
 * 原来的 `Format.signedMoney` 对 `+¥1,085.67` 要 10 个字符 ≈ 60dp，**放不下会被裁掉**——
 * 表现就是"日期格里只有 + 没有金额"，而且金额越大裁得越狠（所以偏偏是大额的 9/8、9/9 看着异常）。
 *
 * 这里是**显示层**的收敛，不是数据问题：精确到分的金额在下方明细面板里照常显示。
 */
internal fun compactCellMoney(v: Double, symbol: String = ""): String {
    if (v == 0.0) return "—"
    val sign = if (v > 0.0) "−" else "+"
    val amount = kotlin.math.abs(v)
    val value = when {
        amount >= 100_000_000 -> java.math.BigDecimal.valueOf(amount / 100_000_000).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "亿"
        amount >= 10_000 -> java.math.BigDecimal.valueOf(amount / 10_000).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "万"
        else -> java.math.BigDecimal.valueOf(amount).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }
    return sign + value
}

/** 柱顶金额短格式：整数不带小数，非整带 2 位 */
private fun compactMoney(v: Double, symbol: String): String {
    val s = if (v % 1.0 == 0.0) v.toLong().toString()
    else {
        val r = Math.round(v * 100).toDouble() / 100.0
        if (r % 1.0 == 0.0) r.toLong().toString() else r.toString()
    }
    return "$symbol$s"
}

/** 月历「消费日历」：格=当日总额；点格在下方展示该日明细 */
@Composable
private fun ExpenseCalendar(
    monthStart: String,
    monthEnd: String,
    daysInMonth: Int,
    /** 当前标签的每日金额；支出为正，收入为负，以复用格子的符号和颜色。 */
    netByDate: Map<String, Double>,
    rows: List<ExpenseRowItem>,
    selectedDay: String,
    income: Boolean,
    onSelectDay: (String) -> Unit,
    swipe: RecordSwipeState,
    onEdit: (ExpenseRowItem, Boolean) -> Unit,
    onDelete: (ExpenseRowItem) -> Unit,
    customColors: Map<String, Long> = emptyMap(),
    customIcons: Map<String, String> = emptyMap()
) {
    SoftCard {
        SectionTitle("${if (income) "收入日历" else "支出日历"} · ${LocalExpenseCurrency.current.unit}")
        Spacer(Modifier.height(8.dp))
        val firstDow = DateUtils.dayOfWeek(monthStart)
        val leading = firstDow - 1
        val weekRows = (leading + daysInMonth + 6) / 7
        // 热力归一化的分母：拿当月最大单日金额做满格，深浅才有对比
        val maxAbs = remember(netByDate) {
            netByDate.values.maxOfOrNull { kotlin.math.abs(it) } ?: 0.0
        }
        // 格子错开入场：identity = monthStart，换月才重播，点某天不重播
        val enter = rememberEnterProgressState(monthStart)

        Row(Modifier.padding(horizontal = 2.dp)) {
            (1..7).forEach { dow ->
                Text(
                    WeekdayShort[dow - 1],
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(weekRows) { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(7) { c ->
                        val day = r * 7 + c - leading + 1
                        val inMonth = day in 1..daysInMonth
                        val date = if (inMonth) DateUtils.addDays(monthStart, day - 1) else null
                        val net = date?.let { netByDate[it] } ?: 0.0
                        ExpenseDayCell(
                            modifier = Modifier
                                .weight(1f)
                                .enterStagger(enter, index = r * 7 + c, riseDp = 10.dp),
                            day = if (inMonth) day else null,
                            net = net,
                            heat = if (maxAbs > 0.0) {
                                (kotlin.math.abs(net) / maxAbs).toFloat().coerceIn(0f, 1f)
                            } else 0f,
                            selected = date != null && date == selectedDay,
                            onClick = { if (date != null) onSelectDay(date) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
        Spacer(Modifier.height(8.dp))

        run {
            Text(
                "${if (selectedDay == DateUtils.today()) "今天 · " else ""}${DateUtils.display(selectedDay)} · ${if (income) "收入" else "支出"} ${LocalExpenseCurrency.current.symbol}${LocalExpenseCurrency.current.format(kotlin.math.abs(netByDate[selectedDay] ?: 0.0))}",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(Modifier.height(4.dp))
            // 同上：别在重组里全量过滤，页面加动画后重组频率会高得多
            val dayRows = remember(rows, selectedDay) { rows.filter { it.date == selectedDay } }
            if (dayRows.isEmpty()) {
                Text(
                    if (income) "当日暂无收入" else "当日暂无支出",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                // 「刚刚记过类似的」轻提示：只提示、不拦截。跟左右滑动切月完全不冲突
                // （它不是手势，是一条可点的行内提示）
                val duplicatePair = remember(dayRows) {
                    SimilarRecords.findRecentDuplicatePair(
                        records = dayRows,
                        groupOf = { it.date },
                        nameOf = { it.title },
                        timeOf = { it.createdAt }
                    )
                }
                val dup = duplicatePair?.older
                if (dup != null) {
                    DuplicateHintBar(
                        event = duplicateReminderEvent(duplicatePair!!.newer, dup),
                        text = "刚刚记过「${dup.title}」，同一笔？",
                        onClick = { onSelectDay(dup.date) },
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                dayRows.forEachIndexed { index, item ->
                    ExpenseSwipeRow(item, swipe, onDelete) {
                        RowContent(
                            item,
                            onClick = { onEdit(item, false) },
                            onLongPress = { onEdit(item, true) },
                            customColors = customColors,
                            customIcons = customIcons
                        )
                    }
                    if (index < dayRows.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant, thickness = 1.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseDayCell(
    day: Int?,
    net: Double,
    heat: Float,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (day == null) {
        Box(modifier.height(52.dp))
        return
    }
    val hasSpend = net != 0.0
    val base = MaterialTheme.colorScheme.surfaceVariant
    // 净支出偏蓝、净收入偏青，与顶部结余卡同一套语义色
    val tint = if (net > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    val bg = when {
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = .17f)
        // 热力：消费越高底色越深。用 alpha 混色而不是不透明填充——
        // 深色模式下不透明色块会刺眼，而且会盖住日期文字的对比度。
        hasSpend -> lerp(base, tint, 0.10f + 0.24f * heat.coerceIn(0f, 1f))
        else -> base.copy(alpha = 0.55f)     // 无消费的日子弱化
    }
    val selectionInk = com.healthdiary.app.ui.components.rememberDateSelectionInk(bg)
    val fg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val haptic = LocalHapticFeedback.current
    Column(
        modifier
            .then(selectionInk.modifier)
            .height(52.dp)
            .clip(MaterialTheme.shapes.small)
            .background(bg)
            .border(if (selected) 1.5.dp else 0.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, MaterialTheme.shapes.small)
            .semantics { this.selected = selected }
            .clickable { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("$day", style = MaterialTheme.typography.labelMedium, color = fg,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val label = compactCellMoney(net)
            val style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp)
            val measurer = rememberTextMeasurer()
            val measured = remember(label, style) { measurer.measure(AnnotatedString(label), style) }
            val scale = ((constraints.maxWidth - 2).coerceAtLeast(1).toFloat() / measured.size.width.coerceAtLeast(1)).coerceAtMost(1f)
            val currency = LocalExpenseCurrency.current
            Text(label, Modifier.fillMaxWidth().semantics {
                contentDescription = "${day}日 ${if (net > 0) "支出" else "收入"} ${currency.symbol}${currency.format(kotlin.math.abs(net))}"
            }, style = style.copy(fontSize = 10.sp * scale), textAlign = TextAlign.Center,
                color = when {
                    net > 0.0 -> MaterialTheme.colorScheme.primary
                    net < 0.0 -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }, maxLines = 1, softWrap = false)
        }
    }
}

/** 设/改「月生活费预算」 */
@Composable
private fun ExpenseBudgetDialog(
    initialText: String,
    currency: ExpenseCurrency,
    onSave: (Double?) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("月生活费预算") },
        text = {
            OutlinedTextField(
                colors = easeFieldColors(),
                value = text,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() || it == '.' }
                    text = if (digits.count { it == '.' } > 1) {
                        digits.substringBefore('.') + "." + digits.substringAfter('.')
                    } else digits
                },
                label = { Text("每月预算（${currency.unit}）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = InputFieldShape
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val v = text.trim().trimEnd('.').toDoubleOrNull()
                    onSave(v)
                }
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** Food-linked expenses share the exact occurrence with DietScreen. */
private fun duplicateReminderEvent(a: ExpenseRowItem, b: ExpenseRowItem): com.healthdiary.app.data.ReminderEvent {
    val food = a.foodRecord != null && b.foodRecord != null
    fun key(row: ExpenseRowItem) = row.foodRecord?.id?.toString()?.let { if (food) it else "food:$it" }
        ?: "expense:${row.manual!!.id}"
    return com.healthdiary.app.data.ReminderEvent.similar(if (food) "food" else "expense", key(a), key(b), maxOf(a.createdAt, b.createdAt))
}
