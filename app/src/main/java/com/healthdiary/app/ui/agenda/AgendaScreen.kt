package com.healthdiary.app.ui.agenda

import androidx.compose.ui.res.stringResource
import com.healthdiary.app.R
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.LocalOverlayStyle
import com.healthdiary.app.ui.components.LocalCardTone
import com.healthdiary.app.ui.theme.InputFieldShape
import com.healthdiary.app.ui.theme.LocalDarkTheme
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.healthdiary.app.data.entity.AgendaReminderEntity
import com.healthdiary.app.ui.notify.AgendaReminder
import com.healthdiary.app.ui.components.WheelTimePicker
import com.healthdiary.app.ui.theme.AccentGap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AGENDA_PLAN_PROMPT_HOUR
import com.healthdiary.app.data.AgendaAutoPrefs
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.tomorrowNeedsPlan
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.EmptyArt
import com.healthdiary.app.ui.components.EmptyStateArt
import com.healthdiary.app.ui.components.Motion
import com.healthdiary.app.ui.components.SheetActions
import com.healthdiary.app.ui.components.SheetContentPadding
import com.healthdiary.app.ui.components.SheetGap
import com.healthdiary.app.ui.components.pressScale
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.performRecordHaptic
import com.healthdiary.app.ui.components.dashedBorder
import com.healthdiary.app.ui.components.guardedWrite
import kotlinx.coroutines.flow.first
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.navigation.navigateToRecordPage
import com.healthdiary.app.util.AgendaEntry
import com.healthdiary.app.util.AgendaKind
import com.healthdiary.app.util.AgendaPlan
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.MealPlan
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import com.healthdiary.app.ui.components.easeFieldColors
import com.healthdiary.app.ui.components.EaseAlertDialog

/**
 * 今日行程：**「今天我准备做什么」**。
 *
 * ## 一页 + 一条连续的清单
 *
 * 刻意**不给每条行程套一张卡片**。一条一行：左边小号时间是时间，中间内容，
 * 右边一枚很小的状态文字，行与行之间一条几乎看不见的细线。卡片套卡片会让人一眼
 * 只看到三件事，而这一页的价值恰恰是「今天有几件事、都是什么」。
 *
 * ## 这一页不做什么
 *
 * 它**不是**当天记录的镜像。早餐/午餐/晚餐/加餐一律不进来——那些属于饮食模块。
 * 自动出现的只有三件事，且都要用户真的开了对应功能：运动（有启用的计划）、
 * 记录体重、今日打卡。
 *
 * ## 完成状态
 *
 * 页面上没有一处独立的勾选状态（自建项除外）。运动项的完成来自计划打卡、
 * 记录体重来自 `body_record`、打卡来自 `checkin_record`。
 *
 * ## 主动规划
 *
 * 页面底部会在晚上提示「明天还没有安排」，日期区还有「今天 / 明天 / 本周」三个快捷入口——
 * 这一页希望用户养成的是**提前安排**的习惯，而不只是回看今天做了什么。
 */
