package com.healthdiary.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.healthdiary.app.R
import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.data.entity.NoteEntity
import com.healthdiary.app.data.entity.SleepRecordEntity
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.EaseCompactText as Text
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.ui.theme.LocalMemberSkin
import com.healthdiary.app.util.AgendaEntry
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import org.json.JSONArray
import org.json.JSONObject

/** 首页卡片排版形态：横条（占满整行）或 方形（半宽小方卡，相邻两张自动并排）。 */
enum class HomeCardSize(val id: String, val label: String) {
    WIDE("wide", "横条"),
    SQUARE("square", "方形");

    fun toggled(): HomeCardSize = if (this == WIDE) SQUARE else WIDE

    companion object {
        fun fromId(raw: String?): HomeCardSize = entries.firstOrNull { it.id == raw } ?: WIDE
    }
}

/**
 * 首页可自由增删、切换横条/方形与拖拽排序的全部模块。
 * 每个模块配备独立高辨识度语义彩，让整个 App 告别单调单色，更有生命力与层次感。
 */
enum class HomeWidgetId(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: EaseGlyph,
    val defaultEnabled: Boolean,
    val defaultSize: HomeCardSize,
    val accentLight: Color,
    val accentDark: Color
) {
    ENERGY(
        "energy", "饮食热量", "摄入、剩余与热量缺口", EaseIcons.Bolt, true, HomeCardSize.WIDE,
        accentLight = Color(0xFFF06F50), accentDark = Color(0xFFFF8F73)
    ),
    WEIGHT(
        "weight", "体重", "最新体重与目标进度", EaseIcons.MonitorWeight, true, HomeCardSize.SQUARE,
        accentLight = Color(0xFF2CB685), accentDark = Color(0xFF52D6A4)
    ),
    WATER(
        "water", "喝水", "饮水量与目标追踪", EaseIcons.WaterDrop, true, HomeCardSize.SQUARE,
        accentLight = Color(0xFF379FF0), accentDark = Color(0xFF66BCFF)
    ),
    EXPENSES(
        "expenses", "收支账本", "当月消费金额与笔数", EaseIcons.Wallet, true, HomeCardSize.SQUARE,
        accentLight = Color(0xFFE79824), accentDark = Color(0xFFF6BA57)
    ),
    SLEEP(
        "sleep", "睡眠", "睡眠时长与入睡作息", EaseIcons.Bedtime, true, HomeCardSize.SQUARE,
        accentLight = Color(0xFF7C72EC), accentDark = Color(0xFFA39BF8)
    ),
    WEIGHT_PROGRESS(
        "weight_progress", "减重进度", "减重里程碑与预计周期", EaseIcons.Flag, true, HomeCardSize.WIDE,
        accentLight = Color(0xFFE5678E), accentDark = Color(0xFFF58FAE)
    ),
    WORKOUT(
        "workout", "运动", "运动消耗与目标完成度", EaseIcons.DirectionsRun, false, HomeCardSize.SQUARE,
        accentLight = Color(0xFF28B978), accentDark = Color(0xFF50D898)
    ),
    CHECKIN(
        "checkin", "打卡连击", "连续记录与累计天数", EaseIcons.LocalFireDepartment, false, HomeCardSize.SQUARE,
        accentLight = Color(0xFFF36B42), accentDark = Color(0xFFFF8C68)
    ),
    NOTES(
        "notes", "手记笔记", "最新一条手记摘要", EaseIcons.AllNotes, false, HomeCardSize.WIDE,
        accentLight = Color(0xFFE09B34), accentDark = Color(0xFFF3BC64)
    ),
    AGENDA(
        "agenda", "今日小计划", "当日待办与打卡清单", EaseIcons.CalendarToday, true, HomeCardSize.WIDE,
        accentLight = Color(0xFF5379F6), accentDark = Color(0xFF81A0FF)
    ),
    QUICK_LINKS(
        "quick_links", "评估与计划", "每日评估、周报与计划入口", EaseIcons.AutoAwesome, true, HomeCardSize.WIDE,
        accentLight = Color(0xFF9867E0), accentDark = Color(0xFFB990F6)
    );

    @Composable
    fun accent(dark: Boolean): Color {
        val skin = LocalMemberSkin.current
        if (skin == null || skin == com.healthdiary.app.ui.theme.MemberSkin.XIAOYI) return if (dark) accentDark else accentLight
        val colors = MaterialTheme.colorScheme
        return when (this) {
            WEIGHT, WEIGHT_PROGRESS, WORKOUT -> colors.secondary
            WATER -> if (dark) Color(0xFFADCEDF) else Color(0xFF577A89)
            SLEEP -> if (dark) Color(0xFFD7BFE0) else Color(0xFF846C8A)
            EXPENSES -> if (dark) Color(0xFFF0C49D) else Color(0xFF996542)
            else -> colors.primary
        }
    }

    companion object {
        fun fromId(raw: String?): HomeWidgetId? = entries.firstOrNull { it.id == raw }
    }
}

