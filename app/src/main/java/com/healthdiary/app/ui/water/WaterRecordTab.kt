package com.healthdiary.app.ui.water

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.entity.DrinkShortcutEntity
import com.healthdiary.app.data.entity.WaterLogEntity
import com.healthdiary.app.ui.components.DrinkVisuals
import com.healthdiary.app.ui.components.IconBadge
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.RecordSwipeRow
import com.healthdiary.app.ui.components.RecordSwipeState
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.UnifiedDateBar
import com.healthdiary.app.ui.components.WaterCup
import com.healthdiary.app.ui.components.dashedBorder
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.pressScale
import com.healthdiary.app.ui.icons.TabIcons
import com.healthdiary.app.ui.theme.WaterColor
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.ui.components.EaseSecondaryButton
import kotlinx.coroutines.delay

/**
 * 喝水模块的「记录」页。
 *
 * 结构：日期切换 → 今日总量卡（杯子 + 数字）→ 可横向滑动的饮品快捷卡 → 今日明细。
 */
@Composable
fun WaterRecordTab(
    date: String,
    onDateChange: (String) -> Unit,
    entries: List<WaterLogEntity>,
    total: Int,
    goal: Int,
    slots: List<DrinkShortcutEntity?>,
    onAdd: (Int) -> Unit,
    onUndo: () -> Unit,
    onDelete: (WaterLogEntity) -> Unit,
    onSetGoalClick: () -> Unit,
    onRecordSlot: (DrinkShortcutEntity) -> Unit,
    onLongPressSlot: (DrinkShortcutEntity) -> Unit,
    onMoveSlot: (Int, Int) -> Unit,
    onSetupSlot: (Int) -> Unit,
    enter: State<Float>,
    modifier: Modifier = Modifier,
    pour: WaterPourEvent? = null,
    nearbyTotals: Map<String, Int> = emptyMap()
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        flingBehavior = com.healthdiary.app.ui.components.rememberQuickFlingBehavior(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = com.healthdiary.app.ui.components.LocalGlassHeaderTopInset.current.coerceAtLeast(4.dp), bottom = 24.dp + com.healthdiary.app.ui.components.LocalBottomGlassOverlap.current),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            UnifiedDateBar(
                date = date,
                onDateChange = onDateChange,
                modifier = Modifier.enterStagger(enter, index = 0, riseDp = 8.dp),
                hasRecord = { day -> day in nearbyTotals }
            )
        }

        item {
            SoftCard(modifier = Modifier.enterStagger(enter, index = 1, riseDp = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(WaterColor.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            EaseIcons.WaterDrop,
                            null,
                            tint = WaterColor,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            // 数字滚动：加一次水，数字从旧值平滑滚到新值，而不是瞬间切换
                            RollingNumber(
                                value = total / 1000.0,
                                identity = date,
                                formatter = { Format.num(it.toFloat(), 1) },
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                " / ${Format.num(goal / 1000f, 1)} L",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        // 进度文案：**不带括号、字重放轻**——它是总量数字的注解，
                        // 抢了主数字的注意力就本末倒置了
                        Text(
                            "已完成 ${if (goal > 0) (total * 100 / goal).coerceAtMost(999) else 0}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (slots.isEmpty()) Spacer(Modifier.height(96.dp))
                else DrinkSlotRow(slots, onRecordSlot, onLongPressSlot, onMoveSlot, onSetupSlot)
                WaterPourScene(total, goal, date, pour,
                    idleName = entries.maxWithOrNull(compareBy<WaterLogEntity> { it.createdAt }.thenBy { it.id })?.drinkName
                        ?: slots.firstOrNull { it?.isPreset == true }?.name
                        ?: com.healthdiary.app.data.entity.DefaultDrinkShortcutName)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(250, 500).forEach { ml ->
                        EaseSecondaryButton(onClick = { onAdd(ml) }, modifier = Modifier.weight(1f)) {
                            Text("+${ml}ml")
                        }
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onUndo, enabled = total > 0) {
                        Icon(
                            EaseIcons.RemoveCircleOutline,
                            null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("撤销一次")
                    }
                    TextButton(onClick = onSetGoalClick) {
                        Icon(EaseIcons.Settings, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("设置目标")
                    }
                }
            }
        }

        item {
            SoftCard(modifier = Modifier.enterStagger(enter, index = 3, riseDp = 8.dp)) {
                SectionTitle("今日饮水明细", "${entries.size} 次")
                Spacer(Modifier.height(8.dp))
                if (entries.isEmpty()) {
                    Text(
                        "今天还没有喝水记录",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    // 用 Column + forEach 而不是嵌套 LazyColumn：外层已经是可滚动的，
                    // 内层再放一个 LazyColumn 会撞上无限高度约束。
                    //
                    // 每行只显示饮品、容量和时间，左滑露出删除。
                    // 原来那行常驻的「不含咖啡因」是固定信息，8 条重复 8 遍只是噪音，
                    // 所以只在真的有咖啡因时才补一个「120mg」。
                    val swipe = remember { RecordSwipeState() }
                    Column {
                        entries.forEachIndexed { i, e ->
                            if (i > 0) {
                                HorizontalDivider(
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.padding(start = 34.dp)
                                )
                            }
                            key(e.id) {
                                RecordSwipeRow(e.id.toString(), swipe, { onDelete(e) }) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(42.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // 明细行的图标同样按饮品走，和快捷卡、编辑弹窗保持一致；
                                        // 颜色只在图标底与图标上，不做整行铺色
                                        val tint = DrinkVisuals.color(e.drinkName)
                                        Box(
                                            Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(tint.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                DrinkVisuals.icon(e.drinkName),
                                                null,
                                                tint = tint,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            // 数值不再带 "+" 前缀：「水 500ml」读起来是一份记录，
                                            // 「水 +500ml」读起来像一个还没执行的动作
                                            "${e.drinkName} ${e.amountMl}ml",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (e.caffeineMg > 0) {
                                            Text(
                                                "${e.caffeineMg}mg",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.width(6.dp))
                                        }
                                        // ⚠️ 老记录的 createdAt = 0（那一列是后来才加的，
                                        // 迁移给它填的默认值就是 0），这种记录**没有时间可显示**，
                                        // 显示成「00:00」等于编一个半夜喝水的故事。
                                        // DateUtils.hhmm 对 <= 0 直接返回空串，这里顺势不画。
                                        val time = DateUtils.hhmm(e.createdAt)
                                        if (time.isNotEmpty()) {
                                            Text(
                                                time,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 饮品快捷栏：按保存顺序显示所有配置，末尾保留添加入口。
 *
 * **空槽和已配置槽必须一眼分得开**，靠三处同时不同：
 * 虚线描边 vs 实心卡底、裸描边加号 vs 饱和色图标块、一行浅字 vs 两行正文。
 * 只靠颜色深浅是不够的——浅色主题下两者几乎一样。
 */
@Composable
private fun DrinkSlotRow(
    slots: List<DrinkShortcutEntity?>,
    onRecord: (DrinkShortcutEntity) -> Unit,
    onLongPress: (DrinkShortcutEntity) -> Unit,
    onMove: (Int, Int) -> Unit,
    onSetup: (Int) -> Unit
) {
    val state = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val latestSlots by rememberUpdatedState(slots)
    val record by rememberUpdatedState(onRecord)
    val openEdit by rememberUpdatedState(onLongPress)
    val move by rememberUpdatedState(onMove)
    var pressed by remember { mutableStateOf<Int?>(null) }
    var drag by remember { mutableStateOf<DrinkSlotDrag?>(null) }
    val target by remember(state) {
        derivedStateOf { drag?.let { state.closestDrinkSlot(it.centerX) } }
    }
    val scrollDirection by remember(state) {
        derivedStateOf {
            val pointer = drag ?: return@derivedStateOf 0
            val width = state.layoutInfo.viewportSize.width
            val edge = width / 9f
            when {
                pointer.pointerX < edge && state.canScrollBackward -> -1
                pointer.pointerX > width - edge && state.canScrollForward -> 1
                else -> 0
            }
        }
    }
    LaunchedEffect(state, scrollDirection) {
        if (scrollDirection != 0) {
            val step = (state.layoutInfo.viewportSize.width / 48f).coerceAtLeast(1f)
            while (state.scrollBy(step * scrollDirection) != 0f) delay(16)
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth().clipToBounds()) {
        val tileWidth = (maxWidth - 24.dp) / 4
        com.healthdiary.app.ui.components.EaseLazyRow(
            modifier = Modifier.fillMaxWidth().pointerInput(state, rtl, haptic) {
                fun logicalX(x: Float) = if (rtl) size.width - x else x

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val x = logicalX(down.position.x)
                    val hit = state.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                        item.key is Int && x >= item.offset && x < item.offset + item.size
                    } ?: return@awaitEachGesture
                    val slot = latestSlots.firstOrNull { it?.slot == hit.key } ?: return@awaitEachGesture
                    pressed = slot.slot
                    try {
                        val hold = awaitLongPressOrCancellation(down.id)
                        if (hold == null) {
                            val up = currentEvent.changes.firstOrNull { it.id == down.id }
                            if (up?.changedToUp() == true) {
                                up.consume()
                                record(slot)
                            }
                            return@awaitEachGesture
                        }
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        hold.consume()
                        val start = hold.position
                        val center = hit.offset + hit.size / 2f
                        var moved = false
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial)
                                .changes.firstOrNull { it.id == hold.id } ?: break
                            if (change.isConsumed) break
                            val delta = change.position - start
                            if (delta.getDistance() > viewConfiguration.touchSlop) moved = true
                            if (moved) {
                                val centerX = center + logicalX(change.position.x) - logicalX(start.x)
                                drag = DrinkSlotDrag(slot, centerX, logicalX(change.position.x))
                            }
                            change.consume()
                            if (!change.pressed) {
                                val destination = drag?.let { state.closestDrinkSlot(it.centerX) }
                                if (!moved) openEdit(slot)
                                else if (destination != null && destination != slot.slot) move(slot.slot, destination)
                                break
                            }
                        }
                    } finally {
                        drag = null
                        pressed = null
                    }
                }
            },
            state = state,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(slots.size, key = { slots[it]?.slot ?: "add" }) { index ->
                val slot = slots[index]
                Box(Modifier.width(tileWidth)) {
                    if (slot == null) {
                        EmptySlotTile(onClick = { onSetup((slots.filterNotNull().maxOfOrNull { it.slot } ?: 0) + 1) })
                    } else {
                        val sorting = drag?.slot?.slot
                        ConfiguredSlotTile(
                            slot = slot,
                            highlighted = target == slot.slot && sorting != slot.slot,
                            modifier = Modifier.graphicsLayer {
                                alpha = if (sorting == slot.slot) 0.30f else 1f
                                scaleX = if (pressed == slot.slot && sorting == null) 0.96f else 1f
                                scaleY = scaleX
                            }.semantics(mergeDescendants = true) {
                                role = Role.Button
                                onClick { onRecord(slot); true }
                                onLongClick("编辑配置") { onLongPress(slot); true }
                                customActions = buildList {
                                    slots.getOrNull(index - 1)?.let { previous ->
                                        add(CustomAccessibilityAction("向前移动") { onMove(slot.slot, previous.slot); true })
                                    }
                                    slots.getOrNull(index + 1)?.let { next ->
                                        add(CustomAccessibilityAction("向后移动") { onMove(slot.slot, next.slot); true })
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
        drag?.let { active ->
            val shape = MaterialTheme.shapes.medium
            Box(
                Modifier.align(Alignment.TopStart).width(tileWidth)
                    .graphicsLayer {
                        val offset = active.centerX - size.width / 2f
                        translationX = if (rtl) -offset else offset
                    }
                    .shadow(5.dp, shape)
                    .background(MaterialTheme.colorScheme.surface, shape)
                    .clearAndSetSemantics {}
            ) {
                ConfiguredSlotTile(active.slot, highlighted = true)
            }
        }
    }
}

private data class DrinkSlotDrag(val slot: DrinkShortcutEntity, val centerX: Float, val pointerX: Float)

private fun LazyListState.closestDrinkSlot(x: Float): Int? =
    layoutInfo.visibleItemsInfo.filter { it.key is Int }
        .minByOrNull { kotlin.math.abs(it.offset + it.size / 2f - x) }?.key as? Int

@Composable
private fun ConfiguredSlotTile(
    slot: DrinkShortcutEntity,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .then(if (highlighted) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // 图标与配色都按饮品种类走：水是水滴、可乐是汽水瓶……不再是同一个杯子换颜色
        DrinkBottleArt(slot.name, Modifier.height(42.dp).width(48.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            slot.name,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            "${slot.volumeMl}ml",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun EmptySlotTile(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val outline = MaterialTheme.colorScheme.outline
    Column(
        Modifier
            .fillMaxWidth()
            .height(96.dp)
            .pressScale(pressedScale = 0.95f, interactionSource = interaction)
            .clip(RoundedCornerShape(16.dp))
            .dashedBorder(color = outline, corner = 16.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            EaseIcons.Add,
            null,
            tint = outline,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "点击设置",
            style = MaterialTheme.typography.labelSmall,
            // 比常规次要文字再淡一档：它是「这里什么都没有」的提示，不该被读成按钮文案
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            maxLines = 1
        )
    }
}