@Composable
fun AgendaScreen(
    container: AppContainer,
    navController: NavController,
    startDate: String = DateUtils.today(),
    /** 从提醒通知点进来时带的那条 id；[Routes.NO_ITEM] = 不指定。**落地就展开它的编辑面板** */
    openItemId: Long = Routes.NO_ITEM
) {
    val vm: AgendaViewModel = viewModel { AgendaViewModel(container, startDate) }
    val date by vm.date.collectAsStateWithLifecycle()

    val entries by vm.entries.collectAsStateWithLifecycle()
    val nowHhmm by vm.nowHhmm.collectAsStateWithLifecycle()
    val autoPrefs by vm.autoPrefs.collectAsStateWithLifecycle()
    val week by vm.week.collectAsStateWithLifecycle()

    val today = DateUtils.today()
    val isToday = date == today
    val (doneCount, total) = AgendaPlan.progress(entries)
    val now = if (isToday) nowHhmm else ""

    // 日期切换的方向：+1 = 往后翻（新内容从右边进来），-1 = 往前翻
    var dirX by remember { mutableStateOf(1f) }
    var lastDate by remember { mutableStateOf(date) }
    LaunchedEffect(date) {
        if (date != lastDate) {
            dirX = if (date > lastDate) 1f else -1f
            lastDate = date
        }
    }

    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AgendaEntry?>(null) }

    // 选时间面板的快捷键：优先放**用户当天已经用过的时间**，比固定那四个准
    val usedTimes = remember(entries) { entries.map { it.timeHhmm }.distinct() }

    // 首页「＋ 添加行程」/「明天还没有安排 ›」点进来的：切到那一天并把添加面板打开。
    // 和 `ExerciseNavigation` 同一套：值即日期，消费掉置回 null
    val pendingAdd by AgendaNavigation.pendingAdd.collectAsStateWithLifecycle()
    LaunchedEffect(pendingAdd) {
        val d = pendingAdd ?: return@LaunchedEffect
        vm.setDate(d)
        adding = true
        AgendaNavigation.consume()
    }
    // 从提醒通知点进来：等列表到了就把那一条的编辑面板展开。
    // `first()` 会挂起到第一帧数据 —— 首页/行程页都会补插自动项，所以一定会来
    LaunchedEffect(openItemId) {
        if (openItemId == Routes.NO_ITEM) return@LaunchedEffect
        val list = vm.entries.first()
        list.firstOrNull { it.id == openItemId }?.let { editing = it }
    }

    var showAuto by remember { mutableStateOf(false) }
    // 正在播删除动画的那一行：先让它缩掉，落库删行放在动画之后
    var removingId by remember { mutableStateOf(-1L) }
    var confirmingDelete by remember { mutableStateOf<AgendaEntry?>(null) }
    LaunchedEffect(removingId) {
        val id = removingId
        if (id > 0) {
            delay(240)
            // 删失败就如实说一声：那一行会自己滑回来（库里还在），
            // 静默吞掉的话用户只看到「点了删除、过一会儿又出现了」
            vm.remove(id) { ok, msg ->
                if (!ok) EaseToast.showError(msg ?: "删除失败 · 请重试")
            }
            removingId = -1L
        }
    }

    val openAdd = guardedWrite(container) { adding = true }

    // 晚上回到家、今天的事基本定了，而明天还空着 → 底部轻轻提一句
    val suggestTomorrow = isToday &&
        DateUtils.hourOf(DateUtils.nowMillis()) >= AGENDA_PLAN_PROMPT_HOUR &&
        tomorrowNeedsPlan(week)

    Box(Modifier.fillMaxSize()) {
        val scrollState = rememberScrollState()
        val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
        com.healthdiary.app.ui.components.SubPageGlassScroll(
            title = stringResource(R.string.tool_agenda),
            onBack = { navController.popBackStack() },
            scrollState = scrollState,
            actions = {
                IconButton(onClick = { showAuto = true }) {
                    Icon(EaseIcons.Tune, "自动任务设置")
                }
                IconButton(onClick = openAdd) {
                    Icon(EaseIcons.Add, "添加行程")
                }
            }
        ) { topInset ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(start = 20.dp, end = 20.dp, top = topInset, bottom = 24.dp + navBottom)
            ) {
                DateLine(
                    date = date,
                    isToday = isToday,
                    nowHhmm = now,
                    onDateChange = vm::setDate
                )

                Spacer(Modifier.height(12.dp))

                StatusBlock(
                    statusLine = AgendaPlan.statusLine(doneCount, total, isToday),
                    done = doneCount,
                    total = total
                )

                Spacer(Modifier.height(6.dp))

                if (entries.isEmpty()) {
                    EmptyBlock(onAdd = openAdd)
                } else {
                    entries.forEachIndexed { i, entry ->
                        key(entry.id) {
                            AnimatedVisibility(
                                visible = removingId != entry.id,
                                // 入场交给 AgendaRow 自己做（这样新增的那一条也能自己淡进来），
                                // 这里只管退场
                                enter = EnterTransition.None,
                                exit = shrinkVertically(animationSpec = Motion.ShrinkVert) +
                                    fadeOut(animationSpec = Motion.FadeOut)
                            ) {
                                AgendaRow(
                                    entry = entry,
                                    isToday = isToday,
                                    ongoing = isToday && AgendaPlan.isOngoing(entry, nowHhmm),
                                    index = i,
                                    dirX = dirX,
                                    onToggle = {
                                        // 体重没完成时点它 → 带他去记一笔（**是跳页，不是弹窗**，
                                        // 因为「勾上」需要一条真实体重值，这里造不出来）
                                        if (!entry.done && entry.kind == AgendaKind.WEIGHT) {
                                            navController.navigate(Routes.BODY)
                                        } else {
                                            vm.toggle(entry, !entry.done)
                                        }
                                    },
                                    onEdit = { editing = entry }
                                )
                            }
                        }
                        if (i < entries.lastIndex) Hairline()
                    }
                    // 「添加」放在清单**末尾**，而不是一颗悬浮在页面上的大按钮：
                    // 一页里最重的那块颜色不该是「新增」，而且悬浮按钮会一直盖住最后一行
                    Spacer(Modifier.height(14.dp))
                    AddRow(onClick = openAdd)
                }

                DesignSection("向前看一天")
                DesignRow(EaseIcons.CalendarToday, "规划明天", "现在安排 · 明天就容易开始") { vm.setDate(DateUtils.addDays(today, 1)); adding = true }
                DesignRow(EaseIcons.CalendarToday, "未来7天", "仅统计你自己安排的事项") { navController.navigate(Routes.AGENDA_WEEK) }
                RoutineSchedule(container, date)

                Spacer(Modifier.height(28.dp))
            }
        }

    }

    if (adding) {
        var saving by remember { mutableStateOf(false) }
        AgendaEditSheet(
            existing = null,
            date = date,
            onDismiss = { if (!saving) adding = false },
            onSave = { title, time, note, kind, reminder, repeatWeekly, _ ->
                if (!saving) {
                    saving = true
                    vm.add(title, time, note, kind, reminder, repeatWeekly) { ok, msg ->
                        saving = false
                        // 只有真写进库才关面板、才提示成功；失败把表单原样留着让用户改
                        if (ok) adding = false else EaseToast.showError(msg ?: "保存失败 · 请重试")
                    }
                }
            },
            onDelete = null,
            saving = saving,
            usedTimes = usedTimes
        )
    }

    editing?.let { entry ->
        // 当前这条的提醒设置。`remember(entry.id)` —— 换一条要重新读，
        // 不带 key 的话会沿用上一条的值，用户会看到别人的提醒档位
        var reminderOffset by remember(entry.id) { mutableStateOf<Int?>(null) }
        LaunchedEffect(entry.id) { reminderOffset = vm.reminderOf(entry) }
        var saving by remember(entry.id) { mutableStateOf(false) }
        AgendaEditSheet(
            existing = entry,
            date = date,
            usedTimes = usedTimes,
            onDismiss = { if (!saving) editing = null },
            onSave = { title, time, note, kind, _, _, targetDate ->
                // 编辑模式下提醒是**改一下立刻落库**的，不走这里，所以最后一个参数丢掉
                if (!saving) {
                    saving = true
                    vm.update(entry.id, title, time, note, kind, targetDate) { ok, msg ->
                        saving = false
                        if (ok) editing = null else EaseToast.showError(msg ?: "保存失败 · 请重试")
                    }
                }
            },
            saving = saving,
            // 改提醒**立刻落库**，不等点保存 —— 调度器在观察这张表，写进去就重排
            reminderOffset = reminderOffset,
            onReminderChange = { v ->
                // 乐观翻转 + 失败回滚：提醒是「改一下立刻落库」的，
                // 但界面不能留一个「看着开了、其实没存」的档位
                val prev = reminderOffset
                reminderOffset = v
                vm.setReminder(entry, v) { ok, msg ->
                    if (!ok) {
                        reminderOffset = prev
                        EaseToast.showError(msg ?: "提醒设置失败")
                    }
                }
            },
            onDelete = {
                confirmingDelete = entry
            }
        )
    }
    confirmingDelete?.let { entry ->
        com.healthdiary.app.ui.components.ConfirmDialog(
            title = "删除这条行程？", message = entry.title, confirmText = "删除", danger = true,
            onConfirm = { confirmingDelete = null; editing = null; removingId = entry.id },
            onDismiss = { confirmingDelete = null }
        )
    }

    if (showAuto) {
        AutoTasksSheet(
            container = container,
            prefs = autoPrefs,
            exerciseCount = entries.count { it.kind == AgendaKind.EXERCISE },
            onWeight = vm::setWeightEnabled,
            onCheckin = vm::setCheckinEnabled,
            onGoExercise = {
                showAuto = false
                navController.navigateToRecordPage(Routes.EXERCISE)
            },
            onDismiss = { showAuto = false }
        )
    }
}