data class HomeWidgetSlot(
    val widget: HomeWidgetId,
    val enabled: Boolean,
    val size: HomeCardSize
)

/**
 * 传入「编辑首页卡片」面板的实时首页快照，让每张卡片所见即所得地直接展示它在首页上的真实内容。
 */
data class HomePreviewData(
    val date: String = DateUtils.today(),
    val needsProfile: Boolean = false,
    val intake: Float = 0f,
    val target: Float = 0f,
    val gap: Float = 0f,
    val weight: Float = 0f,
    val initialWeight: Float = 0f,
    val targetWeight: Float = 0f,
    val water: Int = 0,
    val waterGoal: Int = 2000,
    val workoutKcal: Float = 0f,
    val workoutGoal: Int = 0,
    val weightRecords: List<BodyRecordEntity> = emptyList(),
    val agenda: List<AgendaEntry> = emptyList(),
    val monthExpense: Double = 0.0,
    val expenseCount: Int = 0,
    val latestSleep: SleepRecordEntity? = null,
    val latestNote: NoteEntity? = null,
    val checkinStats: Pair<Int, Int> = 0 to 0
)

sealed interface HomeLayoutRow {
    val key: String
    data class Wide(val slot: HomeWidgetSlot) : HomeLayoutRow {
        override val key: String = "wide_${slot.widget.id}"
    }
    data class PairRow(val left: HomeWidgetSlot, val right: HomeWidgetSlot?) : HomeLayoutRow {
        override val key: String = "pair_${left.widget.id}_${right?.widget?.id ?: "empty"}"
    }
}

internal fun defaultHomeLayout(
    showWeightProgress: Boolean = true,
    showAgenda: Boolean = true
): List<HomeWidgetSlot> = HomeWidgetId.entries.map { w ->
    val enabled = when (w) {
        HomeWidgetId.WEIGHT_PROGRESS -> showWeightProgress
        HomeWidgetId.AGENDA -> showAgenda
        else -> w.defaultEnabled
    }
    HomeWidgetSlot(widget = w, enabled = enabled, size = w.defaultSize)
}

internal fun parseHomeLayout(
    rawJson: String,
    fallbackWeightProgress: Boolean = true,
    fallbackAgenda: Boolean = true
): List<HomeWidgetSlot> {
    if (rawJson.isBlank()) return defaultHomeLayout(fallbackWeightProgress, fallbackAgenda)
    return runCatching {
        val arr = JSONArray(rawJson)
        val parsed = mutableListOf<HomeWidgetSlot>()
        val seen = mutableSetOf<HomeWidgetId>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val widget = HomeWidgetId.fromId(obj.optString("id")) ?: continue
            if (!seen.add(widget)) continue
            val enabled = obj.optBoolean("enabled", widget.defaultEnabled)
            val size = HomeCardSize.fromId(obj.optString("size", widget.defaultSize.id))
            parsed += HomeWidgetSlot(widget, enabled, size)
        }
        HomeWidgetId.entries.forEach { w ->
            if (w !in seen) parsed += HomeWidgetSlot(w, w.defaultEnabled, w.defaultSize)
        }
        parsed
    }.getOrElse { defaultHomeLayout(fallbackWeightProgress, fallbackAgenda) }
}

