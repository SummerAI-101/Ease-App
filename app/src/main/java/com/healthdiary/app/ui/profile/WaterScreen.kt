package com.healthdiary.app.ui.profile

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.collectLatest
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.DrinkShortcutEntity
import com.healthdiary.app.ui.components.GlassBottomLayout
import com.healthdiary.app.ui.components.PageBottomTabs
import com.healthdiary.app.ui.components.PageTab
import com.healthdiary.app.ui.components.Stepper
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.performRecordHaptic
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.icons.TabIcons
import com.healthdiary.app.ui.water.DrinkSlotMenuDialog
import com.healthdiary.app.ui.water.DrinkSlotSetupDialog
import com.healthdiary.app.ui.water.WaterRecordTab
import com.healthdiary.app.ui.water.WaterStatsTab
import com.healthdiary.app.ui.components.EaseAlertDialog

/**
 * 喝水模块：**记录 / 统计** 两页，底部一个页内切换器（样式与主导航栏对齐）。
 *
 * 页内导航放底部而不是顶部 TabRow：这个模块只有两页、且顶栏已经有一个返回键 +
 * 标题，再叠一行 Tab 会把内容区压得很矮；底部切换器同时和主导航栏形成同一个位置记忆。
 */
@Composable
fun WaterScreen(container: AppContainer, navController: NavController) {
    val vm: WaterViewModel = viewModel { WaterViewModel(container) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        com.healthdiary.app.ui.navigation.RecordNavigation.waterDate.collect { selected ->
            if (selected != null) {
                vm.setDate(selected)
                com.healthdiary.app.ui.navigation.RecordNavigation.waterDate.value = null
            }
        }
    }

    val date by vm.date.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val total by vm.total.collectAsStateWithLifecycle()
    val goal by vm.goal.collectAsStateWithLifecycle()
    val nearbyTotals by vm.nearbyTotals.collectAsStateWithLifecycle()
    val slots by vm.slots.collectAsStateWithLifecycle()
    val rangeDays by vm.rangeDays.collectAsStateWithLifecycle()
    val frequency by vm.frequency.collectAsStateWithLifecycle()
    val dailyCaffeine by vm.dailyCaffeine.collectAsStateWithLifecycle()
    val shares by vm.shares.collectAsStateWithLifecycle()
    val rangeCount by vm.rangeCount.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showGoalDialog by remember { mutableStateOf(false) }
    // 两种弹窗各自的目标，互不复用：一个 null 状态同时表达「新增还是编辑」会很容易写错
    var editTarget by remember { mutableStateOf<DrinkShortcutEntity?>(null) }
    var menuTarget by remember { mutableStateOf<DrinkShortcutEntity?>(null) }
    var setupSlot by remember { mutableStateOf<Int?>(null) }
    val context = LocalContext.current
    val presets = remember(slots) {
        slots.filterNotNull().mapNotNull { com.healthdiary.app.ui.water.drinkPreset(it.name) }.distinctBy { it.asset }
    }
    var ready by remember(presets) {
        mutableStateOf(presets.all { com.healthdiary.app.ui.water.DrinkPhotos.peek(it.asset) != null })
    }
    androidx.compose.runtime.LaunchedEffect(presets) {
        presets.forEach { com.healthdiary.app.ui.water.DrinkPhotos.load(context, it) }
        ready = true
    }
    var pour by remember { mutableStateOf<com.healthdiary.app.ui.water.WaterPourEvent?>(null) }
    androidx.compose.runtime.LaunchedEffect(vm) {
        vm.pours.collectLatest { event ->
            com.healthdiary.app.ui.water.drinkPreset(event.name)?.let {
                com.healthdiary.app.ui.water.DrinkPhotos.load(context, it)
            }
            pour = event
            performRecordHaptic(context)
            EaseToast.showSuccess("已记录 ${event.name} +${event.amountMl}ml")
            kotlinx.coroutines.delay(2300)
            pour = null
        }
    }

    // ⚠️ 入场时间轴必须建在 `when (tab)` **之上**：放进去的话每次切页都会被销毁重建、
    // 整页重播入场；而且它同时驱动两张图表的生长进度
    val enter = rememberEnterProgressState(identity = tab)

    Box(Modifier.fillMaxSize()) {
        com.healthdiary.app.ui.components.SubPageGlassNestedScroll(
            title = stringResource(R.string.tool_water),
            onBack = { navController.popBackStack() },
            resetKey = tab
        ) { _ ->
            GlassBottomLayout(
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                bar = {
                    PageBottomTabs(
                        tabs = listOf(
                            PageTab(R.string.tab_record, TabIcons.CupOutline, TabIcons.CupFilled),
                            PageTab(R.string.tab_stats, TabIcons.ChartOutline, TabIcons.ChartFilled)
                        ),
                        selectedIndex = tab,
                        onSelect = { tab = it }
                    )
                }
            ) {
                when (tab) {
                    0 -> WaterRecordTab(
                        date = date,
                        onDateChange = vm::setDate,
                        entries = entries,
                        total = total,
                        goal = goal,
                        nearbyTotals = nearbyTotals,
                        slots = if (ready) slots else emptyList(),
                        pour = pour?.takeIf { it.date == date },
                        onAdd = vm::add,
                        onUndo = vm::undoLast,
                        onDelete = vm::delete,
                        onSetGoalClick = { showGoalDialog = true },
                        onRecordSlot = { slot ->
                            vm.record(slot, slot.volumeMl)
                        },
                        onLongPressSlot = { menuTarget = it },
                        onMoveSlot = vm::moveSlot,
                        onSetupSlot = { setupSlot = it },
                        enter = enter
                    )
                    else -> WaterStatsTab(
                        rangeDays = rangeDays,
                        onRangeChange = vm::setRangeDays,
                        frequency = frequency,
                        dailyCaffeine = dailyCaffeine,
                        shares = shares,
                        rangeCount = rangeCount,
                        enter = enter
                    )
                }
            }

        }

    }

    // ---- 弹窗一律提到页面根节点之外，避免被 Column/LazyColumn 的布局约束带偏 ----

    if (showGoalDialog) {
        com.healthdiary.app.ui.water.WaterGoalSheet(
            current = goal,
            onConfirm = {
                vm.setGoal(it)
                showGoalDialog = false
                EaseToast.showSuccess("已保存")
            },
            onDismiss = { showGoalDialog = false }
        )
    }

    menuTarget?.let { slot ->
        DrinkSlotMenuDialog(
            slot = slot,
            onEdit = {
                editTarget = slot
                menuTarget = null
            },
            onClear = {
                vm.clearSlot(slot.slot)
                menuTarget = null
                EaseToast.showSuccess("已完成")
            },
            onDismiss = { menuTarget = null }
        )
    }

    editTarget?.let { slot ->
        DrinkSlotSetupDialog(
            slot = slot,
            slotNumber = slot.slot,
            onSave = { name, ml, caffeine ->
                vm.saveSlot(slot, name, ml, caffeine)
                editTarget = null
                EaseToast.showSuccess("已保存")
            },
            onDismiss = { editTarget = null }
        )
    }

    setupSlot?.let { n ->
        DrinkSlotSetupDialog(
            slot = null,
            slotNumber = n,
            onSave = { name, ml, caffeine ->
                vm.createSlot(n, name, ml, caffeine)
                setupSlot = null
                EaseToast.showSuccess("已保存")
            },
            onDismiss = { setupSlot = null }
        )
    }
}
