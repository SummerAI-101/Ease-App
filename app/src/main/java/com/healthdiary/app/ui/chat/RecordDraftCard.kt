package com.healthdiary.app.ui.chat

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.record.DraftBox
import com.healthdiary.app.data.record.DraftStatus
import com.healthdiary.app.data.record.MealType
import com.healthdiary.app.data.record.RecordDraft
import com.healthdiary.app.data.record.RecordKind
import com.healthdiary.app.data.record.SleepQuality
import com.healthdiary.app.ui.components.AppChip
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.ChipStyle
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.appCard
import com.healthdiary.app.util.Format
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.WeightTimeField
import com.healthdiary.app.ui.components.rememberMotionEnabled
import com.healthdiary.app.ui.components.surfaceEntrance

/** 异常值的颜色。与计划页的提醒黄同一支，全 App 只有一种「这里不对劲」的黄 */
private val DraftWarn = Color(0xFFF0A546)

/**
 * 「即将添加的记录」预览卡。
 *
 * ## 这张卡是这个功能的全部意义
 *
 * AI 不直接写库、用户看得见每一条、勾得掉、改得动——这三件事都落在这张卡上。
 * 所以它刻意做得**像一张待办的清单**而不是一条聊天气泡：
 * 有勾选框、有明细、有修改入口，最后才是那两粒按钮。
 *
 * ## 三种状态
 *
 * - [DraftStatus.PENDING]：可勾选、可修改、有确认/取消
 * - [DraftStatus.ADDED]：只读，逐条标出**哪几条真的进了库**（没进的标灰）
 * - [DraftStatus.FAILED]：只读，头部一句「添加失败」
 * - [DraftStatus.CANCELLED]：草稿已取消；聊天页收起卡片，保留原问题和回答。
 *
 * 确认保存之后卡片保留：它要留下「刚才那件事后来到底记没记」这个答案，
 * 否则用户回头翻对话只看到一句「识别到 2 条记录」，无从判断。
 */