internal fun serializeHomeLayout(slots: List<HomeWidgetSlot>): String {
    val arr = JSONArray()
    slots.forEach { slot ->
        arr.put(
            JSONObject()
                .put("id", slot.widget.id)
                .put("enabled", slot.enabled)
                .put("size", slot.size.id)
        )
    }
    return arr.toString()
}

internal fun packHomeRows(
    slots: List<HomeWidgetSlot>,
    canRender: (HomeWidgetId) -> Boolean
): List<HomeLayoutRow> {
    val active = slots.filter { it.enabled && canRender(it.widget) }
    return packSlotRows(active)
}

private fun packSlotRows(slots: List<HomeWidgetSlot>): List<HomeLayoutRow> {
    val rows = mutableListOf<HomeLayoutRow>()
    var pendingSquare: HomeWidgetSlot? = null
    slots.forEach { slot ->
        if (slot.size == HomeCardSize.WIDE) {
            pendingSquare?.let {
                rows += HomeLayoutRow.PairRow(it, null)
                pendingSquare = null
            }
            rows += HomeLayoutRow.Wide(slot)
        } else {
            val left = pendingSquare
            if (left == null) {
                pendingSquare = slot
            } else {
                rows += HomeLayoutRow.PairRow(left, slot)
                pendingSquare = null
            }
        }
    }
    pendingSquare?.let { rows += HomeLayoutRow.PairRow(it, null) }
    return rows
}

