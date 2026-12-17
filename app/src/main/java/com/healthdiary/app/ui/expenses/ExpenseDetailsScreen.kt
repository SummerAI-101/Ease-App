@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class
)
package com.healthdiary.app.ui.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberDateRangePickerState
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.ExpenseCurrency
import androidx.compose.runtime.CompositionLocalProvider
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.ExpenseCategoryEntity
import com.healthdiary.app.data.entity.ExpenseEntryEntity
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.RecordSwipeState
import com.healthdiary.app.ui.components.DesignSegments
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

internal fun ExpenseRowItem.matchesExpenseSearch(query: String): Boolean =
    title.contains(query, ignoreCase = true) || categoryLabel.contains(query, ignoreCase = true)

@Composable
private fun ExpenseDateRangeSheet(
    range: ExpenseDateRange,
    onDismiss: () -> Unit,
    onSelect: (ExpenseDateRange) -> Unit
) {
    val today = LocalDate.parse(DateUtils.today())
    val initial = range.takeUnless { it == ExpenseDateRange.All }
    val displayedMonth = initial?.start ?: today
    val picker = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initial?.start?.toPickerMillis(),
        initialSelectedEndDateMillis = initial?.end?.toPickerMillis(),
        initialDisplayedMonthMillis = displayedMonth.toPickerMillis(),
        yearRange = 1900..2100
    )
    val start = picker.selectedStartDateMillis?.toPickerDate()
    val end = picker.selectedEndDateMillis?.toPickerDate()

    AppBottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxHeight().imePadding().navigationBarsPadding()) {
            SheetHeader("选择日期范围", onDismiss)
            DateRangePicker(
                state = picker,
                modifier = Modifier.weight(1f),
                title = null,
                headline = {
                    Text(
                        "${start ?: "开始日期"} 至 ${end ?: "结束日期"}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 20.dp, end = 8.dp)
                    )
                }
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { onSelect(ExpenseDateRange.All) }) { Text("全部日期") }
                Button(enabled = start != null && end != null, onClick = {
                    if (start != null && end != null) onSelect(ExpenseDateRange(start, end))
                }) { Text("应用") }
            }
        }
    }
}

private fun LocalDate.toPickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toPickerDate(): LocalDate = Instant.ofEpochMilli(this).atOffset(ZoneOffset.UTC).toLocalDate()

/**
 * 「全部明细」：按日期范围查看完整流水。
 *
 * ## 为什么要另开一页，而不是把主页那个列表展开到底
 *
 * 主页那一段是「最近明细」——它的职责是**给个感觉**，下面还压着消费日历和分类统计。
 * 一页里同时塞「概览」和「完整流水」，结果就是两边都做不好：概览被推得看不见，
 * 流水又永远只露 8 条。所以这里单独一页，只管一件事：**把这个月的每一笔都列全**。
 *
 * ## 复用了什么（没有重复开发的部分）
 *
 * - `ExpensesViewModel` —— 同一个 ViewModel 类，自己一个实例，月份状态独立；
 * - `ExpenseRowLine` / `ExpenseEditDialog` / `CategoryEditDialog` / `ConfirmDialog`
 *   —— 和主页**同一份**行渲染与编辑弹窗（`ExpenseRowLine` 是从主页提出来共用的）。
 *
 * 所以「编辑 / 删除 / 分类颜色 / 分类为空显示未分类」这些规则只有一处实现。
 */
@Composable
fun ExpenseDetailsScreen(container: AppContainer, navController: NavController) {
    val vm: ExpensesViewModel = viewModel { ExpensesViewModel(container.repository, container.settingsStore.expenseCurrency, container.expenseExchangeRates.state) }
    LaunchedEffect(container) { container.expenseExchangeRates.refresh() }
    val state by vm.state.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalExpenseCurrency provides state.currency,
        LocalExpenseExchangeRate provides state.exchangeRate.rate,
        LocalExpenseExchangeState provides state.exchangeRate) {
        ExpenseDetailsContent(container, navController, vm, state)
    }
}