@Composable
fun RecordDraftCard(
    box: DraftBox,
    confirming: Boolean,
    categories: List<String>,
    onToggle: (RecordDraft, Boolean) -> Unit,
    onEdit: (RecordDraft) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onView: (RecordDraft) -> Unit = {},
    messageTime: Long = 0L
) {
    val pending = box.hasPending
    val selectedCount = box.items.count { it.selected && !it.saved }
    val incomplete = box.items.filter { it.selected && !it.saved }.any { d ->
        runCatching { java.time.LocalDate.parse(d.date) }.isFailure || (d.kind == RecordKind.AGENDA && d.agendaTime.isBlank())
    }
    val motion = rememberMotionEnabled()

    Box(if (motion) Modifier.animateContentSize(tween(180)) else Modifier) {
        if (!pending && box.items.any { it.saved }) {
            var expanded by rememberSaveable(box.items.joinToString { it.key.toString() }) { mutableStateOf(false) }
            val saved = box.items.filter { it.saved }
            val time = saved.maxOfOrNull { it.savedAt }?.takeIf { it > 0L } ?: messageTime
            val summary = saved.groupingBy { it.kind.label }.eachCount().entries.joinToString("、") { "${it.key}${it.value}条" }
            EaseCard(modifier = Modifier.fillMaxWidth(.86f), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 32.dp).clickable { expanded = !expanded }, verticalAlignment = Alignment.CenterVertically) {
                    Text("已保存 · $summary", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (time > 0L) {
                        Text(java.time.Instant.ofEpochMilli(time).atZone(java.time.ZoneId.systemDefault())
                            .format(java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm")),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(6.dp))
                    }
                    Icon(if (expanded) EaseIcons.ExpandLess else EaseIcons.ExpandMore,
                        if (expanded) "收起已保存记录" else "展开已保存记录", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AnimatedVisibility(expanded,
                    enter = if (motion) fadeIn(tween(180)) else EnterTransition.None,
                    exit = if (motion) fadeOut(tween(120)) else ExitTransition.None
                ) {
                    Column {
                        saved.forEach { draft ->
                            key(draft.key) { DraftRow(draft, box.status, categories, {}, {}, onView) }
                        }
                    }
                }
            }
            return@Box
        }

        EaseCard(modifier = Modifier.fillMaxWidth(if(box.items.any { it.saved }) .86f else .94f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 状态**只用一行低调的文字**表达：没有勾号、没有色块、没有图标。
                // 四种状态各自是一个词，扫一眼就知道这一条走到哪一步了
                Text(
                    if (confirming) "保存中" else when (box.status) {
                        DraftStatus.PENDING -> "待确认"
                        DraftStatus.ADDED -> if (box.hasPending) "部分已保存" else "已保存"
                        DraftStatus.FAILED -> "添加失败"
                        DraftStatus.CANCELLED -> "已取消"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    // 失败是唯一给到 error 的一档：它是「事情没成」，用户必须看见；
                    // 其余三档都用中性或主色，不要抢卡片的注意力
                    color = when (box.status) {
                        DraftStatus.FAILED -> MaterialTheme.colorScheme.error
                        DraftStatus.ADDED -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.weight(1f)
                )
                if (pending) {
                    Text(
                        "勾选 $selectedCount/${box.items.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // 「确认后才会写入」这句只对**还没落库**的那一档有意义；
            // 已经处理完的卡片再说一遍是噪音
            if (pending) {
                Spacer(Modifier.height(2.dp))
                Text(
                    if (incomplete) "请先在修改中补充日期或行程时间" else "确认后才会写入 · 写错可以逐条改",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))

            box.items.forEach { d ->
                key(d.key) {
                    if (pending && d.saved) Row(Modifier.fillMaxWidth().heightIn(min = 32.dp).clickable { onView(d) },
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("${d.kind.label} · ${d.title}", style = MaterialTheme.typography.labelSmall,
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Icon(EaseIcons.Check, null, Modifier.size(14.dp).surfaceEntrance(dialog = true),
                            tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(4.dp))
                        Text("已保存", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    } else DraftRow(
                        draft = d,
                        status = box.status,
                        categories = categories,
                        onToggle = { if (!confirming) onToggle(d, it) },
                        onEdit = { if (!confirming) onEdit(it) },
                        onView = onView
                    )
                }
            }

            if (pending) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (box.items.none { it.saved }) TextButton(onClick = onCancel, enabled = !confirming) { Text("取消") }
                    Spacer(Modifier.weight(1f))
                    EasePrimaryButton(
                        onClick = onConfirm,
                        enabled = !confirming && selectedCount > 0 && !incomplete
                    ) {
                        Text(if (confirming) "写入中…" else if (box.items.all { it.priceUpdateUid.isNotBlank() }) "确认更正" else "确认添加")
                    }
                }
            }
        }
    }
}

/** 一行待确认记录：勾选框 + 图标 + 标题 + 明细（+ 异常提示 / 修改） */
@Composable
private fun DraftRow(
    draft: RecordDraft,
    status: DraftStatus,
    categories: List<String>,
    onToggle: (Boolean) -> Unit,
    onEdit: (RecordDraft) -> Unit,
    onView: (RecordDraft) -> Unit
) {
    val pending = status != DraftStatus.CANCELLED && !draft.saved
    var editing by remember(draft.key) { mutableStateOf(false) }
    // 警告**每次现算**：用户改完数值它就该消失，存下来会显示一条已经不存在的问题
    val warnings = draft.warnings()
    val dimmed = !draft.selected

    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (pending) {
                CheckCircle(checked = draft.selected, onClick = { onToggle(!draft.selected) })
                Spacer(Modifier.width(10.dp))
            }
            Icon(
                kindIcon(draft.kind),
                null,
                tint = if (dimmed) MaterialTheme.colorScheme.outline
                else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${draft.kind.label} · ${draft.title}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (dimmed) MaterialTheme.colorScheme.outline
                    else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    draft.detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (draft.kind == RecordKind.FOOD && !draft.nutritionMissing) {
                    Text(
                        "蛋白 ${Format.grams(draft.protein)}g · 碳水 ${Format.grams(draft.carb)}g · 脂肪 ${Format.grams(draft.fat)}g",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // 已处理的卡片上不再给入口：那一页已经不是「待确认」了
            if (pending) {
                TextButton(
                    onClick = { editing = !editing },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Icon(EaseIcons.Edit, null, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(if (editing) "收起" else "修改", style = MaterialTheme.typography.labelSmall)
                }
            } else if (draft.saved) {
                TextButton(onClick = { onView(draft) }) { Text(if (draft.kind == RecordKind.STEPS && !draft.dateResolved) "核对旧记录" else "查看", style = MaterialTheme.typography.labelSmall) }
            } else if (status == DraftStatus.ADDED) {
                // ⚠️ **只有「确认过」的卡片才配得上「已添加」这三个字。**
                //
                // 2026-10-11 修：这一支原来只看 `draft.selected`，没看卡片状态。
                // 后果是用户点了「取消」之后，每一行右边仍然是 **「✓ 已添加」**——
                // 同一张卡上两句话正面打架，而且是往「其实记上了」那个方向误导。
                // 真机上复现过。`selected` 记的是**用户的勾选意图**，不是「写没写进库」。
                //
                // ⚠️ 同一天按需求**去掉了勾号**：状态一律只用文字。
                // 对勾在列表里是一枚「已完成」的强符号，而这一行讲的只是
                // 「这条写进去了」——用词足够了，符号反而让人以为整件事已经结束。
                Text(
                    if (draft.selected) "已添加" else "未添加",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (draft.selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline
                )
            }
            // FAILED / CANCELLED：行尾**什么都不显示**。
            // 失败与取消都是「这一轮整体没成」，逐行再标一遍只会重复头部那句话；
            // 哪几条没进去看行内那颗图标是灰的就知道（`dimmed = !draft.selected`）
        }

        Text(if (draft.date.isBlank()) "日期待确认" else "记录日期  ${draft.date}", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = if (pending) 34.dp else 0.dp))
        if (pending && draft.kind == RecordKind.FOOD && draft.priceUpdateUid.isBlank()) {
            TextButton(onClick = { onEdit(draft.asExpenseOnly()); editing = true }) {
                Text("只记账 不记饮食")
            }
        }
        if (draft.kind == RecordKind.STEPS && draft.stepsBefore > 0 && !draft.saved) Text("当日已有 ${draft.stepsBefore} 步 确认后更新为 ${draft.steps} 步 不会累加", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        if (draft.failure.isNotBlank() && !draft.saved) Text(draft.failure, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        if (warnings.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.padding(start = if (pending) 34.dp else 0.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    EaseIcons.WarningAmber,
                    null,
                    tint = DraftWarn,
                    modifier = Modifier.size(13.dp).padding(top = 2.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    warnings.joinToString("；") + "，请核对后再勾选",
                    style = MaterialTheme.typography.labelSmall,
                    color = DraftWarn
                )
            }
        }

        AnimatedVisibility(
            visible = editing,
            enter = expandVertically(tween(200)) + fadeIn(tween(160)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
            label = "draftEdit"
        ) {
            DraftEditor(draft, categories, onEdit)
        }
    }
}

/** 勾选框：自绘一个圆形，比 Material 的 Checkbox 更轻、和计划页清单的勾选手感一致 */
@Composable
private fun CheckCircle(checked: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(160),
        label = "checkBg"
    )
    val ring by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = tween(160),
        label = "checkRing"
    )
    Box(
        Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(bg)
            // 未选中时靠一圈细描边表达「这里可以点」；选中后描边与底色同色，看不出接缝
            .border(1.dp, ring, CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = if (checked) "已勾选 · 点一下取消" else "未勾选 · 点一下选中" },
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                EaseIcons.Check,
                null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/**
 * 行内编辑区。
 *
 * 就地展开而不是弹窗：需求是「在预览卡片上直接调整数值」，
 * 弹窗会把卡片挡住——用户改完一个数想核对另一条，得先关掉弹窗。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraftEditor(
    draft: RecordDraft,
    categories: List<String>,
    onEdit: (RecordDraft) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 34.dp, top = 6.dp, bottom = 2.dp)
    ) {
        if (draft.priceUpdateUid.isNotBlank()) {
            Text("只更正原记录价格 份量和营养不变", style=MaterialTheme.typography.labelSmall)
            NumberRow("更正后价格", draft.price.toFloat(), "元") {
                onEdit(draft.copy(price=it.toDouble(), selected=it>0f))
            }
            return@Column
        }
        var chooseDate by remember { mutableStateOf(false) }
        TextButton(onClick = { chooseDate = true }) { Text(if (draft.date.isBlank()) "选择记录日期" else "修改日期  ${draft.date}") }
        if (chooseDate) com.healthdiary.app.ui.life.LifeDatePicker(draft.date.ifBlank { com.healthdiary.app.util.DateUtils.today() }, { chooseDate = false }) {
            onEdit(draft.copy(date = it, dateResolved = true, failure = "", stepsBefore = -1)); chooseDate = false
        }
        when (draft.kind) {
            RecordKind.FOOD -> {
                var more by remember(draft.key) { mutableStateOf(false) }
                TextFieldRow("名称", draft.foodName) { onEdit(draft.copy(foodName = it)) }
                NumberRow("克重", draft.grams, "g") {
                    val ratio = if (draft.grams > 0f) it / draft.grams else 1f
                    onEdit(draft.copy(grams = it, kcal = draft.userKcal ?: (draft.kcal * ratio), protein = draft.protein * ratio,
                        carb = draft.carb * ratio, fat = draft.fat * ratio))
                }
                ChipRow("餐次", MealType.ALL.map { it.second to it.first }, draft.mealType) {
                    onEdit(draft.copy(mealType = it))
                }
                TextButton(onClick = { more = !more }) { Text(if (more) "收起更多选项" else "更多选项") }
                if (more) {
                NumberRow("热量", draft.kcal, "kcal") { onEdit(draft.copy(kcal = it, userKcal = it)) }
                // 价格留空 = 这顿不记账。填了之后这笔钱会写进饮食记录本身，
                // 开销页里就是一条「饮食」来源的支出——所以**没有**独立的开销卡片
                NumberRow("花费（可空）", draft.price.toFloat(), "元") {
                    onEdit(draft.copy(price = it.toDouble()))
                }
                if (draft.price > 0.0) {
                    ChipRow("消费分类", categories.map { it to it }, draft.expenseCategoryOrDefault) {
                        onEdit(draft.copy(expenseCategory = it))
                    }
                }
                HintText(if (draft.nutritionMissing) "营养尚未补全，请补充具体食物与份量后重新发送"
                    else "${draft.nutritionSource}：蛋白 ${Format.grams(draft.protein)}g · 碳水 ${Format.grams(draft.carb)}g · 脂肪 ${Format.grams(draft.fat)}g")
                }
            }
            RecordKind.EXERCISE -> {
                TextFieldRow("项目", draft.exerciseName) { onEdit(draft.copy(exerciseName = it)) }
                NumberRow("时长", draft.minutes, "分钟") { onEdit(draft.copy(minutes = it)) }
            }
            RecordKind.EXPENSE -> {
                NumberRow("金额", draft.amount.toFloat(), "元") {
                    onEdit(draft.copy(amount = it.toDouble(), selected = it > 0f))
                }
                ChipRow("分类", categories.map { it to it }, draft.category ?: "其他") {
                    onEdit(draft.copy(category = it))
                }
                TextFieldRow("备注", draft.note.orEmpty()) { onEdit(draft.copy(note = it)) }
            }
            RecordKind.STEPS -> {
                NumberRow("全天步数", draft.steps.toFloat(), "步") { onEdit(draft.copy(steps = it.toInt())) }
                if (draft.userKcal != null) {
                    NumberRow("全天活动消耗", draft.userKcal, "kcal") { onEdit(draft.copy(userKcal = it)) }
                } else TextButton(onClick = { onEdit(draft.copy(userKcal = 0f)) }) { Text("补充全天活动消耗") }
            }
            RecordKind.WEIGHT -> {
                WeightTimeField(draft.weightTime.ifBlank { null }) { onEdit(draft.copy(weightTime = it)) }
                NumberRow("体重", draft.weightKg, "kg") { onEdit(draft.copy(weightKg = it)) }
                NumberRow("腰围（可空）", draft.waistCm, "cm") { onEdit(draft.copy(waistCm = it)) }
                NumberRow("体脂率（可空）", draft.bodyFatPct, "%") { onEdit(draft.copy(bodyFatPct = it)) }
            }
            RecordKind.WATER -> {
                NumberRow("水量", draft.waterMl.toFloat(), "ml") {
                    onEdit(draft.copy(waterMl = it.toInt()))
                }
                TextFieldRow("饮品", draft.drinkName) { onEdit(draft.copy(drinkName = it)) }
                NumberRow("咖啡因（可空）", draft.caffeineMg.toFloat(), "mg") {
                    onEdit(draft.copy(caffeineMg = it.toInt()))
                }
            }
            RecordKind.SLEEP -> {
                TimeRow("入睡 23:30", draft.sleepTime) { onEdit(draft.copy(sleepTime = it)) }
                TimeRow("起床 07:00", draft.wakeTime) { onEdit(draft.copy(wakeTime = it)) }
                ChipRow(
                    "睡眠质量",
                    SleepQuality.ALL.map { it.second to it.first.toString() },
                    draft.quality.toString()
                ) { onEdit(draft.copy(quality = it.toIntOrNull() ?: 3)) }
            }
            RecordKind.NAP -> {
                TimeRow("开始 13:00", draft.napStart) { onEdit(draft.copy(napStart = it)) }
                TimeRow("结束 13:30", draft.napEnd) { onEdit(draft.copy(napEnd = it)) }
            }
            RecordKind.HEIGHT -> NumberRow("身高", draft.heightCm, "cm") {
                onEdit(draft.copy(heightCm = it))
            }
            RecordKind.AGENDA -> {
                TextFieldRow("安排什么", draft.agendaTitle) { onEdit(draft.copy(agendaTitle = it)) }
                TimeRow("时间 09:00", draft.agendaTime) { onEdit(draft.copy(agendaTime = it)) }
                draft.agendaReminderMin?.let { min ->
                    HintText(if (min == 0) "会准时提醒" else "会提前 $min 分钟提醒")
                }
            }
            RecordKind.STUDY -> {
                TextFieldRow("学了什么", draft.studyContent) { onEdit(draft.copy(studyContent = it)) }
                NumberRow("时长", draft.studyMinutes.toFloat(), "分钟") {
                    onEdit(draft.copy(studyMinutes = it.toInt()))
                }
            }
            RecordKind.NOTE -> LongTextRow("笔记内容", draft.noteContent) {
                onEdit(draft.copy(noteContent = it))
            }
            // 打卡没有可改的字段：一天一条、主键就是日期。给一句说明，免得展开之后一片空白
            RecordKind.GYM -> HintText("确认后按卡片日期保存健身房打卡 一天只记一条")
            RecordKind.BLOOD_SUGAR -> {
                NumberRow("血糖值", draft.bloodSugarMmol, "mmol/L") { onEdit(draft.copy(bloodSugarMmol = it)) }
                ChipRow(
                    "测量时段",
                    com.healthdiary.app.data.entity.BloodSugarSlot.entries.map { it.label to it.code },
                    com.healthdiary.app.data.entity.BloodSugarSlot.of(draft.bloodSugarSlot).code
                ) { onEdit(draft.copy(bloodSugarSlot = it)) }
                TimeRow("测量时间 07:30", draft.bloodSugarTime) { onEdit(draft.copy(bloodSugarTime = it)) }
            }
            RecordKind.BLOOD_PRESSURE -> {
                NumberRow("收缩压（高压）", draft.systolic.toFloat(), "mmHg") { onEdit(draft.copy(systolic = it.toInt())) }
                NumberRow("舒张压（低压）", draft.diastolic.toFloat(), "mmHg") { onEdit(draft.copy(diastolic = it.toInt())) }
                NumberRow("心率（可空）", draft.heartRate.toFloat(), "次/分") { onEdit(draft.copy(heartRate = it.toInt())) }
                TimeRow("测量时间 08:00", draft.bpTime) { onEdit(draft.copy(bpTime = it)) }
            }
        }
    }
}

@Composable
private fun TextFieldRow(label: String, value: String, onChange: (String) -> Unit) {
    AppTextField(
        value = value,
        onValueChange = { onChange(it.take(40)) },
        placeholder = label,
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
    )
}

/**
 * 时刻输入（HH:mm）。
 *
 * **不做自动补冒号/补零**：那套「敲到第 3 位就插冒号」的输入法在删字符时会和用户打架
 * （删一位又被补回来），而这里的值最终都要过 `RecordDraft.hmOrEmpty` 归一化——
 * 用户敲「23:3」和「23:30」落库是一样的。所以这里只过滤掉非法字符，别的交给那一步。
 */
@Composable
private fun TimeRow(label: String, value: String, onChange: (String) -> Unit) {
    AppTextField(
        value = value,
        onValueChange = { raw -> onChange(raw.filter { it.isDigit() || it == ':' }.take(5)) },
        placeholder = label,
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
    )
}

/** 长文本（笔记）。上限和 `RecordDraft` 里 `text` 的截断保持一致，免得改完存进去被悄悄砍掉 */
@Composable
private fun LongTextRow(label: String, value: String, onChange: (String) -> Unit) {
    AppTextField(
        value = value,
        onValueChange = { onChange(it.take(500)) },
        placeholder = label,
        singleLine = false,
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
    )
}

/**
 * 数字输入。
 *
 * 文本状态**存在本地**（`remember(key)`）而不是直接从数值渲染：
 * 直接渲染的话，用户敲「12.」的那一刻 `toFloatOrNull` 失败、数值不变，
 * 光标前的那个小数点会被下一次重组抹掉——金额和小数永远输不进去。
 */
@Composable
private fun NumberRow(label: String, value: Float, unit: String, onChange: (Float) -> Unit) {
    var text by remember(label, value) {
        mutableStateOf(if (value % 1f == 0f) value.toInt().toString() else value.toString())
    }
    AppTextField(
        value = text,
        onValueChange = { raw ->
            // 只留数字与**一个**小数点：多出来的点会让 toFloatOrNull 变 null，
            // 用户明明填了数却被静默丢掉
            val digits = raw.filter { it.isDigit() || it == '.' }
            val first = digits.indexOf('.')
            val clean = if (first < 0) digits
            else digits.substring(0, first + 1) + digits.substring(first + 1).filter { it.isDigit() }
            text = clean
            clean.toFloatOrNull()?.let(onChange)
        },
        placeholder = label,
        suffix = unit,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(label: String, options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) {
            Text("$label：${options.firstOrNull { it.second == selected }?.first ?: selected}  ▾")
        }
        com.healthdiary.app.ui.components.EaseGlassDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 260.dp)) {
            options.forEach { (name, id) ->
                androidx.compose.material3.DropdownMenuItem(text = { Text(name) }, onClick = { onPick(id); expanded = false })
            }
        }
    }
}

/** 编辑区里的一行小字说明。**不叫 `Text`**——那会和 Material 的 `Text` 撞名，看的人得先想一下用的是哪个 */
@Composable
private fun HintText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

internal fun kindIcon(kind: RecordKind): EaseGlyph = when (kind) {
    RecordKind.FOOD -> EaseIcons.Restaurant
    RecordKind.EXERCISE -> EaseIcons.DirectionsRun
    RecordKind.EXPENSE -> EaseIcons.Payments
    RecordKind.STEPS -> EaseIcons.StepCount
    RecordKind.WEIGHT -> EaseIcons.MonitorWeight
    RecordKind.WATER -> EaseIcons.WaterDrop
    RecordKind.SLEEP -> EaseIcons.Bedtime
    RecordKind.NAP -> EaseIcons.Nightlight
    RecordKind.HEIGHT -> EaseIcons.Height
    RecordKind.AGENDA -> EaseIcons.Schedule
    RecordKind.STUDY -> EaseIcons.School
    RecordKind.NOTE -> EaseIcons.EditNote
    RecordKind.GYM -> EaseIcons.FitnessCenter
    RecordKind.BLOOD_SUGAR -> EaseIcons.HealthAndSafety
    RecordKind.BLOOD_PRESSURE -> EaseIcons.FavoriteBorder
}