/**
 * 所见即所得「编辑首页卡片」面板：
 * - 上方「展示在首页的卡片」直接渲染每张卡片在首页上的真实实时内容，支持横条 / 方形即时切换预览；
 * - 每张卡左上角红色「−」一键移除、右上角对角缩放箭头一键切换横条/方形、长按拖拽即可调序；
 * - 下方「更多可添加的卡片」同样呈现真实卡片内容，左上角绿色「+」点击一键加入。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeCustomizeSheet(
    slots: List<HomeWidgetSlot>,
    previewData: HomePreviewData = HomePreviewData(),
    onUpdate: (List<HomeWidgetSlot>) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalEaseTokens.current
    val dark = LocalDarkTheme.current
    val haptic = LocalHapticFeedback.current
    var draft by remember(slots) { mutableStateOf(slots) }

    // 拖拽排序状态（长按卡片浮起并按实时命中框交换顺序）
    var draggingWidget by remember { mutableStateOf<HomeWidgetId?>(null) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    val cardBounds = remember { mutableMapOf<HomeWidgetId, Rect>() }

    val enabledRows = remember(draft) { packHomeRows(draft) { true } }
    val disabledRows = remember(draft) { packSlotRows(draft.filter { !it.enabled }) }
    val cardBg = if (dark) colors.surfaceContainerHigh else colors.surfaceContainerLow
    val cardBorder = tokens.cardBorder
    val addGreen = if (dark) Color(0xFF47C284) else Color(0xFF2EA76C)

    fun handleDrag(widget: HomeWidgetId, delta: Offset) {
        dragDelta += delta
        val origin = cardBounds[widget]?.center ?: return
        val finger = origin + dragDelta
        val hit = cardBounds.entries.firstOrNull { (k, rect) ->
            k != widget && rect.contains(finger) && draft.any { it.widget == k && it.enabled }
        }?.key
        if (hit != null) {
            val fromIdx = draft.indexOfFirst { it.widget == widget }
            val toIdx = draft.indexOfFirst { it.widget == hit }
            if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val next = draft.toMutableList()
                val moved = next.removeAt(fromIdx)
                next.add(toIdx, moved)
                draft = next
                dragDelta = Offset.Zero
            }
        }
    }

    AppBottomSheet(onDismiss = onDismiss, scrollable = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
        ) {
            // 顶栏：左侧恢复默认 | 中间标题 | 右侧保存
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    "恢复默认",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .clip(CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            draft = defaultHomeLayout(true, true)
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
                Text(
                    "编辑首页卡片",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    modifier = Modifier.align(Alignment.Center)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .clip(CircleShape)
                        .background(colors.primary)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdate(draft)
                            onDismiss()
                        }
                        .padding(horizontal = 15.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "保存",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onPrimary
                    )
                }
            }

            // 可滚动所见即所得真实卡片画布
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "展示在首页的卡片",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Text(
                        "长按拖拽调序 · 右上角切换大小",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (enabledRows.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp)
                            .height(84.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(cardBg.copy(alpha = 0.7f))
                            .border(0.75.dp, cardBorder, RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("点击下方卡片的「+」添加到首页", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                } else {
                    enabledRows.forEach { row ->
                        when (row) {
                            is HomeLayoutRow.Wide -> {
                                EditableHomePreviewCard(
                                    slot = row.slot,
                                    previewData = previewData,
                                    isWide = true,
                                    dark = dark,
                                    isDragging = draggingWidget == row.slot.widget,
                                    dragOffset = if (draggingWidget == row.slot.widget) dragDelta else Offset.Zero,
                                    modifier = Modifier.fillMaxWidth(),
                                    onBounds = { cardBounds[row.slot.widget] = it },
                                    onToggleSize = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        draft = draft.map {
                                            if (it.widget == row.slot.widget) it.copy(size = it.size.toggled()) else it
                                        }
                                    },
                                    onRemove = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        draft = draft.map {
                                            if (it.widget == row.slot.widget) it.copy(enabled = false) else it
                                        }
                                    },
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        draggingWidget = row.slot.widget
                                        dragDelta = Offset.Zero
                                    },
                                    onDrag = { delta -> handleDrag(row.slot.widget, delta) },
                                    onDragEnd = {
                                        draggingWidget = null
                                        dragDelta = Offset.Zero
                                    }
                                )
                            }

                            is HomeLayoutRow.PairRow -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    EditableHomePreviewCard(
                                        slot = row.left,
                                        previewData = previewData,
                                        isWide = false,
                                        dark = dark,
                                        isDragging = draggingWidget == row.left.widget,
                                        dragOffset = if (draggingWidget == row.left.widget) dragDelta else Offset.Zero,
                                        modifier = Modifier.weight(1f),
                                        onBounds = { cardBounds[row.left.widget] = it },
                                        onToggleSize = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            draft = draft.map {
                                                if (it.widget == row.left.widget) it.copy(size = it.size.toggled()) else it
                                            }
                                        },
                                        onRemove = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            draft = draft.map {
                                                if (it.widget == row.left.widget) it.copy(enabled = false) else it
                                            }
                                        },
                                        onDragStart = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            draggingWidget = row.left.widget
                                            dragDelta = Offset.Zero
                                        },
                                        onDrag = { delta -> handleDrag(row.left.widget, delta) },
                                        onDragEnd = {
                                            draggingWidget = null
                                            dragDelta = Offset.Zero
                                        }
                                    )

                                    if (row.right != null) {
                                        EditableHomePreviewCard(
                                            slot = row.right,
                                            previewData = previewData,
                                            isWide = false,
                                            dark = dark,
                                            isDragging = draggingWidget == row.right.widget,
                                            dragOffset = if (draggingWidget == row.right.widget) dragDelta else Offset.Zero,
                                            modifier = Modifier.weight(1f),
                                            onBounds = { cardBounds[row.right.widget] = it },
                                            onToggleSize = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                draft = draft.map {
                                                    if (it.widget == row.right.widget) it.copy(size = it.size.toggled()) else it
                                                }
                                            },
                                            onRemove = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                draft = draft.map {
                                                    if (it.widget == row.right.widget) it.copy(enabled = false) else it
                                                }
                                            },
                                            onDragStart = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                draggingWidget = row.right.widget
                                                dragDelta = Offset.Zero
                                            },
                                            onDrag = { delta -> handleDrag(row.right.widget, delta) },
                                            onDragEnd = {
                                                draggingWidget = null
                                                dragDelta = Offset.Zero
                                            }
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // 下方「更多可添加的卡片」池（同样展示它在首页里的真实内容）
                if (disabledRows.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "更多可添加的卡片",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            "点一下加入首页",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    disabledRows.forEach { row ->
                        when (row) {
                            is HomeLayoutRow.Wide -> {
                                AddableHomePreviewCard(
                                    slot = row.slot,
                                    previewData = previewData,
                                    addGreen = addGreen,
                                    modifier = Modifier.fillMaxWidth(),
                                    onAdd = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        draft = draft.map {
                                            if (it.widget == row.slot.widget) it.copy(enabled = true) else it
                                        }
                                    }
                                )
                            }

                            is HomeLayoutRow.PairRow -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    AddableHomePreviewCard(
                                        slot = row.left,
                                        previewData = previewData,
                                        addGreen = addGreen,
                                        modifier = Modifier.weight(1f),
                                        onAdd = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            draft = draft.map {
                                                if (it.widget == row.left.widget) it.copy(enabled = true) else it
                                            }
                                        }
                                    )
                                    if (row.right != null) {
                                        AddableHomePreviewCard(
                                            slot = row.right,
                                            previewData = previewData,
                                            addGreen = addGreen,
                                            modifier = Modifier.weight(1f),
                                            onAdd = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                draft = draft.map {
                                                    if (it.widget == row.right.widget) it.copy(enabled = true) else it
                                                }
                                            }
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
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
 * 直接复用首页真实卡片组件渲染实时内容，保证「编辑首页卡片」里每一张都与首页所见完全一致。
 */