// ---------------------------------------------------------------------------
// 顶部：日期 + 快捷跳转 + 状态
// ---------------------------------------------------------------------------

@Composable
private fun DateLine(date: String, isToday: Boolean, nowHhmm: String, onDateChange: (String) -> Unit) {
    com.healthdiary.app.ui.components.UnifiedDateBar(date, onDateChange)
}

/** 翻天的小圆钮。刻意比 IconButton 小一圈——它是辅助操作，不该和内容抢注意力 */
@Composable
private fun DateStepButton(
    icon: EaseGlyph,
    contentDesc: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDesc,
            tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
            modifier = Modifier.size(17.dp)
        )
    }
}

/**
 * 今天 / 明天 / 本周。
 *
 * 这三个不是「筛选」而是**跳转**——「本周」直接去另外一页。放在日期旁边，
 * 是想让「往后看一眼」比「翻今天」更顺手一点：这一页真正想促成的是提前规划。
 */
@Composable
private fun QuickJump(
    date: String,
    today: String,
    onToday: () -> Unit,
    onTomorrow: () -> Unit,
    onWeek: () -> Unit
) {
    val tomorrow = DateUtils.addDays(today, 1)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QuickChip("今天", date == today, onToday)
        QuickChip("明天", date == tomorrow, onTomorrow)
        QuickChip("本周", false, onWeek)
    }
}