@Composable
private fun ExpenseDetailsContent(container: AppContainer, navController: NavController,
    vm: ExpensesViewModel, state: ExpensesUiState) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    val range by vm.dateRange.collectAsStateWithLifecycle()

    var incomeTab by rememberSaveable { mutableStateOf(0) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var rangeOpen by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ExpenseEntryEntity?>(null) }
    var editingFood by remember { mutableStateOf<com.healthdiary.app.data.entity.FoodRecordEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ExpenseRowItem?>(null) }
    var detailsOnly by remember { mutableStateOf(false) }
    val swipe = remember(range, incomeTab, query) { RecordSwipeState() }
    var categoriesOpen by remember { mutableStateOf(false) }
    // 分类的新建 / 编辑（和主页同一套弹窗）
    var catCreating by remember { mutableStateOf(false) }
    var catNewIncome by remember { mutableStateOf(false) }
    var catEditing by remember { mutableStateOf<ExpenseCategoryEntity?>(null) }

    val visibleCategories = remember(categories, incomeTab) { categories.filter { it.isIncome == incomeTab } }
    val customColors = remember(visibleCategories) {
        visibleCategories.associate { it.name to it.color }
    }
    val customIcons = remember(visibleCategories) { visibleCategories.associate { it.name to it.icon } }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyword = query.trim()
    val loadingRange = state.monthStart != range.start.toString() || state.monthEnd != range.end.toString()
    val rows = remember(state.rows, incomeTab, keyword, loadingRange) {
        if (loadingRange) emptyList() else state.rows.filter { row ->
            row.isIncome == (incomeTab == 1) && row.matchesExpenseSearch(keyword)
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(range, keyword, incomeTab) { listState.scrollToItem(0) }

    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "全部明细",
        onBack = { navController.popBackStack() },
        listState = listState,
        actions = {
            IconButton(onClick = {
                if (searchOpen) {
                    focusManager.clearFocus()
                    query = ""
                }
                searchOpen = !searchOpen
            }) {
                Icon(if (searchOpen) EaseIcons.Close else EaseIcons.Search,
                    if (searchOpen) "关闭搜索" else "搜索记录")
            }
            IconButton(onClick = { focusManager.clearFocus(); categoriesOpen = true },
                enabled = !loadingRange && !state.conversionUnavailable) {
                Icon(EaseIcons.BarChart, "分类统计")
            }
            ExpenseCurrencyToggle(state.currency, { selected ->
                scope.launch { container.settingsStore.setExpenseCurrency(selected) }
            }, onRefresh = { scope.launch { container.expenseExchangeRates.refresh(force = true) } })
        }
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 28.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item(key = "expense_details_header") {
                Column(Modifier.fillMaxWidth()) {
                    TextButton(
                        onClick = { focusManager.clearFocus(); rangeOpen = true },
                        modifier = Modifier.padding(horizontal = 0.dp)
                    ) {
                        Icon(EaseIcons.CalendarMonth, "选择日期范围", Modifier.size(19.dp))
                        Text(
                            when (range) {
                                ExpenseDateRange.All -> "全部日期"
                                ExpenseDateRange.month(range.start) -> DateUtils.monthLabel(range.start.toString())
                                else -> "${range.start} 至 ${range.end}"
                            },
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        Icon(EaseIcons.ExpandMore, null, Modifier.size(16.dp))
                    }

                    if (searchOpen) {
                        val focusRequester = remember { FocusRequester() }
                        AppTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = "搜索记录名称或分类",
                            modifier = Modifier.padding(vertical = 4.dp).focusRequester(focusRequester),
                            leadingIcon = EaseIcons.Search,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            trailing = {
                                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                                    Icon(EaseIcons.Close, "清空关键词")
                                }
                            }
                        )
                        LaunchedEffect(Unit) { focusRequester.requestFocus() }
                    }

                    DesignSegments(listOf("支出", "收入"), incomeTab, { incomeTab = it })

                    if (!loadingRange && state.conversionUnavailable) {
                        Text("汇率暂不可用 · 下方显示记录币种", Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!loadingRange) {
                        Text(
                            if (keyword.isEmpty()) "共 ${rows.size} 笔 · 按日期排序" else "找到 ${rows.size} 笔记录",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
                        )
                    }
                }
            }
            if (loadingRange) return@LazyColumn
            if (rows.isEmpty()) {
                item(key = "expense_details_empty") {
                    Text(
                        when {
                            keyword.isNotEmpty() -> "没有找到匹配的记录"
                            incomeTab == 1 -> "所选日期没有收入记录"
                            else -> "所选日期没有支出记录"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                }
            } else {
                items(rows, key = { "${it.kind}:${it.manual?.id ?: it.foodRecord?.id}" }) { row ->
                    ExpenseRowLine(
                        row = row,
                        swipe = swipe,
                        onEdit = { item, quick ->
                            detailsOnly = quick
                            swipe.revealedKey = null
                            editing = item.manual
                            editingFood = item.foodRecord
                        },
                        onDelete = { deleteTarget = it },
                        customColors = customColors,
                        customIcons = customIcons
                    )
                }
            }
        }
    }

    if (rangeOpen) {
        ExpenseDateRangeSheet(range, onDismiss = { rangeOpen = false }, onSelect = {
            vm.setDateRange(it)
            rangeOpen = false
        })
    }

    editingFood?.let { food ->
        FoodExpenseEditSheet(container, food, state, categories,
            detailsOnly = detailsOnly,
            onCreateCategory = { inc -> catNewIncome = inc; catCreating = true },
            onEditCategory = { catEditing = it },
            onSaved = { _, income -> incomeTab = if (income) 1 else 0 },
            onDismiss = { editingFood = null })
    }

    // ---- 编辑（和主页同一个弹窗）----
    editing?.let { entry ->
        ExpenseEditDialog(
            title = if (entry.isIncomeBool) "编辑收入" else "编辑开销",
            start = "1900-01-01",
            end = "2100-12-31",
            initial = entry,
            detailsOnly = detailsOnly,
            initialCurrency = state.currency,
            onCurrencyChange = { selected -> scope.launch { container.settingsStore.setExpenseCurrency(selected) } },
            exchangeRateState = state.exchangeRate,
            onRefreshExchangeRate = { scope.launch { container.expenseExchangeRates.refresh(force = true) } },
            categories = categories,
            onCreateCategory = { inc -> catNewIncome = inc; catCreating = true },
            onEditCategory = { catEditing = it },
            onConfirm = { amount, date, category, note, isIncome, selectedCurrency, done ->
                vm.updateEntry(entry, amount, date, category, note, isIncome, selectedCurrency) { ok, msg ->
                    done(ok)
                    if (ok) {
                        incomeTab = if (isIncome) 1 else 0
                        val savedDate = LocalDate.parse(date)
                        if (savedDate !in range.start..range.end) vm.setMonth(date)
                        val title = note.ifBlank { category }
                        if (!title.contains(keyword, ignoreCase = true) && !category.contains(keyword, ignoreCase = true)) query = ""
                        EaseToast.showSuccess("已保存")
                    } else EaseToast.showError(msg ?: "保存失败 · 请重试")
                }
            },
            onDismiss = { if (editing?.uid == entry.uid && editing?.id == entry.id) editing = null }
        )
    }

    deleteTarget?.let { row ->
        ExpenseDeleteDialog(row, vm) { deleteTarget = null }
    }

    // ---- 分类统计（从主页挪过来的那个面板，实现是同一个 CategoryPieChart）----
    if (categoriesOpen) {
        AppBottomSheet({ categoriesOpen = false }, scrollable = true) {
            SheetHeader("分类统计", { categoriesOpen = false })
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                DesignSegments(listOf("支出", "收入"), incomeTab, { incomeTab = it })
                CategoryPieChart(
                    categories = if (incomeTab == 1) state.byIncomeCategory else state.byCategory,
                    centerLabel = if (incomeTab == 1) "总收入" else "总支出",
                    identity = range to incomeTab,
                    customColors = customColors,
                    isIncome = incomeTab == 1
                )
            }
        }
    }

    // ---- 新建 / 编辑自定义分类 ----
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
            onDelete = {
                vm.deleteCategory(c) { ok, msg ->
                    if (!ok) EaseToast.showError(msg ?: "删除失败 · 请重试")
                }
                catEditing = null
            },
            onDismiss = { if (!saving) catEditing = null },
            saving = saving
        )
    }
}