@Composable
private fun HomePreviewCardContent(
    slot: HomeWidgetSlot,
    data: HomePreviewData,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val isSquare = slot.size == HomeCardSize.SQUARE
    val today = data.date == DateUtils.today()

    val latestWeighIn = remember(data.weightRecords, data.date) {
        data.weightRecords.filter { it.date <= data.date && it.weightKg > 0f }
            .maxWithOrNull(compareBy({ it.date }, { it.timeHhmm.orEmpty() }, { it.id }))
    }
    val shownWeight = latestWeighIn?.weightKg ?: data.weight.takeIf { today && it > 0f }
    val weightGoalProgress = shownWeight?.takeIf {
        data.initialWeight > 0f && data.targetWeight > 0f && data.initialWeight != data.targetWeight
    }?.let { (it - data.initialWeight) / (data.targetWeight - data.initialWeight) }
    val weightHint = when {
        latestWeighIn != null -> "称重 ${DateUtils.display(latestWeighIn.date)}"
        shownWeight != null -> "档案体重"
        else -> "去记录体重"
    }
    val weightLabel = if (today) stringResource(R.string.home_weight_today) else "体重"
    val waterLabel = if (today) "今日饮水" else "当日饮水"
    val waterProgress = data.waterGoal.takeIf { it > 0 }?.let { data.water.toFloat() / it }
    val hasWeightJourney = data.weight > 0f && data.initialWeight > 0f && data.targetWeight > 0f

    when (slot.widget) {
        HomeWidgetId.ENERGY -> if (isSquare) {
            HomeEnergySquareCard(
                needsProfile = data.needsProfile,
                intake = data.intake,
                target = data.target,
                modifier = modifier,
                onClick = {}
            )
        } else if (data.needsProfile) {
            EaseCard(modifier = modifier, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                Text("先了解你 · 再一起记录", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text("完善身体资料后 即可生成专属每日能量目标", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                EasePrimaryButton("完善个人资料", {}, Modifier.fillMaxWidth())
            }
        } else {
            HomeEnergyCard(
                date = data.date,
                today = today,
                intake = data.intake,
                target = data.target,
                gap = data.gap,
                workoutKcal = data.workoutKcal,
                workoutGoal = data.workoutGoal,
                onCalorieDetail = {},
                onWorkoutDetail = {}
            )
        }

        HomeWidgetId.WEIGHT -> {
            val weightTint = HomeWidgetId.WEIGHT.accent(dark)
            if (isSquare) {
                HomeSquareTile(
                    label = weightLabel,
                    value = shownWeight?.let { Format.weight(it) } ?: "—",
                    unit = "kg",
                    hint = weightHint,
                    icon = EaseIcons.MonitorWeight,
                    tint = weightTint,
                    modifier = modifier,
                    progress = weightGoalProgress,
                    onClick = {}
                )
            } else {
                HomeWideStatCard(
                    label = weightLabel,
                    value = shownWeight?.let { Format.weight(it) } ?: "—",
                    unit = "kg",
                    hint = weightHint,
                    icon = EaseIcons.MonitorWeight,
                    tint = weightTint,
                    modifier = modifier,
                    progress = weightGoalProgress,
                    onClick = {}
                )
            }
        }

        HomeWidgetId.WATER -> {
            val waterTint = HomeWidgetId.WATER.accent(dark)
            if (isSquare) {
                HomeSquareTile(
                    label = waterLabel,
                    value = data.water.toString(),
                    unit = "ml",
                    hint = "目标 ${data.waterGoal} ml",
                    icon = EaseIcons.WaterDrop,
                    tint = waterTint,
                    modifier = modifier,
                    progress = waterProgress,
                    onClick = {}
                )
            } else {
                HomeWideStatCard(
                    label = waterLabel,
                    value = data.water.toString(),
                    unit = "ml",
                    hint = "目标 ${data.waterGoal} ml",
                    icon = EaseIcons.WaterDrop,
                    tint = waterTint,
                    modifier = modifier,
                    progress = waterProgress,
                    onClick = {}
                )
            }
        }

        HomeWidgetId.EXPENSES -> HomeExpenseWidgetCard(
            monthExpense = data.monthExpense,
            expenseCount = data.expenseCount,
            size = slot.size,
            modifier = modifier,
            onClick = {}
        )

        HomeWidgetId.SLEEP -> HomeSleepWidgetCard(
            latestSleep = data.latestSleep,
            size = slot.size,
            modifier = modifier,
            onClick = {}
        )

        HomeWidgetId.WEIGHT_PROGRESS -> if (isSquare) {
            HomeWeightProgressSquareCard(
                initialWeight = data.initialWeight,
                currentWeight = data.weight,
                targetWeight = data.targetWeight,
                modifier = modifier,
                onClick = {}
            )
        } else if (hasWeightJourney) {
            WeightProgressCard(
                initialWeight = data.initialWeight,
                currentWeight = data.weight,
                targetWeight = data.targetWeight,
                modifier = modifier,
                onClickCurrent = null,
                weightRecords = data.weightRecords,
                showProgress = true
            )
        } else {
            HomeWideStatCard(
                label = "减重进度",
                value = "—",
                unit = "",
                hint = "完善目标体重后开启里程碑轨迹",
                icon = EaseIcons.Flag,
                tint = HomeWidgetId.WEIGHT_PROGRESS.accent(dark),
                modifier = modifier,
                onClick = {}
            )
        }

        HomeWidgetId.WORKOUT -> HomeWorkoutWidgetCard(
            workoutKcal = data.workoutKcal,
            workoutGoal = data.workoutGoal,
            size = slot.size,
            modifier = modifier,
            onClick = {}
        )

        HomeWidgetId.CHECKIN -> HomeCheckinWidgetCard(
            totalDays = data.checkinStats.first,
            streakDays = data.checkinStats.second,
            size = slot.size,
            modifier = modifier,
            onClick = {}
        )

        HomeWidgetId.NOTES -> HomeNotesWidgetCard(
            latestNote = data.latestNote,
            size = slot.size,
            modifier = modifier,
            onClick = {}
        )

        HomeWidgetId.AGENDA -> if (isSquare) {
            HomeAgendaSquareCard(
                agenda = data.agenda,
                modifier = modifier,
                onClick = {}
            )
        } else {
            HomeAgendaWideCard(
                date = data.date,
                agenda = data.agenda.take(3),
                onOpen = {},
                onOpenEntry = {},
                onToggle = {}
            )
        }

        HomeWidgetId.QUICK_LINKS -> if (isSquare) {
            HomeQuickLinksSquareCard(
                modifier = modifier,
                onAssessment = {},
                onReports = {},
                onPlan = {}
            )
        } else {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomeQuickTile(
                    icon = EaseIcons.AutoAwesome,
                    label = "每日评估",
                    accent = HomeWidgetId.QUICK_LINKS.accent(dark),
                    modifier = Modifier.weight(1f),
                    onClick = {}
                )
                HomeQuickTile(
                    icon = EaseIcons.BarChart,
                    label = "趋势周报",
                    accent = HomeWidgetId.WATER.accent(dark),
                    modifier = Modifier.weight(1f),
                    onClick = {}
                )
                HomeQuickTile(
                    icon = EaseIcons.Flag,
                    label = "我的计划",
                    accent = HomeWidgetId.WEIGHT.accent(dark),
                    modifier = Modifier.weight(1f),
                    onClick = {}
                )
            }
        }
    }
}

@Composable
private fun EditableHomePreviewCard(
    slot: HomeWidgetSlot,
    previewData: HomePreviewData,
    isWide: Boolean,
    dark: Boolean,
    isDragging: Boolean,
    dragOffset: Offset,
    modifier: Modifier,
    onBounds: (Rect) -> Unit,
    onToggleSize: () -> Unit,
    onRemove: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val accent = slot.widget.accent(dark)
    val badgeRing = if (dark) colors.surfaceContainer else colors.surface

    Box(
        modifier = modifier
            .zIndex(if (isDragging) 60f else 1f)
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .graphicsLayer {
                translationX = dragOffset.x
                translationY = dragOffset.y
                val s = if (isDragging) 1.03f else 1f
                scaleX = s
                scaleY = s
            }
    ) {
        // 真实首页卡片本体（四周留出角标外缘空隙，防止角标被裁切或遮住关键文字）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 7.dp, start = 7.dp, end = 7.dp)
                .then(
                    if (isDragging) {
                        Modifier
                            .shadow(
                                elevation = 14.dp,
                                shape = RoundedCornerShape(22.dp),
                                clip = false,
                                ambientColor = Color.Black.copy(alpha = 0.14f),
                                spotColor = Color.Black.copy(alpha = 0.20f)
                            )
                            .border(1.5.dp, accent.copy(alpha = 0.72f), RoundedCornerShape(22.dp))
                    } else Modifier
                )
        ) {
            HomePreviewCardContent(
                slot = slot,
                data = previewData,
                modifier = Modifier.fillMaxWidth()
            )
            // 透明编辑交互遮罩：拦截卡片内部点击避免误跳页面，同时整卡支持长按拖拽排序
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(slot.widget) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { onDragStart() },
                            onDragEnd = { onDragEnd() },
                            onDragCancel = { onDragEnd() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                onDrag(dragAmount)
                            }
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            )
        }

        // 左上角：红色圆形「−」移除角标（带柔和外环，在任何卡片底色上都清晰干净）
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(22.dp)
                .shadow(2.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .background(Color(0xFFEA6963))
                .border(1.5.dp, badgeRing, CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onRemove
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(width = 9.dp, height = 1.8.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }

        // 右上角：悬浮对角伸缩按钮（一键切换横条 ⇄ 方形，带柔白/深色胶囊底避免与卡内文字重叠）
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(26.dp)
                .shadow(2.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .background(if (dark) colors.surfaceContainerHighest else Color.White)
                .border(1.dp, colors.outlineVariant.copy(alpha = if (dark) 0.45f else 0.65f), CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggleSize
                ),
            contentAlignment = Alignment.Center
        ) {
            DiagonalResizeIcon(
                isWide = isWide,
                tint = colors.onSurface.copy(alpha = 0.78f),
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun AddableHomePreviewCard(
    slot: HomeWidgetSlot,
    previewData: HomePreviewData,
    addGreen: Color,
    modifier: Modifier,
    onAdd: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val badgeRing = if (dark) colors.surfaceContainer else colors.surface

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 7.dp, start = 7.dp, end = 7.dp)
                .alpha(0.92f)
        ) {
            HomePreviewCardContent(
                slot = slot,
                data = previewData,
                modifier = Modifier.fillMaxWidth()
            )
            // 透明点击遮罩：点卡片任意处直接添加到首页，不触发卡片内部跳转
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onAdd
                    )
            )
        }

        // 左上角：清脆绿色「+」添加角标
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(22.dp)
                .shadow(2.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .background(addGreen)
                .border(1.5.dp, badgeRing, CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onAdd
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(9.dp)) {
                val c = size.width * 0.5f
                val stroke = 1.8.dp.toPx()
                drawLine(Color.White, Offset(0f, c), Offset(size.width, c), stroke, StrokeCap.Round)
                drawLine(Color.White, Offset(c, 0f), Offset(c, size.height), stroke, StrokeCap.Round)
            }
        }
    }
}