@Composable
private fun QuickChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent,
        tween(180),
        label = "jumpBg"
    )
    val fg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(180),
        label = "jumpFg"
    )
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = fg,
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

/**
 * 今日状态：一句动态文案 + 已完成 N / M + 一条很细的进度条。
 *
 * 数字与进度条由**同一个**补间值驱动（数字是它反算出来的），
 * 所以不可能出现「数字跳到 3/4 了、条子还在半路」。
 */
@Composable
private fun StatusBlock(statusLine: String, done: Int, total: Int) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text("已经完成", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.Bottom) {
            RollingNumber(done.toDouble(), "agendaDone", { it.toInt().toString() }, style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp))
            Text(" / $total 件", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 7.dp))
        }
        if (total == 0) Text("安排一件小事 · 慢慢开始", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------------------
// 一条行程
// ---------------------------------------------------------------------------

/**
 * 一行行程：`07:00 │ 称体重 / 记录今天的体重，趋势才连得上          未完成`。
 *
 * 整行可点 = 编辑；右侧那枚状态文字自己吃手势 = 完成 / 去记录。
 * 两者分工和上一版的卡片一致，只是不再有卡片。
 *
 * ⚠️ 入场动画放在**这一行自己**身上（`remember` + `Animatable`），而不是父级共享一条时间轴：
 * 共享时间轴只在「换日期」时重播，用户新加的那一条会**硬生生蹦出来**。
 * 按 id 记住各自的状态之后，新增的那一行自然地从它所在的位置淡进来，
 * 而数据刷新（同一批 id）不会重播。
 */
@Composable
private fun AgendaRow(
    entry: AgendaEntry,
    isToday: Boolean,
    ongoing: Boolean,
    index: Int,
    dirX: Float,
    /** 点状态标签：双向切换完成状态 */
    onToggle: () -> Unit,
    onEdit: () -> Unit
) {
    val accent = accentOf(entry.kind)
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(
            1f,
            tween(300, delayMillis = (index * 40).coerceAtMost(240), easing = FastOutSlowInEasing)
        )
    }
    // 完成后只是**弱化**，不是灰掉：这一页要保留回看当天做了什么的能力
    val titleColor by animateColorAsState(
        if (entry.done) MaterialTheme.colorScheme.onSurfaceVariant
        else MaterialTheme.colorScheme.onSurface,
        tween(260),
        label = "rowTitle"
    )
    val noteAlpha by animateFloatAsState(if (entry.done) 0.6f else 1f, tween(260), label = "rowNote")
    val statusColor by animateColorAsState(
        if (entry.done) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(260),
        label = "rowStatus"
    )

    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 10.dp.toPx()
                translationX = (1f - appear.value) * dirX * 18.dp.toPx()
            }
            .clickable(onClick = onEdit),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 时间：小号、低饱和。不抢戏，但一眼能扫到
        Text(
            entry.timeHhmm,
            Modifier.width(42.dp),
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.labelSmall,
            color = if (ongoing) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )

        // 时间与内容之间一道很淡的竖线：一条清单里最轻的「这里分了两栏」
        Box(
            Modifier
                .padding(horizontal = 11.dp)
                .width(1.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        )

        Column(
            Modifier
                .weight(1f)
                .padding(vertical = 11.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    iconOf(entry.kind),
                    contentDescription = null,
                    tint = accent.copy(alpha = if (entry.done) 0.55f else 0.9f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    entry.title,
                    // 一屏要看六七条，标题收一档：bodyMedium 仍是这一行里最大的字，
                    // 但整页的高度明显下来了（用户反馈「字体和占用空间要更小」）
                    style = MaterialTheme.typography.bodyMedium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (ongoing) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "进行中",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            val sub = subtitleOf(entry, isToday)
            if (sub.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(start = 21.dp)
                        .graphicsLayer { alpha = noteAlpha }
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        StatusChip(
            done = entry.done,
            canToggle = !entry.completedByTime,
            accent = accent,
            statusColor = statusColor,
            onToggle = onToggle
        )
    }
}

/**
 * 右侧那枚「未完成 / 已完成」。
 *
 * ## 为什么只有它能点、而且不做长按
 *
 * 上一版是**整行都能点**，手指划过就会把状态改掉；所以那时加了一道 380ms 的长按确认。
 * 但长按本身又变成了新的摩擦——一次简单的勾选要按住将近半秒。
 *
 * 现在两件事一起收口：
 * - **只有这一小块能改状态**（整行其余地方点开的是编辑弹层，不碰状态），
 *   误触面积从「一整行」缩到「一枚 60dp 的小胶囊」，长按就不再需要了；
 * - 点下去**立即生效**，只有一点颜色过渡 + 一次短促震动。
 *
 * **双向**：未完成 → 已完成 → 再点回到未完成。取消不需要二次确认，
 * 因为这里没有破坏性——它改的就是「这一条做没做」。
 */
@Composable
private fun StatusChip(
    done: Boolean,
    canToggle: Boolean,
    accent: Color,
    statusColor: Color,
    onToggle: () -> Unit
) {
    val context = LocalContext.current
    // 2026-10-02：和 AgendaHomeSection 的 PlanPill 对齐 —— 底色一律 accent 体系，
    // 未完成不再是「透明底 + 灰描边」（那个描边和输入框的灰边撞在一起，分不清是不是能点）
    val bg by animateColorAsState(
        targetValue = accent.copy(alpha = if (done) 0.15f else 0.08f),
        tween(200),
        label = "chipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = Color.Transparent,
        tween(200),
        label = "chipBorder"
    )

    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, borderColor, CircleShape)
            .pressScale(0.94f, interactionSource = interaction)
            .clickable(
                enabled = canToggle,
                interactionSource = interaction,
                indication = null,
                onClick = {
                    // 轻量反馈：一次短促震动。**不弹任何东西**
                    performRecordHaptic(context)
                    onToggle()
                }
            )
            .padding(horizontal = 9.dp, vertical = 6.dp)
    ) {
        Text(
            if (done) "已完成" else "未完成",
            style = MaterialTheme.typography.labelSmall,
            color = statusColor,
            maxLines = 1
        )
    }
}

/**
 * 副标题（备注那一行）。
 *
 * ⚠️ 已完成的项**仍然显示它自己的备注**，不要换成「已完成」——右侧那枚状态标签
 * 已经写着「已完成」了，两边都写就是同一句话说两遍。上一版没有右侧标签时
 * 这里才需要顶替。
 *
 * 历史日期上**不显示「去记一笔」这类行动号召**——那天已经过去了。
 */
private fun subtitleOf(entry: AgendaEntry, isToday: Boolean): String = when {
    entry.note.isNotBlank() -> entry.note
    entry.done -> "已完成"
    !isToday -> "未记录"
    else -> ""
}

/**
 * 清单末尾的「添加行程」。
 *
 * 虚线框是这一套 UI 里「这里可以放东西」的既有语汇（同 `dashedBorder` 在别的页面的用法），
 * 比一颗悬浮大按钮轻得多，也不会一直盖住最后一行。
 */
@Composable
private fun AddRow(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .dashedBorder(
                color = MaterialTheme.colorScheme.outline,
                corner = 14.dp,
                strokeWidth = 1.dp,
                dash = 5.dp,
                gap = 4.dp
            )
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            EaseIcons.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            "添加行程",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 行程之间的分隔：一条淡到几乎看不见的线，比纯留白更能表达「这些是一伙的」 */
@Composable
private fun Hairline() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    )
}