/**
 * 对角双向伸缩箭头：
 * - isWide == true（当前为横条）：两箭头向内收拢（↗↙），暗示点一下变小成方形；
 * - isWide == false（当前为方形）：两箭头向外展开（↙↗），暗示点一下拉宽成横条。
 */
@Composable
private fun DiagonalResizeIcon(
    isWide: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.4.dp.toPx()
        val head = w * 0.28f
        if (isWide) {
            // 向内收拢箭头
            val blEnd = Offset(w * 0.42f, h * 0.58f)
            drawLine(tint, Offset(w * 0.08f, h * 0.92f), blEnd, stroke, StrokeCap.Round)
            drawLine(tint, blEnd, Offset(blEnd.x - head, blEnd.y), stroke, StrokeCap.Round)
            drawLine(tint, blEnd, Offset(blEnd.x, blEnd.y + head), stroke, StrokeCap.Round)
            val trEnd = Offset(w * 0.58f, h * 0.42f)
            drawLine(tint, Offset(w * 0.92f, h * 0.08f), trEnd, stroke, StrokeCap.Round)
            drawLine(tint, trEnd, Offset(trEnd.x + head, trEnd.y), stroke, StrokeCap.Round)
            drawLine(tint, trEnd, Offset(trEnd.x, trEnd.y - head), stroke, StrokeCap.Round)
        } else {
            // 向外展开箭头
            val bl = Offset(w * 0.12f, h * 0.88f)
            val tr = Offset(w * 0.88f, h * 0.12f)
            drawLine(tint, bl, tr, stroke, StrokeCap.Round)
            drawLine(tint, bl, Offset(bl.x + head, bl.y), stroke, StrokeCap.Round)
            drawLine(tint, bl, Offset(bl.x, bl.y - head), stroke, StrokeCap.Round)
            drawLine(tint, tr, Offset(tr.x - head, tr.y), stroke, StrokeCap.Round)
            drawLine(tint, tr, Offset(tr.x, tr.y + head), stroke, StrokeCap.Round)
        }
    }
}