// ---------------------------------------------------------------------------
// 空态 / 规划提示
// ---------------------------------------------------------------------------

@Composable
private fun EmptyBlock(onAdd: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        EmptyStateArt(EmptyArt.NOTE, "今天还没有安排")
        Spacer(Modifier.height(4.dp))
        Text(
            "给自己安排一件想完成的事吧",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onAdd,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Icon(EaseIcons.Add, null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text("添加第一件事", style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * 页面底部的「规划明天」提示。
 *
 * 刻意做得**很轻**：一条细线 + 三行小字，不是一张卡片。这一页要养成的习惯是
 * 「睡前想一下明天」，但任何一次弹窗式打扰都会让这个习惯变成负担。
 */
@Composable
private fun PlanTomorrowHint(onPlan: () -> Unit, onWeek: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            "明天还没有安排",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(3.dp))
        Text(
            "提前安排一下 · 明天会轻松很多",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "规划明天",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onPlan)
                    .padding(vertical = 4.dp, horizontal = 2.dp)
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                EaseIcons.KeyboardArrowRight,
                null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.weight(1f))
            Text(
                "看本周",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onWeek)
                    .padding(vertical = 4.dp, horizontal = 6.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 添加 / 编辑弹层
// ---------------------------------------------------------------------------

/**
 * 新增与编辑共用一个弹层（`existing == null` 就是新增）。
 *
 * 时间一律由 M3 的 24 小时制 `TimePicker` 给出，**不做文本输入**——
 * 计划页那个「敲 8:20 保存键一直是灰的」的 bug 就是因为文本输入要用户去满足
 * 一个补零格式，而用户根本不知道有这条规矩。
 *
 * 类型选择器只在**自建项**上出现：系统项的 `type` 决定完成状态怎么算、勾选写哪张表，
 * 让一次编辑把它改掉，等于把「记录体重」变成一条普通待办，而且不会报任何错。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AgendaEditSheet(
    existing: AgendaEntry?,
    /** 这条行程算在哪一天。**算「提醒会不会落在过去」要用它** */
    date: String,
    onDismiss: () -> Unit,
    onSave: (title: String, timeHhmm: String, note: String, kind: AgendaKind, reminderOffset: Int?, repeatWeekly: Boolean?, date: String) -> Unit,
    onDelete: (() -> Unit)?,
    /** 正在写入。true 时禁用保存钮，防止连点写出两条一样的行程 */
    saving: Boolean = false,
    /** 当前这条的提醒提前量（分钟）。null = 没设。**新建时恒为 null** —— 还没有 id */
    reminderOffset: Int? = null,
    onReminderChange: (Int?) -> Unit = {},
    /** 当天已有行程用过的时间 —— 选时间面板把它们排在最前面 */
    usedTimes: List<String> = emptyList()
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    var kind by remember { mutableStateOf(existing?.kind ?: AgendaKind.LIFE) }
    var time by remember {
        mutableStateOf(existing?.timeHhmm?.takeIf { MealPlan.isValidTime(it) } ?: "09:00")
    }
    var picking by remember { mutableStateOf(false) }
    var pickingReminder by remember { mutableStateOf(false) }
    // 新增模式：本地先攒着，保存后由 vm.add 拿着新 id 写进去（见 AgendaViewModel.add 的注释）
    var newReminder by remember { mutableStateOf<Int?>(null) }
    var repetition by remember { mutableStateOf(0) }
    var targetDate by remember(existing?.id, date) { mutableStateOf(date) }
    val validDate = targetDate.length == 10 && runCatching { java.time.LocalDate.parse(targetDate) }.isSuccess

    if (pickingReminder) {
        ReminderPickerDialog(
            current = if (existing != null) reminderOffset else newReminder,
            itemTime = time,
            onDismiss = { pickingReminder = false },
            onPick = {
                pickingReminder = false
                if (existing != null) onReminderChange(it) else newReminder = it
            }
        )
    }

    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        Column(SheetContentPadding) {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // ① 标题行：右边那枚圆形垃圾桶取代了底部那条红色文字按钮
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (existing == null) "添加行程" else "编辑行程",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.weight(1f))
                    if (onDelete != null) TextButton(onClick = onDelete, enabled = !saving) { Text("删除") }
                }

                // ② 做什么
                AgendaLabel("做什么？") {
                    AgendaField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = "晚饭后散步"
                    )
                }

                // ③ 时间与提醒**并排**：两个都是「点开一个面板」的入口，各占一半
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(Modifier.weight(1f)) {
                        AgendaLabel("时间") {
                            AgendaTapField(
                                text = time,
                                icon = EaseIcons.Schedule,
                                desc = "改时间",
                                onClick = { picking = true }
                            )
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        val shown = if (existing != null) reminderOffset else newReminder
                        AgendaLabel("提醒") {
                            AgendaTapField(
                                text = AgendaReminderEntity.PRESETS.toMap()[shown]
                                    ?: shown?.let { "提前 $it 分钟" } ?: "不提醒",
                                icon = EaseIcons.NotificationsNone,
                                desc = "改提醒",
                                onClick = { pickingReminder = true }
                            )
                        }
                    }
                }

                // ④ 过期提示：**挂在时间那行下面**（原来摆在「做什么」上面，位置不对）。
                // ⚠️ 提醒落在过去会被调度器静默跳过，而且两种来源后果不同 ——
                // 自建项是一次性的，错过就永远不响；自动项天天重复，今天过了明天照常
                run {
                    val effOffset = if (existing != null) reminderOffset else newReminder
                    val isPast = effOffset?.let { off ->
                        AgendaReminder.Item("", date, time, "").triggerAt(off)
                            ?.let { it <= System.currentTimeMillis() } ?: false
                    } ?: false
                    if (isPast) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (LocalDarkTheme.current) Color(0xFF3A2F1A)
                                    else Color(0xFFFAEEDA)
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                EaseIcons.Info, null,
                                tint = Color(0xFF854F0B),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (existing?.source == "custom" || existing == null)
                                    "这个时间今天已经过了，这条不会响 —— 换一个稍后的时间"
                                else "这个时间今天已经过了 · 明天照常提醒",
                                fontSize = 12.sp,
                                color = Color(0xFF854F0B)
                            )
                        }
                    }
                }

                if (existing?.isAuto != true) {
                    AgendaLabel("类型") {
                        TypePicker(selected = kind, onSelect = { kind = it })
                    }
                }

                AgendaLabel("备注（可选）") {
                    AgendaField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = "想写点什么"
                    )
                }
                if (existing != null && !existing.kind.isSystem && existing.kind != AgendaKind.MEDICINE) {
                    AgendaLabel(if (existing.isRecurring) "这一次的日期" else "日期") {
                        AgendaField(value = targetDate, onValueChange = { targetDate = it.take(10) },
                            placeholder = "YYYY-MM-DD")
                    }
                }
                if (existing == null) {
                    AgendaLabel("重复") {
                        com.healthdiary.app.ui.components.DesignSegments(
                            listOf("仅一次", "每天", "每周"), repetition, { repetition = it })
                    }
                }

                Spacer(Modifier.height(2.dp))

                // ⑤ 只留一个全宽主按钮。下滑/点遮罩 = 放弃，所以不再有「取消」
                EasePrimaryButton(
                    onClick = {
                        onSave(title, time, note, kind, if (existing == null) newReminder else null,
                            if (repetition == 0) null else repetition == 2, targetDate)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = title.isNotBlank() && validDate && !saving
                ) {
                    Text(
                        if (existing == null) "添加" else "保存",
                        fontSize = 16.sp
                    )
                }
            }
        }
    }

    if (picking) {
        // 改成底部面板（原来是居中对话框）。临时值由面板自己管，
        // 「确定」才落到 `time` 上；下滑/点遮罩 = 放弃修改
        TimePickerSheet(
            initial = time,
            usedTimes = usedTimes,
            onConfirm = { time = it; picking = false },
            onDismiss = { picking = false }
        )
    }
}

/**
 * 字段标签：12sp 次要灰，摆在控件**上方**。
 *
 * 这一版把「标签 + 控件」的样式统一了 —— 原来只有「做什么/备注」走 `LabeledField`，
 * 「时间」是自己写的一套，两者高度和圆角都不一样。
 */
@Composable
private fun AgendaLabel(label: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp, bottom = 6.dp)
        )
        content()
    }
}

/**
 * 统一输入框：**48dp 高、圆角 14dp、实色底、平时没有描边**，聚焦时才浮出 1.5dp accent 框。
 *
 * 没有沿用 `AppTextField`：那个是「白 60% 底 + 常驻细描边」的另一套语言，
 * 而这里在浮层内部，底色要实色、描边只在聚焦时出现。
 */
@Composable
private fun AgendaField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val accent = LocalCardTone.current.accentNow
    val fieldBg = LocalOverlayStyle.current?.field ?: MaterialTheme.colorScheme.surfaceVariant
    val shape = InputFieldShape
    var focused by remember { mutableStateOf(false) }

    Box(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(fieldBg)
            .then(if (focused) Modifier.border(1.5.dp, accent, shape) else Modifier)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(
                placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.outline
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(accent),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
        )
    }
}

/** 点击型字段（时间 / 提醒）：同一副壳，里面是「图标 + accent 文字」 */
@Composable
private fun AgendaTapField(
    text: String,
    icon: com.healthdiary.app.ui.icons.EaseGlyph,
    desc: String,
    onClick: () -> Unit
) {
    val accent = LocalCardTone.current.accentNow
    val fieldBg = LocalOverlayStyle.current?.field ?: MaterialTheme.colorScheme.surfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(InputFieldShape)
            .background(fieldBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, desc, tint = accent, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = accent, maxLines = 1)
    }
}

/** 一行小标签 + 它的控件。标签到控件的间距比控件之间小，视线才不会断 */
@Composable
private fun LabeledField(label: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp, bottom = 7.dp)
        )
        content()
    }
}

/**
 * 类型选择器：一排带线性图标的轻胶囊。
 *
 * 手写而不用 `AppChip`：那个没有 leading 图标槽，而这一组选项**必须带图标**
 * （「运动/健康/学习/生活」光看两个字分不出气质）。版式照着 `AppChip` 来——
 * 未选中透明底 + 细描边，选中才有同色淡底，靠底色而不是边框粗细区分。
 *
 * 用 `FlowRow` 而不是 `Row`：5 个胶囊在 411dp 宽的屏幕上排不下。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypePicker(selected: AgendaKind, onSelect: (AgendaKind) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AgendaKind.pickable.forEach { k ->
            TypeChip(kind = k, selected = k == selected, onClick = { onSelect(k) })
        }
    }
}

@Composable
private fun TypeChip(kind: AgendaKind, selected: Boolean, onClick: () -> Unit) {
    val accent = accentOf(kind)
    val bg by animateColorAsState(
        if (selected) accent.copy(alpha = 0.12f) else Color.Transparent,
        tween(180),
        label = "typeChipBg"
    )
    val border by animateColorAsState(
        if (selected) accent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline,
        tween(180),
        label = "typeChipBorder"
    )
    val fg by animateColorAsState(
        if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(180),
        label = "typeChipText"
    )

    Row(
        Modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(iconOf(kind), null, tint = fg, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(kind.label, style = MaterialTheme.typography.labelMedium, color = fg)
    }
}

// ---------------------------------------------------------------------------
// 自动任务弹层
// ---------------------------------------------------------------------------

/**
 * 「自动任务」：决定这一页自动出现什么。
 *
 * 只有两个开关——运动**没有开关**，它由「有没有启用的运动计划」决定，
 * 那件事归运动页管，在这里再放一个开关就会出现两个真相来源。
 *
 * ⚠️ 文案必须说清「关掉不等于删除」：用户看到卡片消失，第一反应是
 * 「我的体重记录是不是没了」。关掉的只是这一页上的一个入口。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AutoTasksSheet(
    container: AppContainer,
    prefs: AgendaAutoPrefs,
    exerciseCount: Int,
    onWeight: (Boolean) -> Unit,
    onCheckin: (Boolean) -> Unit,
    onGoExercise: () -> Unit,
    onDismiss: () -> Unit
) {
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        Column(SheetContentPadding) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "自动任务",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Ease 按你的设置自动加进行程的任务。关掉只是这里不再显示，" +
                        "已经记下的数据一条都不会少",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SheetGap(2.dp)

                AutoSwitchRow(
                    icon = iconOf(AgendaKind.WEIGHT),
                    label = AgendaKind.WEIGHT.label,
                    sub = AgendaPlan.NOTE_WEIGHT,
                    checked = prefs.weightEnabled,
                    onCheckedChange = onWeight
                )
                AutoSwitchRow(
                    icon = iconOf(AgendaKind.CHECKIN),
                    label = AgendaKind.CHECKIN.label,
                    sub = AgendaPlan.NOTE_CHECKIN,
                    checked = prefs.checkinEnabled,
                    onCheckedChange = onCheckin
                )

                SheetGap(2.dp)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SheetGap(2.dp)

                // 运动不是开关，是「有没有计划」的结果——把这件事直接说清楚，
                // 免得用户在这里找不到开关，以为功能坏了
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        iconOf(AgendaKind.EXERCISE),
                        null,
                        tint = accentOf(AgendaKind.EXERCISE),
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            AgendaKind.EXERCISE.label,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            if (exerciseCount > 0) "今天的计划里有 $exerciseCount 项"
                            else "还没有启用的运动计划",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onGoExercise) {
                    Text("去运动页管理计划", style = MaterialTheme.typography.labelMedium)
                }
                RecurringTaskList(container)
            }
        }
    }
}

/** 开关行。版式对着设置页那套：整行可点，图标 + 两行文字 + 右侧开关 */
@Composable
private fun AutoSwitchRow(
    icon: EaseGlyph,
    label: String,
    sub: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * 提醒提前量选择器。选项来自 [AgendaReminderEntity.PRESETS]，
 * 外加一个「自定义」——用户输入任意分钟数。
 */
/**
 * 提醒提前量选择器。
 *
 * ## 交互：**单选即时生效** —— 点哪一项就选中并关掉弹窗
 *
 * 唯一例外是「自定义」：它需要用户输入分钟数，所以在**原弹窗内**展开一个输入框 +
 * 「确定」，而不是再弹一层。多弹一层会让「我刚才点的是哪个」变得含糊。
 *
 * 所以「取消」只在没选任何东西时才是出口；选完就没有确认步骤了，这是有意的 ——
 * 单选列表加确认按钮是多余的一步。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderPickerDialog(
    current: Int?,
    /** 这条行程本身的时间点。**让用户能心算出提醒落在几点**，不用自己减 */
    itemTime: String,
    onDismiss: () -> Unit,
    onPick: (Int?) -> Unit
) {
    var custom by remember { mutableStateOf(false) }
    var customText by remember { mutableStateOf("") }
    val presetValues = AgendaReminderEntity.PRESETS.map { it.first }
    val isCustomCurrent = current != null && current !in presetValues

    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("提前多久提醒") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "事项时间：$itemTime",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))

                // 「不提醒」是**关掉**，和「选一个提前量」性质不同，用分隔线隔开。
                // 混在一列里用户会以为它只是「提前 0 分钟」的另一种说法
                ReminderOption("不提醒", current == null) { onPick(null) }
                HorizontalDivider(
                    Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                AgendaReminderEntity.PRESETS.forEach { (v, label) ->
                    ReminderOption(label, current == v) { onPick(v) }
                }
                ReminderOption("自定义", isCustomCurrent) { custom = true }

                if (custom) {
                    OutlinedTextField(
                        colors = easeFieldColors(),
                        value = customText,
                        onValueChange = { customText = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("提前多少分钟") },
                        suffix = { Text("分钟") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = InputFieldShape
                    )
                    TextButton(
                        onClick = { onPick(customText.toIntOrNull()) },
                        enabled = (customText.toIntOrNull() ?: -1) >= 0
                    ) { Text("确定") }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/** 单选行：文字 + **选中时右侧的对勾**。只把文字染蓝太弱，扫一眼看不出选了哪个 */
@Composable
private fun ReminderOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                EaseIcons.Check, "已选",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
